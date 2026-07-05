package com.example.ui

import android.app.WallpaperInfo
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.NotificationSound
import com.example.data.WallpaperVideo
import com.example.data.BatteryState
import com.example.service.NotificationSoundService
import com.example.service.VideoWallpaperService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val wallpapers by viewModel.wallpapers.collectAsStateWithLifecycle()
    val sounds by viewModel.sounds.collectAsStateWithLifecycle()
    val batteryState by viewModel.batteryState.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(0) } // 0 = Wallpapers, 1 = Sounds, 2 = System Status

    // Dynamic Permission Statuses
    var isWallpaperActive by remember { mutableStateOf(false) }
    var isNotificationAccessGranted by remember { mutableStateOf(false) }
    var isWriteSettingsGranted by remember { mutableStateOf(false) }

    // Periodic check for permission statuses
    LaunchedEffect(Unit) {
        while (true) {
            isWallpaperActive = checkWallpaperServiceActive(context)
            isNotificationAccessGranted = checkNotificationAccessGranted(context)
            isWriteSettingsGranted = checkWriteSettingsGranted(context)
            viewModel.updateWallpaperServiceActive(isWallpaperActive)
            kotlinx.coroutines.delay(2000)
        }
    }

    // SAF Document Pickers
    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) {
                Log.e("MainScreen", "Failed to persist URI permission", e)
            }
            viewModel.addWallpaper(it)
        }
    }

    val soundPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) {
                Log.e("MainScreen", "Failed to persist URI permission", e)
            }
            viewModel.addSound(it)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xFFD0BCFF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    tint = Color(0xFF381E72),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Vibe Engine",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color(0xFFE6E1E5)
                            )
                        }

                        // Optimized badge
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF49454F))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF4ADE80)) // green-400
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "OPTIMIZED",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE6E1E5),
                                fontSize = 10.sp
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1C1B1F)
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF2B2930),
                tonalElevation = 0.dp
            ) {
                NavigationBarItem(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    icon = { Icon(if (activeTab == 0) Icons.Filled.VideoLibrary else Icons.Outlined.VideoLibrary, contentDescription = "Wallpapers") },
                    label = { Text("Wallpapers") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFFD0BCFF),
                        selectedTextColor = Color(0xFFD0BCFF),
                        unselectedIconColor = Color(0xFFC9C5D0),
                        unselectedTextColor = Color(0xFFC9C5D0),
                        indicatorColor = Color(0xFF4A4458)
                    )
                )
                NavigationBarItem(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    icon = { Icon(if (activeTab == 1) Icons.Filled.Audiotrack else Icons.Outlined.Audiotrack, contentDescription = "Sounds") },
                    label = { Text("Sounds") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFFD0BCFF),
                        selectedTextColor = Color(0xFFD0BCFF),
                        unselectedIconColor = Color(0xFFC9C5D0),
                        unselectedTextColor = Color(0xFFC9C5D0),
                        indicatorColor = Color(0xFF4A4458)
                    )
                )
                NavigationBarItem(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    icon = { Icon(if (activeTab == 2) Icons.Filled.Settings else Icons.Outlined.Settings, contentDescription = "Engine") },
                    label = { Text("Engine") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFFD0BCFF),
                        selectedTextColor = Color(0xFFD0BCFF),
                        unselectedIconColor = Color(0xFFC9C5D0),
                        unselectedTextColor = Color(0xFFC9C5D0),
                        indicatorColor = Color(0xFF4A4458)
                    )
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFF1C1B1F))
        ) {
            when (activeTab) {
                0 -> WallpaperTabContent(
                    wallpapers = wallpapers,
                    isActiveService = isWallpaperActive,
                    batteryState = batteryState,
                    onAddClick = {
                        if (wallpapers.size < 8) {
                            wallpaperPickerLauncher.launch(arrayOf("video/*"))
                        }
                    },
                    onToggleActive = { id, active -> viewModel.toggleWallpaperActive(id, active) },
                    onDelete = { id -> viewModel.deleteWallpaper(id) },
                    onSetupWallpaperClick = { triggerWallpaperSetup(context) }
                )
                1 -> SoundTabContent(
                    sounds = sounds,
                    isListenerGranted = isNotificationAccessGranted,
                    isWriteGranted = isWriteSettingsGranted,
                    onAddClick = {
                        if (sounds.size < 6) {
                            soundPickerLauncher.launch(arrayOf("audio/*"))
                        }
                    },
                    onToggleActive = { id, active -> viewModel.toggleSoundActive(id, active) },
                    onDelete = { id -> viewModel.deleteSound(id) },
                    onGrantListenerClick = { triggerNotificationAccessSetup(context) },
                    onGrantWriteClick = { triggerWriteSettingsSetup(context) }
                )
                2 -> EngineSettingsContent(
                    isWallpaperActive = isWallpaperActive,
                    isNotificationAccessGranted = isNotificationAccessGranted,
                    isWriteSettingsGranted = isWriteSettingsGranted,
                    wallpaperCount = wallpapers.filter { it.isActive }.size,
                    soundCount = sounds.filter { it.isActive }.size,
                    batteryState = batteryState,
                    storageStats = storageStats,
                    onCompressClick = { onComplete ->
                        viewModel.compressApp(onComplete)
                    },
                    onSetupWallpaperClick = { triggerWallpaperSetup(context) },
                    onGrantListenerClick = { triggerNotificationAccessSetup(context) },
                    onGrantWriteClick = { triggerWriteSettingsSetup(context) }
                )
            }
        }
    }
}

