# İngilizce Kelime Öğrenme Uygulaması (Android - Kotlin & Jetpack Compose)

Tamamen çevrimdışı (offline) çalışan, klasör tabanlı, toplu kelime ekleme (`[İngilizce (okunuş), anlam]`), İngilizce sesli okunuş (TTS), 4 şıklı çoktan seçmeli test ve kelime eşleştirme oyunu içeren Android uygulaması.

## 1. Gereksinimler
- **Android Studio:** Ladybug (2024.2.1) veya daha yeni bir sürüm
- **JDK:** 17
- **Min SDK:** 24 (Android 7.0) / **Target SDK:** 35 (Android 15)

## 2. Projeyi Çalıştırma
1. Proje klasörünü Android Studio ile açın (`File -> Open`).
2. Gradle senkronizasyonunun (`Sync Project with Gradle Files`) tamamlanmasını bekleyin.
3. Fiziksel bir Android cihaz bağlayın veya bir emülatör başlatıp **Run (`Shift + F10`)** düğmesine basın.

## 3. Birim Testlerini Çalıştırma
Terminal üzerinden tüm JUnit testlerini çalıştırmak için:
```bash
./gradlew testDebugUnitTest
```

## 4. İmzalı (Signed) Release APK / AAB Üretimi

Uygulamanın farklı cihazlara sorunsuz kurulabilmesi ve Google Play'e yüklenebilmesi için `app/build.gradle.kts` içinde `release` imzalama yapılandırması hazırdır.

### Adım 1: Keystore (İmza Anahtarı) Oluşturma
Terminalde proje kök dizinindeyken şu komutu çalıştırın:
```bash
keytool -genkey -v -keystore release-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias kelime_ezber_key
```
*(Komut sizden bir parola belirlemenizi ve ad/organizasyon bilgilerini girmenizi isteyecektir.)*

### Adım 2: `keystore.properties` Dosyasını Tanımlama
Projenin **kök dizininde** (`settings.gradle.kts` ile aynı dizinde) `keystore.properties` adlı bir dosya oluşturun ve kendi bilgilerinizi girin:
```properties
storeFile=../release-key.jks
storePassword=SIZIN_STORE_PAROLANIZ
keyAlias=kelime_ezber_key
keyPassword=SIZIN_KEY_PAROLANIZ
```
> **Güvenlik Notu:** `keystore.properties` ve `*.jks` dosyalarını `.gitignore` dosyasına ekleyin, versiyon kontrol sistemine (Git) yüklemeyin.

### Adım 3: İmzalı APK veya AAB Derleme
Terminalden imzalı **APK** üretmek için:
```bash
./gradlew assembleRelease
```
Üretilen imzalı APK dosyasının konumu:
`app/build/outputs/apk/release/app-release.apk`

Google Play Store için imzalı **AAB (Android App Bundle)** üretmek için:
```bash
./gradlew bundleRelease
```
Üretilen AAB dosyasının konumu:
`app/build/outputs/bundle/release/app-release.aab`