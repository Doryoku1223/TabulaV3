#!/usr/bin/env bash
# 两清每轮机器门禁：全量单测 + 打包 + XML 聚合 + aapt2 包内版本核对。
# 用法：bash .workbuddy/skills/liangqing-dev/gate.sh [--fast]
# 只输出机器能判的事实；人工清单在末尾打印。不读任何凭据文件。
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
cd "$ROOT" || { echo "GATE: FAIL (项目根目录不存在: $ROOT)"; exit 1; }

SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-C:/Users/Xingcong/AppData/Local/Android/Sdk}}"
AAPT2="$SDK/build-tools/36.0.0/aapt2.exe"

if [ "${1:-}" = "--fast" ]; then
  TASKS=":app:testDebugUnitTest"
else
  # r545：detekt 从「手动 CLI」并入机器门禁（Gradle 任务 + baseline，只拦新增）。
  TASKS=":app:testDebugUnitTest :app:assembleDebug :app:detekt"
fi

echo "GATE: 跑 $TASKS --rerun-tasks ..."
LOG="$(mktemp)"
cmd //c ".\\gradlew.bat $TASKS --rerun-tasks --console=plain" 2>&1 | tee "$LOG"
BUILD_OK="$(grep -c 'BUILD SUCCESSFUL' "$LOG" || true)"

STATS=""
for PYBIN in python python3 "C:/Users/Xingcong/AppData/Local/Programs/Python/Python312/python.exe"; do
  STATS="$("$PYBIN" - <<'PY'
import glob, xml.etree.ElementTree as ET
t = f = e = s = 0
for p in glob.glob('app/build/test-results/testDebugUnitTest/*.xml'):
    r = ET.parse(p).getroot()
    t += int(r.get('tests', 0)); f += int(r.get('failures', 0))
    e += int(r.get('errors', 0)); s += int(r.get('skipped', 0))
print('%d/%d/%d/%d' % (t, f, e, s))
PY
)" 2>/dev/null || STATS=""
  case "$STATS" in
    */*) break ;;
  esac
done

SRC_VER="$(grep -oE 'versionCode = [0-9]+|versionName = "[^"]+"' app/build.gradle.kts | tr '\n' ' ')"
APK="app/build/outputs/apk/debug/app-debug.apk"
if [ -x "$AAPT2" ] && [ -f "$APK" ]; then
  APK_VER="$("$AAPT2" dump badging "$APK" 2>/dev/null | grep -oE "versionCode='[0-9]*' versionName='[^']*'" | head -1)"
else
  APK_VER="(aapt2 或 APK 不可用)"
fi

TESTS="${STATS%%/*}"
FAILS="$(echo "$STATS" | cut -d/ -f2)"
ERRORS="$(echo "$STATS" | cut -d/ -f3)"

if [ "$BUILD_OK" -ge 1 ] && [ "$TESTS" != "0" ] && [ "$FAILS" = "0" ] && [ "$ERRORS" = "0" ]; then
  echo "GATE: PASS | tests=$STATS (tests/failures/errors/skipped) | apk=$APK_VER | src=$SRC_VER"
else
  echo "GATE: FAIL | build_ok=$BUILD_OK stats=$STATS"
  rm -f "$LOG"
  exit 1
fi
rm -f "$LOG"

cat <<'EOF'
人工清单（脚本不做）：① 抬 versionCode/versionName ② spec 追加一条 ③ HANDOFF §4/§8 同步
④ 全量 APK 复制到根目录（旧包不删）⑤ 全量 dex dexdump 查 DeckScreen 寄存器 <250
⑥ 浅色+深色各截图 ⑦ git commit（别带临时脚本/截图）
EOF