@Composable
fun WallpaperTabContent(
    wallpapers: List<WallpaperVideo>,
    isActiveService: Boolean,
    batteryState: BatteryState,
    onAddClick: () -> Unit,
    onToggleActive: (Int, Boolean) -> Unit,
    onDelete: (Int) -> Unit,
    onSetupWallpaperClick: () -> Unit
) {
    val activeCount = wallpapers.count { it.isActive }
    val meetsRequirement = wallpapers.size >= 2
    var previewingWallpaper by remember { mutableStateOf<WallpaperVideo?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Battery Status Widget
        item {
            BatteryStatusWidget(batteryState = batteryState)
        }

        // Headers matching the layout: "Video Wallpaper Playlist" / "Swaps on Power On"
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "VIDEO WALLPAPER PLAYLIST",
                    color = Color(0xFFD0BCFF),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Swaps on Power On",
                    color = Color(0xFF938F99),
                    fontSize = 11.sp
                )
            }
        }

        // Status Banner
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isActiveService) Color(0xFF2B2930) else Color(0x33F44336)
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, if (isActiveService) Color(0xFF49454F) else Color(0x66F44336), RoundedCornerShape(20.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isActiveService) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (isActiveService) Color(0xFF4ADE80) else Color(0xFFE57373),
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isActiveService) "Video Wallpaper is Active" else "Wallpaper Service Inactive",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE6E1E5)
                        )
                        Text(
                            text = if (isActiveService) "Active & cycling videos on each power-on event." else "Tap activate to setup the system engine.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF938F99)
                        )
                    }
                    if (!isActiveService) {
                        Button(
                            onClick = onSetupWallpaperClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFE57373),
                                contentColor = Color(0xFF1C1B1F)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("wallpaper_setup_btn")
                        ) {
                            Text("Activate", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Requirements Indicator
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF2B2930)
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF49454F), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Wallpaper List (${wallpapers.size} added, Min 2 / Max 8)",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFE6E1E5)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Add between 2 and 8 videos from your gallery. Active videos will cycle consecutively when you power on your phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF938F99)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { (wallpapers.size.toFloat() / 2f).coerceAtMost(1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = if (meetsRequirement) Color(0xFFD0BCFF) else Color(0xFF49454F),
                        trackColor = Color(0xFF1C1B1F)
                    )
                }
            }
        }

        // Add Button (Styled like the dashed border button / high fidelity action button)
        item {
            val isMaxReached = wallpapers.size >= 8
            Button(
                onClick = onAddClick,
                enabled = !isMaxReached,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2B2930),
                    contentColor = Color(0xFFD0BCFF),
                    disabledContainerColor = Color(0x1AFFFFFF),
                    disabledContentColor = Color(0x66FFFFFF)
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .then(
                        if (isMaxReached) {
                            Modifier.border(2.dp, Color(0xFF49454F), RoundedCornerShape(20.dp))
                        } else {
                            Modifier.border(2.dp, Brush.linearGradient(listOf(Color(0xFF381E72), Color(0xFFD0BCFF))), RoundedCornerShape(20.dp))
                        }
                    )
                    .testTag("add_wallpaper_btn"),
            ) {
                Icon(if (isMaxReached) Icons.Filled.DoNotDisturbOn else Icons.Filled.Add, contentDescription = null, tint = if (isMaxReached) Color(0xFF938F99) else Color(0xFFD0BCFF))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isMaxReached) "Limit Reached (Max 8 Videos)" else "Add Video from Gallery",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = if (isMaxReached) Color(0xFF938F99) else Color(0xFFD0BCFF)
                )
            }
        }

        if (wallpapers.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.VideoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = Color(0xFF49454F)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No videos added yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF938F99)
                        )
                    }
                }
            }
        } else {
            items(wallpapers, key = { it.id }) { wallpaper ->
                WallpaperItemRow(
                    wallpaper = wallpaper,
                    onToggleActive = { active -> onToggleActive(wallpaper.id, active) },
                    onDelete = { onDelete(wallpaper.id) },
                    onPreviewClick = { previewingWallpaper = wallpaper }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            FilesByGoogleCard()
        }
    }

    if (previewingWallpaper != null) {
        HomeScreenPreviewDialog(
            wallpaper = previewingWallpaper!!,
            onDismiss = { previewingWallpaper = null },
            onApplyToggle = { active ->
                onToggleActive(previewingWallpaper!!.id, active)
            }
        )
    }
}

