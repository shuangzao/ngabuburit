use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    if !tx.schema().has_table("gift_events").await? {
        tx.schema().create("gift_events", |table| {
            table.id();
            table.foreign_id("room_id").constrained().cascade_on_delete();
            table.foreign_id("from_user_id").references("users").cascade_on_delete();
            table.foreign_id("gift_id").constrained().cascade_on_delete();
            table.timestamps();
        }).await?;
    } else if !tx.schema().has_column("gift_events", "updated_at").await? {
        tx.schema().alter("gift_events", |table| {
            table.timestamp("updated_at").nullable();
        }).await?;
    }
    Ok(())
}
