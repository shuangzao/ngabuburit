use rusqlite::{Connection, params};
use std::path::PathBuf;
use std::sync::Mutex;

pub fn db_path() -> PathBuf {
    std::env::var("NGABUBURIT_DB")
        .map(PathBuf::from)
        .unwrap_or_else(|_| PathBuf::from("data/ngabuburit.sqlite"))
}

pub fn conn() -> Connection {
    let path = db_path();
    if let Some(parent) = path.parent() {
        let _ = std::fs::create_dir_all(parent);
    }
    let c = Connection::open(&path).expect("buka database");
    let _ = c.execute_batch("PRAGMA journal_mode=WAL; PRAGMA synchronous=OFF; PRAGMA foreign_keys=ON; PRAGMA temp_store=MEMORY;");
    c
}

static INIT: Mutex<bool> = Mutex::new(false);

pub fn init() {
    let mut done = INIT.lock().unwrap();
    if *done {
        return;
    }
    *done = true;
    let c = conn();
    c.execute_batch(
        "
        CREATE TABLE IF NOT EXISTS users(
          id INTEGER PRIMARY KEY AUTOINCREMENT,
          name TEXT NOT NULL,
          username TEXT NOT NULL UNIQUE,
          password_hash TEXT NOT NULL,
          google_sub TEXT,
          email TEXT,
          coins INTEGER NOT NULL DEFAULT 100,
          level INTEGER NOT NULL DEFAULT 1,
          created_at TEXT NOT NULL DEFAULT (datetime('now')),
          updated_at TEXT
        );
        CREATE TABLE IF NOT EXISTS tokens(
          token_hash TEXT PRIMARY KEY,
          user_id INTEGER NOT NULL REFERENCES users(id),
          created_at TEXT NOT NULL DEFAULT (datetime('now')),
          updated_at TEXT
        );
        CREATE TABLE IF NOT EXISTS rooms(
          id INTEGER PRIMARY KEY AUTOINCREMENT,
          host_id INTEGER NOT NULL REFERENCES users(id),
          title TEXT NOT NULL,
          category TEXT NOT NULL DEFAULT 'Ngabuburit',
          description TEXT NOT NULL DEFAULT '',
          is_live INTEGER NOT NULL DEFAULT 1,
          created_at TEXT NOT NULL DEFAULT (datetime('now')),
          updated_at TEXT
        );
        CREATE TABLE IF NOT EXISTS room_members(
          id INTEGER PRIMARY KEY AUTOINCREMENT,
          room_id INTEGER NOT NULL REFERENCES rooms(id),
          user_id INTEGER NOT NULL REFERENCES users(id),
          role TEXT NOT NULL DEFAULT 'listener',
          seat INTEGER,
          muted INTEGER NOT NULL DEFAULT 0,
          created_at TEXT,
          updated_at TEXT,
          UNIQUE(room_id, user_id)
        );
        CREATE TABLE IF NOT EXISTS messages(
          id INTEGER PRIMARY KEY AUTOINCREMENT,
          room_id INTEGER NOT NULL REFERENCES rooms(id),
          user_id INTEGER NOT NULL REFERENCES users(id),
          body TEXT NOT NULL,
          created_at TEXT NOT NULL DEFAULT (datetime('now')),
          updated_at TEXT
        );
        CREATE TABLE IF NOT EXISTS gifts(
          id INTEGER PRIMARY KEY AUTOINCREMENT,
          name TEXT NOT NULL UNIQUE,
          icon TEXT NOT NULL,
          price INTEGER NOT NULL,
          created_at TEXT,
          updated_at TEXT
        );
        CREATE TABLE IF NOT EXISTS gift_events(
          id INTEGER PRIMARY KEY AUTOINCREMENT,
          room_id INTEGER NOT NULL REFERENCES rooms(id),
          from_user_id INTEGER NOT NULL REFERENCES users(id),
          gift_id INTEGER NOT NULL REFERENCES gifts(id),
          created_at TEXT NOT NULL DEFAULT (datetime('now')),
          updated_at TEXT
        );
        INSERT OR IGNORE INTO gifts(name, icon, price) VALUES
          ('Kurma','kurma',5),('Teh Manis','teh',10),('Kolak','kolak',15),
          ('Ketupat','ketupat',25),('Lentera','lentera',50),('Bulan Sabit','bulan',100),
          ('Masjid','masjid',250),('Bintang','bintang',500);
        ",
    )
    .expect("init schema");
    for column in ["google_sub", "email"] {
        let _ = c.execute(&format!("ALTER TABLE users ADD COLUMN {column} TEXT"), []);
    }
    // Host controls (v0.1.8): idempotent column/table additions so the
    // live VPS database upgrades in place without losing rooms/users.
    for (table, column, decl) in [
        ("rooms", "locked", "INTEGER NOT NULL DEFAULT 0"),
        ("rooms", "slow_mode_seconds", "INTEGER NOT NULL DEFAULT 0"),
        ("rooms", "recording", "INTEGER NOT NULL DEFAULT 0"),
        ("rooms", "invite_code", "TEXT"),
        ("room_members", "hand_raised", "INTEGER NOT NULL DEFAULT 0"),
        ("room_members", "requested_seat", "INTEGER"),
        ("room_members", "chat_muted", "INTEGER NOT NULL DEFAULT 0"),
        ("room_members", "banned", "INTEGER NOT NULL DEFAULT 0"),
        ("gift_events", "to_user_id", "INTEGER"),
    ] {
        let _ = c.execute(&format!("ALTER TABLE {table} ADD COLUMN {column} {decl}"), []);
    }
    let _ = c.execute_batch(
        "CREATE TABLE IF NOT EXISTS join_history(
           id INTEGER PRIMARY KEY AUTOINCREMENT,
           user_id INTEGER NOT NULL REFERENCES users(id),
           room_id INTEGER NOT NULL REFERENCES rooms(id),
           joined_at TEXT NOT NULL DEFAULT (datetime('now')),
           left_at TEXT,
           created_at TEXT, updated_at TEXT);
         CREATE TABLE IF NOT EXISTS recordings(
           id INTEGER PRIMARY KEY AUTOINCREMENT,
           room_id INTEGER NOT NULL REFERENCES rooms(id),
           started_by INTEGER NOT NULL REFERENCES users(id),
           status TEXT NOT NULL DEFAULT 'recording',
           started_at TEXT NOT NULL DEFAULT (datetime('now')),
           ended_at TEXT, created_at TEXT, updated_at TEXT);",
    );
}

pub fn user_by_token(token: &str) -> Option<serde_json::Value> {
    let hash = crate::http::handlers::sha256_hex(token);
    let c = conn();
    c.query_row(
        "SELECT u.id,u.name,u.username,u.coins,u.level FROM tokens t JOIN users u ON u.id=t.user_id WHERE t.token_hash=?1",
        params![hash],
        |r| {
            Ok(serde_json::json!({
                "id": r.get::<_, i64>(0)?, "name": r.get::<_, String>(1)?,
                "username": r.get::<_, String>(2)?, "coins": r.get::<_, i64>(3)?,
                "level": r.get::<_, i64>(4)?
            }))
        },
    )
    .ok()
}
