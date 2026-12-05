#!/usr/bin/env bash
# 在 netcup 上用 Docker 构建 rayplayer 的 debug APK
# 用法: bash builder/build.sh [gradle 参数...]，默认 assembleDebug
# 产物: app/build/outputs/apk/debug/app-debug.apk
set -euo pipefail
cd "$(dirname "$0")/.."

# 同一时间只跑一个构建
exec 9>/tmp/rayplayer-build.lock
flock -n 9 || { echo "已有构建在运行"; exit 1; }

args=("$@")
[ ${#args[@]} -eq 0 ] && args=(assembleDebug)

# 镜像沿用 vr180-builder（JDK 21 + SDK 36/37 + NDK 28.2 + CMake 3.22.1）
# 同机有生产服务：限制 CPU 和内存
# gradle 缓存复用 bookreader-gradle 卷（同一套 Gradle/AGP/Kotlin/Compose 版本，磁盘只剩约 5%，不再另建一份）
# debug 签名密钥放宿主机目录 /root/code/rayplayer-keys（不放 docker 卷：卷被 prune 过一次，密钥丢了就无法覆盖安装）
docker run --rm --cpus 4 --memory 6g \
    -v "$PWD":/src \
    -v bookreader-gradle:/root/.gradle \
    -v /root/code/rayplayer-keys:/root/.android \
    -w /src \
    vr180-builder \
    bash ./gradlew --no-daemon --console=plain -Pkotlin.compiler.execution.strategy=in-process "${args[@]}"

ls -l app/build/outputs/apk/debug/
