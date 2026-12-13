# Keep yt-dlp wrapper + Jackson models if you enable minification
-keep class com.yausername.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**
