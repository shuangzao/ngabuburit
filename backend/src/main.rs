use std::process::ExitCode;
fn main() -> ExitCode {
    // Console commands (migrate, db:seed, ...) run without the HTTP
    // side services; only serving boots signaling + legacy init.
    if std::env::args().len() <= 1 {
        app::services::db::init();
        app::services::signaling::spawn();
    }
    app::configure().run()
}
