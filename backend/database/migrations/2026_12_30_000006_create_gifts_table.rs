use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    if !tx.schema().has_table("gifts").await? {
        tx.schema().create("gifts", |table| {
            table.id();
            table.string("name").unique();
            table.string("icon");
            table.integer("price");
            table.timestamps();
        }).await?;
    } else if !tx.schema().has_column("gifts", "updated_at").await? {
        tx.schema().alter("gifts", |table| {
            table.timestamp("updated_at").nullable();
        }).await?;
    }
    Ok(())
}
