use laravel::prelude::*;
use rand::RngCore;
use rusqlite::params;
use serde_json::{Value, json};
use sha2::{Digest, Sha256};

use crate::services::db;

pub fn sha256_hex(input: &str) -> String {
    Sha256::digest(input.as_bytes())
        .iter()
        .map(|b| format!("{b:02x}"))
        .collect()
}

/// Salted iterated SHA-256. bcrypt cost 6 took ~35s on this VPS
/// (host iowait/steal), which timed out registration from phones.
/// Legacy bcrypt hashes still verify; they upgrade on next register.
fn hash_password(password: &str) -> String {
    let mut salt = [0u8; 16];
    rand::thread_rng().fill_bytes(&mut salt);
    let salt_hex: String = salt.iter().map(|b| format!("{b:02x}")).collect();
    format!("s256${salt_hex}${}", stretch(&salt_hex, password))
}
fn stretch(salt_hex: &str, password: &str) -> String {
    let mut digest = sha256_hex(&format!("{salt_hex}:{password}"));
    for _ in 0..5000 {
        digest = sha256_hex(&digest);
    }
    digest
}
fn verify_password(password: &str, stored: &str) -> bool {
    if let Some(rest) = stored.strip_prefix("s256$") {
        if let Some((salt, expected)) = rest.split_once('$') {
            return stretch(salt, password) == expected;
        }
        return false;
    }
    bcrypt::verify(password, stored).unwrap_or(false)
}

fn resp(status: u16, body: Value) -> Response {
    Response::new(Json(body)).with_status(status)
}

fn body_json(request: &Request) -> Value {
    request
        .content()
        .and_then(|b| serde_json::from_slice(b).ok())
        .unwrap_or_else(|| json!({}))
}

fn auth(request: &Request) -> Option<Value> {
    request
        .bearer_token()
        .map(str::trim)
        .filter(|v| !v.is_empty())
        .and_then(db::user_by_token)
}

fn issue_token(user_id: i64) -> String {
    let mut bytes = [0u8; 32];
    rand::thread_rng().fill_bytes(&mut bytes);
    let token: String = bytes.iter().map(|b| format!("{b:02x}")).collect();
    let c = db::conn();
    let _ = c.execute(
        "INSERT INTO tokens(token_hash,user_id,created_at,updated_at) VALUES(?1,?2,datetime('now'),datetime('now'))",
        params![sha256_hex(&token), user_id],
    );
    token
}

fn user_json(c: &rusqlite::Connection, id: i64) -> Value {
    c.query_row(
        "SELECT id,name,username,coins,level FROM users WHERE id=?1",
        params![id],
        |r| {
            Ok(json!({"id":r.get::<_,i64>(0)?,"name":r.get::<_,String>(1)?,
            "username":r.get::<_,String>(2)?,"coins":r.get::<_,i64>(3)?,"level":r.get::<_,i64>(4)?}))
        },
    )
    .unwrap_or_else(|_| json!(null))
}

pub async fn health() -> Response {
    resp(
        200,
        json!({"status":"ok","service":"ngabuburit","runtime":"laravel-rust"}),
    )
}

pub async fn register(request: Request) -> Response {
    let body = body_json(&request);
    let name = body["name"].as_str().unwrap_or_default().trim();
    let username = body["username"].as_str().unwrap_or_default().trim();
    let password = body["password"].as_str().unwrap_or_default();
    if name.is_empty() || username.len() < 3 || password.len() < 6 {
        return resp(
            422,
            json!({"message":"Nama, username (min 3), dan kata sandi (min 6) wajib diisi."}),
        );
    }
    let hash = hash_password(password);
    let c = db::conn();
    match c.execute(
        "INSERT INTO users(name,username,password_hash,created_at,updated_at) VALUES(?1,?2,?3,datetime('now'),datetime('now'))",
        params![name, username, hash],
    ) {
        Ok(_) => {
            let id = c.last_insert_rowid();
            resp(
                201,
                json!({"token":issue_token(id),"user":user_json(&c,id)}),
            )
        }
        Err(_) => resp(409, json!({"message":"Username sudah dipakai."})),
    }
}

pub async fn login(request: Request) -> Response {
    let body = body_json(&request);
    let username = body["username"].as_str().unwrap_or_default().trim();
    let password = body["password"].as_str().unwrap_or_default();
    let c = db::conn();
    let row = c.query_row(
        "SELECT id,password_hash FROM users WHERE username=?1",
        params![username],
        |r| Ok((r.get::<_, i64>(0)?, r.get::<_, String>(1)?)),
    );
    let verified = match &row {
        Ok((_, hash)) => verify_password(password, hash),
        Err(_) => false,
    };
    match row {
        Ok((id, _)) if verified => {
            resp(200, json!({"token":issue_token(id),"user":user_json(&c,id)}))
        }
        _ => resp(401, json!({"message":"Username atau kata sandi salah."})),
    }
}

