use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    if !tx.schema().has_column("users", "google_sub").await? {
        tx.schema().alter("users", |t| { t.string("google_sub").nullable(); }).await?;
    }
    if !tx.schema().has_column("users", "email").await? {
        tx.schema().alter("users", |t| { t.string("email").nullable(); }).await?;
    }
    Ok(())
}
