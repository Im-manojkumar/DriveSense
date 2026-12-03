# MediaPipe Tasks (face landmarker) uses reflection and JNI.
-keep class com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**
-dontwarn com.google.protobuf.**

# Annotation-only classes that MediaPipe and its dependencies reference but do not ship.
-dontwarn com.google.auto.value.**
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**

# Room, CameraX, DataStore and Compose ship their own consumer rules.