/// Login Google: ID token dari Credential Manager diverifikasi ke Google
/// (tokeninfo), audience harus GOOGLE_WEB_CLIENT_ID di env VPS.
/// Akun dicari dari google_sub, lalu email, kalau belum ada dibuatkan.
pub async fn google_login(request: Request) -> Response {
    let client_id = std::env::var("GOOGLE_WEB_CLIENT_ID").unwrap_or_default();
    if client_id.trim().is_empty() {
        return resp(503, json!({"message":"Login Google belum dikonfigurasi di server."}));
    }
    let body = body_json(&request);
    let id_token = body["id_token"].as_str().unwrap_or_default().trim();
    if id_token.is_empty() {
        return resp(422, json!({"message":"Token Google kosong."}));
    }
    let verified = reqwest::Client::new()
        .get(format!("https://oauth2.googleapis.com/tokeninfo?id_token={id_token}"))
        .send()
        .await
        .ok()
        .filter(|r| r.status().is_success());
    let Some(response) = verified else {
        return resp(401, json!({"message":"Token Google tidak valid."}));
    };
    let Ok(claims) = response.json::<Value>().await else {
        return resp(401, json!({"message":"Token Google tidak valid."}));
    };
    let aud_ok = claims["aud"].as_str() == Some(client_id.trim());
    let email = claims["email"].as_str().unwrap_or_default().trim().to_lowercase();
    let email_ok = claims["email_verified"].as_str() == Some("true")
        || claims["email_verified"].as_bool() == Some(true);
    let sub = claims["sub"].as_str().unwrap_or_default().trim().to_string();
    if !aud_ok || !email_ok || sub.is_empty() || email.is_empty() {
        return resp(401, json!({"message":"Akun Google tidak terverifikasi."}));
    }
    let name = claims["name"].as_str().unwrap_or_default().trim();
    let name = if name.is_empty() { email.split('@').next().unwrap_or("Pengguna") } else { name };
    let c = db::conn();
    let existing: Option<i64> = c.query_row(
        "SELECT id FROM users WHERE google_sub=?1", params![sub], |r| r.get(0)).ok()
        .or_else(|| c.query_row(
            "SELECT id FROM users WHERE email=?1", params![email], |r| r.get(0)).ok());
    let user_id = match existing {
        Some(id) => {
            let _ = c.execute(
                "UPDATE users SET google_sub=?1,email=?2,updated_at=datetime('now') WHERE id=?3",
                params![sub, email, id]);
            id
        }
        None => {
            let base: String = email.split('@').next().unwrap_or("pengguna")
                .chars().filter(|ch| ch.is_ascii_alphanumeric() || *ch == '_' || *ch == '.')
                .collect();
            let base = if base.len() < 3 { format!("{base}user") } else { base };
            let mut username = base.clone();
            let mut suffix = 1;
            loop {
                let taken: bool = c.query_row(
                    "SELECT COUNT(*) FROM users WHERE username=?1",
                    params![username], |r| r.get::<_, i64>(0))
                    .map(|n| n > 0).unwrap_or(false);
                if !taken { break; }
                suffix += 1;
                username = format!("{base}{suffix}");
            }
            let unusable = hash_password(&format!("google:{sub}:{}", sha256_hex(&sub)));
            match c.execute(
                "INSERT INTO users(name,username,password_hash,google_sub,email,created_at,updated_at) VALUES(?1,?2,?3,?4,?5,datetime('now'),datetime('now'))",
                params![name, username, unusable, sub, email]) {
                Ok(_) => c.last_insert_rowid(),
                Err(_) => return resp(409, json!({"message":"Akun Google gagal dibuat."})),
            }
        }
    };
    resp(200, json!({"token":issue_token(user_id),"user":user_json(&c,user_id)}))
}

pub async fn me(request: Request) -> Response {
    match auth(&request) {
        Some(user) => resp(200, json!({"user": user})),
        None => resp(401, json!({"message":"Masuk dulu."})),
    }
}

fn room_json(c: &rusqlite::Connection, id: i64) -> Value {
    c.query_row(
        "SELECT r.id,r.title,r.category,r.description,r.is_live,r.created_at,
                u.id,u.name,u.username,
                (SELECT COUNT(*) FROM room_members m WHERE m.room_id=r.id AND COALESCE(m.banned,0)=0),
                COALESCE(r.locked,0),COALESCE(r.slow_mode_seconds,0),COALESCE(r.recording,0),r.invite_code
         FROM rooms r JOIN users u ON u.id=r.host_id WHERE r.id=?1",
        params![id],
        |r| {
            Ok(json!({
                "id":r.get::<_,i64>(0)?,"title":r.get::<_,String>(1)?,
                "category":r.get::<_,String>(2)?,"description":r.get::<_,String>(3)?,
                "is_live":r.get::<_,i64>(4)?==1,"created_at":r.get::<_,Option<String>>(5)?.unwrap_or_default(),
                "host":{"id":r.get::<_,i64>(6)?,"name":r.get::<_,String>(7)?,"username":r.get::<_,String>(8)?},
                "listeners":r.get::<_,i64>(9)?,
                "locked":r.get::<_,i64>(10)?==1,"slow_mode_seconds":r.get::<_,i64>(11)?,
                "recording":r.get::<_,i64>(12)?==1,"invite_code":r.get::<_,Option<String>>(13)?
            }))
        },
    )
    .unwrap_or_else(|_| json!(null))
}

