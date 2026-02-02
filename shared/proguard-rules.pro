# Shared module ProGuard rules
# Keep AIDL generated classes
-keep class io.github.bokchidevchan.edm.shared.** { *; }

# Keep Parcelable implementations
-keepclassmembers class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}
