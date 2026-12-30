use laravel::{Application, foundation::ApplicationBuilder};
use crate::routes;

laravel::db::migrations!(fn migrations = "database/migrations");

pub fn configure() -> ApplicationBuilder {
    Application::configure()
        .with_migrations(migrations())
        .with_routing(|routing, _| {
            routing.routes(routes::api::routes).health("/up");
        })
        .with_middleware(|middleware, _| {
            middleware.trust_hosts(["109.123.235.168", "127.0.0.1", "localhost", "*"]);
        })
}
pub fn create() -> Application { configure().create() }