@Composable
fun WallpaperItemRow(
    wallpaper: WallpaperVideo,
    onToggleActive: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onPreviewClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF49454F), RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF2B2930)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF1C1B1F)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Movie,
                    contentDescription = null,
                    tint = Color(0xFFD0BCFF),
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = wallpaper.displayName,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFE6E1E5),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (wallpaper.isActive) "Active in cycle" else "Inactive",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (wallpaper.isActive) Color(0xFF4ADE80) else Color(0xFF938F99)
                )
            }
            Switch(
                checked = wallpaper.isActive,
                onCheckedChange = onToggleActive,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFFD0BCFF),
                    checkedTrackColor = Color(0xFF381E72),
                    uncheckedThumbColor = Color(0xFF938F99),
                    uncheckedTrackColor = Color(0xFF1C1B1F)
                ),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            IconButton(onClick = onPreviewClick) {
                Icon(
                    imageVector = Icons.Outlined.Visibility,
                    contentDescription = "Preview wallpaper on home screen",
                    tint = Color(0xFFD0BCFF)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Delete wallpaper",
                    tint = Color(0xFFE57373)
                )
            }
        }
    }
}

@Composable
fun SoundTabContent(
    sounds: List<NotificationSound>,
    isListenerGranted: Boolean,
    isWriteGranted: Boolean,
    onAddClick: () -> Unit,
    onToggleActive: (Int, Boolean) -> Unit,
    onDelete: (Int) -> Unit,
    onGrantListenerClick: () -> Unit,
    onGrantWriteClick: () -> Unit
) {
    val meetsRequirement = sounds.size >= 2

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Headers matching the design layout: "Smart Audio Rotation" / "Sounds Configured"
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "SMART AUDIO ROTATION",
                    color = Color(0xFFD0BCFF),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "${sounds.size} Sounds Configured",
                    color = Color(0xFF938F99),
                    fontSize = 11.sp
                )
            }
        }

        // Notification Listener Alert
        if (!isListenerGranted) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0x22F44336)
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0x55F44336), RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.NotificationImportant,
                                contentDescription = null,
                                tint = Color(0xFFE57373),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Notification Access Required",
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE6E1E5)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "To change the sound whenever a new notification arrives, AuraWallpaper needs permission to detect notifications.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF938F99)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onGrantListenerClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFE57373),
                                contentColor = Color(0xFF1C1B1F)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("permission_notification_btn")
                        ) {
                            Text("Grant Access", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Settings Write Alert
        if (!isWriteGranted) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF2B2930)
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFF49454F), RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.SettingsSuggest,
                                contentDescription = null,
                                tint = Color(0xFFD0BCFF),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Modify Settings (Optional)",
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE6E1E5)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "To dynamically swap the global system notification ringtone, please allow modifying system settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF938F99)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onGrantWriteClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF4A4458),
                                contentColor = Color(0xFFD0BCFF)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("permission_settings_btn")
                        ) {
                            Text("Allow Modifying Settings", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Requirements Indicator
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF2B2930)
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF49454F), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Notification Sounds (${sounds.size} added, Min 2 / Max 6)",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFE6E1E5)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Add between 2 and 6 audio tracks. Active sounds will cycle sequentially on every incoming notification.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF938F99)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { (sounds.size.toFloat() / 2f).coerceAtMost(1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = if (meetsRequirement) Color(0xFFD0BCFF) else Color(0xFF49454F),
                        trackColor = Color(0xFF1C1B1F)
                    )
                }
            }
        }

        // Add Button
        item {
            val isMaxReached = sounds.size >= 6
            Button(
                onClick = onAddClick,
                enabled = !isMaxReached,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2B2930),
                    contentColor = Color(0xFFD0BCFF),
                    disabledContainerColor = Color(0x1AFFFFFF),
                    disabledContentColor = Color(0x66FFFFFF)
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .then(
                        if (isMaxReached) {
                            Modifier.border(2.dp, Color(0xFF49454F), RoundedCornerShape(20.dp))
                        } else {
                            Modifier.border(2.dp, Brush.linearGradient(listOf(Color(0xFF381E72), Color(0xFFD0BCFF))), RoundedCornerShape(20.dp))
                        }
                    )
                    .testTag("add_sound_btn"),
            ) {
                Icon(if (isMaxReached) Icons.Filled.DoNotDisturbOn else Icons.Filled.Add, contentDescription = null, tint = if (isMaxReached) Color(0xFF938F99) else Color(0xFFD0BCFF))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isMaxReached) "Limit Reached (Max 6 Sounds)" else "Select Sound from Files",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = if (isMaxReached) Color(0xFF938F99) else Color(0xFFD0BCFF)
                )
            }
        }

        if (sounds.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.Audiotrack,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = Color(0xFF49454F)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No notification sounds added yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF938F99)
                        )
                    }
                }
            }
        } else {
            items(sounds, key = { it.id }) { sound ->
                SoundItemRow(
                    sound = sound,
                    onToggleActive = { active -> onToggleActive(sound.id, active) },
                    onDelete = { onDelete(sound.id) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            FilesByGoogleCard()
        }
    }
}

@Composable
fun SoundItemRow(
    sound: NotificationSound,
    onToggleActive: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF49454F), RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF2B2930)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF1C1B1F)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = Color(0xFFD0BCFF),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sound.displayName,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFE6E1E5),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (sound.isActive) "Active in cycle" else "Inactive",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (sound.isActive) Color(0xFF4ADE80) else Color(0xFF938F99)
                )
            }
            Switch(
                checked = sound.isActive,
                onCheckedChange = onToggleActive,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFFD0BCFF),
                    checkedTrackColor = Color(0xFF381E72),
                    uncheckedThumbColor = Color(0xFF938F99),
                    uncheckedTrackColor = Color(0xFF1C1B1F)
                ),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Delete sound",
                    tint = Color(0xFFE57373)
                )
            }
        }
    }
}

