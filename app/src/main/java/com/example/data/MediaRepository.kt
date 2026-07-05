package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.flow.Flow

class MediaRepository(private val context: Context) {

    private val database = AppDatabase.getInstance(context)
    private val appDao = database.appDao()

    private val prefs = context.getSharedPreferences("media_prefs", Context.MODE_PRIVATE)

    val allWallpapers: Flow<List<WallpaperVideo>> = appDao.getAllWallpapersFlow()
    val allSounds: Flow<List<NotificationSound>> = appDao.getAllSoundsFlow()

    // Add a wallpaper
    suspend fun addWallpaper(uri: Uri, displayName: String) {
        val copiedUri = copyUriToInternalStorage(uri, "wallpapers", displayName) ?: uri
        val wallpaper = WallpaperVideo(
            uriString = copiedUri.toString(),
            displayName = displayName
        )
        appDao.insertWallpaper(wallpaper)
    }

    // Toggle wallpaper active status
    suspend fun toggleWallpaperActive(id: Int, isActive: Boolean) {
        appDao.updateWallpaperActiveStatus(id, isActive)
    }

    // Delete a wallpaper
    suspend fun deleteWallpaper(id: Int) {
        try {
            val wallpaper = appDao.getWallpaperById(id)
            if (wallpaper != null) {
                val uri = Uri.parse(wallpaper.uriString)
                if (uri.scheme == "file") {
                    uri.path?.let { path ->
                        val file = java.io.File(path)
                        if (file.exists()) {
                            file.delete()
                            Log.d("MediaRepository", "Deleted local wallpaper file: $path")
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("MediaRepository", "Failed to delete wallpaper file", e)
        }
        appDao.deleteWallpaperById(id)
    }

    // Add a sound
    suspend fun addSound(uri: Uri, displayName: String) {
        val copiedUri = copyUriToInternalStorage(uri, "sounds", displayName) ?: uri
        val sound = NotificationSound(
            uriString = copiedUri.toString(),
            displayName = displayName
        )
        appDao.insertSound(sound)
    }

    // Toggle sound active status
    suspend fun toggleSoundActive(id: Int, isActive: Boolean) {
        appDao.updateSoundActiveStatus(id, isActive)
    }

    // Delete a sound
    suspend fun deleteSound(id: Int) {
        try {
            val sound = appDao.getSoundById(id)
            if (sound != null) {
                val uri = Uri.parse(sound.uriString)
                if (uri.scheme == "file") {
                    uri.path?.let { path ->
                        val file = java.io.File(path)
                        if (file.exists()) {
                            file.delete()
                            Log.d("MediaRepository", "Deleted local sound file: $path")
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("MediaRepository", "Failed to delete sound file", e)
        }
        appDao.deleteSoundById(id)
    }

    // Get and cycle next active wallpaper Uri
    suspend fun getAndCycleNextWallpaperUri(): Uri? {
        val activeWallpapers = appDao.getActiveWallpapers()
        if (activeWallpapers.isEmpty()) {
            Log.d("MediaRepository", "No active wallpapers configured.")
            return null
        }

        val lastIndex = prefs.getInt(KEY_WALLPAPER_INDEX, -1)
        val nextIndex = if (activeWallpapers.size <= 1) {
            0
        } else {
            (lastIndex + 1) % activeWallpapers.size
        }

        prefs.edit().putInt(KEY_WALLPAPER_INDEX, nextIndex).apply()
        val nextWallpaper = activeWallpapers[nextIndex]
        Log.d("MediaRepository", "Cycling to wallpaper at index $nextIndex: ${nextWallpaper.displayName}")
        return Uri.parse(nextWallpaper.uriString)
    }

    // Get the current wallpaper Uri (without cycling, e.g. for initial setup)
    suspend fun getCurrentWallpaperUri(): Uri? {
        val activeWallpapers = appDao.getActiveWallpapers()
        if (activeWallpapers.isEmpty()) return null

        var currentIndex = prefs.getInt(KEY_WALLPAPER_INDEX, 0)
        if (currentIndex >= activeWallpapers.size || currentIndex < 0) {
            currentIndex = 0
            prefs.edit().putInt(KEY_WALLPAPER_INDEX, 0).apply()
        }
        return Uri.parse(activeWallpapers[currentIndex].uriString)
    }

    // Get and cycle next active sound Uri
    suspend fun getAndCycleNextSoundUri(): Uri? {
        val activeSounds = appDao.getActiveSounds()
        if (activeSounds.isEmpty()) {
            Log.d("MediaRepository", "No active notification sounds configured.")
            return null
        }

        val lastIndex = prefs.getInt(KEY_SOUND_INDEX, -1)
        val nextIndex = if (activeSounds.size <= 1) {
            0
        } else {
            (lastIndex + 1) % activeSounds.size
        }

        prefs.edit().putInt(KEY_SOUND_INDEX, nextIndex).apply()
        val nextSound = activeSounds[nextIndex]
        Log.d("MediaRepository", "Cycling to sound at index $nextIndex: ${nextSound.displayName}")
        return Uri.parse(nextSound.uriString)
    }

    companion object {
        private const val KEY_WALLPAPER_INDEX = "current_wallpaper_index"
        private const val KEY_SOUND_INDEX = "current_sound_index"
        private const val KEY_LAST_COMPRESSED = "last_compressed_time"
        private const val KEY_LAST_SAVED = "last_saved_bytes"
    }

    fun getAppStorageStats(): StorageStats {
        val dbFile = context.getDatabasePath("wallpaper_sound_database")
        var dbSize = 0L
        if (dbFile.exists()) {
            dbSize += dbFile.length()
            val parent = dbFile.parentFile
            if (parent != null && parent.isDirectory) {
                parent.listFiles()?.forEach { file ->
                    if (file.name.startsWith(dbFile.name)) {
                        dbSize += file.length()
                    }
                }
            }
        }

        val cacheSize = getDirectorySize(context.cacheDir) + (context.externalCacheDir?.let { getDirectorySize(it) } ?: 0L)
        val filesSize = getDirectorySize(context.filesDir)
        val totalSize = dbSize + cacheSize + filesSize

        val lastCompressed = prefs.getString(KEY_LAST_COMPRESSED, "Never") ?: "Never"
        val lastSaved = prefs.getLong(KEY_LAST_SAVED, 0L)

        return StorageStats(
            totalSize = totalSize,
            dbSize = dbSize,
            cacheSize = cacheSize,
            lastCompressed = lastCompressed,
            lastSavedAmount = lastSaved
        )
    }

    suspend fun compressAndVacuumApp(): Long {
        val initialStats = getAppStorageStats()
        
        // 1. Vacuum SQLite database
        try {
            database.openHelper.writableDatabase.execSQL("VACUUM")
        } catch (e: Exception) {
            Log.e("MediaRepository", "Failed to run VACUUM", e)
        }

        // 2. Clear cache directories
        try {
            clearDirectoryContents(context.cacheDir)
            context.externalCacheDir?.let { clearDirectoryContents(it) }
        } catch (e: Exception) {
            Log.e("MediaRepository", "Failed to clear cache", e)
        }

        // 3. GC trigger
        System.gc()

        // 4. Update preference tracking
        val finalStats = getAppStorageStats()
        val savedBytes = (initialStats.totalSize - finalStats.totalSize).coerceAtLeast(0L)
        
        val now = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
        prefs.edit()
            .putString(KEY_LAST_COMPRESSED, now)
            .putLong(KEY_LAST_SAVED, savedBytes)
            .apply()

        return savedBytes
    }

    private fun getDirectorySize(dir: java.io.File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        var size = 0L
        val files = dir.listFiles() ?: return 0L
        for (file in files) {
            size += if (file.isDirectory) {
                getDirectorySize(file)
            } else {
                file.length()
            }
        }
        return size
    }

    private fun clearDirectoryContents(dir: java.io.File?): Boolean {
        if (dir == null || !dir.exists()) return false
        if (dir.isDirectory) {
            val children = dir.listFiles() ?: return true
            for (child in children) {
                if (child.isDirectory) {
                    clearDirectoryContents(child)
                }
                child.delete()
            }
        }
        return true
    }

    private suspend fun copyUriToInternalStorage(uri: Uri, folderName: String, fileName: String): Uri? {
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val dir = java.io.File(context.filesDir, folderName)
                if (!dir.exists()) {
                    dir.mkdirs()
                }
                
                // Create a unique file name to avoid collisions
                val extension = getFileExtension(uri) ?: "bin"
                val sanitizedName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val uniqueFileName = "${System.currentTimeMillis()}_$sanitizedName"
                val destFile = java.io.File(dir, uniqueFileName)
                
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    java.io.FileOutputStream(destFile).use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }
                Uri.fromFile(destFile)
            } catch (e: Exception) {
                Log.e("MediaRepository", "Failed to copy URI to internal storage", e)
                null
            }
        }
    }

    private fun getFileExtension(uri: Uri): String? {
        return context.contentResolver.getType(uri)?.let { mimeType ->
            android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
        } ?: run {
            val path = uri.path
            if (path != null) {
                val lastDot = path.lastIndexOf('.')
                if (lastDot != -1 && lastDot < path.length - 1) {
                    path.substring(lastDot + 1)
                } else null
            } else null
        }
    }
}

data class StorageStats(
    val totalSize: Long = 0L,
    val dbSize: Long = 0L,
    val cacheSize: Long = 0L,
    val lastCompressed: String = "Never",
    val lastSavedAmount: Long = 0L,
    val isCompressing: Boolean = false
)

