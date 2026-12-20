package app.securify.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.text.format.Formatter
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.securify.R
import app.securify.core.NavBarLabels
import app.securify.core.NavBarLayout
import app.securify.core.NavBarStyle
import app.securify.core.Store
import app.securify.vpn.SecurifyVpn

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            SecurifyTheme {
                val prefs = Store.state.collectAsState().value.prefs
                val hazeState = LocalHazeState.current!!
                Box(Modifier.fillMaxSize()) {
                    WallpaperBackdrop(
                        enabled = prefs.wallpaperEnabled,
                        path = prefs.wallpaperPath,
                        scale = prefs.wallpaperScale,
                        offsetX = prefs.wallpaperOffsetX,
                        offsetY = prefs.wallpaperOffsetY,
                        wallpaperBlur = prefs.wallpaperBlur,
                        dim = prefs.wallpaperDim,
                        hazeState = hazeState,
                    )
                    SecurifyApp()
                }
            }
        }
    }
}

fun Context.bytes(b: Long): String = Formatter.formatShortFileSize(this, b)

private data class NavTab(
    val label: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val navTabs = listOf(
    NavTab(R.string.tab_home, Icons.Rounded.Home, Icons.Outlined.Home),
    NavTab(R.string.tab_servers, Icons.Rounded.Dns, Icons.Outlined.Dns),
    NavTab(R.string.tab_settings, Icons.Rounded.Settings, Icons.Outlined.Settings),
)

@Composable
fun SecurifyApp() {
    val ctx = LocalContext.current
    var current by rememberSaveable { mutableIntStateOf(0) }
    var overlay by rememberSaveable { mutableStateOf<String?>(null) }

    val vpnPermission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (VpnService.prepare(ctx) == null) SecurifyVpn.start(ctx)
    }
    val connect = { VpnService.prepare(ctx)?.let(vpnPermission::launch) ?: SecurifyVpn.start(ctx) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { connect() }
    val toggle = {
        when {
            SecurifyVpn.isActive -> SecurifyVpn.stop(ctx)
            Build.VERSION.SDK_INT >= 33 &&
                ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ->
                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> connect()
        }
    }

    overlay?.let { o ->
        val close = {
            overlay = null
            if (o != "logs" && o != "appearance") SecurifyVpn.restartIfOn(ctx)
        }
        BackHandler(enabled = o != "rules", onBack = close)
        if (o == "appearance") {
            WallpaperStudioScreen(onBack = close)
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars).union(WindowInsets.displayCutout)),
            ) {
                when (o) {
                    "rules" -> RulesScreen(onBack = close)
                    "logs" -> LogsScreen(onBack = close)
                    else -> AppsScreen(onBack = close)
                }
            }
        }
        return
    }

    val c = MaterialTheme.colorScheme
    val prefs = Store.state.collectAsState().value.prefs

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout)),
        containerColor = Color.Transparent,
        contentColor = c.onBackground,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            AppNavigationBar(
                selectedIndex = current,
                onSelect = { current = it },
                style = prefs.navBarStyle,
                labels = prefs.navBarLabels,
                layout = prefs.navBarLayout,
                showIndicator = prefs.navBarIndicator,
                applyInsets = true,
            )
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad)) {
            Crossfade(targetState = current, label = "mainTab") { tab ->
                when (tab) {
                    0 -> HomeScreen(
                        modifier = Modifier.fillMaxSize(),
                        onToggle = toggle,
                        onServers = { current = 1 },
                        onAppearance = { overlay = "appearance" },
                    )
                    1 -> ServersScreen(Modifier.fillMaxSize())
                    else -> SettingsScreen(
                        modifier = Modifier.fillMaxSize(),
                        onAppearance = { overlay = "appearance" },
                        onApps = { overlay = "apps" },
                        onRules = { overlay = "rules" },
                        onLogs = { overlay = "logs" },
                    )
                }
            }
        }
    }
}

@Composable
fun AppNavigationBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    style: NavBarStyle,
    labels: NavBarLabels,
    layout: NavBarLayout,
    showIndicator: Boolean,
    applyInsets: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val glass = LocalGlassStyle.current
    val floating = style == NavBarStyle.FLOATING
    val navShape = if (floating) RoundedCornerShape(32.dp) else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val iconPos = if (layout == NavBarLayout.HORIZONTAL && labels != NavBarLabels.HIDDEN) {
        NavigationItemIconPosition.Start
    } else {
        NavigationItemIconPosition.Top
    }

    val outerMod = if (floating) {
        modifier
            .fillMaxWidth()
            .then(if (applyInsets) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
            .padding(horizontal = 20.dp, vertical = 10.dp)
    } else {
        modifier.fillMaxWidth()
    }

    val barContainerMod = if (floating) {
        Modifier
            .widthIn(max = 460.dp)
            .then(if (!glass.wallpaperActive) Modifier.shadow(6.dp, navShape, clip = false) else Modifier)
            .glassSurface(
                shape = navShape,
                color = if (glass.wallpaperActive) c.surfaceContainer else c.surfaceContainerHigh,
                alphaMultiplier = 1.06f,
            )
            .then(
                if (!glass.wallpaperActive) Modifier.border(0.75.dp, c.outlineVariant.copy(alpha = 0.45f), navShape)
                else Modifier,
            )
    } else {
        Modifier
            .fillMaxWidth()
            .glassSurface(
                shape = navShape,
                color = c.surfaceContainer,
                alphaMultiplier = 1.06f,
            )
            .then(if (applyInsets) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
    }

    Box(outerMod, contentAlignment = Alignment.Center) {
        Box(barContainerMod) {
            ShortNavigationBar(
                containerColor = Color.Transparent,
                contentColor = c.onSurface,
                windowInsets = WindowInsets(0),
            ) {
                navTabs.forEachIndexed { index, tab ->
                    val selected = selectedIndex == index
                    val showLabel = when (labels) {
                        NavBarLabels.ALWAYS -> true
                        NavBarLabels.SELECTED -> selected
                        NavBarLabels.HIDDEN -> false
                    }
                    ShortNavigationBarItem(
                        selected = selected,
                        onClick = { onSelect(index) },
                        iconPosition = iconPos,
                        icon = {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = stringResource(tab.label),
                            )
                        },
                        label = if (showLabel) {
                            {
                                Text(
                                    stringResource(tab.label),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else null,
                        colors = ShortNavigationBarItemDefaults.colors(
                            selectedIconColor = if (showIndicator) c.onSecondaryContainer else c.primary,
                            selectedTextColorTopIconPosition = if (showIndicator) c.onSurface else c.primary,
                            selectedTextColorStartIconPosition = if (showIndicator) c.onSecondaryContainer else c.primary,
                            selectedIndicatorColor = if (showIndicator) c.secondaryContainer else Color.Transparent,
                            unselectedIconColor = c.onSurfaceVariant,
                            unselectedTextColor = c.onSurfaceVariant,
                        ),
                    )
                }
            }
        }
    }
}
