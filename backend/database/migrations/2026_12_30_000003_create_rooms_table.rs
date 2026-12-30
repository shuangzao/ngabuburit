use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    if !tx.schema().has_table("rooms").await? {
        tx.schema().create("rooms", |table| {
            table.id();
            table.foreign_id("host_id").references("users").cascade_on_delete();
            table.string("title");
            table.string("category").default("Ngabuburit");
            table.string("description").default("");
            table.boolean("is_live").default(true);
            table.timestamps();
        }).await?;
    } else if !tx.schema().has_column("rooms", "updated_at").await? {
        tx.schema().alter("rooms", |table| {
            table.timestamp("updated_at").nullable();
        }).await?;
    }
    Ok(())
}
