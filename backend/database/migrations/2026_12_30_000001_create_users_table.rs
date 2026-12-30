use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    if !tx.schema().has_table("users").await? {
        tx.schema().create("users", |table| {
            table.id();
            table.string("name");
            table.string("username").unique();
            table.string("password_hash");
            table.integer("coins").default(100);
            table.integer("level").default(1);
            table.timestamps();
        }).await?;
    } else if !tx.schema().has_column("users", "updated_at").await? {
        tx.schema().alter("users", |table| {
            table.timestamp("updated_at").nullable();
        }).await?;
    }
    Ok(())
}
