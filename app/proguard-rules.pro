# MotoFuel ProGuard / R8 Rules

# Keep widgets, receivers, activities & FileProvider referenced from manifest/XML
-keep public class com.motofuel.tracker.widget.** { *; }
-keep public class com.motofuel.tracker.notifications.** { *; }
-keep public class com.motofuel.tracker.QuickLogActivity { *; }
-keep public class com.motofuel.tracker.QuickOdoActivity { *; }
-keep public class com.motofuel.tracker.MainActivity { *; }

# Keep model classes & enums for safety
-keep class com.motofuel.tracker.model.** { *; }

# OSMDroid
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**

# ML Kit Text Recognition
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# AndroidX Biometric
-keep class androidx.biometric.** { *; }

# Silence harmless optional annotations warnings during R8
-dontwarn org.slf4j.**
-dontwarn javax.annotation.**
-dontwarn kotlin.Metadata
