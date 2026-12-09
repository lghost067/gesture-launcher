# MediaPipe uses native (C++) code + protobuf under the hood.
# R8 can't see those calls, so without these rules it strips classes and the app crashes in release.
-keep class com.google.mediapipe.** { *; }
-keep class com.google.protobuf.** { *; }

-dontwarn com.google.mediapipe.**
-dontwarn com.google.protobuf.**
-dontwarn com.google.auto.value.**
-dontwarn autovalue.shaded.**
-dontwarn javax.annotation.**
-dontwarn javax.lang.model.**

-keep class com.google.common.flogger.** { *; }
-dontwarn com.google.common.flogger.**
