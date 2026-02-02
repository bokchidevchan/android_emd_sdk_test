# SDK module ProGuard rules

# Keep public API
-keep class io.github.bokchidevchan.edm.sdk.EDMClient { *; }
-keep class io.github.bokchidevchan.edm.sdk.EDMClient$* { *; }

# Keep connection classes
-keep class io.github.bokchidevchan.edm.sdk.connection.** { *; }

# Keep Flow classes
-keep class io.github.bokchidevchan.edm.sdk.flow.** { *; }
