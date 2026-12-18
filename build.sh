#!/usr/bin/env bash
# 离线构建脚本：不依赖 Android Studio / Gradle，只需要 JDK + aapt + zipalign + apksigner。
# 用法：  ./build.sh
# 产物：  dist/wx-antirevoke-${VER:-v1.0}.apk
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
SRC="$HERE/app/src/main"
OUT="$HERE/dist"
WORK="$HERE/build"
APK_NAME="wx-antirevoke-${VER:-v1.0}.apk"
LIBS="$HERE/app/libs/xposed-api-82.jar"

R8_JAR="${R8_JAR:-/root/build-deli/libs/r8.jar}"

say() { printf '\n=== %s ===\n' "$*"; }

# ---------- 1. 环境检查 ----------
say "检查工具链"
for t in javac keytool aapt zipalign apksigner; do
    command -v "$t" >/dev/null 2>&1 || { echo "缺少命令: $t"; exit 1; }
done
[ -f "$LIBS" ] || { echo "缺少 Xposed API：$LIBS"; exit 1; }

# 编译用 android.jar（需要 API 26+ 的 NotificationChannel 等符号）
ANDROID_JAR="${ANDROID_JAR:-}"
if [ -z "$ANDROID_JAR" ]; then
    for c in \
        /root/work/tools/plat/android-35/android.jar \
        /usr/lib/android-sdk/platforms/android-34/android.jar \
        /usr/lib/android-sdk/platforms/android-23/android.jar \
        "${ANDROID_HOME:-/nonexistent}/platforms/android-34/android.jar"; do
        if [ -f "$c" ]; then ANDROID_JAR="$c"; break; fi
    done
fi
[ -n "$ANDROID_JAR" ] && [ -f "$ANDROID_JAR" ] || {
    echo "找不到 android.jar，请设置 ANDROID_JAR=/path/to/android.jar"; exit 1; }
echo "编译用 android.jar = $ANDROID_JAR"

# aapt 用的资源框架：旧版 aapt 无法解析过高版本的 framework 资源，
# 单独选一个兼容的 android.jar 传给 aapt -I（不影响编译与 dex）。
AAPT_JAR="${AAPT_JAR:-}"
if [ -z "$AAPT_JAR" ]; then
    for c in \
        /root/work/tools/plat30/android-11/android.jar \
        /usr/lib/android-sdk/platforms/android-34/android.jar \
        /usr/lib/android-sdk/platforms/android-23/android.jar \
        /root/work/tools/plat/android-35/android.jar \
        "$ANDROID_JAR"; do
        if [ -f "$c" ]; then AAPT_JAR="$c"; break; fi
    done
fi
[ -n "$AAPT_JAR" ] && [ -f "$AAPT_JAR" ] || AAPT_JAR="$ANDROID_JAR"
echo "aapt 资源框架 = $AAPT_JAR"

if [ ! -f "$R8_JAR" ]; then
    echo "下载 d8/r8 ..."
    mkdir -p "$(dirname "$R8_JAR")"
    curl -fL --retry 3 -o "$R8_JAR" \
        "https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.13.25/r8-8.13.25.jar"
fi

# ---------- 2. 资源与清单（同时生成 R.java） ----------
say "打包资源与清单"
rm -rf "$WORK"
mkdir -p "$WORK/classes" "$WORK/dex" "$WORK/r" "$OUT"

aapt package -f \
    -M "$SRC/AndroidManifest.xml" \
    -S "$SRC/res" \
    -A "$SRC/assets" \
    -I "$AAPT_JAR" \
    -J "$WORK/r" \
    -F "$WORK/unsigned.apk"

# ---------- 3. 编译 Java ----------
say "编译 Java"
find "$SRC/java" -name '*.java' > "$WORK/sources.txt"
echo "$WORK/r/R.java" >> "$WORK/sources.txt"
javac -encoding UTF-8 --release 8 -nowarn \
    -sourcepath "$SRC/java:$WORK/r" \
    -classpath "$LIBS:$ANDROID_JAR" \
    -d "$WORK/classes" \
    @"$WORK/sources.txt"

# ---------- 4. 打包 classes.dex ----------
say "生成 dex"
( cd "$WORK/classes" && jar cf "$WORK/classes.jar" . )
java -cp "$R8_JAR" com.android.tools.r8.D8 \
    --release --min-api 26 --lib "$ANDROID_JAR" \
    --output "$WORK/dex" "$WORK/classes.jar"

cp "$WORK/dex/classes.dex" "$WORK/classes.dex"
( cd "$WORK" && aapt add -f unsigned.apk classes.dex >/dev/null )

# ---------- 5. 对齐 + 签名 ----------
say "对齐与签名"
zipalign -f 4 "$WORK/unsigned.apk" "$WORK/aligned.apk"

KS="$HERE/tools/debug.keystore"
if [ ! -f "$KS" ]; then
    mkdir -p "$(dirname "$KS")"
    keytool -genkeypair -v -keystore "$KS" -alias androiddebugkey \
        -storepass android -keypass android \
        -keyalg RSA -keysize 2048 -validity 10950 \
        -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi

apksigner sign \
    --ks "$KS" --ks-key-alias androiddebugkey \
    --ks-pass pass:android --key-pass pass:android \
    --out "$OUT/$APK_NAME" "$WORK/aligned.apk"

apksigner verify --print-certs "$OUT/$APK_NAME" | head -5

say "完成"
ls -lh "$OUT/$APK_NAME"
echo "安装：adb install -r \"$OUT/$APK_NAME\"（或直接把 APK 传到手机上安装）"