pub async fn rooms() -> Response {
    let c = db::conn();
    let Ok(mut stmt) = c.prepare("SELECT id FROM rooms WHERE is_live=1 ORDER BY id DESC LIMIT 100") else {
        return resp(500, json!({"message":"Server bermasalah. Coba lagi."}));
    };
    let ids: Vec<i64> = stmt
        .query_map([], |r| r.get(0))
        .map(|rows| rows.collect::<Vec<_>>())
        .unwrap_or_default()
        .into_iter()
        .filter_map(|r| r.ok())
        .collect();
    let rooms: Vec<Value> = ids.iter().map(|id| room_json(&c, *id)).collect();
    resp(200, json!({"rooms": rooms}))
}

pub async fn create_room(request: Request) -> Response {
    let Some(user) = auth(&request) else {
        return resp(401, json!({"message":"Masuk dulu."}));
    };
    let body = body_json(&request);
    let title = body["title"].as_str().unwrap_or_default().trim();
    if title.is_empty() {
        return resp(422, json!({"message":"Judul room wajib diisi."}));
    }
    let category = body["category"].as_str().unwrap_or("Ngabuburit");
    let description = body["description"].as_str().unwrap_or_default();
    let c = db::conn();
    let invite = invite_code();
    let _ = c.execute(
        "INSERT INTO rooms(host_id,title,category,description,invite_code,created_at,updated_at) VALUES(?1,?2,?3,?4,?5,datetime('now'),datetime('now'))",
        params![user["id"].as_i64().unwrap(), title, category, description, invite],
    );
    let id = c.last_insert_rowid();
    let _ = c.execute(
        "INSERT OR IGNORE INTO room_members(room_id,user_id,role,seat,muted,created_at,updated_at) VALUES(?1,?2,'host',0,1,datetime('now'),datetime('now'))",
        params![id, user["id"].as_i64().unwrap()],
    );
    room_detail(Params(id)).await
}

pub async fn room_detail(Params(id): Params<i64>) -> Response {
    let c = db::conn();
    let room = room_json(&c, id);
    if room.is_null() {
        return resp(404, json!({"message":"Room tidak ditemukan."}));
    }
    let Ok(mut stmt) = c.prepare(
        "SELECT u.id,u.name,u.username,m.role,m.seat,m.muted,
                COALESCE(m.hand_raised,0),m.requested_seat,COALESCE(m.chat_muted,0),
                COALESCE((SELECT SUM(g.price) FROM gift_events e JOIN gifts g ON g.id=e.gift_id
                          WHERE e.room_id=m.room_id AND e.to_user_id=m.user_id),0)
                + COALESCE((SELECT SUM(g.price) FROM gift_events e JOIN gifts g ON g.id=e.gift_id
                          WHERE e.room_id=m.room_id AND e.from_user_id=m.user_id),0)/2
                + (SELECT COUNT(*) FROM messages msg WHERE msg.room_id=m.room_id AND msg.user_id=m.user_id)*2
         FROM room_members m JOIN users u ON u.id=m.user_id
         WHERE m.room_id=?1 AND COALESCE(m.banned,0)=0
         ORDER BY m.seat IS NULL, m.seat, m.created_at, m.id",
    ) else {
        return resp(500, json!({"message":"Server bermasalah. Coba lagi."}));
    };
    let members: Vec<Value> = stmt
        .query_map(params![id], |r| {
            Ok(json!({"id":r.get::<_,i64>(0)?,"name":r.get::<_,String>(1)?,
            "username":r.get::<_,String>(2)?,"role":r.get::<_,String>(3)?,
            "seat":r.get::<_,Option<i64>>(4)?,"muted":r.get::<_,i64>(5)?==1,
            "hand_raised":r.get::<_,i64>(6)?==1,"requested_seat":r.get::<_,Option<i64>>(7)?,
            "chat_muted":r.get::<_,i64>(8)?==1,"score":r.get::<_,i64>(9)?}))
        })
        .map(|rows| rows.filter_map(|r| r.ok()).collect())
        .unwrap_or_default();
    resp(200, json!({"room": room, "members": members}))
}

pub async fn join_room(Params(id): Params<i64>, request: Request) -> Response {
    let Some(user) = auth(&request) else {
        return resp(401, json!({"message":"Masuk dulu."}));
    };
    let body = body_json(&request);
    join_room_inner(id, user["id"].as_i64().unwrap(), body["invite_code"].as_str()).await
}

