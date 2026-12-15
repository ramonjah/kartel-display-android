// KARTEL Display — Android TV client, app module.
// Renderer MVP (Этап 5, DISPLAY_ARCHITECTURE.md): Compose for TV rendering
// одного Layout, полученного один раз через display_get_screen_config —
// без Realtime-подписки ещё (Этап 6, sync-модуль).

import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Release-подпись (Этап 11, первая реальная установка «в бою») — путь и
// пароли живут ТОЛЬКО в local.properties (gitignored), не в этом файле:
// репозиторий публичный (Этап 10), keystore/пароли в git было бы утечкой
// permanent signing identity приложения. debug-сборка (весь предыдущий
// цикл разработки в этой сессии) продолжает работать без local.properties
// — signingConfig на release подключается, только если секреты найдены.
val localProperties = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val releaseKeystorePath = localProperties.getProperty("KARTEL_RELEASE_STORE_FILE")
val hasReleaseSigning = releaseKeystorePath != null && rootProject.file(releaseKeystorePath).exists()

android {
    namespace = "com.kartel.display"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.kartel.display"
        minSdk = 28 // Android TV boxes в реальном парке редко ниже Android 9
        targetSdk = 35
        versionCode = 8
        versionName = "1.1.4"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseKeystorePath!!)
                storePassword = localProperties.getProperty("KARTEL_RELEASE_STORE_PASSWORD")
                keyAlias = localProperties.getProperty("KARTEL_RELEASE_KEY_ALIAS")
                keyPassword = localProperties.getProperty("KARTEL_RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            // Без hasReleaseSigning release-сборка остаётся debug-подписанной
            // (AGP-дефолт) — годится для продолжения разработки в этой
            // песочнице, но НЕ для реальной установки в точке (§16 security:
            // debug-ключ публичен по своей природе, публикуется во всех
            // форках Android SDK).
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        // BuildConfig.VERSION_CODE — updater/UpdateChecker.kt сравнивает
        // текущую версию с display_check_update, не хардкодит число.
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))

    // Compose for TV — официальный TV-SDK (§5 DISPLAY_ARCHITECTURE.md:
    // "Рекомендация: основной движок рендера"), не WebView/Canvas.
    implementation("androidx.tv:tv-foundation:1.0.0-alpha12")
    implementation("androidx.tv:tv-material:1.0.0")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.1")
    // FileProvider — content:// URI для скачанного APK (updater/, Этап 10).
    implementation("androidx.core:core-ktx:1.13.1")
    // Splash screen (владелец: приложение стартовало с чёрного экрана без
    // логотипа) — официальная compat-библиотека, а не самодельный Compose
    // экран поверх MainActivity: рисует иконку до onCreate/setContent, пока
    // Compose ещё не готов, и работает единообразно на API 28+ (minSdk).
    implementation("androidx.core:core-splashscreen:1.0.1")

    // Сеть: те же RPC, что уже проверены живьём против production Supabase
    // (display_request_pairing/claim/get_screen_config/heartbeat/log_event).
    implementation(platform("io.github.jan-tennert.supabase:bom:2.5.4"))
    implementation("io.github.jan-tennert.supabase:postgrest-kt")
    // Broadcast, не postgres_changes — RLS на screens/layouts/playlists
    // блокирует anon SELECT (device token — единственная граница доверия),
    // сервер шлёт realtime.send() на topic screen:<id> (миграция 058).
    implementation("io.github.jan-tennert.supabase:realtime-kt")
    implementation("io.ktor:ktor-client-okhttp:2.3.11")
    // Погода — та же схема, что и WeatherAnalyticsService.js (rstore-dashboard):
    // Open-Meteo напрямую, без ключа, без нового KARTEL RPC (§10 MVP Templates).
    implementation("io.ktor:ktor-client-content-negotiation:2.3.11")
    implementation("io.ktor:ktor-serialization-kotlinx-json:2.3.11")

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Изображения (image-виджет) и локальный кэш ассетов (§13 offline).
    implementation("io.coil-kt:coil-compose:2.6.0")

    // Видео (video-виджет, promo_banner-плейлист) — Media3, официальный
    // преемник ExoPlayer (§10 MVP Templates).
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")

    // QR-виджет — та же независимая от Android библиотека, что и везде в вебе.
    implementation("com.google.zxing:core:3.5.3")

    // Device token — Android Keystore-backed, не plaintext (§16 security).
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    testImplementation("junit:junit:4.13.2")
    testImplementation("io.mockk:mockk:1.13.12")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}
