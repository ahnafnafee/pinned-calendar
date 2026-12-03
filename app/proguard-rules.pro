# Billing's telemetry transport is excluded in build.gradle.kts; billing catches its absence.
-dontwarn com.google.android.datatransport.**
# Compile-time annotation referenced by play-review-ktx, not needed at runtime.
-dontwarn com.google.android.gms.common.annotation.NoNullnessRewrite