async fn join_room_inner(id: i64, user_id: i64, invite: Option<&str>) -> Response {
    let c = db::conn();
    let room = room_json(&c, id);
    if room.is_null() {
        return resp(404, json!({"message":"Room tidak ditemukan."}));
    }
    if room["is_live"].as_bool() != Some(true) {
        return resp(410, json!({"message":"Room sudah ditutup host."}));
    }
    let member: Option<(i64, i64)> = c.query_row(
        "SELECT COALESCE(banned,0), COALESCE(seat,-1) FROM room_members WHERE room_id=?1 AND user_id=?2",
        params![id, user_id], |r| Ok((r.get(0)?, r.get(1)?))).ok();
    if let Some((1, _)) = member {
        return resp(403, json!({"message":"Kamu dikeluarkan dari room ini oleh host."}));
    }
    let is_host = room["host"]["id"].as_i64() == Some(user_id);
    let invite_ok = invite.map(str::trim).filter(|v| !v.is_empty())
        .map(|v| room["invite_code"].as_str() == Some(v)).unwrap_or(false);
    if room["locked"].as_bool() == Some(true) && member.is_none() && !is_host && !invite_ok {
        return resp(403, json!({"message":"Room dikunci host. Minta kode undangan."}));
    }
    let role = if is_host { "host" } else { "listener" };
    let _ = c.execute(
        "INSERT OR IGNORE INTO room_members(room_id,user_id,role,seat,muted,created_at,updated_at)
         VALUES(?1,?2,?3,?4,1,datetime('now'),datetime('now'))",
        params![id, user_id, role, if is_host { Some(0i64) } else { None }],
    );
    let _ = c.execute(
        "INSERT INTO join_history(user_id,room_id,joined_at,created_at,updated_at)
         VALUES(?1,?2,datetime('now'),datetime('now'),datetime('now'))",
        params![user_id, id]);
    room_detail(Params(id)).await
}

pub async fn leave_room(Params(id): Params<i64>, request: Request) -> Response {
    let Some(user) = auth(&request) else {
        return resp(401, json!({"message":"Masuk dulu."}));
    };
    let c = db::conn();
    let uid = user["id"].as_i64().unwrap();
    let _ = c.execute(
        "UPDATE join_history SET left_at=datetime('now') WHERE id=
           (SELECT MAX(id) FROM join_history WHERE user_id=?1 AND room_id=?2 AND left_at IS NULL)",
        params![uid, id]);
    let _ = c.execute(
        "DELETE FROM room_members WHERE room_id=?1 AND user_id=?2 AND COALESCE(banned,0)=0 AND role!='host'",
        params![id, uid]);
    let _ = c.execute(
        "UPDATE room_members SET muted=1,hand_raised=0 WHERE room_id=?1 AND user_id=?2 AND role='host'",
        params![id, uid]);
    resp(200, json!({"ok": true}))
}

pub async fn messages(Params(id): Params<i64>) -> Response {
    let c = db::conn();
    let Ok(mut stmt) = c.prepare(
        "SELECT m.id,m.body,COALESCE(m.created_at,''),u.id,u.name,u.username
         FROM messages m JOIN users u ON u.id=m.user_id
         WHERE m.room_id=?1 ORDER BY m.id DESC LIMIT 100",
    ) else {
        return resp(500, json!({"message":"Server bermasalah. Coba lagi."}));
    };
    let mut rows: Vec<Value> = stmt
        .query_map(params![id], |r| {
            Ok(json!({"id":r.get::<_,i64>(0)?,"body":r.get::<_,String>(1)?,
            "created_at":r.get::<_,String>(2)?,
            "user":{"id":r.get::<_,i64>(3)?,"name":r.get::<_,String>(4)?,"username":r.get::<_,String>(5)?}}))
        })
        .map(|rows| rows.filter_map(|r| r.ok()).collect())
        .unwrap_or_default();
    rows.reverse();
    resp(200, json!({"messages": rows}))
}

