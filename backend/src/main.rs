use std::process::ExitCode;
fn main() -> ExitCode {
    app::services::db::init();
    app::services::signaling::spawn();
    app::configure().run()
}
