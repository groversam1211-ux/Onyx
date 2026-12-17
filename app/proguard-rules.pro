# Targeted R8 Full Mode ProGuard rules for Onyx

# Preserve readable stack trace line numbers for OnyxCrashLogger
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# NextLib Media3 Extension & FFmpeg Decoders (reflection lookup + native JNI bindings)
-keep class io.github.anilbeesetti.nextlib.** { *; }
-keep class androidx.media3.decoder.ffmpeg.** { *; }

# Native ASS/SSA renderer (libass / ass-media JNI & native callbacks)
-keep class io.github.peerless2012.ass.** { *; }

# Keep enum lookup methods for persisted settings enums in com.example.**
-keepclassmembers enum com.example.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public static kotlin.enums.EnumEntries getEntries();
}

# Keep XML-inflated Media3 PlayerView constructors (res/layout/onyx_player_view_texture.xml)
-keep class androidx.media3.ui.PlayerView {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

