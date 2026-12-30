use futures_util::{SinkExt, StreamExt};
use std::collections::HashMap;
use std::sync::{Arc, Mutex};
use tokio::net::TcpListener;
use tokio::sync::mpsc;
use tokio_tungstenite::tungstenite::Message;

type Peers = Arc<Mutex<HashMap<String, HashMap<String, mpsc::UnboundedSender<Message>>>>>;

/// WebSocket signaling WebRTC: klien kirim JSON
/// {"type":"join","room":"1","peer":"<user_id>"} lalu offer/answer/ice
/// diteruskan ke peer lain di room yang sama. Audio peer-to-peer
/// lewat STUN/TURN Cloudflare (lihat /api/ice).
pub fn spawn() {
    let port: u16 = std::env::var("NGABUBURIT_WS_PORT")
        .ok()
        .and_then(|v| v.parse().ok())
        .unwrap_or(8796);
    std::thread::spawn(move || {
        let rt = tokio::runtime::Builder::new_multi_thread()
            .enable_all()
            .build()
            .expect("runtime signaling");
        rt.block_on(async move {
            let listener = TcpListener::bind(("0.0.0.0", port))
                .await
                .expect("bind signaling");
            eprintln!("signaling ws://0.0.0.0:{port}");
            let peers: Peers = Arc::new(Mutex::new(HashMap::new()));
            while let Ok((stream, _)) = listener.accept().await {
                let peers = peers.clone();
                tokio::spawn(handle(stream, peers));
            }
        });
    });
}

async fn handle(stream: tokio::net::TcpStream, peers: Peers) {
    let Ok(ws) = tokio_tungstenite::accept_async(stream).await else {
        return;
    };
    let (mut sink, mut source) = ws.split();
    let (tx, mut rx) = mpsc::unbounded_channel::<Message>();
    tokio::spawn(async move {
        while let Some(msg) = rx.recv().await {
            if sink.send(msg).await.is_err() {
                break;
            }
        }
    });
    let mut room_id = String::new();
    let mut peer_id = String::new();
    while let Some(Ok(msg)) = source.next().await {
        if !msg.is_text() {
            continue;
        }
        let text = msg.to_text().unwrap_or_default().to_string();
        let Ok(value) = serde_json::from_str::<serde_json::Value>(&text) else {
            continue;
        };
        match value["type"].as_str().unwrap_or_default() {
            "join" => {
                room_id = value["room"].as_str().unwrap_or_default().to_string();
                peer_id = value["peer"].as_str().unwrap_or_default().to_string();
                if room_id.is_empty() || peer_id.is_empty() {
                    continue;
                }
                let others: Vec<String> = {
                    let mut map = peers.lock().unwrap();
                    let room = map.entry(room_id.clone()).or_default();
                    let others: Vec<String> = room.keys().cloned().collect();
                    room.insert(peer_id.clone(), tx.clone());
                    others
                };
                let _ = tx.send(Message::text(
                    serde_json::json!({"type":"joined","peers":others}).to_string(),
                ));
                broadcast(
                    &peers,
                    &room_id,
                    &peer_id,
                    serde_json::json!({"type":"peer-joined","peer":peer_id}).to_string(),
                );
            }
            "offer" | "answer" | "ice" | "speaking" | "mute" | "hand" | "gift" | "room-update" | "member-update" | "kicked" => {
                if room_id.is_empty() {
                    continue;
                }
                let mut out = value.clone();
                out["from"] = serde_json::json!(peer_id);
                if let Some(to) = value["to"].as_str() {
                    send_to(&peers, &room_id, to, out.to_string());
                } else {
                    broadcast(&peers, &room_id, &peer_id, out.to_string());
                }
            }
            "leave" => break,
            _ => {}
        }
    }
    if !room_id.is_empty() && !peer_id.is_empty() {
        {
            let mut map = peers.lock().unwrap();
            if let Some(room) = map.get_mut(&room_id) {
                room.remove(&peer_id);
            }
        }
        broadcast(
            &peers,
            &room_id,
            &peer_id,
            serde_json::json!({"type":"peer-left","peer":peer_id}).to_string(),
        );
    }
}

fn broadcast(peers: &Peers, room: &str, except: &str, text: String) {
    let map = peers.lock().unwrap();
    if let Some(members) = map.get(room) {
        for (id, tx) in members {
            if id != except {
                let _ = tx.send(Message::text(text.clone()));
            }
        }
    }
}

fn send_to(peers: &Peers, room: &str, to: &str, text: String) {
    let map = peers.lock().unwrap();
    if let Some(tx) = map.get(room).and_then(|m| m.get(to)) {
        let _ = tx.send(Message::text(text));
    }
}
