package dev.pager.companion

import android.app.Activity
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private const val SelectedThemeKey = "selected_theme"
private const val ImportedThemesKey = "imported_themes"

@Composable
fun PagerScreen(
    phase: Phase,
    onConnect: () -> Unit,
    onWifi: () -> Unit,
    onDisconnect: () -> Unit,
    live: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val preferences = remember(context) {
        context.applicationContext.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    }
    val bundled by produceState<Result<List<PagerTheme>>?>(initialValue = null, key1 = context) {
        value = withContext(Dispatchers.IO) {
            try {
                Result.success(readBundledThemes(context))
            } catch (error: IOException) {
                Result.failure(error)
            }
        }
    }
    var imported by remember(preferences) {
        mutableStateOf(
            preferences.getString(ImportedThemesKey, "").orEmpty()
                .lineSequence()
                .mapNotNull(PagerTheme::fromRecord)
                .toList(),
        )
    }
    var selectedId by remember(preferences) {
        mutableStateOf(preferences.getString(SelectedThemeKey, fieldKit.id) ?: fieldKit.id)
    }
    var themesOpen by rememberSaveable { mutableStateOf(false) }
    val themeOptions = remember(imported, bundled) {
        listOf(fieldKit) + imported + bundled?.getOrNull().orEmpty()
    }
    val activeTheme = themeOptions.firstOrNull { it.id == selectedId } ?: fieldKit

    SideEffect {
        val window = (context as? Activity)?.window
        if (window != null) {
            val darkIcons = activeTheme.color(0).luminance() > 0.4f
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = darkIcons
                isAppearanceLightNavigationBars = darkIcons
            }
        }
    }

    PagerMaterialTheme(activeTheme) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                PagerHeader(
                    phase = phase,
                    theme = activeTheme,
                    onThemes = { themesOpen = true },
                    onDisconnect = onDisconnect,
                )
                if (phase == Phase.Live) {
                    Box(Modifier.weight(1f).fillMaxWidth()) { live() }
                } else {
                    ConnectionScreen(
                        phase = phase,
                        onConnect = onConnect,
                        onWifi = onWifi,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (themesOpen) {
            ThemePicker(
                themes = themeOptions,
                loading = bundled == null,
                catalogUnavailable = bundled?.isFailure == true,
                activeTheme = activeTheme,
                onSelect = {
                    selectedId = it.id
                    preferences.edit().putString(SelectedThemeKey, selectedId).apply()
                },
                onImport = { theme ->
                    imported = listOf(theme) + imported.filterNot { it.id == theme.id }
                    selectedId = theme.id
                    preferences.edit()
                        .putString(ImportedThemesKey, imported.joinToString("\n", transform = PagerTheme::record))
                        .putString(SelectedThemeKey, selectedId)
                        .apply()
                },
                onDismiss = { themesOpen = false },
            )
        }
    }
}

@Composable
private fun PagerHeader(
    phase: Phase,
    theme: PagerTheme,
    onThemes: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val live = phase == Phase.Live
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).padding(start = 4.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (live) {
                    Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                }
                Text(
                    text = if (live) "Live Pager" else "Pager Companion",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() },
                )
            }
            TextButton(onClick = onThemes) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!live) {
                        Box(
                            Modifier.size(12.dp)
                                .background(theme.color(10), CircleShape)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                        )
                    }
                    Text("Themes")
                }
            }
            if (live) {
                TextButton(onClick = onDisconnect) { Text("Disconnect") }
            }
        }
    }
}

@Composable
private fun ConnectionScreen(
    phase: Phase,
    onConnect: () -> Unit,
    onWifi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val shortWindow = maxHeight < 420.dp
        Column(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (shortWindow) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    ConnectionBody(phase)
                    ConnectionActions(phase, onConnect, onWifi)
                }
            } else {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ConnectionBody(phase)
                }
                ConnectionActions(phase, onConnect, onWifi)
            }
        }
    }
}

