use laravel::config::database::{ConnectionConfig, Database};
use laravel::config::{self, Env};

#[config::section]
fn database(env: &Env) -> Database {
    let mut database = Database::from_env(env);
    if env.get::<String>("DB_CONNECTION").is_none() {
        database.default = "sqlite".to_string();
    }
    if env.get::<String>("DATABASE_URL").is_none() {
        let path = env.get::<String>("NGABUBURIT_DB")
            .unwrap_or_else(|| "data/ngabuburit.sqlite".to_string());
        database.add_connection(
            "sqlite",
            ConnectionConfig::new(format!("sqlite:{path}?mode=rwc&journal_mode=wal&busy_timeout=5000")),
        );
    }
    database
}
