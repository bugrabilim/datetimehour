// Saat Tarih Wear OS saat kadranı (rakip analizi listesi #78): Watch Face Format ile kodsuz kadran paketi
// (res/raw/watchface.xml + görseller). Wear OS 4+ (API 33). Paket adı ayrı: kadranlar Play'de saat uygulamasından
// ayrı bir paket olarak yayımlanır. Kadran XML'i Google'ın WFF 1 şemasıyla (github.com/google/watchface) doğrulandı.
plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "tr.bumba.time.watchface"
    compileSdk = 37

    defaultConfig {
        applicationId = "tr.bumba.time.watchface"
        minSdk = 33
        targetSdk = 36
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = "1.0"
    }

    // Play'e yükleme imzası: yalnız android-release.yml'de (UPLOAD_KEYSTORE, UPLOAD_KEY_PASSWORD); yoksa imzasız
    val uploadStore = System.getenv("UPLOAD_KEYSTORE")
    signingConfigs {
        if (uploadStore != null) {
            create("upload") {
                storeFile = file(uploadStore)
                storePassword = System.getenv("UPLOAD_KEY_PASSWORD")
                keyAlias = "upload"
                keyPassword = System.getenv("UPLOAD_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            if (uploadStore != null) signingConfig = signingConfigs.getByName("upload")
            // Kodsuz kadranda paket dex içeremez (minSdk 33 kuralı); R8 kullanılmayan R sınıflarını atar, dex çıkmaz
            isMinifyEnabled = true
        }
    }
}
