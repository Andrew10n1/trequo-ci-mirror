# JVM parity check (Nov 25 2026, Instinct)

Throwaway tooling, not shipped in the app. Compiles the pure-Java engines (DecisionEngine, MatchReviewEngine) against a tiny
org.json look-alike and checks them against fixtures generated from the web engines.

    node tools/export-decision-scenarios.js
    node tools/jvm-check/make-fixtures.js /tmp/fixtures.json
    javac -encoding UTF-8 -d /tmp/jc tools/jvm-check/org/json/*.java tools/jvm-check/com/pitchcraft/coach/ParityCheck.java \
      android/app/src/main/java/com/pitchcraft/coach/{KeyValueStore,DecisionEngine,MatchReviewEngine}.java
    java -cp /tmp/jc com.pitchcraft.coach.ParityCheck android/app/src/main/assets /tmp/fixtures.json

This does NOT compile the Android screens or MainActivity. Those need the Android SDK (Gradle assembleDebug).
