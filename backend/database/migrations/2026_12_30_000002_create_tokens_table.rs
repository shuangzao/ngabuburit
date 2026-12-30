use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    if !tx.schema().has_table("tokens").await? {
        tx.schema().create("tokens", |table| {
            table.string("token_hash").primary();
            table.foreign_id("user_id").constrained().cascade_on_delete();
            table.timestamps();
        }).await?;
    } else if !tx.schema().has_column("tokens", "updated_at").await? {
        tx.schema().alter("tokens", |table| {
            table.timestamp("updated_at").nullable();
        }).await?;
    }
    Ok(())
}