@Composable
fun EngineSettingsContent(
    isWallpaperActive: Boolean,
    isNotificationAccessGranted: Boolean,
    isWriteSettingsGranted: Boolean,
    wallpaperCount: Int,
    soundCount: Int,
    batteryState: BatteryState,
    storageStats: com.example.data.StorageStats,
    onCompressClick: ((Long) -> Unit) -> Unit,
    onSetupWallpaperClick: () -> Unit,
    onGrantListenerClick: () -> Unit,
    onGrantWriteClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Battery-Optimized Engine Status",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = Color(0xFFE6E1E5),
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        // Engine highlights card matching CSS bg-gradient-to-br from-[#381E72] to-[#4F378B]
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Color.Transparent
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF381E72), Color(0xFF4F378B))
                        ),
                        shape = RoundedCornerShape(24.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "ENGINE EFFICIENCY",
                                color = Color.White.copy(alpha = 0.7f),
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 1.5.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "98.4% optimized",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .border(2.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(22.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "AI",
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 14.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "• Auto-Sleep: Video rendering pauses instantly when screen goes off or you enter other apps, consuming 0% background CPU.\n" +
                               "• Hardware Acceleration: Decodes straight through native Android framework pipeline for highest energy-efficiency.\n" +
                               "• Event-Driven Observer: Restricts wake-locks by listening strictly to system events without running constant awake threads.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                        lineHeight = 18.sp
                    )
                }
            }
        }

        item {
            BatteryStatusWidget(batteryState = batteryState)
        }

        // Active Status Checklist in a clean outline container
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF2B2930)
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF49454F), RoundedCornerShape(24.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "System Integration Checklist",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFE6E1E5),
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    StatusRow(
                        label = "Video Wallpaper Service",
                        isActive = isWallpaperActive,
                        detail = "Triggers wallpaper swap on screen power on",
                        onActionClick = onSetupWallpaperClick,
                        actionLabel = "Configure"
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 14.dp),
                        color = Color(0xFF49454F)
                    )

                    StatusRow(
                        label = "Notification Service",
                        isActive = isNotificationAccessGranted,
                        detail = "Cycles sound on every incoming notification",
                        onActionClick = onGrantListenerClick,
                        actionLabel = "Grant Access"
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 14.dp),
                        color = Color(0xFF49454F)
                    )

                    StatusRow(
                        label = "System Settings Permission",
                        isActive = isWriteSettingsGranted,
                        detail = "Synchronizes default system notification sounds",
                        onActionClick = onGrantWriteClick,
                        actionLabel = "Allow Modify"
                    )
                }
            }
        }

        // Current Pool Statistics
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF2B2930).copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF49454F).copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Active Media Statistics",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFE6E1E5),
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Text("• Wallpaper Videos Active: $wallpaperCount (Min 2 recommended)", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF938F99))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("• Notification Sounds Active: $soundCount (Min 2 recommended)", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF938F99))
                }
            }
        }

        item {
            AppCompressorCard(
                stats = storageStats,
                onCompressClick = onCompressClick
            )
        }

        item {
            AppApkExporterCard()
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            FilesByGoogleCard()
        }
    }
}

