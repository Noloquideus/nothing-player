-keep class com.nothing.** { *; }
-dontwarn com.nothing.**

# youtubedl-android unpacks Python/yt-dlp assets through Apache Commons
# Compress and discovers compressor implementations reflectively.  R8's
# class merging/renaming breaks that discovery in the release APK.
-keep class org.apache.commons.compress.** { *; }
-keep interface org.apache.commons.compress.** { *; }
-keep enum org.apache.commons.compress.** { *; }
-keepnames class org.apache.commons.compress.**
-dontwarn org.tukaani.xz.**

# Rust JNI uses class and method names to resolve symbols in the release APK.
-keep class dev.noloquideus.nothingplayer.equalizer.SotfRustNative { *; }
-keep class dev.noloquideus.nothingplayer.equalizer.AutoEqRustNative { *; }
