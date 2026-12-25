# kotlin-logging (used by the Jellyfin SDK) can log through SLF4J, which the app does not ship: it logs through
# DirectLoggerFactory instead (data/jellyfin, useAndroidLog).
-dontwarn org.slf4j.**

# The release build writes no debug or verbose line to the system log: R8 removes these calls. The
# project's own lines are all written by `log` of module core, which calls Log.d.
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