pub async fn send_message(Params(id): Params<i64>, request: Request) -> Response {
    let Some(user) = auth(&request) else {
        return resp(401, json!({"message":"Masuk dulu."}));
    };
    let body = body_json(&request);
    let text = body["body"].as_str().unwrap_or_default().trim();
    if text.is_empty() {
        return resp(422, json!({"message":"Pesan kosong."}));
    }
    let c = db::conn();
    let uid = user["id"].as_i64().unwrap();
    let room = room_json(&c, id);
    if room.is_null() { return resp(404, json!({"message":"Room tidak ditemukan."})); }
    if room["is_live"].as_bool() != Some(true) {
        return resp(410, json!({"message":"Room sudah ditutup host."}));
    }
    let member: Option<(i64, i64)> = c.query_row(
        "SELECT COALESCE(chat_muted,0),COALESCE(banned,0) FROM room_members WHERE room_id=?1 AND user_id=?2",
        params![id, uid], |r| Ok((r.get(0)?, r.get(1)?))).ok();
    match member {
        None => return resp(403, json!({"message":"Gabung room dulu untuk chat."})),
        Some((_, 1)) => return resp(403, json!({"message":"Kamu dikeluarkan dari room ini."})),
        Some((1, _)) => return resp(403, json!({"message":"Chat kamu dibisukan host."})),
        _ => {}
    }
    let slow = room["slow_mode_seconds"].as_i64().unwrap_or(0);
    if slow > 0 && room["host"]["id"].as_i64() != Some(uid) {
        let wait: i64 = c.query_row(
            "SELECT COALESCE(MAX(0, ?3 - CAST(strftime('%s','now') AS INTEGER)
                    + CAST(strftime('%s',created_at) AS INTEGER)),0)
             FROM messages WHERE room_id=?1 AND user_id=?2",
            params![id, uid, slow], |r| r.get(0)).unwrap_or(0);
        if wait > 0 {
            return resp(429, json!({"message":format!("Slow mode: tunggu {wait} detik lagi.")}));
        }
    }
    let _ = c.execute(
        "INSERT INTO messages(room_id,user_id,body,created_at,updated_at) VALUES(?1,?2,?3,datetime('now'),datetime('now'))",
        params![id, uid, text],
    );
    messages(Params(id)).await
}

pub async fn gifts() -> Response {
    let c = db::conn();
    let Ok(mut stmt) = c.prepare("SELECT id,name,icon,price FROM gifts ORDER BY price") else {
        return resp(500, json!({"message":"Server bermasalah. Coba lagi."}));
    };
    let rows: Vec<Value> = stmt
        .query_map([], |r| {
            Ok(json!({"id":r.get::<_,i64>(0)?,"name":r.get::<_,String>(1)?,
            "icon":r.get::<_,String>(2)?,"price":r.get::<_,i64>(3)?}))
        })
        .map(|rows| rows.filter_map(|r| r.ok()).collect())
        .unwrap_or_default();
    resp(200, json!({"gifts": rows}))
}

pub async fn send_gift(Params(id): Params<i64>, request: Request) -> Response {
    let Some(user) = auth(&request) else {
        return resp(401, json!({"message":"Masuk dulu."}));
    };
    let body = body_json(&request);
    let gift_id = body["gift_id"].as_i64().unwrap_or_default();
    let c = db::conn();
    let price: Option<i64> = c
        .query_row(
            "SELECT price FROM gifts WHERE id=?1",
            params![gift_id],
            |r| r.get(0),
        )
        .ok();
    let Some(price) = price else {
        return resp(404, json!({"message":"Gift tidak ditemukan."}));
    };
    let user_id = user["id"].as_i64().unwrap();
    let changed = c
        .execute(
            "UPDATE users SET coins=coins-?1 WHERE id=?2 AND coins>=?1",
            params![price, user_id],
        )
        .unwrap_or(0);
    if changed == 0 {
        return resp(402, json!({"message":"Koin tidak cukup."}));
    }
    let to_user = body["to_user_id"].as_i64()
        .filter(|to| *to != user_id)
        .or_else(|| room_json(&c, id)["host"]["id"].as_i64());
    let _ = c.execute(
        "INSERT INTO gift_events(room_id,from_user_id,gift_id,to_user_id,created_at,updated_at) VALUES(?1,?2,?3,?4,datetime('now'),datetime('now'))",
        params![id, user_id, gift_id, to_user],
    );
    resp(200, json!({"ok":true,"user":user_json(&c,user_id)}))
}

/// STUN Cloudflare selalu ada. TURN Cloudflare: backend menukar
/// CF_TURN_KEY_ID + CF_TURN_KEY_SECRET (env VPS, tidak pernah ke klien)
/// menjadi kredensial berumur pendek lewat API Realtime Cloudflare.
/// Tanpa env itu, jujur turn_configured=false dan hanya STUN yang dikirim.
pub async fn ice(request: Request) -> Response {
    let stun = json!({"urls":"stun:stun.cloudflare.com:3478"});
    let key_id = std::env::var("CF_TURN_KEY_ID").unwrap_or_default();
    let secret = std::env::var("CF_TURN_KEY_SECRET").unwrap_or_default();
    // Kredensial TURN hanya untuk pengguna masuk.
    if key_id.is_empty() || secret.is_empty() || auth(&request).is_none() {
        return resp(200, json!({"ice_servers":[stun],"turn_configured":false}));
    }
    let url = format!(
        "https://rtc.live.cloudflare.com/v1/turn/keys/{key_id}/credentials/generate-ice-servers"
    );
    let generated = reqwest::Client::new()
        .post(&url)
        .bearer_auth(&secret)
        .json(&json!({"ttl": 86400}))
        .send()
        .await
        .ok()
        .filter(|r| r.status().is_success());
    if let Some(response) = generated {
        if let Ok(body) = response.json::<Value>().await {
            if let Some(servers) = body.get("iceServers").cloned() {
                return resp(200, json!({"ice_servers":servers,"turn_configured":true}));
            }
        }
    }
    resp(200, json!({"ice_servers":[stun],"turn_configured":false}))
}

