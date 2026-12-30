use laravel::model::{BelongsTo, model};
use laravel::time::Timestamp;
use crate::models::User;
#[model]
pub struct Token {
    #[key]
    pub token_hash: String,
    pub user_id: i64,
    pub created_at: Timestamp,
    pub updated_at: Timestamp,
    #[belongs_to]
    pub user: BelongsTo<User>,
}
