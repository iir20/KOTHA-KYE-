#!/usr/bin/env bash
set -euo pipefail

# Builds official Telegram TinyASR (https://github.com/dkaraush/tinyasr) static libraries
# for Android ABIs and fetches the Bengali model pack (bn.tzf.gz, ~34.17 MiB) + Silero VAD.
#
# By default builds arm64-v8a (Nothing Phone 3a and all modern Android 10+ phones)
# and x86_64 (emulators). Pass INCLUDE_ARMV7=1 to also build armeabi-v7a with +neon enabled.
#
# Requirements:
#   - Rust toolchain (rustup + cargo)
#   - Android NDK installed (ANDROID_NDK_HOME set)
#   - curl

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TINYASR_DIR="${ROOT_DIR}/native/tinyasr"
OUT_JNI_DIR="${ROOT_DIR}/app/src/main/jniLibs"
OUT_ASSETS_DIR="${ROOT_DIR}/app/src/main/assets/models"
TINYASR_REF="${TINYASR_REF:-main}"
INCLUDE_ARMV7="${INCLUDE_ARMV7:-0}"

if [ -z "${ANDROID_NDK_HOME:-}" ]; then
  echo "ERROR: ANDROID_NDK_HOME is not set." >&2
  exit 1
fi

if [ ! -f "${TINYASR_DIR}/Cargo.toml" ]; then
  SAVED_TARGET=""
  if [ -d "${TINYASR_DIR}/target" ]; then
    SAVED_TARGET="$(mktemp -d "${ROOT_DIR}/native/.tinyasr-target-XXXXXX")"
    echo "Preserving cached target/ artifacts while cloning tinyasr..."
    mv "${TINYASR_DIR}/target" "${SAVED_TARGET}/target"
  fi
  rm -rf "${TINYASR_DIR}"
  echo "Cloning official dkaraush/tinyasr (${TINYASR_REF})..."
  git clone --depth 1 --branch "${TINYASR_REF}" https://github.com/dkaraush/tinyasr.git "${TINYASR_DIR}"
  if [ -n "${SAVED_TARGET}" ] && [ -d "${SAVED_TARGET}/target" ]; then
    mv "${SAVED_TARGET}/target" "${TINYASR_DIR}/target"
    rmdir "${SAVED_TARGET}"
  fi
fi

# Build ABI list cleanly
TARGETS=("aarch64-linux-android" "x86_64-linux-android")
ABI_PAIRS=("arm64-v8a:aarch64-linux-android" "x86_64:x86_64-linux-android")
CARGO_NDK_ARGS=(-t arm64-v8a -t x86_64)

if [ "${INCLUDE_ARMV7}" = "1" ]; then
  TARGETS+=("armv7-linux-androideabi")
  ABI_PAIRS+=("armeabi-v7a:armv7-linux-androideabi")
  CARGO_NDK_ARGS+=(-t armeabi-v7a)
  # Required for TinyASR ARM32 inline NEON assembly (vld1.32, vmla.f32, vst1.32)
  export CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_RUSTFLAGS="-C target-feature=+neon ${CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_RUSTFLAGS:-}"
fi

rustup target add "${TARGETS[@]}"

if ! command -v cargo-ndk >/dev/null 2>&1; then
  echo "Installing cargo-ndk..."
  cargo install cargo-ndk
fi

echo "Building libtinyasr.a (--features c-api) for: ${TARGETS[*]}..."
(
  cd "${TINYASR_DIR}"
  cargo ndk "${CARGO_NDK_ARGS[@]}" build --release --features c-api
)

for abi_pair in "${ABI_PAIRS[@]}"; do
  abi="${abi_pair%%:*}"
  triple="${abi_pair##*:}"
  mkdir -p "${OUT_JNI_DIR}/${abi}"
  cp "${TINYASR_DIR}/target/${triple}/release/libtinyasr.a" "${OUT_JNI_DIR}/${abi}/libtinyasr.a"
  echo "Copied ${OUT_JNI_DIR}/${abi}/libtinyasr.a"
done

mkdir -p "${OUT_ASSETS_DIR}"
if [ ! -f "${OUT_ASSETS_DIR}/bn.tzf.gz" ]; then
  echo "Downloading Bengali model pack (models/bn.tzf.gz) from TelegramMessenger/TinyASR..."
  curl -fL "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/bn.tzf.gz" \
    -o "${OUT_ASSETS_DIR}/bn.tzf.gz"
fi

if [ ! -f "${OUT_ASSETS_DIR}/silero_vad.onnx" ]; then
  echo "Downloading Silero VAD (silero_vad.onnx.gz)..."
  curl -fL "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/silero_vad.onnx.gz" \
    -o "${OUT_ASSETS_DIR}/silero_vad.onnx.gz"
  gunzip -f "${OUT_ASSETS_DIR}/silero_vad.onnx.gz"
fi

echo "Done! Native libraries in ${OUT_JNI_DIR} and models in ${OUT_ASSETS_DIR}."
echo "Now build with: ./gradlew :app:assembleDebug -PwithTinyAsrNative=true"
