# Antrenmanım

Offline-first, **calisthenics** odaklı Android antrenman ve akıllı PDF ayrıştırıcı uygulaması. **Kotlin**, **Jetpack Compose** ve **Material 3** ile koyu neon spor salonu temasında geliştirilmiştir.

## Temel Özellikler

- **Akıllı PDF Tarama & Çevrimdışı OCR:** PdfBox-Android ile düzen korumalı metin çıkarımı (çok sütunlu sayfalar ve `BLOCK A / BLOCK B` desteği); taranmış PDF'lerde ML Kit Text Recognition ile çevrimdışı OCR.
- **Calisthenics Sözlüğü & Hibrit AI Analizi:**
  - Hareket kategorileri (`Statik`, `İtiş`, `Çekiş`, `Core`, `Mobilite`, `Bacak`), ekipman, progresyon seviyesi (`Tuck`, `Adv. Tuck`, `One Leg`, `Straddle`, `Full`, `Ağırlıklı`), bölüm (`Isınma`, `Skill`, `Ana`, `Soğuma`) ve özel formatlar (`hold`, `max hold`, `% max`, negatif, cluster set, GTG).
  - Önce kural tabanlı ayrıştırıcı + sözlük çalışır; belirsiz/düşük güvenli satırlarda cihaz içi **Gemini Nano** (ML Kit GenAI Prompt API) veya kullanıcının Ayarlar'dan kendi anahtarıyla açtığı isteğe bağlı **Gemini API** (EncryptedSharedPreferences) devreye girer.
- **Özgür Gün ve Gün İçi Hareket Seçimi:**
  - Ana ekrandan herhangi bir programa ait günü tek dokunuşla seçip önizleme veya doğrudan başlatma.
  - Program Detay ekranında istediğin hareketten başlatma; Antrenman Oynatıcıda yatay hareket seçici şeridiyle gün içinde serbest geçiş ve dairesel tamamlanmamış set takibi.
- **Kayıtlı Rutini Sonradan Düzenleme:** Program adı, gün ekleme/silme/yeniden adlandırma, hareket ekleme/düzenleme/silme, günler arası taşıma ve yukarı/aşağı sıralama — geçmiş antrenman ve PR kayıtları korunarak yerinde güncelleme.
- **Ön Plan Zamanlayıcı & Geri Bildirim:** Arka planda/ekran kapalıyken çalışan `ForegroundService` dinlenme & hold zamanlayıcısı, bildirim aksiyonları (`Duraklat/Devam`, `+10 sn`, `Atla`), titreşim, sentez ses ve Türkçe TTS anonsu.
- **Görsel Katman:** AGSL neon arka plan shader'ı (API 33+, ayarlardan kapatılabilir), Canvas dinlenme halkası ve durum makineli maskot (Rive alternatifi), Lottie bitiş/boş durum animasyonları, `SharedTransitionLayout` geçişleri ve `Animasyonları Azalt` ayarı.
- **İlerleme, Widget & Yedekleme:** Streak takvimi, hareket bazlı ilerleme önerileri, Jetpack Glance ana ekran widget'ı ve tüm veriyi JSON olarak dışa/içe aktarma.

## Mimari (5 Modül)

| Modül | Sorumluluk |
| :--- | :--- |
| `:parser` | Saf Kotlin PDF ayrıştırıcı, calisthenics sözlüğü, antrenman dışı içerik filtresi ve hibrit AI sözleşmeleri |
| `:data` | Room veritabanı, DataStore ayarları, streak ve ilerleme motorları, JSON yedekleme |
| `:timer` | Arka plan zamanlayıcı servisi, bildirim aksiyonları, ses/titreşim/Türkçe TTS |
| `:ui` | Material 3 tema, Compose ekranlar, navigasyon, AGSL/Canvas/Lottie animasyon bileşenleri |
| `:app` | Uygulama girişi, PDF/OCR çıkarıcı, Gemini Nano/Bulut adaptörleri, şifreli anahtar deposu, Glance widget |

## Gereksinimler

- Android Studio (güncel) / JDK 17+
- Android SDK `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`

## Opsiyonel: MinerU 4.x Entegrasyonu (Mac)

[opendatalab/MinerU](https://github.com/opendatalab/MinerU) Python (`3.11–3.14`) tabanlı ve büyük model ağırlıklı (~2.7 GB venv + model) bir araç olduğu için Android APK'ya doğrudan gömülmez. Bunun yerine Mac'te izole Python 3.12 sanal ortamında çalıştırılır:

```bash
# Kurulum (Mac)
/opt/homebrew/bin/python3.12 -m venv .mineru-venv
.mineru-venv/bin/pip install --upgrade pip
.mineru-venv/bin/pip install -U "mineru>=4.0,<5" fastapi uvicorn python-multipart

# PDF'i cikti/<dosya>.md ve cikti/<dosya>.json olarak dönüştürme
./pdf-cevir.sh /yol/program.pdf

# (İsteğe bağlı) Aynı Wi-Fi'deki telefon için yerel FastAPI sunucusu (sadece LAN IP'lerine açık)
./mineru-sunucu.sh
```

Android tarafında iki kullanım yolu bulunur:
1. Ana ekrandaki **`MinerU (.md / .json) İçe Aktar`** butonuyla dönüştürülen dosyayı seçme.
2. **`Ayarlar > MinerU Yerel Sunucu`** (varsayılan kapalı) üzerinden Mac'in yerel Wi-Fi adresini (`http://192.168.x.x:8766`) kaydedip doğrulama. Sunucuya ulaşılamazsa mevcut cihaz içi PDF/OCR + AI analizi otomatik devreye girer.

## Derleme ve Test

```bash
# Tüm birim testleri çalıştır ve debug APK üret
./gradlew :parser:test :data:testDebugUnitTest :ui:testDebugUnitTest :app:assembleDebug
```

Debug APK çıktısı: `app/build/outputs/apk/debug/app-debug.apk`

## Gizlilik

- Varsayılan olarak tamamen çevrimdışı çalışır; hesap, reklam veya izleme içermez.
- İsteğe bağlı bulut Gemini API analizi varsayılan olarak kapalıdır, yalnızca açık onay sonrası kullanıcının kendi API anahtarıyla çalışır ve anahtar cihazda şifreli (`EncryptedSharedPreferences`) saklanır.
