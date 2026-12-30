use laravel::db::Transaction;

pub async fn migrate(tx: &mut Transaction<'_>) -> laravel::Result<()> {
    for (table, column) in [
        ("rooms", "locked"), ("rooms", "slow_mode_seconds"),
        ("rooms", "recording"), ("room_members", "hand_raised"),
        ("room_members", "chat_muted"), ("room_members", "banned"),
    ] {
        if tx.schema().has_table(table).await? && !tx.schema().has_column(table, column).await? {
            tx.schema().alter(table, |t| { t.boolean(column).default(false); }).await?;
        }
    }
    if tx.schema().has_table("rooms").await? && !tx.schema().has_column("rooms", "invite_code").await? {
        tx.schema().alter("rooms", |t| { t.string("invite_code").nullable(); }).await?;
    }
    if tx.schema().has_table("room_members").await?
        && !tx.schema().has_column("room_members", "requested_seat").await? {
        tx.schema().alter("room_members", |t| { t.integer("requested_seat").nullable(); }).await?;
    }
    if tx.schema().has_table("gift_events").await?
        && !tx.schema().has_column("gift_events", "to_user_id").await? {
        tx.schema().alter("gift_events", |t| { t.integer("to_user_id").nullable(); }).await?;
    }
    if !tx.schema().has_table("join_history").await? {
        tx.schema().create("join_history", |table| {
            table.id();
            table.foreign_id("user_id").references("users").cascade_on_delete();
            table.foreign_id("room_id").references("rooms").cascade_on_delete();
            table.timestamp("joined_at").nullable();
            table.timestamp("left_at").nullable();
            table.timestamps();
        }).await?;
    }
    if !tx.schema().has_table("recordings").await? {
        tx.schema().create("recordings", |table| {
            table.id();
            table.foreign_id("room_id").references("rooms").cascade_on_delete();
            table.foreign_id("started_by").references("users").cascade_on_delete();
            table.string("status").default("recording");
            table.timestamp("started_at").nullable();
            table.timestamp("ended_at").nullable();
            table.timestamps();
        }).await?;
    }
    Ok(())
}
