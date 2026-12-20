package app.securify.ui

import android.Manifest
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.securify.R
import app.securify.core.AppMode
import app.securify.core.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class AppEntry(val pkg: String, val label: String, val system: Boolean)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pm = ctx.packageManager
    val p = Store.state.collectAsState().value.prefs
    var query by rememberSaveable { mutableStateOf("") }
    var showUser by rememberSaveable { mutableStateOf(true) }
    var showSystem by rememberSaveable { mutableStateOf(false) }
    val apps by produceState<List<AppEntry>?>(null) {
        value = withContext(Dispatchers.IO) {
            val picked = Store.state.value.prefs.apps
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
                .filter { it.packageName != ctx.packageName && it.requestedPermissions?.contains(Manifest.permission.INTERNET) == true }
                .map {
                    AppEntry(
                        it.packageName, it.applicationInfo?.loadLabel(pm)?.toString() ?: it.packageName,
                        (it.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM != 0,
                    )
                }
                .sortedWith(compareBy<AppEntry> { it.pkg !in picked }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        }
    }

    val c = MaterialTheme.colorScheme
    val modes = listOf(
        AppMode.OFF to R.string.apps_mode_off,
        AppMode.ONLY to R.string.apps_mode_only,
        AppMode.BYPASS to R.string.apps_mode_bypass,
    )

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = c.onBackground,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.apps),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.close))
                    }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).centeredContent().padding(horizontal = 16.dp)) {
            // Connected M3E ButtonGroup for split-tunneling mode
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                modes.forEachIndexed { idx, (mode, labelRes) ->
                    val selected = p.appMode == mode
                    FilledTonalToggleButton(
                        checked = selected,
                        onCheckedChange = { Store.prefs { it.copy(appMode = mode) } },
                        modifier = Modifier.weight(1f),
                        shapes = when (idx) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        colors = FilledTonalToggleButtonDefaults.colors(
                            containerColor = adaptiveContainerColor(c.surfaceContainerHigh),
                            contentColor = c.onSurfaceVariant,
                            checkedContainerColor = c.primaryContainer,
                            checkedContentColor = c.onPrimaryContainer,
                        ),
                    ) {
                        if (selected) {
                            Icon(Icons.Rounded.Check, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(stringResource(labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            ExpressiveTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                placeholder = stringResource(R.string.search),
                singleLine = true,
                enabled = p.appMode != AppMode.OFF,
                leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(20.dp)) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, null, Modifier.size(18.dp))
                        }
                    }
                } else null,
            )

            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val chipColors = FilterChipDefaults.filterChipColors(
                    containerColor = adaptiveContainerColor(c.surfaceContainer),
                    labelColor = c.onSurface,
                    selectedContainerColor = c.secondaryContainer,
                    selectedLabelColor = c.onSecondaryContainer,
                    selectedLeadingIconColor = c.onSecondaryContainer,
                )
                FilterChip(
                    selected = showUser,
                    enabled = p.appMode != AppMode.OFF,
                    onClick = { showUser = !showUser },
                    colors = chipColors,
                    label = { Text(stringResource(R.string.apps_user)) },
                    leadingIcon = if (showUser) {
                        { Icon(Icons.Rounded.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
                    } else null,
                )
                FilterChip(
                    selected = showSystem,
                    enabled = p.appMode != AppMode.OFF,
                    onClick = { showSystem = !showSystem },
                    colors = chipColors,
                    label = { Text(stringResource(R.string.apps_system)) },
                    leadingIcon = if (showSystem) {
                        { Icon(Icons.Rounded.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
                    } else null,
                )
            }

            val list = apps
            if (list == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator(Modifier.size(44.dp))
                }
            } else {
                val q = query.trim()
                val shown = list.filter { a -> a.pkg in p.apps || (if (a.system) showSystem else showUser) }
                    .filter { q.isEmpty() || it.label.contains(q, true) || it.pkg.contains(q, true) }
                val active = p.appMode != AppMode.OFF

                LazyColumn(
                    contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    itemsIndexed(shown, key = { _, a -> a.pkg }) { i, a ->
                        val on = a.pkg in p.apps
                        val toggle = { Store.prefs { it.copy(apps = if (on) it.apps - a.pkg else it.apps + a.pkg) } }
                        val shape = segmentShape(i == 0, i == shown.lastIndex)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .glassSurface(
                                    shape = shape,
                                    color = if (on && active) c.primaryContainer else c.surfaceContainer,
                                )
                                .clickable(enabled = active, onClick = toggle)
                                .alpha(if (active) 1f else 0.55f)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(a.pkg)
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(
                                    a.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (on && active) c.onPrimaryContainer else c.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    a.pkg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (on && active) c.onPrimaryContainer.copy(alpha = 0.78f) else c.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Checkbox(
                                checked = on,
                                onCheckedChange = { toggle() },
                                enabled = active,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIcon(pkg: String) {
    val pm = LocalContext.current.packageManager
    val icon by produceState<ImageBitmap?>(null, pkg) {
        value = withContext(Dispatchers.IO) { runCatching { pm.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull() }
    }
    val bitmap = icon
    if (bitmap != null) {
        Image(bitmap, null, Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)))
    } else {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                pkg.substringAfterLast('.').take(1).uppercase(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
