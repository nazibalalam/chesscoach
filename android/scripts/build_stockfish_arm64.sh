#!/usr/bin/env bash
set -euo pipefail

# Build official Stockfish for Android arm64-v8a as libstockfish.so
# Usage:
#   ANDROID_NDK_HOME=/path/to/ndk/28.0.12674087 ./android/scripts/build_stockfish_arm64.sh
#
# Optional env vars:
#   STOCKFISH_TAG   - Git tag/branch to build (default: sf_17)
#   STOCKFISH_DIR   - Local checkout path (if omitted, clones to /tmp/stockfish-android-build)
#   ARCH            - Stockfish target arch (default: armv8)

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ANDROID_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
OUT_DIR="${ANDROID_DIR}/app/src/main/jniLibs/arm64-v8a"
OUT_BIN="${OUT_DIR}/libstockfish.so"

STOCKFISH_TAG="${STOCKFISH_TAG:-sf_17}"
ARCH="${ARCH:-armv8}"
BUILD_ROOT="${STOCKFISH_DIR:-/tmp/stockfish-android-build}"
API_LEVEL="${API_LEVEL:-29}"

if [[ -z "${ANDROID_NDK_HOME:-}" ]]; then
  if [[ -n "${ANDROID_HOME:-}" && -d "${ANDROID_HOME}/ndk" ]]; then
    ANDROID_NDK_HOME="$(ls -1d "${ANDROID_HOME}/ndk/"* | sort -V | tail -n1)"
  fi
fi

if [[ -z "${ANDROID_NDK_HOME:-}" || ! -d "${ANDROID_NDK_HOME}" ]]; then
  echo "Error: ANDROID_NDK_HOME is not set or does not exist." >&2
  echo "Install Android NDK r28+ via Android Studio SDK Manager, then run:" >&2
  echo "  ANDROID_NDK_HOME=\"\$ANDROID_HOME/ndk/28.0.12674087\" $0" >&2
  exit 1
fi

HOST_OS="$(uname -s | tr '[:upper:]' '[:lower:]')"
case "${HOST_OS}" in
  linux*)  HOST_TAG="linux-x86_64" ;;
  darwin*)
    if [[ -d "${ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/darwin-arm64" ]]; then
      HOST_TAG="darwin-arm64"
    else
      HOST_TAG="darwin-x86_64"
    fi
    ;;
  *)
    echo "Unsupported host OS: ${HOST_OS}. Run from Linux, macOS, or WSL2." >&2
    exit 1
    ;;
esac

TOOLCHAIN="${ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/${HOST_TAG}"
CXX="${TOOLCHAIN}/bin/aarch64-linux-android${API_LEVEL}-clang++"
STRIP="${TOOLCHAIN}/bin/llvm-strip"
OBJDUMP="${TOOLCHAIN}/bin/llvm-objdump"

if [[ ! -x "${CXX}" ]]; then
  echo "Error: NDK compiler not found at ${CXX}" >&2
  exit 1
fi

if [[ ! -d "${BUILD_ROOT}" ]]; then
  echo "Cloning Stockfish (${STOCKFISH_TAG}) into ${BUILD_ROOT}..."
  git clone --depth 1 --branch "${STOCKFISH_TAG}" https://github.com/official-stockfish/Stockfish.git "${BUILD_ROOT}"
fi

SRC_DIR="${BUILD_ROOT}/src"
if [[ ! -d "${SRC_DIR}" ]]; then
  echo "Error: ${SRC_DIR} not found." >&2
  exit 1
fi

echo "Downloading Stockfish NNUE networks (if needed)..."
make -C "${SRC_DIR}" net || true

echo "Building Stockfish (${ARCH}) for Android arm64-v8a (API ${API_LEVEL}, 16 KB page aligned)..."
make -C "${SRC_DIR}" clean
make -C "${SRC_DIR}" -j"$(nproc 2>/dev/null || sysctl -n hw.ncpu 2>/dev/null || echo 4)" \
  build \
  ARCH="${ARCH}" \
  COMP=clang \
  CXX="${CXX}" \
  CXXFLAGS="-O3 -DNDEBUG -fPIE -fPIC" \
  LDFLAGS="-fPIE -pie -static-libstdc++ -Wl,-z,max-page-size=16384"

mkdir -p "${OUT_DIR}"
cp "${SRC_DIR}/stockfish" "${OUT_BIN}"
chmod 755 "${OUT_BIN}"

if [[ -x "${STRIP}" ]]; then
  "${STRIP}" "${OUT_BIN}"
fi

echo "Packaged: ${OUT_BIN}"
ls -lh "${OUT_BIN}"

if [[ -x "${OBJDUMP}" ]]; then
  echo "Checking ELF LOAD segment alignment (must be 2**14 [16 KB] or 2**16 [64 KB]):"
  "${OBJDUMP}" -p "${OUT_BIN}" | grep -E "LOAD|align" || true
fi

echo "Done. Ensure you comply with GPLv3 when distributing (see android/NOTICE_GPLv3.txt)."
