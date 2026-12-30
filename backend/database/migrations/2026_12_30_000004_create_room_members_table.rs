use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    if !tx.schema().has_table("room_members").await? {
        tx.schema().create("room_members", |table| {
            table.id();
            table.foreign_id("room_id").constrained().cascade_on_delete();
            table.foreign_id("user_id").constrained().cascade_on_delete();
            table.string("role").default("listener");
            table.integer("seat").nullable();
            table.boolean("muted").default(false);
            table.timestamps();
            table.unique(["room_id", "user_id"]);
        }).await?;
    } else if !tx.schema().has_column("room_members", "id").await? {
        // Tabel lama tanpa id: buat ulang preserving data, tambah updated_at.
        tx.query("CREATE TABLE room_members_new (id INTEGER PRIMARY KEY AUTOINCREMENT, room_id INTEGER NOT NULL REFERENCES rooms(id), user_id INTEGER NOT NULL REFERENCES users(id), role TEXT NOT NULL DEFAULT 'listener', seat INTEGER, muted INTEGER NOT NULL DEFAULT 0, created_at TEXT, updated_at TEXT, UNIQUE(room_id, user_id))").statement().await?;
        tx.query("INSERT INTO room_members_new(room_id,user_id,role,seat,muted,created_at) SELECT room_id,user_id,role,seat,muted,joined_at FROM room_members").statement().await?;
        tx.query("DROP TABLE room_members").statement().await?;
        tx.query("ALTER TABLE room_members_new RENAME TO room_members").statement().await?;
    }
    Ok(())
}