// ---- Host controls, moderation, ranking, history (v0.1.8) ----

fn invite_code() -> String {
    let mut bytes = [0u8; 4];
    rand::thread_rng().fill_bytes(&mut bytes);
    bytes.iter().map(|b| format!("{b:02X}")).collect()
}

fn require_host(c: &rusqlite::Connection, room_id: i64, user_id: i64) -> Option<Response> {
    let room = room_json(c, room_id);
    if room.is_null() {
        return Some(resp(404, json!({"message":"Room tidak ditemukan."})));
    }
    if room["host"]["id"].as_i64() != Some(user_id) {
        return Some(resp(403, json!({"message":"Hanya host yang bisa mengatur room ini."})));
    }
    None
}

/// Host: judul, kategori, deskripsi, kunci room, slow mode, rekam, tutup room.
pub async fn update_room(Params(id): Params<i64>, request: Request) -> Response {
    let Some(user) = auth(&request) else {
        return resp(401, json!({"message":"Masuk dulu."}));
    };
    let c = db::conn();
    if let Some(err) = require_host(&c, id, user["id"].as_i64().unwrap()) {
        return err;
    }
    let body = body_json(&request);
    if let Some(title) = body["title"].as_str().map(str::trim).filter(|v| !v.is_empty()) {
        let _ = c.execute("UPDATE rooms SET title=?1 WHERE id=?2", params![title, id]);
    }
    if let Some(category) = body["category"].as_str().map(str::trim).filter(|v| !v.is_empty()) {
        let _ = c.execute("UPDATE rooms SET category=?1 WHERE id=?2", params![category, id]);
    }
    if let Some(desc) = body["description"].as_str() {
        let _ = c.execute("UPDATE rooms SET description=?1 WHERE id=?2", params![desc.trim(), id]);
    }
    if let Some(locked) = body["locked"].as_bool() {
        let _ = c.execute("UPDATE rooms SET locked=?1 WHERE id=?2", params![locked as i64, id]);
    }
    if let Some(slow) = body["slow_mode_seconds"].as_i64() {
        let _ = c.execute("UPDATE rooms SET slow_mode_seconds=?1 WHERE id=?2",
            params![slow.clamp(0, 300), id]);
    }
    if let Some(recording) = body["recording"].as_bool() {
        let _ = c.execute("UPDATE rooms SET recording=?1 WHERE id=?2", params![recording as i64, id]);
        if recording {
            let _ = c.execute(
                "INSERT INTO recordings(room_id,started_by,status,started_at,created_at,updated_at)
                 VALUES(?1,?2,'recording',datetime('now'),datetime('now'),datetime('now'))",
                params![id, user["id"].as_i64().unwrap()]);
        } else {
            let _ = c.execute(
                "UPDATE recordings SET status='done',ended_at=datetime('now') WHERE room_id=?1 AND status='recording'",
                params![id]);
        }
    }
    if body["close"].as_bool() == Some(true) {
        let _ = c.execute(
            "UPDATE rooms SET is_live=0,recording=0 WHERE id=?1", params![id]);
        let _ = c.execute(
            "UPDATE recordings SET status='done',ended_at=datetime('now') WHERE room_id=?1 AND status='recording'",
            params![id]);
        let _ = c.execute(
            "UPDATE room_members SET muted=1,hand_raised=0 WHERE room_id=?1", params![id]);
    }
    if body["reopen"].as_bool() == Some(true) {
        let _ = c.execute("UPDATE rooms SET is_live=1 WHERE id=?1", params![id]);
    }
    let _ = c.execute("UPDATE rooms SET updated_at=datetime('now') WHERE id=?1", params![id]);
    room_detail(Params(id)).await
}

/// Pendengar angkat tangan / minta kursi tertentu; host menyetujui lewat members/seat.
pub async fn raise_hand(Params(id): Params<i64>, request: Request) -> Response {
    let Some(user) = auth(&request) else {
        return resp(401, json!({"message":"Masuk dulu."}));
    };
    let body = body_json(&request);
    let raised = body["raised"].as_bool().unwrap_or(true);
    let seat = body["seat"].as_i64().filter(|v| (1..=9).contains(v));
    let c = db::conn();
    let changed = c.execute(
        "UPDATE room_members SET hand_raised=?1,requested_seat=?2,updated_at=datetime('now')
         WHERE room_id=?3 AND user_id=?4 AND COALESCE(banned,0)=0",
        params![raised as i64, if raised { seat } else { None }, id, user["id"].as_i64().unwrap()],
    ).unwrap_or(0);
    if changed == 0 {
        return resp(403, json!({"message":"Gabung room dulu."}));
    }
    room_detail(Params(id)).await
}