@Composable
private fun ConnectionBody(phase: Phase) {
    val scheme = MaterialTheme.colorScheme
    val heading: String
    val detail: String
    val status: String
    when (phase) {
        Phase.Checking -> {
            heading = "Looking for your Pager"
            detail = "Checking for Virtual Pager over your local network."
            status = "Connecting"
        }
        Phase.Offline -> {
            heading = "Pager unreachable"
            detail = if (BuildConfig.PAGER_LAN_HOST.isEmpty()) "Check that your Pager is on and your phone is still on its Wi-Fi, then try again."
                else "Check that your phone and Pager are on the same home Wi-Fi, or join the Pager’s management network."
            status = "Offline"
        }
        Phase.Idle, Phase.Live -> {
            heading = "My Pager"
            detail = if (BuildConfig.PAGER_LAN_HOST.isEmpty()) "Open Virtual Pager on your phone over your Pager’s Wi-Fi."
                else "Open Virtual Pager over your home Wi-Fi or the Pager’s management network."
            status = "Ready to connect"
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.fillMaxWidth().heightIn(max = 248.dp).aspectRatio(1.95f).clip(RoundedCornerShape(20.dp))) {
            Image(
                painterResource(R.drawable.pager_cover),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Surface(shape = CircleShape, color = scheme.primaryContainer) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val dotColor = if (phase == Phase.Offline) scheme.error else scheme.onPrimaryContainer
                    Box(Modifier.size(6.dp).background(dotColor, CircleShape))
                    Text(status, style = MaterialTheme.typography.labelMedium, color = scheme.onPrimaryContainer)
                }
            }
            Text(
                heading,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            Text(detail, style = MaterialTheme.typography.bodyLarge)
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = scheme.surface,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
            Column(
                Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (BuildConfig.PAGER_LAN_HOST.isNotEmpty()) {
                    SetupStep("1", "Use your home Wi-Fi", "Your phone can reach the Pager at ${BuildConfig.PAGER_LAN_HOST} when both are on that network.")
                    SetupStep("2", "Or join the management network", "Enable Management AP Setup on the Pager, then join its Wi-Fi and choose to stay connected.")
                } else {
                    SetupStep("1", "Enable the management network", "On your Pager, go to Settings → Network → Management AP Setup.")
                    SetupStep("2", "Join your Pager’s Wi-Fi", "If Android says there’s no internet, choose to stay connected.")
                }
            }
        }
    }
}

@Composable
private fun SetupStep(number: String, title: String, detail: String) {
    val scheme = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier.size(26.dp).background(scheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(number, style = MaterialTheme.typography.labelMedium, color = scheme.onPrimaryContainer)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ConnectionActions(phase: Phase, onConnect: () -> Unit, onWifi: () -> Unit) {
    val checking = phase == Phase.Checking
    val buttonLabel = when (phase) {
        Phase.Checking -> "Connecting…"
        Phase.Offline -> "Try again"
        Phase.Idle, Phase.Live -> "Connect to Pager"
    }
    Column(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Button(
            onClick = onConnect,
            enabled = !checking,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = MaterialTheme.colorScheme.primaryContainer,
                disabledContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
        ) {
            if (checking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    trackColor = Color.Transparent,
                    strokeWidth = 2.dp,
                )
            }
            Text(buttonLabel, Modifier.padding(start = if (checking) 8.dp else 0.dp))
        }
        OutlinedButton(
            onClick = onWifi,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("Open Wi-Fi settings")
        }
    }
}

@Composable
private fun ThemePicker(
    themes: List<PagerTheme>,
    loading: Boolean,
    catalogUnavailable: Boolean,
    activeTheme: PagerTheme,
    onSelect: (PagerTheme) -> Unit,
    onImport: (PagerTheme) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var importError by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { document ->
        if (document == null) return@rememberLauncherForActivityResult
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(document)?.use(::readBase16Theme)
                } catch (_: IOException) {
                    null
                } catch (_: SecurityException) {
                    null
                }
            }
            importError = imported == null
            if (imported != null) {
                query = ""
                onImport(imported)
            }
        }
    }
    val results = remember(query, themes) {
        val words = query.trim().split(Regex("\\s+"))
        themes.filter { theme ->
            val variant = if (theme.dark) "dark" else "light"
            words.all { word ->
                theme.name.contains(word, ignoreCase = true) ||
                    theme.author.contains(word, ignoreCase = true) ||
                    variant.contains(word, ignoreCase = true)
            }
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val focusManager = LocalFocusManager.current
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Themes",
                        modifier = Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(onClick = onDismiss) { Text("Done") }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search themes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    trailingIcon = if (query.isNotEmpty()) {
                        { TextButton(onClick = { query = "" }) { Text("Clear") } }
                    } else {
                        null
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val resultCount = when {
                        loading -> "Loading themes…"
                        catalogUnavailable -> "Built-in themes unavailable"
                        results.size == 1 -> "1 theme"
                        else -> "${results.size} themes"
                    }
                    Text(
                        resultCount,
                        Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(
                        onClick = {
                            importError = false
                            focusManager.clearFocus()
                            importer.launch(arrayOf("*/*"))
                        },
                    ) {
                        Text("Import Base16")
                    }
                }
                if (importError) {
                    Text(
                        "Couldn’t import this file. Choose a Base16 YAML file with all 16 colors.",
                        modifier = Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (results.isEmpty() && !loading) {
                    Text(
                        "No themes found",
                        modifier = Modifier.padding(vertical = 16.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                LazyColumn(Modifier.weight(1f).selectableGroup()) {
                    items(results, key = PagerTheme::id) { theme ->
                        ThemeRow(theme, theme.id == activeTheme.id) { onSelect(theme) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeRow(theme: PagerTheme, selected: Boolean, onSelect: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) scheme.primaryContainer else scheme.surface)
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .heightIn(min = 60.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f)) {
            Text(
                theme.name,
                color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                if (theme.dark) "Dark" else "Light",
                color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        ThemeSwatches(theme)
    }
}
