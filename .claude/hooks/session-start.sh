#!/bin/bash
# Menyiapkan sesi cloud Claude Code supaya build, tes, dan lint Newst langsung bisa dijalankan.
# Di komputer sendiri skrip ini tidak melakukan apa-apa. Aman dijalankan berulang: yang sudah terpasang dilewati.
set -euo pipefail

if [ "${CLAUDE_CODE_REMOTE:-}" != "true" ]; then
  exit 0
fi

cd "${CLAUDE_PROJECT_DIR:-$(dirname "$0")/../..}"
self=.claude/hooks/session-start.sh

export ANDROID_HOME="${ANDROID_HOME:-/opt/android-sdk}"
gradle_home="${GRADLE_USER_HOME:-$HOME/.gradle}"

# Berhasil bila tidak ada berkas di daftar hash yang berubah sejak pemasangan terakhir yang sukses.
up_to_date() { sha256sum --check --status "$1" 2>/dev/null; }

# Unduhan kadang gagal sesaat (batas laju), jadi dicoba beberapa kali sebelum menyerah.
retry() {
  local n
  for n in 1 2 3; do
    "$@" && return 0
    echo "Percobaan $n gagal: $*" >&2
    sleep $((n * 10))
  done
  return 1
}

# ---------- Android SDK ----------
sdk_hashes="$ANDROID_HOME/.session-start.sha256"
if ! up_to_date "$sdk_hashes"; then
  rm -f "$sdk_hashes"
  if [ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]; then
    tmp=$(mktemp -d)
    retry curl -fsS --max-time 600 -o "$tmp/tools.zip" \
      https://dl.google.com/android/repository/commandlinetools-linux-17093898_latest.zip
    echo "004febf4fc1c08a429c3a8bb9811ce5b48c69652  $tmp/tools.zip" | sha1sum --check --status
    unzip -q "$tmp/tools.zip" -d "$tmp"
    mkdir -p "$ANDROID_HOME/cmdline-tools"
    rm -rf "$ANDROID_HOME/cmdline-tools/latest"
    mv "$tmp/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
    rm -rf "$tmp"
  fi
  sdkmanager="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
  (yes || true) | "$sdkmanager" --licenses >/dev/null 2>&1 || true
  # Versinya mengikuti compileSdk di app/build.gradle.kts.
  retry "$sdkmanager" "platform-tools" "platforms;android-36.1" "build-tools;36.0.0" >/dev/null
  sha256sum "$self" app/build.gradle.kts > "$sdk_hashes"
fi

# ---------- Mirror Maven Central ----------
# Dari jaringan sesi cloud, repo.maven.apache.org kadang menjawab 404/429 untuk berkas yang ada, dan Gradle menyimpan
# jawaban itu. Mirror resmi Google berisi berkas yang sama. Hanya berlaku di container ini, bukan di repo.
mkdir -p "$gradle_home/init.d"
cat > "$gradle_home/init.d/newst-cloud-mirror.init.gradle.kts" <<'KTS'
val mirror = "https://maven-central.storage-download.googleapis.com/maven2/"

fun RepositoryHandler.useMirror() = configureEach {
    if (this is MavenArtifactRepository && url.host == "repo.maven.apache.org") setUrl(mirror)
}

settingsEvaluated {
    pluginManagement.repositories.useMirror()
    dependencyResolutionManagement.repositories.useMirror()
}

allprojects {
    // Robolectric mengunduh jar Android sendiri saat tes berjalan.
    tasks.withType<Test>().configureEach { systemProperty("robolectric.dependency.repo.url", mirror.removeSuffix("/")) }
}
KTS

# Kunci tanda tangan sementara untuk APK debug/cepat (diabaikan Git; CI memakai kunci dari secret).
if [ ! -f debug.keystore ]; then
  keytool -genkey -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US" 2>/dev/null
fi

# ---------- Pustaka Rust untuk uji kesetaraan Rust vs Kotlin ----------
rust_target=rust/newst-jni/target
if command -v cargo >/dev/null && ! up_to_date "$rust_target/.session-start.sha256"; then
  rm -f "$rust_target/.session-start.sha256"
  (cd rust/newst-jni && retry cargo build --release --quiet)
  find rust/newst-core/src rust/newst-jni/src rust/newst-core/Cargo.toml rust/newst-jni/Cargo.toml -type f -print0 \
    | xargs -0 sha256sum "$self" > "$rust_target/.session-start.sha256"
fi

# ---------- Dependensi Gradle ----------
# Mengompilasi kode tes mengunduh semua yang dibutuhkan testDebugUnitTest dan lintDebug.
gradle_hashes="$gradle_home/.newst-session-start.sha256"
if ! up_to_date "$gradle_hashes"; then
  rm -f "$gradle_hashes"
  retry ./gradlew --quiet --console=plain compileDebugUnitTestKotlin >&2
  sha256sum "$self" gradle/libs.versions.toml gradle/wrapper/gradle-wrapper.properties \
    settings.gradle.kts build.gradle.kts app/build.gradle.kts > "$gradle_hashes"
fi

# ---------- Variabel untuk perintah berikutnya di sesi ini ----------
if [ -n "${CLAUDE_ENV_FILE:-}" ]; then
  {
    echo "export ANDROID_HOME=\"$ANDROID_HOME\""
    echo "export PATH=\"$ANDROID_HOME/platform-tools:\$PATH\""
  } >> "$CLAUDE_ENV_FILE"
fi
