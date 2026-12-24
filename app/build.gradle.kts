import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.io.ByteArrayOutputStream

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "id.hpdealfinder"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "id.hpdealfinder"
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
      isCrunchPngs = false
      isMinifyEnabled = false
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
    // APK untuk dipakai sehari-hari. Android menjalankan Compose jauh lebih lambat di APK debug, jadi yang ini
    // tidak debuggable. Kuncinya sama dengan APK debug supaya bisa saling memperbarui tanpa hapus data.
    create("cepat") {
      initWith(getByName("release"))
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
    // Kalender memakai java.time, yang baru ada di Android 8; ini membuatnya jalan di minSdk 24.
    isCoreLibraryDesugaringEnabled = true
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  androidResources {
    noCompress += listOf("png")
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      isReturnDefaultValues = true
    }
  }
  lint {
    // Laporan teks dibaca CI untuk menampilkan error lint sebagai anotasi.
    textReport = true
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Unit test JVM memuat libnewst host (dibangun CI dari rust/newst-jni) untuk uji kesetaraan Rust vs Kotlin.
val rustHostLibDir: String = rootProject.file("rust/newst-jni/target/release").absolutePath
val requireRustInTests: String = System.getenv("NEWST_REQUIRE_RUST") ?: "false"
tasks.withType<Test>().configureEach {
  // Satu proses per kelas uji: Java hanya mau memuat libnewst sekali per proses, sedangkan Robolectric memuatnya di
  // class loader-nya sendiri. Bila berbagi proses, RustParityTest gagal atau tidak tergantung urutan kelasnya.
  setForkEvery(1)
  maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(1)
  systemProperty("java.library.path", rustHostLibDir)
  systemProperty("newst.requireRust", requireRustInTests)
  systemProperty("roborazzi.test.record", "true")
  systemProperty("robolectric.pixelCopyRenderMode", "hardware")
  systemProperty("robolectric.screenshot.hwrdr.native", "true")
  // Screenshot UI dijalankan di langkah CI terpisah (UI_SHOTS=true) supaya gangguan unduhan
  // Robolectric tidak pernah menggagalkan build APK.
  if (System.getenv("UI_SHOTS") == "true") {
    filter.includeTestsMatching("*ScreenshotTest")
  } else {
    filter.excludeTestsMatching("*ScreenshotTest")
  }
}

// Room mengekspor skema database tiap versi ke app/schemas/ supaya migrasi bisa diuji & dilacak.
ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material3.windowsize)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  // Versi dipilih yang cocok dengan Compose 1.7; versi lebih baru memaksa Compose ikut naik.
  implementation(libs.zoomable)
  implementation(libs.calendar.compose)
  coreLibraryDesugaring(libs.desugar.jdk.libs)
  // implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  // Push opsional (gratis): hanya aktif bila google-services.json ada dan pengguna mengizinkan notifikasi.
  implementation(libs.firebase.messaging)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation(libs.jsoup)
  implementation(libs.androidx.webkit)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.ui)
  // Pemutar musik latar: MediaSessionService + MediaController (notifikasi & layar kunci)
  implementation(libs.androidx.media3.session)
  implementation(libs.androidx.work.runtime.ktx)
  // Terjemahan & deteksi bahasa on-device untuk Radar Global (gratis, tanpa API key)
  implementation(libs.mlkit.translate)
  implementation(libs.mlkit.language.id)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.json)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  // Screenshot UI di JVM (Roborazzi, MIT) — hasilnya dicetak di log CI.
  testImplementation("io.github.takahirom.roborazzi:roborazzi:1.43.0")
  testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.43.0")
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Pencari kebocoran memori: hanya di APK debug, tidak ikut ke APK cepat / rilis.
  debugImplementation(libs.leakcanary.android)
  "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}

abstract class GenerateSourceBundleTask : DefaultTask() {
  @get:org.gradle.api.tasks.Input
  abstract val rootDirPath: Property<String>

  @get:org.gradle.api.tasks.Input
  abstract val appDirPath: Property<String>

  @get:org.gradle.api.tasks.OutputDirectory
  abstract val outputDir: DirectoryProperty

  @org.gradle.api.tasks.TaskAction
  fun generate() {
    val rootDirFile = File(rootDirPath.get())
    val appDirFile = File(appDirPath.get())
    val targetDir = outputDir.get().asFile
    targetDir.mkdirs()
    val bundleFile = File(targetDir, "source_code_bundle.txt")
    val rootBundleFile = File(rootDirFile, "MallHuntAI_AllCode.txt")
    val includedExtensions = setOf("kt", "kts", "xml", "html", "properties", "md")
    val rootFiles = listOf(
      File(rootDirFile, "settings.gradle.kts"),
      File(rootDirFile, "build.gradle.kts"),
      File(rootDirFile, "gradle.properties"),
      File(appDirFile, "build.gradle.kts")
    ).filter { it.isFile }
    val srcTreeFiles = File(appDirFile, "src")
      .walkTopDown()
      .filter { file ->
        file.isFile &&
          file.extension.lowercase() in includedExtensions &&
          !file.path.contains("${File.separator}build${File.separator}")
      }
      .sortedBy { it.relativeTo(rootDirFile).path }
      .toList()
    val allFiles = (rootFiles + srcTreeFiles).distinctBy { it.canonicalPath }
    bundleFile.bufferedWriter(Charsets.UTF_8).use { writer ->
      writer.appendLine("// ========================================================")
      writer.appendLine("// MallHunt AI — Full Project Source Code Bundle")
      writer.appendLine("// Total Files: ${allFiles.size}")
      writer.appendLine("// ========================================================")
      writer.appendLine()
      allFiles.forEachIndexed { index, file ->
        val relPath = file.relativeTo(rootDirFile).invariantSeparatorsPath
        val content = file.readText(Charsets.UTF_8)
        writer.appendLine("===== FILE [${index + 1}/${allFiles.size}]: $relPath =====")
        writer.append(content)
        if (!content.endsWith("\n")) {
          writer.appendLine()
        }
        writer.appendLine()
      }
    }
    bundleFile.copyTo(rootBundleFile, overwrite = true)
    val previewHtml = File(rootDirFile, "MallHuntAI_Preview.html")
    if (previewHtml.isFile) {
      previewHtml.copyTo(File(targetDir, "mallhunt_preview.html"), overwrite = true)
    }
  }
}

val bundleRootDirPath = rootProject.projectDir.absolutePath
val bundleAppDirPath = project.projectDir.absolutePath
val generateSourceBundle = tasks.register<GenerateSourceBundleTask>("generateSourceBundle") {
  rootDirPath.set(bundleRootDirPath)
  appDirPath.set(bundleAppDirPath)
  outputs.upToDateWhen { false }
}

androidComponents {
  onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(
      generateSourceBundle,
      GenerateSourceBundleTask::outputDir
    )
  }
}
