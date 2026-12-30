use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    if !tx.schema().has_table("messages").await? {
        tx.schema().create("messages", |table| {
            table.id();
            table.foreign_id("room_id").constrained().cascade_on_delete();
            table.foreign_id("user_id").constrained().cascade_on_delete();
            table.text("body");
            table.timestamps();
        }).await?;
    } else if !tx.schema().has_column("messages", "updated_at").await? {
        tx.schema().alter("messages", |table| {
            table.timestamp("updated_at").nullable();
        }).await?;
    }
    Ok(())
}