/// Sinkron status mic sendiri (hanya host/pembicara berkursi yang boleh hidup).
pub async fn set_mic(Params(id): Params<i64>, request: Request) -> Response {
    let Some(user) = auth(&request) else {
        return resp(401, json!({"message":"Masuk dulu."}));
    };
    let body = body_json(&request);
    let muted = body["muted"].as_bool().unwrap_or(true);
    let c = db::conn();
    let uid = user["id"].as_i64().unwrap();
    if !muted {
        let seated: bool = c.query_row(
            "SELECT COUNT(*) FROM room_members WHERE room_id=?1 AND user_id=?2
             AND (role='host' OR seat IS NOT NULL) AND COALESCE(banned,0)=0",
            params![id, uid], |r| r.get::<_, i64>(0)).map(|n| n > 0).unwrap_or(false);
        if !seated {
            return resp(403, json!({"message":"Angkat tangan dulu, host yang menaikkan ke kursi."}));
        }
    }
    let _ = c.execute(
        "UPDATE room_members SET muted=?1,updated_at=datetime('now') WHERE room_id=?2 AND user_id=?3",
        params![muted as i64, id, uid]);
    room_detail(Params(id)).await
}

fn host_member_action(id: i64, request: &Request) -> Result<(rusqlite::Connection, Value, i64), Response> {
    let Some(user) = auth(request) else {
        return Err(resp(401, json!({"message":"Masuk dulu."})));
    };
    let c = db::conn();
    if let Some(err) = require_host(&c, id, user["id"].as_i64().unwrap()) {
        return Err(err);
    }
    let body = body_json(request);
    let target = body["user_id"].as_i64().unwrap_or_default();
    if target == 0 || target == user["id"].as_i64().unwrap() {
        return Err(resp(422, json!({"message":"Anggota tidak valid."})));
    }
    Ok((c, body, target))
}

/// Host naikkan pendengar ke kursi (1-9), pindahkan, atau turunkan (seat null).
pub async fn member_seat(Params(id): Params<i64>, request: Request) -> Response {
    let (c, body, target) = match host_member_action(id, &request) {
        Ok(v) => v, Err(e) => return e,
    };
    let seat = body["seat"].as_i64().filter(|v| (1..=9).contains(v));
    if let Some(seat) = seat {
        let taken: bool = c.query_row(
            "SELECT COUNT(*) FROM room_members WHERE room_id=?1 AND seat=?2 AND user_id!=?3 AND COALESCE(banned,0)=0",
            params![id, seat, target], |r| r.get::<_, i64>(0)).map(|n| n > 0).unwrap_or(false);
        if taken {
            return resp(409, json!({"message":"Kursi itu sudah terisi."}));
        }
    }
    let changed = c.execute(
        "UPDATE room_members SET seat=?1,role=?2,hand_raised=0,requested_seat=NULL,
         muted=CASE WHEN ?1 IS NULL THEN 1 ELSE muted END,updated_at=datetime('now')
         WHERE room_id=?3 AND user_id=?4 AND COALESCE(banned,0)=0",
        params![seat, if seat.is_some() { "speaker" } else { "listener" }, id, target],
    ).unwrap_or(0);
    if changed == 0 {
        return resp(404, json!({"message":"Anggota tidak ada di room."}));
    }
    room_detail(Params(id)).await
}

/// Host bisukan / hidupkan mic anggota.
pub async fn member_mute(Params(id): Params<i64>, request: Request) -> Response {
    let (c, body, target) = match host_member_action(id, &request) {
        Ok(v) => v, Err(e) => return e,
    };
    let muted = body["muted"].as_bool().unwrap_or(true);
    let _ = c.execute(
        "UPDATE room_members SET muted=?1,updated_at=datetime('now') WHERE room_id=?2 AND user_id=?3",
        params![muted as i64, id, target]);
    room_detail(Params(id)).await
}

/// Moderasi: bisukan chat anggota.
pub async fn member_chat_mute(Params(id): Params<i64>, request: Request) -> Response {
    let (c, body, target) = match host_member_action(id, &request) {
        Ok(v) => v, Err(e) => return e,
    };
    let muted = body["muted"].as_bool().unwrap_or(true);
    let _ = c.execute(
        "UPDATE room_members SET chat_muted=?1,updated_at=datetime('now') WHERE room_id=?2 AND user_id=?3",
        params![muted as i64, id, target]);
    room_detail(Params(id)).await
}

