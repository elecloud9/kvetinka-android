# Copyright (c) 2026 elecloud9. Licensed under the PolyForm Noncommercial License 1.0.0 - see LICENSE.
# R8 rules for release builds made with KVETINKA_MINIFY=true. Libraries (Room, ML Kit, Compose,
# coroutines) ship their own rules; these cover what Kvetinka itself needs.

# Readable crash reports: keep file names and line numbers, but rename the source file attribute.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room entities and DAOs are found by generated code; keep their fields and names stable.
-keep class app.kvetinka.data.** { *; }

# Activities, receivers and the application are named in the manifest (R8 keeps these anyway).
-keep class app.kvetinka.KvetinkaApplication
-keep class * extends android.content.BroadcastReceiver

# Enums read back with valueOf() from saved settings.
-keepclassmembers enum app.kvetinka.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# jsoup has optional references to classes that are not on Android.
-dontwarn org.jsoup.**
-dontwarn com.google.re2j.**
