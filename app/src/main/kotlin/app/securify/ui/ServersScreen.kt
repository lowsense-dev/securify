package app.securify.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.securify.R
import app.securify.core.MANUAL_ID
import app.securify.core.PING_PENDING
import app.securify.core.PingMethod
import app.securify.core.Server
import app.securify.core.SortMode
import app.securify.core.Store
import app.securify.core.Sub
import app.securify.core.Subs
import app.securify.core.fuzzyMatch
import app.securify.core.pingAll
import app.securify.core.protocolLabel
import app.securify.core.stopPing
import app.securify.vpn.SecurifyVpn
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ServersScreen(modifier: Modifier) {
    val ctx = LocalContext.current
    val app by Store.state.collectAsState()
    val pings by Store.pings.collectAsState()
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var refreshing by remember { mutableStateOf(emptySet<String>()) }
    var importing by remember { mutableStateOf(false) }
    var addMenuOpen by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var manual by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val searchFocus = remember { FocusRequester() }
    var settingsSub by remember { mutableStateOf<Sub?>(null) }
    var renameServer by remember { mutableStateOf<Server?>(null) }
    var importText by remember { mutableStateOf<String?>(null) }
    var pageId by rememberSaveable { mutableStateOf<String?>(null) }
    val subs = app.subs
    val wanted = subs.indexOfFirst { it.id == pageId }.takeIf { it >= 0 }
        ?: subs.indexOfFirst { s -> s.auto?.key == app.selected?.key || s.servers.any { it.key == app.selected?.key } }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = wanted) { subs.size }
    val latestSubs by rememberUpdatedState(subs)
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { i -> latestSubs.getOrNull(i)?.let { pageId = it.id } } }
    LaunchedEffect(wanted) { if (wanted < pager.pageCount && pager.currentPage != wanted) pager.scrollToPage(wanted) }
    val page = subs.getOrNull(pager.currentPage)
    val list = page?.let { sortServers(it.servers, app.prefs.sort, pings) }.orEmpty().filter { fuzzyMatch(it.name, searchQuery) }
    LaunchedEffect(searching) { if (searching) searchFocus.requestFocus() }

    fun runImport(text: String) {
        scope.launch {
            importing = true
            val msg = runCatching { withContext(Dispatchers.IO) { Subs.import(text) } }.fold(
                onSuccess = {
                    when (it) {
                        is Subs.Imported.Subscription -> { pageId = it.id; ctx.getString(R.string.imported_sub, it.name, it.servers) }
                        is Subs.Imported.Servers -> { pageId = MANUAL_ID; ctx.getString(R.string.imported_servers, it.count) }
                        Subs.Imported.Nothing -> ctx.getString(R.string.import_nothing)
                    }
                },
                onFailure = { ctx.getString(R.string.import_failed, it.message ?: it.toString()) },
            )
            importing = false
            snack.showSnackbar(msg)
        }
    }

    fun import(text: String?) {
        if (text.isNullOrBlank()) return
        if (Subs.subscriptionUrls(text).isEmpty()) runImport(text) else importText = text
    }

    fun refresh(targets: List<Sub>) {
        scope.launch {
            refreshing = refreshing + targets.map { it.id }
            val failed = targets.firstNotNullOfOrNull { s ->
                runCatching { withContext(Dispatchers.IO) { Subs.refresh(s) } }.exceptionOrNull()?.let { s to it }
            }
            refreshing = refreshing - targets.map { it.id }.toSet()
            failed?.let { (s, e) -> snack.showSnackbar(ctx.getString(R.string.refresh_failed, s.title, e.message ?: e.toString())) }
        }
    }

    fun pingAllServers(sub: Sub) {
        pingAll(sortServers(sub.servers, app.prefs.sort, pings), app.prefs.ping, app.prefs.pingUrl)
    }

    val scan = rememberLauncherForActivityResult(ScanContract()) { import(it.contents) }
    val scanLaunch = {
        scan.launch(
            ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt(ctx.getString(R.string.qr_prompt))
                .setBeepEnabled(false).setOrientationLocked(false),
        )
    }

    BackHandler(searching) { searching = false; searchQuery = "" }
    val c = MaterialTheme.colorScheme

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = c.onBackground,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = {
            SnackbarHost(snack) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(18.dp),
                    containerColor = c.inverseSurface,
                    contentColor = c.inverseOnSurface,
                    actionColor = c.inversePrimary,
                )
            }
        },
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.tab_servers),
                subtitle = if (searching) null else pluralStringResource(R.plurals.servers, list.size, list.size),
                actions = {
                    if (searching) {
                        IconButton(onClick = { searching = false; searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.close))
                        }
                    } else {
                        IconButton(enabled = list.isNotEmpty(), onClick = { searching = true }) {
                            Icon(Icons.Rounded.Search, stringResource(R.string.search_servers))
                        }

                        // Expressive grouped Sort & Ping-Method Menu
                        Box {
                            IconButton(onClick = { sortMenuOpen = true }) {
                                Icon(Icons.AutoMirrored.Rounded.Sort, stringResource(R.string.sort))
                            }
                            SortAndPingMenu(
                                expanded = sortMenuOpen,
                                currentSort = app.prefs.sort,
                                currentPing = app.prefs.ping,
                                onDismiss = { sortMenuOpen = false },
                                onSort = { mode ->
                                    Store.prefs { it.copy(sort = mode) }
                                    sortMenuOpen = false
                                },
                                onPingMethod = { method ->
                                    Store.prefs { it.copy(ping = method) }
                                    Store.pings.value = emptyMap()
                                    sortMenuOpen = false
                                },
                            )
                        }

                        if (pings.containsValue(PING_PENDING)) {
                            FilledTonalIconButton(
                                onClick = { stopPing() },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = c.errorContainer,
                                    contentColor = c.onErrorContainer,
                                ),
                            ) {
                                Icon(Icons.Rounded.Stop, stringResource(R.string.ping_stop), Modifier.size(20.dp))
                            }
                        }

                        if (importing) {
                            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                LoadingIndicator(Modifier.size(26.dp))
                            }
                        } else {
                            // Expressive Vibrant Add Subscription Menu
                            Box(Modifier.padding(end = 6.dp)) {
                                FilledTonalIconButton(
                                    onClick = { addMenuOpen = true },
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = c.primaryContainer,
                                        contentColor = c.onPrimaryContainer,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.Add, stringResource(R.string.add))
                                }
                                AddSubscriptionMenu(
                                    expanded = addMenuOpen,
                                    onDismiss = { addMenuOpen = false },
                                    onClipboard = { addMenuOpen = false; import(clipboardText(ctx)) },
                                    onScan = { addMenuOpen = false; scanLaunch() },
                                    onManual = { addMenuOpen = false; manual = true },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            AnimatedVisibility(visible = searching) {
                ExpressiveTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .focusRequester(searchFocus),
                    placeholder = stringResource(R.string.search_servers),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(20.dp)) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, null, Modifier.size(18.dp))
                            }
                        }
                    } else null,
                )
            }
            if (subs.size > 1) {
                SubTabs(subs, page?.id) { id ->
                    scope.launch { pager.animateScrollToPage(subs.indexOfFirst { it.id == id }) }
                }
            }
            if (subs.isEmpty()) {
                EmptyState(onAdd = { addMenuOpen = true })
            } else {
                HorizontalPager(pager, Modifier.weight(1f), key = { subs.getOrNull(it)?.id ?: it }) { index ->
                    val sub = subs.getOrNull(index) ?: return@HorizontalPager
                    val servers = sortServers(sub.servers, app.prefs.sort, pings).filter { fuzzyMatch(it.name, searchQuery) }
                    val serverList: @Composable () -> Unit = {
                        LazyColumn(
                            Modifier.centeredContent(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                        ) {
                            item(key = "sub:" + sub.id) {
                                SubPanel(
                                    sub = sub,
                                    refreshing = sub.id in refreshing,
                                    onRefresh = { refresh(listOf(sub)) },
                                    onPing = { pingAllServers(sub) },
                                    onDelete = {
                                        Store.removeSub(sub.id)
                                        scope.launch {
                                            val r = snack.showSnackbar(
                                                ctx.getString(R.string.sub_deleted, sub.title.ifEmpty { ctx.getString(R.string.manual_group) }),
                                                ctx.getString(R.string.undo),
                                            )
                                            if (r == SnackbarResult.ActionPerformed) Store.putSub(sub)
                                        }
                                    },
                                    onSettings = { settingsSub = it },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                            sub.auto?.let { a ->
                                item(key = a.key) {
                                    ServerRow(
                                        s = a,
                                        first = true,
                                        last = true,
                                        selected = a.key == app.selected?.key,
                                        ping = null,
                                        modifier = Modifier.animateItem().padding(bottom = 10.dp),
                                    ) {
                                        if (a.key != app.selected?.key) {
                                            Store.prefs { it.copy(selected = a.key) }
                                            SecurifyVpn.restartIfOn(ctx)
                                        }
                                    }
                                }
                            }
                            itemsIndexed(servers, key = { _, s -> sub.id + "/" + s.key }) { i, s ->
                                ServerRow(
                                    s = s,
                                    first = i == 0,
                                    last = i == servers.lastIndex,
                                    selected = s.key == app.selected?.key,
                                    ping = pings[s.key],
                                    onRename = if (sub.id == MANUAL_ID) ({ renameServer = s }) else null,
                                    onDelete = if (sub.id == MANUAL_ID) {
                                        {
                                            val prevSub = sub
                                            val prevSelected = app.prefs.selected
                                            val wasSelected = s.key == app.selected?.key
                                            Store.removeManualEntry(s.key)
                                            if (wasSelected) SecurifyVpn.restartIfOn(ctx)
                                            scope.launch {
                                                val r = snack.showSnackbar(
                                                    ctx.getString(R.string.server_deleted, s.name),
                                                    ctx.getString(R.string.undo),
                                                )
                                                if (r == SnackbarResult.ActionPerformed) {
                                                    Store.putSub(prevSub)
                                                    if (prevSelected != null) {
                                                        Store.prefs { it.copy(selected = prevSelected) }
                                                    }
                                                }
                                            }
                                        }
                                    } else null,
                                    modifier = Modifier
                                        .animateItem()
                                        .padding(bottom = if (i == servers.lastIndex) 0.dp else ListItemDefaults.SegmentedGap),
                                ) {
                                    if (s.key != app.selected?.key) {
                                        Store.prefs { it.copy(selected = s.key) }
                                        SecurifyVpn.restartIfOn(ctx)
                                    }
                                }
                            }
                        }
                    }
                    if (sub.url.isNotEmpty()) {
                        val ptrState = rememberPullToRefreshState()
                        PullToRefreshBox(
                            isRefreshing = sub.id in refreshing,
                            onRefresh = { if (sub.id !in refreshing) refresh(listOf(sub)) },
                            state = ptrState,
                            modifier = Modifier.fillMaxSize(),
                            indicator = {
                                PullToRefreshDefaults.LoadingIndicator(
                                    state = ptrState,
                                    isRefreshing = sub.id in refreshing,
                                    modifier = Modifier.align(Alignment.TopCenter),
                                )
                            },
                        ) {
                            serverList()
                        }
                    } else {
                        serverList()
                    }
                }
            }
        }
    }

    if (manual) ManualDialog(onDismiss = { manual = false }) { manual = false; import(it) }

    importText?.let { text ->
        importText = null
        runImport(text)
    }

    settingsSub?.let { sub ->
        SubSettingsDialog(
            title = stringResource(R.string.sub_settings),
            initial = sub,
            onDismiss = { settingsSub = null },
            onSave = { name, url ->
                val updated = sub.renamed(name).copy(url = url)
                Store.putSub(updated)
                settingsSub = null
                if (updated.url != sub.url && updated.url.isNotEmpty()) refresh(listOf(updated))
            },
        )
    }

    renameServer?.let { server ->
        RenameServerDialog(
            initialName = server.name,
            onDismiss = { renameServer = null },
            onSave = { newName ->
                Store.renameManualEntry(server.key, newName)
                renameServer = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AddSubscriptionMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onClipboard: () -> Unit,
    onScan: () -> Unit,
    onManual: () -> Unit,
) {
    DropdownMenuPopup(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(0, 2),
            containerColor = MenuDefaults.groupVibrantContainerColor,
        ) {
            DropdownMenuItem(
                onClick = onClipboard,
                text = { Text(stringResource(R.string.import_clipboard)) },
                shape = MenuDefaults.leadingItemShape,
                leadingIcon = { Icon(Icons.Rounded.ContentPaste, null, Modifier.size(20.dp)) },
                colors = MenuDefaults.itemVibrantColors(),
            )
            DropdownMenuItem(
                onClick = onScan,
                text = { Text(stringResource(R.string.import_qr)) },
                shape = MenuDefaults.trailingItemShape,
                leadingIcon = { Icon(Icons.Rounded.QrCodeScanner, null, Modifier.size(20.dp)) },
                colors = MenuDefaults.itemVibrantColors(),
            )
        }
        Spacer(Modifier.height(MenuDefaults.GroupSpacing))
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(1, 2),
            containerColor = MenuDefaults.groupStandardContainerColor,
        ) {
            DropdownMenuItem(
                onClick = onManual,
                text = { Text(stringResource(R.string.import_manual)) },
                shape = MenuDefaults.standaloneItemShape,
                leadingIcon = { Icon(Icons.Rounded.EditNote, null, Modifier.size(20.dp)) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SortAndPingMenu(
    expanded: Boolean,
    currentSort: SortMode,
    currentPing: PingMethod,
    onDismiss: () -> Unit,
    onSort: (SortMode) -> Unit,
    onPingMethod: (PingMethod) -> Unit,
) {
    var showPingSubmenu by remember(expanded) { mutableStateOf(false) }
    val sortItems = listOf(
        SortMode.ORIGIN to R.string.sort_origin,
        SortMode.NAME to R.string.sort_name,
        SortMode.PING to R.string.sort_ping,
    )
    val pingItems = listOf(
        PingMethod.TCP to "TCP",
        PingMethod.ICMP to "ICMP",
        PingMethod.REAL to stringResource(R.string.ping_real),
    )

    DropdownMenuPopup(expanded = expanded, onDismissRequest = onDismiss) {
        val groupCount = if (showPingSubmenu) 3 else 2
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(0, groupCount),
            containerColor = MenuDefaults.groupStandardContainerColor,
        ) {
            MenuDefaults.DropdownMenuGroupLabel {
                Text(
                    stringResource(R.string.sort),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            sortItems.forEachIndexed { idx, (mode, labelRes) ->
                val selected = mode == currentSort
                SelectableDropdownMenuItem(
                    selected = selected,
                    onClick = { onSort(mode) },
                    text = { Text(stringResource(labelRes)) },
                    shapes = MenuDefaults.itemShape(idx, sortItems.size),
                    colors = MenuDefaults.selectableItemColors(),
                    trailingContent = if (selected) {
                        { Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) }
                    } else null,
                )
            }
        }
        Spacer(Modifier.height(MenuDefaults.GroupSpacing))
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(1, groupCount),
            containerColor = MenuDefaults.groupStandardContainerColor,
        ) {
            val chevronRot by animateFloatAsState(if (showPingSubmenu) 90f else 0f, label = "pingSubRot")
            DropdownMenuItem(
                onClick = { showPingSubmenu = !showPingSubmenu },
                text = { Text(stringResource(R.string.ping_method)) },
                shape = MenuDefaults.standaloneItemShape,
                leadingIcon = { Icon(Icons.Rounded.Speed, null, Modifier.size(20.dp)) },
                trailingContent = {
                    Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp).rotate(chevronRot))
                },
            )
        }
        if (showPingSubmenu) {
            Spacer(Modifier.height(MenuDefaults.GroupSpacing))
            DropdownMenuGroup(
                shapes = MenuDefaults.groupShape(2, groupCount),
                containerColor = MenuDefaults.groupVibrantContainerColor,
            ) {
                pingItems.forEachIndexed { idx, (method, label) ->
                    val selected = method == currentPing
                    SelectableDropdownMenuItem(
                        selected = selected,
                        onClick = { onPingMethod(method) },
                        text = { Text(label) },
                        shapes = MenuDefaults.itemShape(idx, pingItems.size),
                        colors = MenuDefaults.selectableItemVibrantColors(),
                        trailingContent = if (selected) {
                            { Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) }
                        } else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun SubSettingsDialog(
    title: String,
    initial: Sub,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember(initial.id) { mutableStateOf(initial.title) }
    var url by remember(initial.id) { mutableStateOf(initial.url) }
    val validUrl = initial.url.isEmpty() || url.trim().let { it.startsWith("http://") || it.startsWith("https://") }

    AppDialog(title = title, onDismiss = onDismiss) {
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            ExpressiveTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.sub_name),
                singleLine = true,
            )
            if (initial.url.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                ExpressiveTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.sub_url),
                    singleLine = true,
                )
            }
        }
        DialogButtons(
            confirm = stringResource(R.string.save),
            enabled = validUrl,
            onConfirm = { onSave(name, url.trim()) },
            onDismiss = onDismiss,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SubTabs(subs: List<Sub>, current: String?, onSelect: (String) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val c = MaterialTheme.colorScheme
    var order by remember(subs) { mutableStateOf(subs) }
    val rowState = rememberLazyListState()
    LaunchedEffect(current) {
        val i = order.indexOfFirst { it.id == current }
        val info = rowState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == i }
        if (i >= 0 && (item == null || item.offset < 0 || item.offset + item.size > info.viewportEndOffset)) rowState.animateScrollToItem(i)
    }
    val reorder = rememberReorderableLazyListState(rowState) { from, to ->
        order = order.toMutableList().apply { add(to.index, removeAt(from.index)) }
        haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }
    LazyRow(
        state = rowState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(order, key = { it.id }) { s ->
            ReorderableItem(reorder, key = s.id) { dragging ->
                val scale by animateFloatAsState(if (dragging) 1.06f else 1f, label = "tabDragScale")
                val selected = s.id == current
                val corner by animateDpAsState(
                    targetValue = if (selected) 50.dp else 14.dp,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "tabCorner",
                )
                val shape = RoundedCornerShape(corner)
                Surface(
                    onClick = { onSelect(s.id) },
                    shape = shape,
                    color = if (selected) c.primary else adaptiveContainerColor(c.surfaceContainerHigh),
                    contentColor = if (selected) c.onPrimary else c.onSurface,
                    modifier = Modifier
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .longPressDraggableHandle(
                            onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                            onDragStopped = { Store.reorderSubs(order.map { it.id }) },
                        ),
                ) {
                    Text(
                        subTitle(s),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .widthIn(max = 180.dp)
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}

fun sortServers(list: List<Server>, sort: SortMode, pings: Map<String, Long>): List<Server> = when (sort) {
    SortMode.ORIGIN -> list
    SortMode.NAME -> list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    SortMode.PING -> list.sortedBy { s -> pings[s.key]?.takeIf { it >= 0 } ?: Long.MAX_VALUE }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmptyState(onAdd: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(104.dp)
                .clip(MaterialShapes.Flower.toShape())
                .background(c.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Dns, null, Modifier.size(42.dp), tint = c.onPrimaryContainer)
        }
        Text(
            stringResource(R.string.empty_title),
            style = MaterialTheme.typography.headlineSmall,
            color = c.onSurface,
            modifier = Modifier.padding(top = 22.dp),
        )
        Text(
            stringResource(R.string.empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = c.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        Button(
            onClick = onAdd,
            modifier = Modifier.padding(top = 22.dp),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
        ) {
            Icon(Icons.Rounded.Add, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.add_subscription))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SubPanel(
    sub: Sub,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onPing: () -> Unit,
    onDelete: () -> Unit,
    onSettings: (Sub) -> Unit,
    modifier: Modifier,
) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val info = sub.info
    var menu by remember { mutableStateOf(false) }
    var qr by remember { mutableStateOf(false) }
    if (qr) QrDialog(subTitle(sub), sub.url) { qr = false }

    Column(
        modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 10.dp)
            .glassSurface(RoundedCornerShape(26.dp), c.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    subTitle(sub),
                    style = MaterialTheme.typography.titleLarge,
                    color = c.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val updated = if (sub.updatedAt > 0) " · " + DateUtils.getRelativeTimeSpanString(sub.updatedAt) else ""
                Text(
                    pluralStringResource(R.plurals.servers, sub.servers.size, sub.servers.size) + updated,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            FilledTonalIconButton(
                onClick = onPing,
                enabled = sub.servers.isNotEmpty(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = c.secondaryContainer,
                    contentColor = c.onSecondaryContainer,
                ),
            ) {
                Icon(Icons.Rounded.Speed, stringResource(R.string.ping_all), Modifier.size(20.dp))
            }
            if (sub.url.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                if (refreshing) {
                    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                        LoadingIndicator(Modifier.size(24.dp))
                    }
                } else {
                    FilledTonalIconButton(
                        onClick = onRefresh,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = c.secondaryContainer,
                            contentColor = c.onSecondaryContainer,
                        ),
                    ) {
                        Icon(Icons.Rounded.Refresh, stringResource(R.string.refresh), Modifier.size(20.dp))
                    }
                }
            }
            Box {
                IconButton(
                    onClick = { menu = true },
                    colors = IconButtonDefaults.iconButtonColors(contentColor = c.onSurfaceVariant),
                ) {
                    Icon(Icons.Rounded.MoreVert, null, tint = c.onSurfaceVariant)
                }
                SubOverflowMenu(
                    expanded = menu,
                    sub = sub,
                    onDismiss = { menu = false },
                    onQr = { qr = true },
                    onSettings = { onSettings(sub) },
                    onDelete = onDelete,
                )
            }
        }
        info.announce?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        val used = info.upload + info.download
        if (info.total > 0) {
            val fraction = (used.toFloat() / info.total).coerceIn(0f, 1f)
            LinearWavyProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                color = if (fraction > 0.9f) c.error else c.primary,
                trackColor = c.surfaceContainerHighest,
            )
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.traffic_left, ctx.bytes((info.total - used).coerceAtLeast(0))),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = c.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(R.string.traffic_of, ctx.bytes(used), ctx.bytes(info.total)),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = c.onSurfaceVariant,
                )
            }
        } else if (sub.url.isNotEmpty() && used > 0) {
            Text(
                stringResource(R.string.traffic_unlimited, ctx.bytes(used)),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = c.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        if (info.expire > 0) {
            val ms = info.expire * 1000
            val days = ((ms - System.currentTimeMillis()) / DateUtils.DAY_IN_MILLIS).toInt()
            val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ms))
            Text(
                if (ms < System.currentTimeMillis()) stringResource(R.string.expired, date)
                else stringResource(R.string.expires, date) + " · " + pluralStringResource(R.plurals.days_left, days, days),
                style = MaterialTheme.typography.labelMedium,
                color = if (days < 3) c.error else c.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/**
 * M3E Grouped Overflow Menu with an expandable Export/Share submenu.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SubOverflowMenu(
    expanded: Boolean,
    sub: Sub,
    onDismiss: () -> Unit,
    onQr: () -> Unit,
    onSettings: () -> Unit,
    onDelete: () -> Unit,
) {
    val ctx = LocalContext.current
    val info = sub.info
    val c = MaterialTheme.colorScheme
    var exportExpanded by remember(expanded) { mutableStateOf(false) }

    fun act(f: () -> Unit) {
        onDismiss()
        f()
    }

    val hasLinks = info.supportUrl != null || info.webPageUrl != null
    val hasUrl = sub.url.isNotEmpty()
    val groups = mutableListOf<String>().apply {
        if (hasUrl) add("exportTrigger")
        if (hasUrl && exportExpanded) add("exportSubmenu")
        if (hasLinks) add("links")
        add("manage")
    }

    DropdownMenuPopup(expanded = expanded, onDismissRequest = onDismiss) {
        groups.forEachIndexed { gIdx, tag ->
            if (gIdx > 0) Spacer(Modifier.height(MenuDefaults.GroupSpacing))
            when (tag) {
                "exportTrigger" -> {
                    val rot by animateFloatAsState(if (exportExpanded) 180f else 0f, label = "exportSubRot")
                    DropdownMenuGroup(
                        shapes = MenuDefaults.groupShape(gIdx, groups.size),
                        containerColor = MenuDefaults.groupStandardContainerColor,
                    ) {
                        DropdownMenuItem(
                            onClick = { exportExpanded = !exportExpanded },
                            text = { Text(stringResource(R.string.submenu_export)) },
                            shape = MenuDefaults.standaloneItemShape,
                            leadingIcon = { Icon(Icons.Rounded.Share, null, Modifier.size(20.dp)) },
                            trailingContent = { Icon(Icons.Rounded.ExpandMore, null, Modifier.size(18.dp).rotate(rot)) },
                        )
                    }
                }
                "exportSubmenu" -> {
                    DropdownMenuGroup(
                        shapes = MenuDefaults.groupShape(gIdx, groups.size),
                        containerColor = MenuDefaults.groupVibrantContainerColor,
                    ) {
                        DropdownMenuItem(
                            onClick = { act { copyText(ctx, sub.title, sub.url, sensitive = true) } },
                            text = { Text(stringResource(R.string.copy_link)) },
                            shape = MenuDefaults.leadingItemShape,
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(20.dp)) },
                            colors = MenuDefaults.itemVibrantColors(),
                        )
                        DropdownMenuItem(
                            onClick = { act { shareText(ctx, sub.url) } },
                            text = { Text(stringResource(R.string.share)) },
                            shape = MenuDefaults.middleItemShape,
                            leadingIcon = { Icon(Icons.Rounded.Share, null, Modifier.size(20.dp)) },
                            colors = MenuDefaults.itemVibrantColors(),
                        )
                        DropdownMenuItem(
                            onClick = { act(onQr) },
                            text = { Text(stringResource(R.string.show_qr)) },
                            shape = MenuDefaults.middleItemShape,
                            leadingIcon = { Icon(Icons.Rounded.QrCode2, null, Modifier.size(20.dp)) },
                            colors = MenuDefaults.itemVibrantColors(),
                        )
                        DropdownMenuItem(
                            onClick = { act { copyText(ctx, "HWID", Subs.hwid(sub.url)) } },
                            text = { Text(stringResource(R.string.copy_hwid)) },
                            shape = MenuDefaults.trailingItemShape,
                            leadingIcon = { Icon(Icons.Rounded.Fingerprint, null, Modifier.size(20.dp)) },
                            colors = MenuDefaults.itemVibrantColors(),
                        )
                    }
                }
                "links" -> {
                    DropdownMenuGroup(
                        shapes = MenuDefaults.groupShape(gIdx, groups.size),
                        containerColor = MenuDefaults.groupStandardContainerColor,
                    ) {
                        val linkItems = listOfNotNull(
                            info.supportUrl?.let { Triple(R.string.sub_support, Icons.AutoMirrored.Rounded.HelpOutline, it) },
                            info.webPageUrl?.let { Triple(R.string.sub_web, Icons.Rounded.Language, it) },
                        )
                        linkItems.forEachIndexed { i, (labelRes, icon, url) ->
                            val itemShape = when {
                                linkItems.size == 1 -> MenuDefaults.standaloneItemShape
                                i == 0 -> MenuDefaults.leadingItemShape
                                i == linkItems.lastIndex -> MenuDefaults.trailingItemShape
                                else -> MenuDefaults.middleItemShape
                            }
                            DropdownMenuItem(
                                onClick = { act { openUri(ctx, url) } },
                                text = { Text(stringResource(labelRes)) },
                                shape = itemShape,
                                leadingIcon = { Icon(icon, null, Modifier.size(20.dp)) },
                            )
                        }
                    }
                }
                "manage" -> {
                    DropdownMenuGroup(
                        shapes = MenuDefaults.groupShape(gIdx, groups.size),
                        containerColor = MenuDefaults.groupStandardContainerColor,
                    ) {
                        DropdownMenuItem(
                            onClick = { act(onSettings) },
                            text = { Text(stringResource(R.string.sub_settings)) },
                            shape = MenuDefaults.leadingItemShape,
                            leadingIcon = { Icon(Icons.Rounded.Settings, null, Modifier.size(20.dp)) },
                        )
                        DropdownMenuItem(
                            onClick = { act(onDelete) },
                            text = { Text(stringResource(R.string.delete), color = c.error) },
                            shape = MenuDefaults.trailingItemShape,
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(20.dp), tint = c.error) },
                        )
                    }
                }
            }
        }
    }
}

private fun openUri(ctx: Context, url: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ServerRow(
    s: Server,
    first: Boolean,
    last: Boolean,
    selected: Boolean,
    ping: Long?,
    modifier: Modifier,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val auto = s.group.isNotEmpty()
    var menu by remember { mutableStateOf(false) }
    var qr by remember { mutableStateOf(false) }
    if (qr) QrDialog(s.name, s.key) { qr = false }

    val topCorner by animateDpAsState(
        targetValue = if (selected || first) 24.dp else 6.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "srvTop",
    )
    val bottomCorner by animateDpAsState(
        targetValue = if (selected || last) 24.dp else 6.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "srvBot",
    )
    val shape = RoundedCornerShape(
        topStart = topCorner,
        topEnd = topCorner,
        bottomStart = bottomCorner,
        bottomEnd = bottomCorner,
    )
    val bgColor = if (selected) c.primaryContainer else c.surfaceContainer
    val titleColor = if (selected) c.onPrimaryContainer else c.onSurface
    val subColor = if (selected) c.onPrimaryContainer.copy(alpha = 0.78f) else c.onSurfaceVariant

    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .glassSurface(shape = shape, color = bgColor, alphaMultiplier = if (selected) 1.08f else 1f)
                .combinedClickable(onLongClick = if (auto) null else ({ menu = true }), onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProtocolBadge(s.protocol, selected)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(
                    if (auto) stringResource(R.string.auto) else s.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (auto) stringResource(R.string.auto_hint, s.group.size)
                    else listOf(protocolLabel(s.protocol), s.transport, s.security)
                        .filter { it.isNotEmpty() && it != "none" }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = subColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PingLabel(ping)
        }

        DropdownMenuPopup(expanded = menu, onDismissRequest = { menu = false }) {
            val hasManage = onRename != null || onDelete != null
            val groupCount = if (hasManage) 2 else 1
            DropdownMenuGroup(
                shapes = MenuDefaults.groupShape(0, groupCount),
                containerColor = MenuDefaults.groupStandardContainerColor,
            ) {
                MenuDefaults.DropdownMenuGroupLabel {
                    Text(
                        s.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                        color = c.onSurfaceVariant,
                    )
                }
                DropdownMenuItem(
                    onClick = { menu = false; copyText(ctx, s.name, s.key, sensitive = true) },
                    text = { Text(stringResource(R.string.copy_link)) },
                    shape = MenuDefaults.leadingItemShape,
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(20.dp)) },
                )
                DropdownMenuItem(
                    onClick = { menu = false; shareText(ctx, s.key) },
                    text = { Text(stringResource(R.string.share)) },
                    shape = MenuDefaults.middleItemShape,
                    leadingIcon = { Icon(Icons.Rounded.Share, null, Modifier.size(20.dp)) },
                )
                DropdownMenuItem(
                    onClick = { menu = false; qr = true },
                    text = { Text(stringResource(R.string.show_qr)) },
                    shape = MenuDefaults.trailingItemShape,
                    leadingIcon = { Icon(Icons.Rounded.QrCode2, null, Modifier.size(20.dp)) },
                )
            }
            if (hasManage) {
                Spacer(Modifier.height(MenuDefaults.GroupSpacing))
                DropdownMenuGroup(
                    shapes = MenuDefaults.groupShape(1, groupCount),
                    containerColor = MenuDefaults.groupStandardContainerColor,
                ) {
                    if (onRename != null) {
                        DropdownMenuItem(
                            onClick = { menu = false; onRename() },
                            text = { Text(stringResource(R.string.rename)) },
                            shape = if (onDelete != null) MenuDefaults.leadingItemShape else MenuDefaults.standaloneItemShape,
                            leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(20.dp)) },
                        )
                    }
                    if (onDelete != null) {
                        DropdownMenuItem(
                            onClick = { menu = false; onDelete() },
                            text = { Text(stringResource(R.string.delete), color = c.error) },
                            shape = if (onRename != null) MenuDefaults.trailingItemShape else MenuDefaults.standaloneItemShape,
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(20.dp), tint = c.error) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RenameServerDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by rememberSaveable(initialName) { mutableStateOf(initialName) }
    AppDialog(title = stringResource(R.string.rename_server), onDismiss = onDismiss) {
        ExpressiveTextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.sub_name),
            singleLine = true,
        )
        DialogButtons(
            confirm = stringResource(R.string.save),
            enabled = name.isNotBlank(),
            onConfirm = { onSave(name.trim()) },
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun ManualDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    AppDialog(
        title = stringResource(R.string.import_manual),
        summary = stringResource(R.string.manual_hint),
        onDismiss = onDismiss,
    ) {
        ExpressiveTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "https://… / vless://…",
            minLines = 3,
            maxLines = 8,
        )
        DialogButtons(
            confirm = stringResource(R.string.add),
            enabled = text.isNotBlank(),
            onConfirm = { onAdd(text) },
            onDismiss = onDismiss,
        )
    }
}
