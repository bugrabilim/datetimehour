import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Saat Tarih telefon uygulaması (Jetpack Compose). Hesaplar :core'da; metinler ve veriler sitedeki tek kaynaktan
// `node mobile/shared/gen-strings.mjs` ile üretilir (res/values*/strings.xml, assets/*.json).
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "tr.bumba.time"
    // Compose 1.12 kütüphaneleri 37 ister; hedef API (targetSdk) Google Play kuralına göre 36
    compileSdk = 37

    defaultConfig {
        applicationId = "tr.bumba.time"
        minSdk = 26
        targetSdk = 36
        // CI yapı numarasını verir (Google Play her yüklemede artmasını ister)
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
            // Metinler çalışma anında adla okunduğu için kaynak küçültme kapalı (bkz. Strings.kt)
            isMinifyEnabled = true
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // Ekran görüntüleri emülatörsüz, Robolectric ile (ScreenshotTest): ./gradlew :app:testDebugUnitTest
    // → app/build/screens/*.png (CI'da artifact)
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("roborazzi.test.record", "true")
                it.systemProperty("screens.dir", layout.buildDirectory.dir("screens").get().asFile.path)
                // Play mağaza görselleri yalnız istenince (PlayStoreScreensTest): -Pplay.shots
                if (project.hasProperty("play.shots")) it.systemProperty("play.shots", "1")
                it.maxHeapSize = "2g"
                // Robolectric'in Android kitaplıkları Maven Central yerine Google'ın Central aynasından: CI'da Central
                // zaman zaman bağlantı hatası/429 veriyor (31 Ekim 2026, 15 test sınıfı indirme hatasıyla düştü)
                it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
                it.systemProperty("robolectric.dependency.repo.id", "google-central-mirror")
            }
        }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    // Hareketli hava simgeleri (Meteocons, Lottie; 27 Aralık 2026)
    implementation(libs.lottie.compose)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.play.location)
    implementation(libs.play.review)
    implementation(libs.play.wearable)
    implementation(libs.health.connect)
    implementation(libs.zxing.core)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
}
