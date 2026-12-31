# Keep youtubedl-android and bundled ffmpeg classes
-keep class com.yausername.youtubedl_android.** { *; }
-keep class com.yausername.ffmpeg.** { *; }
-keep class com.yausername.youtubedl_common.** { *; }

# Keep Jackson mapper models used by YoutubeDL.getInfo()
-keep class com.yausername.youtubedl_android.mapper.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
