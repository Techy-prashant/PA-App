# PA-App ProGuard / R8 rules
-keepclassmembers class * extends androidx.room.RoomDatabase {
    void clearAllTables();
}

# Preserve MapLibre native JNI callbacks if referenced dynamically
-dontwarn org.maplibre.android.**
