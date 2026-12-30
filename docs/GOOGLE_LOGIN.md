# Setup Login Google (Google Cloud Console)

Kode Android (Credential Manager) dan backend (`POST /api/auth/google`,
verifikasi ID token ke Google) sudah siap. Yang tersisa hanya membuat
OAuth client di Google Cloud Console dan mengisi web client ID-nya.

## 1. Buat project + consent screen
1. Buka https://console.cloud.google.com → buat project `Ngabuburit`.
2. APIs & Services → OAuth consent screen → External → isi nama aplikasi
   `Ngabuburit`, email dukungan, simpan. Tambahkan test user bila masih
   mode Testing.

## 2. Buat Android OAuth client
APIs & Services → Credentials → Create credentials → OAuth client ID →
Android:
- Package name: `com.nezha.ngabuburit`
- SHA-1 keystore rilis permanen: `B8:CF:E6:73:7E:86:0C:B2:6C:16:12:E6:76:01:A7:90:31:D8:78:09`

## 3. Buat Web OAuth client
Create credentials → OAuth client ID → Web application, nama
`Ngabuburit Web`. Salin **Client ID**-nya (`...apps.googleusercontent.com`).
Client ID inilah yang dipakai aplikasi (`serverClientId`) dan backend
(audience ID token). Tidak ada client secret yang dipakai.

## 4. Isi client ID
- Build APK: env/property `GOOGLE_WEB_CLIENT_ID` (CI: secret repo
  `GOOGLE_WEB_CLIENT_ID`), masuk ke `BuildConfig.GOOGLE_WEB_CLIENT_ID`.
- Backend VPS: `GOOGLE_WEB_CLIENT_ID=...` di `/opt/ngabuburit/.env`,
  lalu restart service `ngabuburit`.

Tanpa client ID, tombol Google menampilkan pesan jujur
"Login Google belum dikonfigurasi" dan backend membalas 503.
