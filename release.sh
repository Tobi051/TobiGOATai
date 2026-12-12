#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

GRADLE_FILE=$(ls app/build.gradle.kts 2>/dev/null || echo app/build.gradle)
CUR=$(grep -oE 'versionName[[:space:]]*=?[[:space:]]*"[^"]+"' "$GRADLE_FILE" | grep -oE '[0-9]+\.[0-9]+' | head -1)
NEW="${CUR%.*}.$(( ${CUR#*.} + 1 ))"
echo "Version: $CUR -> $NEW"

python3 - "$GRADLE_FILE" "$NEW" <<'PY'
import re,sys
p,new=sys.argv[1],sys.argv[2]
s=open(p,encoding='utf-8').read()
s=re.sub(r'(versionCode\s*=?\s*)(\d+)', lambda m:m.group(1)+str(int(m.group(2))+1), s, count=1)
s=re.sub(r'(versionName\s*=?\s*)"[^"]*"', lambda m:m.group(1)+'"%s"'%new, s, count=1)
open(p,'w',encoding='utf-8').write(s)
PY

./gradlew assembleDebug
APK=app/build/outputs/apk/debug/TobE-debug.apk
[ -f "$APK" ] || APK=$(ls app/build/outputs/apk/debug/*.apk | head -1)
cp "$APK" /sdcard/Download/TobE-debug.apk || true

git add -A
git commit -m "Release v$NEW" || echo "nichts zu committen"
git push
git tag "v$NEW" 2>/dev/null || true
git push origin "v$NEW"
gh release create "v$NEW" "$APK" --title "TobE v$NEW" --notes "Update v$NEW"

echo "Fertig: v$NEW ist auf GitHub und in der App verfügbar"
