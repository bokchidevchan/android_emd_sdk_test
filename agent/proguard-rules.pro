# Agent module ProGuard rules

# Keep Device Admin Receiver
-keep class io.github.bokchidevchan.edm.agent.receiver.** { *; }

# Keep Service
-keep class io.github.bokchidevchan.edm.agent.service.** { *; }

# Keep Hilt generated classes
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.internal.managers.ComponentSupplier { *; }

# Keep Retrofit
-keepattributes Signature
-keepattributes *Annotation*
-keep class retrofit2.** { *; }
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}

# Keep MQTT
-keep class org.eclipse.paho.** { *; }

# Keep Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
