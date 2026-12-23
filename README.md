# TudyShard

Oyuncuların aktif oyun süresiyle kazandığı özel Shard ekonomi birimi, PlaceholderAPI desteği ve onay menülü Shard Market eklentisi.

## Öne Çıkan Özellikler

- Belirlenen aralıklarla (varsayılan 5 dk) otomatik Shard ödülü ve yetki bazlı çarpan (`tudyshard.multiplier.<n>`)
- 54 slotluk `shop.yml` üzerinden tamamen özelleştirilebilir Shard Market ve Paper onay penceresi
- `K`, `M`, `B`, `T` kısaltmalı miktar gösterimi ve `%tudyshard_shards%` PlaceholderAPI desteği
- TudySettings ile Bonus Shard bildirimi açma/kapatma ve asenkron SQLite veri tabanı

## Komutlar

| Komut | Türkçe Alias | Açıklama |
| :--- | :--- | :--- |
| `/shard [oyuncu]` | `/shards` | Kendi veya başka bir oyuncunun Shard miktarını gösterir |
| `/shardshop` | `/shardmarket` | Shard Market menüsünü açar |
| `/shard ekle|sil|sıfırla <oyuncu> [miktar]` | `—` | Admin Shard yönetim komutları |
| `/shard reload` | `—` | Yapılandırma, market ve mesaj dosyalarını yeniler |

## Yetkiler (Permissions)

| Yetki | Varsayılan | Açıklama |
| :--- | :---: | :--- |
| `tudyshard.admin` | `op` | Shard ekleme, silme, sıfırlama ve reload yetkisi |
| `tudyshard.multiplier.<sayı>` | `—` | Oyun süresi Shard ödülü çarpanı (örn. `tudyshard.multiplier.2`) |

## Kurulum

### Gereksinimler
- Paper 26.4.1+ & Java 25
- PlaceholderAPI (opsiyonel)

### Adımlar
1. En güncel `TudyShard-1.0.jar` dosyasını [Releases](https://github.com/TudyProjects/TudyShard/releases/latest) sayfasından indirin.
2. İndirdiğiniz `.jar` dosyasını sunucunuzun `plugins/` klasörüne atın.
3. Sunucuyu başlatın; `plugins/TudyShard/` altında yapılandırma ve veri dosyaları otomatik oluşturulur.
4. `config.yml` üzerinden ayarları ve isteğe bağlı `auto-update: true` otomatik güncelleme seçeneğini düzenleyin.

---
**Geliştirici:** `tudy314` · **Seri:** [TudyProjects](https://github.com/TudyProjects)