/// Host keluarkan anggota; ban=true melarang gabung lagi.
pub async fn member_kick(Params(id): Params<i64>, request: Request) -> Response {
    let (c, body, target) = match host_member_action(id, &request) {
        Ok(v) => v, Err(e) => return e,
    };
    if body["ban"].as_bool() == Some(true) {
        let _ = c.execute(
            "UPDATE room_members SET banned=1,seat=NULL,muted=1,hand_raised=0,updated_at=datetime('now')
             WHERE room_id=?1 AND user_id=?2", params![id, target]);
    } else {
        let _ = c.execute(
            "DELETE FROM room_members WHERE room_id=?1 AND user_id=?2", params![id, target]);
    }
    let _ = c.execute(
        "UPDATE join_history SET left_at=datetime('now') WHERE user_id=?1 AND room_id=?2 AND left_at IS NULL",
        params![target, id]);
    room_detail(Params(id)).await
}

/// Peringkat kompleks: gift diterima penuh + gift dikirim separuh + chat x2,
/// diurutkan skor lalu lama di room.
pub async fn ranking(Params(id): Params<i64>) -> Response {
    let detail = room_detail(Params(id)).await;
    let _ = detail;
    let c = db::conn();
    let Ok(mut stmt) = c.prepare(
        "SELECT u.id,u.name,u.username,m.role,m.seat,
           COALESCE((SELECT SUM(g.price) FROM gift_events e JOIN gifts g ON g.id=e.gift_id
                     WHERE e.room_id=m.room_id AND e.to_user_id=m.user_id),0) AS received,
           COALESCE((SELECT SUM(g.price) FROM gift_events e JOIN gifts g ON g.id=e.gift_id
                     WHERE e.room_id=m.room_id AND e.from_user_id=m.user_id),0) AS sent,
           (SELECT COUNT(*) FROM messages msg WHERE msg.room_id=m.room_id AND msg.user_id=m.user_id) AS chats
         FROM room_members m JOIN users u ON u.id=m.user_id
         WHERE m.room_id=?1 AND COALESCE(m.banned,0)=0") else {
        return resp(500, json!({"message":"Server bermasalah. Coba lagi."}));
    };
    let mut rows: Vec<Value> = stmt.query_map(params![id], |r| {
        let received = r.get::<_, i64>(5)?;
        let sent = r.get::<_, i64>(6)?;
        let chats = r.get::<_, i64>(7)?;
        Ok(json!({"id":r.get::<_,i64>(0)?,"name":r.get::<_,String>(1)?,
          "username":r.get::<_,String>(2)?,"role":r.get::<_,String>(3)?,
          "seat":r.get::<_,Option<i64>>(4)?,"gift_received":received,
          "gift_sent":sent,"chats":chats,"score":received + sent/2 + chats*2}))
    }).map(|rows| rows.filter_map(|r| r.ok()).collect()).unwrap_or_default();
    rows.sort_by(|a, b| b["score"].as_i64().cmp(&a["score"].as_i64()));
    resp(200, json!({"ranking": rows}))
}

/// Riwayat gabung room milik pengguna.
pub async fn my_history(request: Request) -> Response {
    let Some(user) = auth(&request) else {
        return resp(401, json!({"message":"Masuk dulu."}));
    };
    let c = db::conn();
    let Ok(mut stmt) = c.prepare(
        "SELECT h.room_id,h.joined_at,h.left_at FROM join_history h
         WHERE h.user_id=?1 ORDER BY h.id DESC LIMIT 50") else {
        return resp(500, json!({"message":"Server bermasalah. Coba lagi."}));
    };
    let rows: Vec<(i64, String, Option<String>)> = stmt.query_map(
        params![user["id"].as_i64().unwrap()],
        |r| Ok((r.get(0)?, r.get::<_, Option<String>>(1)?.unwrap_or_default(), r.get(2)?)),
    ).map(|rows| rows.filter_map(|r| r.ok()).collect()).unwrap_or_default();
    let history: Vec<Value> = rows.iter().map(|(room_id, joined, left)| {
        json!({"room": room_json(&c, *room_id), "joined_at": joined, "left_at": left})
    }).filter(|v| !v["room"].is_null()).collect();
    resp(200, json!({"history": history}))
}

/// Undang: gabung room terkunci memakai kode undangan dari host.
pub async fn join_by_code(request: Request) -> Response {
    let Some(user) = auth(&request) else {
        return resp(401, json!({"message":"Masuk dulu."}));
    };
    let body = body_json(&request);
    let code = body["invite_code"].as_str().unwrap_or_default().trim().to_uppercase();
    if code.is_empty() {
        return resp(422, json!({"message":"Kode undangan kosong."}));
    }
    let c = db::conn();
    let room_id: Option<i64> = c.query_row(
        "SELECT id FROM rooms WHERE invite_code=?1 AND is_live=1",
        params![code], |r| r.get(0)).ok();
    match room_id {
        Some(id) => join_room_inner(id, user["id"].as_i64().unwrap(), Some(&code)).await,
        None => resp(404, json!({"message":"Kode undangan tidak ditemukan."})),
    }
}
