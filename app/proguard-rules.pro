# PA-App ProGuard / R8 rules
-keepclassmembers class * extends androidx.room.RoomDatabase {
    void clearAllTables();
}

# Preserve MapLibre native JNI callbacks if referenced dynamically
-dontwarn org.maplibre.android.**

# Preserve ML Kit Vision / Face Detection runtime registrations
-dontwarn com.google.mlkit.**
-keep class com.google.mlkit.vision.face.** { *; }
-keep class com.google.android.gms.vision.** { *; }
