# GPS Speed Logger release R8 rules.
#
# Room, MapLibre, and kotlinx.serialization all ship their own consumer
# proguard/R8 rules inside their AARs/JARs, which R8 merges in automatically.
# The rules below are the app-specific belt-and-suspenders on top of that:
# Room entities/DAOs are reflectively instantiated by generated code, and the
# kotlinx.serialization models below are (de)serialized to/from JSON for the
# cached session summary and CSV/GPX/GeoJSON/KML export.

# ---- Room -------------------------------------------------------------
# Entities and the generated *_Impl DAO/database classes are looked up
# reflectively; keep their shape (fields + no-arg-free constructors) intact.
-keep class com.example.gpsspeedlogger.data.LocationPoint { *; }
-keep class com.example.gpsspeedlogger.data.Session { *; }
-keep class com.example.gpsspeedlogger.data.Marker { *; }
-keep class com.example.gpsspeedlogger.data.MarkerType { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }

# ---- kotlinx.serialization ---------------------------------------------
# Keep generated $$serializer companions and Serializer lookups for every
# @Serializable model persisted in Session.summaryJson or used in export.
-keepattributes *Annotation*, InnerClasses
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <1>$<2> {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.example.gpsspeedlogger.domain.SessionAnalytics { *; }
-keepclasseswithmembers class com.example.gpsspeedlogger.domain.SpeedBracket { *; }
-keepclasseswithmembers class com.example.gpsspeedlogger.domain.SpeedBracketId { *; }
-keepclasseswithmembers class com.example.gpsspeedlogger.domain.ElevationSource { *; }

# ---- MapLibre ------------------------------------------------------------
# Native/JNI peers and offline-region callbacks are invoked reflectively
# from native code; the AAR's consumer rules cover most of this, this is
# extra insurance for the offline manager callback interfaces we implement.
-keep class org.maplibre.android.** { *; }
-keep interface org.maplibre.android.** { *; }
-dontwarn org.maplibre.android.**

# ---- Play Services Location ----------------------------------------------
-dontwarn com.google.android.gms.**
