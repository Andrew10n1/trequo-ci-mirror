#!/usr/bin/env bash
# Lesson visual lane G+F+D+E — compile pure Java, run tests, compile Android Views.
# Usage: ./run-tests.sh   (JDK17 via JAVA_HOME or workspace .tools; ANDROID_JAR optional)
set -euo pipefail
cd "$(dirname "$0")"
if [ -n "${JAVA_HOME:-}" ]; then JAVAC="$JAVA_HOME/bin/javac"; JAVA="$JAVA_HOME/bin/java";
elif [ -x "$HOME/workspace/.tools/jdk-17.0.21.1+2/bin/javac" ]; then
  JAVAC="$HOME/workspace/.tools/jdk-17.0.21.1+2/bin/javac"; JAVA="$HOME/workspace/.tools/jdk-17.0.21.1+2/bin/java";
else JAVAC=javac; JAVA=java; fi
"$JAVA" -version 2>&1 | head -1
OUT="$(mktemp -d)"; trap 'rm -rf "$OUT"' EXIT
PKG=src/main/java/com/pitchcraft/coach/lessonvisual
TPKG=src/test/java/com/pitchcraft/coach/lessonvisual
# 1) Pure models + tests (no Android on classpath — proves purity)
"$JAVAC" -encoding UTF-8 -d "$OUT" "$PKG/UiUxSpec.java" "$PKG/PitchModel.java" \
  "$PKG/TacticalBoardModel.java" "$PKG/LessonScreenModel.java" \
  "$TPKG/UiUxSpecTest.java" "$TPKG/PitchModelTest.java" \
  "$TPKG/TacticalBoardModelTest.java" "$TPKG/LessonScreenModelTest.java"
for T in UiUxSpecTest PitchModelTest TacticalBoardModelTest LessonScreenModelTest; do
  "$JAVA" -cp "$OUT" "com.pitchcraft.coach.lessonvisual.$T"
done
# 2) Forbidden tech gate: no Compose/XML/Fragment/WebView in lane sources
if grep -RInE '^import .*(compose|webkit|Fragment)|new WebView|R\.layout' src/main/java; then
  echo "FAIL forbidden tech found"; exit 1; else echo "forbidden-tech gate: clean"; fi
# 3) Android Views compile against android.jar when available (syntax/API proof only)
ANDROID_JAR="${ANDROID_JAR:-$HOME/workspace/trequo-transform-matchday/verify/android-34/android.jar}"
if [ -f "$ANDROID_JAR" ]; then
  "$JAVAC" -encoding UTF-8 -cp "$ANDROID_JAR" -d "$OUT" "$PKG"/*.java
  echo "android Views compile: OK ($ANDROID_JAR)"
else
  echo "android Views compile: SKIPPED (no android.jar; set ANDROID_JAR)"
fi
echo "ALL GREEN"
