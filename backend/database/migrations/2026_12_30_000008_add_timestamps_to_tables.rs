use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    for table in ["users", "tokens", "rooms", "messages", "gifts", "gift_events"] {
        if !tx.schema().has_column(table, "created_at").await? {
            tx.schema().alter(table, |t| { t.timestamp("created_at").nullable(); }).await?;
        }
        if !tx.schema().has_column(table, "updated_at").await? {
            tx.schema().alter(table, |t| { t.timestamp("updated_at").nullable(); }).await?;
        }
    }
    Ok(())
}
