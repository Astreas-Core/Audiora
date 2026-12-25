package com.neww.tunebridge.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.imageLoader
import com.neww.tunebridge.core.db.SettingsRepository
import com.neww.tunebridge.core.services.UpdateInfo
import com.neww.tunebridge.core.services.UpdateService
import com.neww.tunebridge.theme.AudioraTheme
import com.neww.tunebridge.theme.BwBackground
import com.neww.tunebridge.theme.BwPrimary
import com.neww.tunebridge.theme.OliveBackground
import com.neww.tunebridge.theme.OlivePrimary
import com.neww.tunebridge.ui.components.GlassCircleButton
import com.neww.tunebridge.ui.components.UpdateAvailableDialog
import com.neww.tunebridge.ui.components.clearFastImageMemoryCache
import com.neww.tunebridge.ui.components.topSafeBarPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class, coil.annotation.ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(
    settingsRepository: SettingsRepository = koinInject(),
    onNavigateBack: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val tokens = AudioraTheme.tokens
    val versionName = remember(context) { UpdateService.getInstalledVersionName(context) }
    val audioQuality by settingsRepository.audioQualityFlow.collectAsState(initial = "Auto")
    val theme by settingsRepository.themeFlow.collectAsState(initial = SettingsRepository.THEME_OLIVE_NEON)

    var showQualitySheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }

    val updateService = remember { UpdateService() }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var showNoUpdateDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .topSafeBarPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassCircleButton(onClick = onNavigateBack, size = 44.dp) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "audio") {
                SettingsCategory(title = "Audio")
                SettingsItem(
                    icon = Icons.Rounded.Audiotrack,
                    title = "Audio Quality",
                    subtitle = audioQuality,
                    onClick = { showQualitySheet = true }
                )
                Spacer(modifier = Modifier.height(10.dp))

                val fadeIn by settingsRepository.fadeInFlow.collectAsState(initial = 0)
                val fadeOut by settingsRepository.fadeOutFlow.collectAsState(initial = 0)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(tokens.glassSurface)
                        .border(1.dp, tokens.glassBorder, RoundedCornerShape(20.dp))
                        .padding(18.dp)
                ) {
                    Text(
                        "Fade In (${fadeIn}s)",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Slider(
                        value = fadeIn.toFloat(),
                        onValueChange = { coroutineScope.launch { settingsRepository.setFadeIn(it.toInt()) } },
                        valueRange = 0f..10f,
                        steps = 9,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        "Fade Out (${fadeOut}s)",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Slider(
                        value = fadeOut.toFloat(),
                        onValueChange = { coroutineScope.launch { settingsRepository.setFadeOut(it.toInt()) } },
                        valueRange = 0f..10f,
                        steps = 9,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            item(key = "appearance") {
                SettingsCategory(title = "Appearance")
                SettingsItem(
                    icon = Icons.Rounded.DarkMode,
                    title = "Theme",
                    subtitle = theme,
                    onClick = { showThemeSheet = true }
                )
            }

            item(key = "storage") {
                SettingsCategory(title = "Storage")
                SettingsItem(
                    icon = Icons.Rounded.DeleteOutline,
                    title = "Clear Cache",
                    subtitle = "Free up space by deleting cached images and temporary files",
                    onClick = {
                        coroutineScope.launch {
                            clearFastImageMemoryCache()
                            val loader = context.imageLoader
                            loader.memoryCache?.clear()
                            withContext(Dispatchers.IO) {
                                loader.diskCache?.clear()
                                context.cacheDir.listFiles()?.forEach { file ->
                                    if (file.name != "image_cache") {
                                        file.deleteRecursively()
                                    }
                                }
                            }
                            Toast.makeText(context, "Cache cleared", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }

            item(key = "about") {
                SettingsCategory(title = "About")
                SettingsItem(
                    icon = Icons.Rounded.Update,
                    title = if (isCheckingUpdate) "Checking for Updates..." else "Check for Updates",
                    subtitle = "Version $versionName",
                    onClick = {
                        if (!isCheckingUpdate) {
                            coroutineScope.launch {
                                isCheckingUpdate = true
                                val info = updateService.checkForUpdates()
                                isCheckingUpdate = false
                                when {
                                    info == null -> {
                                        Toast.makeText(
                                            context,
                                            "Could not check for updates",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    UpdateService.isNewerVersion(info.version, versionName) -> {
                                        updateInfo = info
                                        showUpdateDialog = true
                                    }
                                    else -> {
                                        showNoUpdateDialog = true
                                    }
                                }
                            }
                        }
                    }
                )
                Spacer(modifier = Modifier.height(36.dp))
            }
        }
    }

    val activeUpdate = updateInfo
    if (showUpdateDialog && activeUpdate != null) {
        UpdateAvailableDialog(
            updateInfo = activeUpdate,
            onDownload = {
                showUpdateDialog = false
                UpdateService.openDownloadUrl(context, activeUpdate.downloadUrl)
            },
            onDismiss = { showUpdateDialog = false }
        )
    }

    if (showNoUpdateDialog) {
        AlertDialog(
            onDismissRequest = { showNoUpdateDialog = false },
            containerColor = tokens.surface,
            title = { Text("Up to date") },
            text = { Text("You are already on the latest version.") },
            confirmButton = {
                TextButton(onClick = { showNoUpdateDialog = false }) {
                    Text("OK", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }

    if (showThemeSheet) {
        ModalBottomSheet(
            onDismissRequest = { showThemeSheet = false },
            containerColor = tokens.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Choose Theme",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                ThemeOptionCard(
                    title = SettingsRepository.THEME_OLIVE_NEON,
                    subtitle = "Green-olive charcoal with electric neon lime",
                    bgPreview = OliveBackground,
                    accentPreview = OlivePrimary,
                    selected = theme == SettingsRepository.THEME_OLIVE_NEON,
                    onClick = {
                        coroutineScope.launch {
                            settingsRepository.setTheme(SettingsRepository.THEME_OLIVE_NEON)
                        }
                        showThemeSheet = false
                    }
                )

                ThemeOptionCard(
                    title = SettingsRepository.THEME_CLASSIC_BW,
                    subtitle = "Pure pitch black with crisp white highlights",
                    bgPreview = BwBackground,
                    accentPreview = BwPrimary,
                    selected = theme == SettingsRepository.THEME_CLASSIC_BW,
                    onClick = {
                        coroutineScope.launch {
                            settingsRepository.setTheme(SettingsRepository.THEME_CLASSIC_BW)
                        }
                        showThemeSheet = false
                    }
                )
            }
        }
    }

    if (showQualitySheet) {
        ModalBottomSheet(
            onDismissRequest = { showQualitySheet = false },
            containerColor = tokens.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = "Audio Quality",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf("Auto", "High", "Low").forEach { quality ->
                        QualityButton(
                            text = quality,
                            isSelected = audioQuality == quality,
                            onClick = {
                                coroutineScope.launch { settingsRepository.setAudioQuality(quality) }
                                showQualitySheet = false
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun ThemeOptionCard(
    title: String,
    subtitle: String,
    bgPreview: Color,
    accentPreview: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tokens = AudioraTheme.tokens
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else tokens.glassBorder
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(tokens.glassSurface)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(bgPreview)
                .border(1.dp, tokens.glassBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(accentPreview)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun QualityButton(text: String, isSelected: Boolean, onClick: () -> Unit) {
    val tokens = AudioraTheme.tokens
    Button(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primary else tokens.glassSurface,
            contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
        )
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SettingsCategory(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp, start = 4.dp)
    )
}

@Composable
fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val tokens = AudioraTheme.tokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(tokens.glassSurface)
            .border(1.dp, tokens.glassBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
