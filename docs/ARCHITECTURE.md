# Arsitektur Ngabuburit

Android (XML+Kotlin, Hilt, StateFlow)
  -> REST API Laravel-Rust di VPS (auth token Bearer, rooms, chat, gift)
  -> WebSocket signaling di VPS (join/offer/answer/ice/speaking/mute)
  -> WebRTC peer-to-peer, STUN/TURN Cloudflare (GET /api/ice)
  -> R2 Cloudflare untuk rekaman/avatar (env R2_*)

Backend satu binary Laravel-Rust + SQLite. Service systemd `ngabuburit`
di VPS, API port 8795, signaling port 8796. 9Router tidak disentuh.

Catatan jujur v0.1.3: join room diperbaiki (kolom joined_at hilang pasca-migration), chat polling 4 detik, signaling reconnect, Sentry Android aktif. Audio peer WebRTC native masih tahap berikutnya; TURN aktif setelah CF_TURN_KEY_ID/SECRET diisi di env VPS.

Catatan lama v0.1.0: signaling + mic permission + state kursi/chat/gift
jalan end-to-end ke backend asli. Audio peer WebRTC native (library
google-webrtc) tahap berikutnya; TURN Cloudflare aktif setelah kredensial
diisi di env VPS (STUN Cloudflare sudah aktif).
