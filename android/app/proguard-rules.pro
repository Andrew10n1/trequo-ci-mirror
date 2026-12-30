# Trequo release rules (audit C-06: minify/shrink now on for release).
# Keep line numbers for crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
# WebView JS bridge (StudyVideoActivity): keep the annotated methods.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
# ONNX Runtime JNI (dormant detector): its own consumer rules cover most of
# this; keep the Java API surface explicit so R8 cannot strip entry points.
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**
# MissionScheduler.CLASS_PROBE resolves surfaces by name (R-04): keep the
# probed class names or R8 renaming makes missions silently vanish.
-keep class com.pitchcraft.coach.MatchLabSequences
-keep class com.pitchcraft.coach.FreezeFrameShot
-keep class com.pitchcraft.coach.SetPieceAnalysis
-keep class com.pitchcraft.coach.OppositionReport
-keep class com.pitchcraft.coach.GuidedMatchMission
-keep class com.pitchcraft.coach.MasterclassCatalog
-keep class com.pitchcraft.coach.ProTagging
-keep class com.pitchcraft.coach.GuidedMatchAnalysis
# MockUi resolves mock_* drawables by name: res/raw/keep.xml holds them
# against shrinkResources.
# WorkManager workers are instantiated by name from the manifest/DB.
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
