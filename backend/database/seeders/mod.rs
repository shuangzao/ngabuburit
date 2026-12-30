use laravel::db::seeder;
use laravel::model::row;
use crate::models::Gift;

/// Seed katalog gift bawaan (idempoten lewat upsert nama unik).
#[seeder(default, without_events)]
pub async fn database() -> laravel::Result<()> {
    let gifts = [
        ("Kurma", "kurma", 5), ("Teh Manis", "teh", 10), ("Kolak", "kolak", 15),
        ("Ketupat", "ketupat", 25), ("Lentera", "lentera", 50),
        ("Bulan Sabit", "bulan", 100), ("Masjid", "masjid", 250), ("Bintang", "bintang", 500),
    ].map(|(name, icon, price)| row!(Gift { name, icon, price }));
    Gift::upsert(gifts, [Gift::name], [Gift::icon]).await?;
    Ok(())
}