@Composable
fun StatusRow(
    label: String,
    isActive: Boolean,
    detail: String,
    onActionClick: () -> Unit,
    actionLabel: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isActive) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
            contentDescription = null,
            tint = if (isActive) Color(0xFF4ADE80) else Color(0xFFE57373),
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFE6E1E5)
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF938F99)
            )
        }
        if (!isActive) {
            Button(
                onClick = onActionClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF4A4458),
                    contentColor = Color(0xFFD0BCFF)
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(36.dp)
            ) {
                Text(actionLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// Utility functions to check service/permission statuses
fun checkWallpaperServiceActive(context: Context): Boolean {
    val wallpaperManager = WallpaperManager.getInstance(context)
    val info: WallpaperInfo? = wallpaperManager.wallpaperInfo
    return info != null && info.packageName == context.packageName && info.serviceName == VideoWallpaperService::class.java.name
}

fun checkNotificationAccessGranted(context: Context): Boolean {
    val contentResolver = context.contentResolver
    val enabledListeners = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
    return enabledListeners != null && enabledListeners.contains(context.packageName)
}

fun checkWriteSettingsGranted(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        Settings.System.canWrite(context)
    } else {
        true
    }
}

// Utility functions to open settings
fun triggerWallpaperSetup(context: Context) {
    try {
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(context, VideoWallpaperService::class.java)
            )
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        // Fallback to wallpaper selector
        try {
            val intent = Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)
            context.startActivity(intent)
        } catch (ex: Exception) {
            Log.e("MainScreen", "Failed to open wallpaper settings", ex)
        }
    }
}

fun triggerNotificationAccessSetup(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        context.startActivity(intent)
    } catch (e: Exception) {
        Log.e("MainScreen", "Failed to open notification settings", e)
    }
}

fun triggerWriteSettingsSetup(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        try {
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e("MainScreen", "Failed to open write settings permission screen", e)
        }
    }
}

