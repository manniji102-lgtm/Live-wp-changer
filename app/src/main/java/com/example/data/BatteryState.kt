package com.example.data

data class BatteryState(
    val percentage: Int = 100,
    val isCharging: Boolean = false,
    val isWallpaperServiceActive: Boolean = false
) {
    // Estimations of remaining uptime:
    // Standard phone battery mixed-use discharge is estimated around 18 hours at 100%.
    // When using the active video wallpaper, power consumption increases, dropping mixed-use to ~14 hours.
    // Active Screen-On continuous rendering drops from ~8 hours to ~6 hours when video wallpaper is running.
    
    val mixedUptimeHours: Int
        get() = if (isWallpaperServiceActive) {
            (14 * percentage) / 100
        } else {
            (18 * percentage) / 100
        }

    val mixedUptimeMinutes: Int
        get() = if (isWallpaperServiceActive) {
            ((14 * percentage * 60) / 100) % 60
        } else {
            ((18 * percentage * 60) / 100) % 60
        }

    val activeUptimeHours: Int
        get() = if (isWallpaperServiceActive) {
            (6 * percentage) / 100
        } else {
            (8 * percentage) / 100
        }

    val activeUptimeMinutes: Int
        get() = if (isWallpaperServiceActive) {
            ((6 * percentage * 60) / 100) % 60
        } else {
            ((8 * percentage * 60) / 100) % 60
        }
}
