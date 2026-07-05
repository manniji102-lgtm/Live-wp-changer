package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BatteryState
import com.example.data.MediaRepository
import com.example.data.NotificationSound
import com.example.data.WallpaperVideo
import com.example.data.StorageStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MediaRepository(application)

    // Battery monitoring
    private val _batteryState = MutableStateFlow(BatteryState())
    val batteryState: StateFlow<BatteryState> = _batteryState.asStateFlow()

    // Storage monitoring
    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)

            val pct = if (level != -1 && scale != -1) {
                (level.toFloat() / scale.toFloat() * 100).toInt()
            } else {
                100
            }

            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL

            _batteryState.value = _batteryState.value.copy(
                percentage = pct,
                isCharging = charging
            )
        }
    }

    init {
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        application.registerReceiver(batteryReceiver, filter)
        refreshStorageStats()
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            val stats = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                repository.getAppStorageStats()
            }
            _storageStats.value = stats
        }
    }

    fun compressApp(onComplete: (Long) -> Unit) {
        if (_storageStats.value.isCompressing) return
        _storageStats.value = _storageStats.value.copy(isCompressing = true)
        viewModelScope.launch {
            val savedBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                repository.compressAndVacuumApp()
            }
            val stats = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                repository.getAppStorageStats()
            }
            _storageStats.value = stats.copy(isCompressing = false)
            onComplete(savedBytes)
        }
    }

    fun updateWallpaperServiceActive(isActive: Boolean) {
        if (_batteryState.value.isWallpaperServiceActive != isActive) {
            _batteryState.value = _batteryState.value.copy(
                isWallpaperServiceActive = isActive
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            getApplication<Application>().unregisterReceiver(batteryReceiver)
        } catch (e: Exception) {
            Log.e("MainViewModel", "Failed to unregister battery receiver", e)
        }
    }

    val wallpapers: StateFlow<List<WallpaperVideo>> = repository.allWallpapers
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val sounds: StateFlow<List<NotificationSound>> = repository.allSounds
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun addWallpaper(uri: Uri) {
        viewModelScope.launch {
            try {
                // Query file name
                val displayName = getFileNameFromUri(uri) ?: "Video Wallpaper"
                repository.addWallpaper(uri, displayName)
            } catch (e: Exception) {
                Log.e("MainViewModel", "Failed to add wallpaper", e)
            }
        }
    }

    fun toggleWallpaperActive(id: Int, isActive: Boolean) {
        viewModelScope.launch {
            repository.toggleWallpaperActive(id, isActive)
        }
    }

    fun deleteWallpaper(id: Int) {
        viewModelScope.launch {
            repository.deleteWallpaper(id)
        }
    }

    fun addSound(uri: Uri) {
        viewModelScope.launch {
            try {
                // Query file name
                val displayName = getFileNameFromUri(uri) ?: "Notification Sound"
                repository.addSound(uri, displayName)
            } catch (e: Exception) {
                Log.e("MainViewModel", "Failed to add sound", e)
            }
        }
    }

    fun toggleSoundActive(id: Int, isActive: Boolean) {
        viewModelScope.launch {
            repository.toggleSoundActive(id, isActive)
        }
    }

    fun deleteSound(id: Int) {
        viewModelScope.launch {
            repository.deleteSound(id)
        }
    }

    private fun getFileNameFromUri(uri: Uri): String? {
        var name: String? = null
        val context = getApplication<Application>().applicationContext
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index != -1) {
                    name = cursor.getString(index)
                }
            }
        }
        return name
    }
}