@Composable
fun BatteryStatusWidget(
    batteryState: BatteryState,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF49454F), RoundedCornerShape(24.dp)),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF2B2930)
        ),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (batteryState.isCharging) Color(0xFF4ADE80).copy(alpha = 0.2f)
                                else Color(0xFFD0BCFF).copy(alpha = 0.2f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (batteryState.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryFull,
                            contentDescription = "Battery Status",
                            tint = if (batteryState.isCharging) Color(0xFF4ADE80) else Color(0xFFD0BCFF),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Battery Status",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFE6E1E5)
                        )
                        Text(
                            text = if (batteryState.isCharging) "Charging" else "Discharging",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (batteryState.isCharging) Color(0xFF4ADE80) else Color(0xFF938F99)
                        )
                    }
                }

                // Battery percentage text with display styling
                Text(
                    text = "${batteryState.percentage}%",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (batteryState.percentage <= 20) Color(0xFFF2B8B5) else Color(0xFFD0BCFF)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Linear Progress Bar for Battery Percentage
            val animatedProgress by animateFloatAsState(
                targetValue = batteryState.percentage / 100f,
                label = "Battery Progress"
            )
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = when {
                    batteryState.isCharging -> Color(0xFF4ADE80)
                    batteryState.percentage <= 20 -> Color(0xFFF2B8B5)
                    else -> Color(0xFFD0BCFF)
                },
                trackColor = Color(0xFF49454F)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Uptime remaining card area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1C1B1F), RoundedCornerShape(16.dp))
                    .border(1.dp, Color(0xFF49454F).copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "VIDEO WALLPAPER UPTIME",
                            color = Color(0xFFD0BCFF),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp
                        )

                        // Active/Inactive tag for live wallpaper service
                        val activeTagText = if (batteryState.isWallpaperServiceActive) "ACTIVE" else "INACTIVE"
                        val activeTagColor = if (batteryState.isWallpaperServiceActive) Color(0xFF4ADE80) else Color(0xFF938F99)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(activeTagColor.copy(alpha = 0.15f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(activeTagColor)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = activeTagText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = activeTagColor,
                                fontSize = 9.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Display Remaining Estimates
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Mixed Daily Use",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF938F99)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${batteryState.mixedUptimeHours}h ${batteryState.mixedUptimeMinutes}m",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        VerticalDivider(
                            modifier = Modifier
                                .height(40.dp)
                                .padding(horizontal = 16.dp),
                            color = Color(0xFF49454F)
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Continuous Screen-On",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF938F99)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${batteryState.activeUptimeHours}h ${batteryState.activeUptimeMinutes}m",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Helpful microtip
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.padding(horizontal = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = Color(0xFFD0BCFF),
                    modifier = Modifier
                        .size(16.dp)
                        .padding(top = 1.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (batteryState.isWallpaperServiceActive) {
                        "With active video wallpaper, battery uptime is slightly adjusted due to hardware acceleration rendering."
                    } else {
                        "Enable the video wallpaper service. Remaining uptime is calculated based on active usage profiles."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF938F99),
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
fun FilesByGoogleCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val packageName = "com.google.android.apps.nfiles"
    var isInstalled by remember { mutableStateOf(false) }

    // Run the check on initial composition & resume
    LaunchedEffect(Unit) {
        isInstalled = try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (e: Exception) {
            false
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF49454F), RoundedCornerShape(24.dp)),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF2B2930)
        ),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFFD0BCFF).copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Folder,
                            contentDescription = "Files by Google",
                            tint = Color(0xFFD0BCFF),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Files by Google",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFE6E1E5)
                        )
                        Text(
                            text = if (isInstalled) "Installed on Device" else "Quick File Access",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isInstalled) Color(0xFF4ADE80) else Color(0xFF938F99)
                        )
                    }
                }

                // Status badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isInstalled) Color(0xFF4ADE80).copy(alpha = 0.15f) else Color(0xFF381E72).copy(alpha = 0.2f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (isInstalled) Color(0xFF4ADE80) else Color(0xFFD0BCFF))
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isInstalled) "LAUNCH" else "GET APP",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isInstalled) Color(0xFF4ADE80) else Color(0xFFD0BCFF),
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Use Files by Google to download, transfer, or manage your favorite loop videos and audio clips on this device or emulator preview.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF938F99),
                lineHeight = 16.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    val intent = context.packageManager.getLaunchIntentForPackage(packageName)
                    if (intent != null) {
                        context.startActivity(intent)
                    } else {
                        // Open Google Play Store
                        try {
                            val playStoreIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(playStoreIntent)
                        } catch (e: Exception) {
                            try {
                                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName")).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(webIntent)
                            } catch (ex: Exception) {
                                android.widget.Toast.makeText(context, "Could not open App Store", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF381E72),
                    contentColor = Color(0xFFD0BCFF)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = if (isInstalled) Icons.Filled.Launch else Icons.Filled.GetApp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isInstalled) "Open Files by Google" else "Install Files by Google",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
fun AppCompressorCard(
    stats: com.example.data.StorageStats,
    onCompressClick: ((Long) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var justSavedAmount by remember { mutableStateOf<Long?>(null) }
    var showSavedMessage by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF49454F), RoundedCornerShape(24.dp)),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF2B2930)
        ),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFFD0BCFF).copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Storage,
                            contentDescription = "Storage Compressor",
                            tint = Color(0xFFD0BCFF),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Engine Storage Compressor",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFE6E1E5)
                        )
                        Text(
                            text = "Active Sandbox Optimization",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF938F99)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Stats row grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Total Size
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1B1F)),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Total Footprint",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF938F99)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatFileSize(stats.totalSize),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFD0BCFF)
                        )
                    }
                }

                // DB Size
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1B1F)),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Room Database",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF938F99)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatFileSize(stats.dbSize),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFE6E1E5)
                        )
                    }
                }

                // Cache Size
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1B1F)),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Temp Cache",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF938F99)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatFileSize(stats.cacheSize),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFE6E1E5)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Tech stats / info text
            Text(
                text = "💡 Zero-Copy Pipeline: Wallpapers are streamed virtually using persistable content-provider links instead of copying large video files locally. This keeps standard installation overhead ultra-light.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF938F99),
                lineHeight = 16.sp
            )

            if (stats.lastCompressed != "Never") {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Last Compressed:",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF938F99)
                    )
                    Text(
                        text = stats.lastCompressed,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFD0BCFF),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (showSavedMessage && justSavedAmount != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF4ADE80).copy(alpha = 0.15f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = Color(0xFF4ADE80),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (justSavedAmount!! > 0) "Optimized! Reclaimed ${formatFileSize(justSavedAmount!!)}" else "Already fully optimized & compressed!",
                        color = Color(0xFF4ADE80),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    onCompressClick { saved ->
                        justSavedAmount = saved
                        showSavedMessage = true
                    }
                },
                enabled = !stats.isCompressing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF381E72),
                    contentColor = Color(0xFFD0BCFF),
                    disabledContainerColor = Color(0x33381E72)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("compress_app_btn")
            ) {
                if (stats.isCompressing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color(0xFFD0BCFF),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Compressing Sandbox...",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Cached,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Compress & Optimize App Storage",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(java.util.Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(java.util.Locale.US, "%.2f MB", mb)
}

fun exportAppApk(context: Context): String? {
    try {
        val srcApk = File(context.applicationInfo.sourceDir)
        if (!srcApk.exists()) {
            return null
        }

        val apkName = "VibeEngine_Installer.apk"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, apkName)
                put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues) ?: return null
            resolver.openOutputStream(uri)?.use { outputStream ->
                FileInputStream(srcApk).use { inputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            return "Downloads/$apkName"
        } else {
            @Suppress("DEPRECATION")
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadsDir.exists()) {
                downloadsDir.mkdirs()
            }
            val destFile = File(downloadsDir, apkName)
            FileInputStream(srcApk).use { inputStream ->
                FileOutputStream(destFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            return destFile.absolutePath
        }
    } catch (e: Exception) {
        Log.e("ApkExport", "Failed to export APK", e)
        return null
    }
}

@Composable
fun VideoPreviewPlayer(uriString: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val uri = remember(uriString) { Uri.parse(uriString) }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    var mediaPlayer: MediaPlayer? = null

                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        val s = Surface(surface)
                        mediaPlayer = MediaPlayer().apply {
                            setSurface(s)
                            try {
                                if (uri.scheme == "file") {
                                    setDataSource(uri.path)
                                } else {
                                    ctx.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                                        setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                                    }
                                }
                            } catch (e: Exception) {
                                try {
                                    setDataSource(ctx, uri)
                                } catch (e2: Exception) {
                                    Log.e("VideoPreviewPlayer", "Failed to set data source", e2)
                                }
                            }
                            isLooping = true
                            setVolume(0f, 0f) // Keep it muted for preview
                            setOnPreparedListener { mp ->
                                try {
                                    mp.start()
                                } catch (e: Exception) {
                                    Log.e("VideoPreviewPlayer", "Failed to start playback", e)
                                }
                            }
                            setOnErrorListener { _, what, extra ->
                                Log.e("VideoPreviewPlayer", "MediaPlayer error: what=$what, extra=$extra")
                                true
                            }
                            prepareAsync()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        mediaPlayer?.apply {
                            try {
                                if (isPlaying) stop()
                            } catch (e: Exception) {}
                            try {
                                release()
                            } catch (e: Exception) {}
                        }
                        mediaPlayer = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
                }
            }
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreenPreviewDialog(
    wallpaper: WallpaperVideo,
    onDismiss: () -> Unit,
    onApplyToggle: (Boolean) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // 1. Live Video Background
            key(wallpaper.uriString) {
                VideoPreviewPlayer(
                    uriString = wallpaper.uriString,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Dark vignette overlay for readability of widgets
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.4f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.6f)
                            )
                        )
                    )
            )

            // 2. Mock Android Status Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Time
                Text(
                    text = "12:00",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                // Icons
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(imageVector = Icons.Filled.Wifi, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Icon(imageVector = Icons.Filled.SignalCellular4Bar, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Icon(imageVector = Icons.Filled.Battery5Bar, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }

            // 3. Simulated Homescreen Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(60.dp))

                // Beautiful Clock Widget
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.wrapContentSize()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "12:00",
                            style = MaterialTheme.typography.displayLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 64.sp
                        )
                        Text(
                            text = "Sunday, July 5",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Simulated App Icons Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MockAppIcon(name = "Phone", icon = Icons.Filled.Phone)
                    MockAppIcon(name = "Messages", icon = Icons.Filled.Comment)
                    MockAppIcon(name = "Chrome", icon = Icons.Filled.Language)
                    MockAppIcon(name = "Aura", icon = Icons.Filled.Bolt)
                }

                Spacer(modifier = Modifier.height(28.dp))

                // Simulated Search Bar Widget
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.15f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(28.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Filled.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Search...",
                            color = Color.White.copy(alpha = 0.6f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Icon(imageVector = Icons.Filled.Mic, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(40.dp))
            }

            // 4. Floating Action Controls (At the absolute bottom, below the navigation bars)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 24.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1B1F).copy(alpha = 0.9f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFF49454F), RoundedCornerShape(28.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = wallpaper.displayName,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Back Button
                            OutlinedButton(
                                onClick = onDismiss,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = Color.White
                                ),
                                border = ButtonDefaults.outlinedButtonBorder.copy(
                                    brush = Brush.linearGradient(listOf(Color(0xFF49454F), Color(0xFF49454F)))
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(imageVector = Icons.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Close", fontWeight = FontWeight.SemiBold)
                            }

                            // Toggle/Apply Button
                            Button(
                                onClick = {
                                    onApplyToggle(!wallpaper.isActive)
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (wallpaper.isActive) Color(0xFFE57373) else Color(0xFFD0BCFF),
                                    contentColor = if (wallpaper.isActive) Color(0xFF1C1B1F) else Color(0xFF381E72)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Icon(
                                    imageVector = if (wallpaper.isActive) Icons.Filled.Cancel else Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (wallpaper.isActive) "Disable Swap" else "Enable Swap",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MockAppIcon(name: String, icon: ImageVector) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.2f))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = name,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun AppApkExporterCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isExporting by remember { mutableStateOf(false) }
    var exportResultPath by remember { mutableStateOf<String?>(null) }
    var showResultMessage by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF49454F), RoundedCornerShape(24.dp)),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF2B2930)
        ),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFFD0BCFF).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = "APK Exporter",
                        tint = Color(0xFFD0BCFF),
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Standalone APK Exporter",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFE6E1E5)
                    )
                    Text(
                        text = "Build Offline Shareable Installer",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF938F99)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Package the currently running Vibe Engine as a standalone installer (.apk) and save it directly to your phone's public Downloads folder. You can transfer this file to install the wallpaper engine offline on any other Android device!",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF938F99),
                lineHeight = 18.sp
            )

            if (showResultMessage) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (exportResultPath != null) Color(0xFF4ADE80).copy(alpha = 0.15f)
                            else Color(0xFFE57373).copy(alpha = 0.15f)
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (exportResultPath != null) Icons.Filled.CheckCircle else Icons.Filled.Error,
                        contentDescription = null,
                        tint = if (exportResultPath != null) Color(0xFF4ADE80) else Color(0xFFE57373),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (exportResultPath != null) {
                            "APK successfully saved to: \n$exportResultPath"
                        } else {
                            "Failed to generate and extract APK!"
                        },
                        color = if (exportResultPath != null) Color(0xFF4ADE80) else Color(0xFFE57373),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    isExporting = true
                    exportResultPath = null
                    showResultMessage = false
                    scope.launch(Dispatchers.IO) {
                        val path = exportAppApk(context)
                        withContext(Dispatchers.Main) {
                            exportResultPath = path
                            showResultMessage = true
                            isExporting = false
                        }
                    }
                },
                enabled = !isExporting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF381E72),
                    contentColor = Color(0xFFD0BCFF),
                    disabledContainerColor = Color(0x33381E72)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("export_apk_btn")
            ) {
                if (isExporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color(0xFFD0BCFF),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Packaging Installer APK...",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Export Installer APK to Downloads",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

