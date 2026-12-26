import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  // alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.arshfaris.xflox"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.arshfaris.vvziwp"
    minSdk = 24
    targetSdk = 36
    versionCode = (project.findProperty("APP_VERSION_CODE") as? String)?.toIntOrNull() ?: 1
    versionName = (project.findProperty("APP_VERSION_NAME") as? String)?.takeIf { it.isNotBlank() } ?: "1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    ndk {
      // Mobile-only ARM64 ABI (excludes desktop/emulator x86_64 bloat)
      abiFilters += listOf("arm64-v8a")
    }

    val dotEnvProps = Properties().apply {
      val envFile = rootProject.file(".env")
      if (envFile.exists()) {
        envFile.inputStream().use { load(it) }
      }
    }
    val rawAdMobAppId = (System.getenv("ADMOB_APP_ID") ?: dotEnvProps.getProperty("ADMOB_APP_ID"))
      ?.trim().orEmpty()
    val safeAdMobAppId = if (Regex("^ca-app-pub-\\d{16}~\\d{10}$").matches(rawAdMobAppId)) {
      rawAdMobAppId
    } else {
      "ca-app-pub-3940256099942544~3347511713"
    }
    val rawStartIoAppId = (System.getenv("STARTIO_APP_ID") ?: dotEnvProps.getProperty("STARTIO_APP_ID"))
      ?.trim().orEmpty()
    val safeStartIoAppId = if (Regex("^\\d{8,12}$").matches(rawStartIoAppId)) {
      rawStartIoAppId
    } else {
      "200000000"
    }
    manifestPlaceholders["ADMOB_APP_ID"] = safeAdMobAppId
    manifestPlaceholders["STARTIO_APP_ID"] = safeStartIoAppId
    buildConfigField("String", "ADMOB_APP_ID", "\"$safeAdMobAppId\"")
    buildConfigField("String", "STARTIO_APP_ID", "\"$safeStartIoAppId\"")

    // Safe Firebase fallback config (env/.env first, then app/google-services.json or root google-services.json)
    val gsFile = file("google-services.json").takeIf { it.exists() }
      ?: rootProject.file("google-services.json").takeIf { it.exists() }
    val gsText = gsFile?.readText().orEmpty()
    fun gsExtract(pattern: String): String =
      Regex(pattern).find(gsText)?.groupValues?.getOrNull(1)?.trim().orEmpty()

    val fbProjectId = (System.getenv("FIREBASE_PROJECT_ID") ?: dotEnvProps.getProperty("FIREBASE_PROJECT_ID"))
      ?.trim().takeUnless { it.isNullOrBlank() }
      ?: gsExtract(""""project_id"\s*:\s*"([^"]+)"""")
        .ifBlank { "gen-lang-client-0112873527" }
    val rawFbDatabaseUrl = (System.getenv("FIREBASE_DATABASE_URL") ?: dotEnvProps.getProperty("FIREBASE_DATABASE_URL"))
      ?.trim().takeUnless { it.isNullOrBlank() }
      ?: gsExtract(""""firebase_url"\s*:\s*"([^"]+)"""")
    val fbDatabaseUrl = if (
      rawFbDatabaseUrl.startsWith("https://") &&
      !rawFbDatabaseUrl.trimEnd('/').equals("https://firebasedatabase.app", ignoreCase = true)
    ) {
      rawFbDatabaseUrl
    } else {
      "https://gen-lang-client-0112873527-default-rtdb.asia-southeast1.firebasedatabase.app"
    }
    val fbAppId = (System.getenv("FIREBASE_APP_ID") ?: dotEnvProps.getProperty("FIREBASE_APP_ID"))
      ?.trim().takeUnless { it.isNullOrBlank() }
      ?: gsExtract(""""mobilesdk_app_id"\s*:\s*"([^"]+)"""")
    val fbApiKey = (System.getenv("FIREBASE_API_KEY") ?: dotEnvProps.getProperty("FIREBASE_API_KEY"))
      ?.trim().takeUnless { it.isNullOrBlank() }
      ?: gsExtract(""""current_key"\s*:\s*"([^"]+)"""")
    val fbStorageBucket = (System.getenv("FIREBASE_STORAGE_BUCKET") ?: dotEnvProps.getProperty("FIREBASE_STORAGE_BUCKET"))
      ?.trim().takeUnless { it.isNullOrBlank() }
      ?: gsExtract(""""storage_bucket"\s*:\s*"([^"]+)"""")

    if (fbAppId.isBlank() || fbApiKey.isBlank()) {
      logger.warn(
        "WARNING: Missing Firebase app ID or API key. Add app/google-services.json " +
          "or set FIREBASE_APP_ID and FIREBASE_API_KEY in .env / CI secrets."
      )
    }

    buildConfigField("String", "FIREBASE_PROJECT_ID", "\"$fbProjectId\"")
    buildConfigField("String", "FIREBASE_DATABASE_URL", "\"$fbDatabaseUrl\"")
    buildConfigField("String", "FIREBASE_APP_ID", "\"$fbAppId\"")
    buildConfigField("String", "FIREBASE_API_KEY", "\"$fbApiKey\"")
    buildConfigField("String", "FIREBASE_STORAGE_BUCKET", "\"$fbStorageBucket\"")

    fun escapeBuildConfigString(raw: String): String =
      raw.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "").replace("\r", "")

    val geminiApiKey = (System.getenv("GEMINI_API_KEY") ?: dotEnvProps.getProperty("GEMINI_API_KEY"))
      ?.trim().orEmpty()
    val geminiApiKey2 = (System.getenv("GEMINI_API_KEY_2") ?: dotEnvProps.getProperty("GEMINI_API_KEY_2"))
      ?.trim().orEmpty()
    val adminEmails = (System.getenv("ADMIN_EMAILS") ?: dotEnvProps.getProperty("ADMIN_EMAILS"))
      ?.trim().orEmpty()
    val zegoAppId = (System.getenv("ZEGO_APP_ID") ?: dotEnvProps.getProperty("ZEGO_APP_ID"))
      ?.trim().orEmpty()
    val zegoAppSign = (System.getenv("ZEGO_APP_SIGN") ?: dotEnvProps.getProperty("ZEGO_APP_SIGN"))
      ?.trim().orEmpty()
    buildConfigField("String", "GEMINI_API_KEY", "\"${escapeBuildConfigString(geminiApiKey)}\"")
    buildConfigField("String", "GEMINI_API_KEY_2", "\"${escapeBuildConfigString(geminiApiKey2)}\"")
    buildConfigField("String", "ADMIN_EMAILS", "\"${escapeBuildConfigString(adminEmails)}\"")
    buildConfigField("String", "ZEGO_APP_ID", "\"${escapeBuildConfigString(zegoAppId)}\"")
    buildConfigField("String", "ZEGO_APP_SIGN", "\"${escapeBuildConfigString(zegoAppSign)}\"")
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = true
      isMinifyEnabled = false
      isShrinkResources = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  packaging {
    jniLibs {
      useLegacyPackaging = true
    }
  }
  lint {
    checkReleaseBuilds = false
    abortOnError = false
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
  ignoreList.add("ADMOB_APP_ID")
  ignoreList.add("STARTIO_APP_ID")
  ignoreList.add("FIREBASE_PROJECT_ID")
  ignoreList.add("FIREBASE_DATABASE_URL")
  ignoreList.add("FIREBASE_APP_ID")
  ignoreList.add("FIREBASE_API_KEY")
  ignoreList.add("FIREBASE_STORAGE_BUCKET")
  ignoreList.add("GEMINI_API_KEY")
  ignoreList.add("GEMINI_API_KEY_2")
  ignoreList.add("ADMIN_EMAILS")
  ignoreList.add("ZEGO_APP_ID")
  ignoreList.add("ZEGO_APP_SIGN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.biometric)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)
  implementation(libs.androidx.camera.video)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.process)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  implementation(libs.firebase.database)
  implementation(libs.firebase.storage)
  implementation(libs.firebase.messaging)
  implementation(libs.firebase.config)
  // implementation(libs.firebase.firestore)
  implementation(libs.firebase.auth)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  // Supabase SDK (storage-kt & postgrest-kt) alongside Firebase
  implementation(platform(libs.supabase.bom))
  implementation(libs.supabase.storage.kt)
  implementation(libs.supabase.postgrest.kt)
  implementation(libs.ktor.client.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)

  // Media3 ExoPlayer + Offline Cache + Watermark Transformer + WorkManager
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.ui)
  implementation(libs.androidx.media3.common)
  implementation(libs.androidx.media3.database)
  implementation(libs.androidx.media3.datasource)
  implementation(libs.androidx.media3.transformer)
  implementation(libs.androidx.media3.effect)
  implementation(libs.androidx.work.runtime.ktx)

  // Google ML Kit Selfie Segmentation & Face Detection (on-device AI Green Screen + live AR face lenses)
  implementation(libs.mlkit.segmentation.selfie)
  implementation(libs.mlkit.face.detection)

  // Agora RTC Calling (core audio/video/screen-share only; excludes ~32 MB unused AI/AV1/face plugins)
  implementation(libs.agora.rtc) {
    exclude(group = "io.agora.rtc", module = "ains")
    exclude(group = "io.agora.rtc", module = "ains-ll")
    exclude(group = "io.agora.rtc", module = "audio-beauty")
    exclude(group = "io.agora.rtc", module = "clear-vision")
    exclude(group = "io.agora.rtc", module = "full-content-inspect")
    exclude(group = "io.agora.rtc", module = "full-virtual-background")
    exclude(group = "io.agora.rtc", module = "spatial-audio")
    exclude(group = "io.agora.rtc", module = "aiaec")
    exclude(group = "io.agora.rtc", module = "aiaec-ll")
    exclude(group = "io.agora.rtc", module = "full-vqa")
    exclude(group = "io.agora.rtc", module = "full-face-detect")
    exclude(group = "io.agora.rtc", module = "full-face-capture")
    exclude(group = "io.agora.rtc", module = "full-voice-drive")
    exclude(group = "io.agora.rtc", module = "full-video-av1-codec-enc")
    exclude(group = "io.agora.rtc", module = "full-video-av1-codec-dec")
  }
  // ZegoCloud Express Video SDK (backup 10,000 mins dual-provider calling; initialized only when Agora threshold reached or Agora fails)
  implementation(libs.zego.express)

  // Multi-Network Ads (activated only when real IDs are configured)
  implementation(libs.play.services.ads)
  implementation(libs.unity.ads)
  implementation(libs.startio.ads)

  // Google Play In-App Updates
  implementation(libs.play.app.update)
  implementation(libs.play.app.update.ktx)

  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
