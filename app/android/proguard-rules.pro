# kotlin-logging (used by the Jellyfin SDK) can log through SLF4J, which the app does not ship: it logs through
# DirectLoggerFactory instead (data/jellyfin, useAndroidLog).
-dontwarn org.slf4j.**
