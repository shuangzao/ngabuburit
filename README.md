# Ngabuburit

Komunitas voice room menemani Ramadhan — ngobrol, tadarus, dan sahur bareng
sambil menunggu buka puasa.

## Stack

- **Android**: XML + Kotlin hybrid (dominan XML, programmatic seperlunya),
  100% Threads UI default light mode (putih-hitam-abu, hairline, tipografi bold), full animation,
  Hilt, ViewModel + StateFlow, Retrofit/OkHttp, DataStore.
  Package `com.nezha.ngabuburit`, APK universal armeabi-v7a + arm64-v8a.
- **Backend**: Laravel-Rust (API + auth + WebSocket signaling voice) di VPS.
  Data asli dari database SQLite backend — tidak ada mock data di aplikasi.
- **Cloudflare**: STUN selalu aktif; TURN lewat kredensial berumur pendek dari backend (`CF_TURN_KEY_ID`/`CF_TURN_KEY_SECRET` di env VPS), R2 untuk rekaman/avatar.
- **Sentry**: project `ngabuburit-android` (org nezha-valkyrie-soft), crash + error room/chat terkirim.

## Struktur

- `app/` — Android, kode dipecah terkecil per fitur
  (`ui/home`, `ui/explore`, `ui/room`, `ui/auth`, `ui/create`, `ui/profile`, `ui/common` sheet+toast, `core/`, `data/`, `di/`)
- `backend/` — Laravel-Rust: `routes/`, `http/handlers.rs`, `services/db.rs`,
  `services/signaling.rs`
- `docs/ARCHITECTURE.md` — arsitektur dan endpoint

## API

Base: `http://109.123.235.168:30043/ngabuburit` · Signaling WS: `ws://109.123.235.168:30043/ngabuburit-ws`

`POST /api/auth/register|login|google`, `GET /api/me`, `GET|POST /api/rooms`,
`GET /api/rooms/{id}`, `POST /api/rooms/{id}/join|leave|messages|gifts`,
`GET /api/gifts`, `GET /api/ice`
