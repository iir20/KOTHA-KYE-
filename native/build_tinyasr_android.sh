#!/usr/bin/env bash
set -euo pipefail

# Builds official Telegram TinyASR (https://github.com/dkaraush/tinyasr) static libraries
# for Android ABIs and fetches the Bengali model pack (bn.tzf.gz, ~34.17 MiB) + Silero VAD.
#
# Requirements:
#   - Rust toolchain (rustup + cargo)
#   - Android NDK installed (ANDROID_NDK_HOME set)
#   - curl or huggingface-hub CLI

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TINYASR_DIR="${ROOT_DIR}/native/tinyasr"
OUT_JNI_DIR="${ROOT_DIR}/app/src/main/jniLibs"
OUT_ASSETS_DIR="${ROOT_DIR}/app/src/main/assets/models"
TINYASR_REF="${TINYASR_REF:-main}"

if [ -z "${ANDROID_NDK_HOME:-}" ]; then
  echo "ERROR: ANDROID_NDK_HOME is not set." >&2
  exit 1
fi

if [ ! -d "${TINYASR_DIR}" ]; then
  echo "Cloning official dkaraush/tinyasr..."
  git clone --depth 1 --branch "${TINYASR_REF}" https://github.com/dkaraush/tinyasr.git "${TINYASR_DIR}"
fi

rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android

if ! command -v cargo-ndk >/dev/null 2>&1; then
  echo "Installing cargo-ndk..."
  cargo install cargo-ndk
fi

echo "Building libtinyasr.a (--features c-api) for Android..."
(
  cd "${TINYASR_DIR}"
  cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 build --release --features c-api
)

for abi_pair in "arm64-v8a:aarch64-linux-android" "armeabi-v7a:armv7-linux-androideabi" "x86_64:x86_64-linux-android"; do
  abi="${abi_pair%%:*}"
  triple="${abi_pair##*:}"
  mkdir -p "${OUT_JNI_DIR}/${abi}"
  cp "${TINYASR_DIR}/target/${triple}/release/libtinyasr.a" "${OUT_JNI_DIR}/${abi}/libtinyasr.a"
done

mkdir -p "${OUT_ASSETS_DIR}"
if [ ! -f "${OUT_ASSETS_DIR}/bn.tzf.gz" ]; then
  echo "Downloading Bengali model pack (models/bn.tzf.gz) from TelegramMessenger/TinyASR..."
  curl -fL "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/bn.tzf.gz" \
    -o "${OUT_ASSETS_DIR}/bn.tzf.gz"
fi

if [ ! -f "${OUT_ASSETS_DIR}/silero_vad.onnx" ]; then
  echo "Downloading Silero VAD (silero_vad.onnx)..."
  curl -fL "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/silero_vad.onnx.gz" \
    -o "${OUT_ASSETS_DIR}/silero_vad.onnx.gz"
  gunzip -f "${OUT_ASSETS_DIR}/silero_vad.onnx.gz"
fi

echo "Done! Native libraries in ${OUT_JNI_DIR} and models in ${OUT_ASSETS_DIR}."
echo "Now build with: ./gradlew :app:assembleDebug -PwithTinyAsrNative=true"
