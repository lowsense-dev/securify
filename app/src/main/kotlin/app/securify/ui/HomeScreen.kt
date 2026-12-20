package app.securify.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import app.securify.R
import app.securify.core.Store
import app.securify.core.VpnState
import app.securify.vpn.SecurifyVpn
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    modifier: Modifier,
    onToggle: () -> Unit,
    onServers: () -> Unit,
    onAppearance: () -> Unit,
) {
    val vpn by SecurifyVpn.state.collectAsState()
    val c = MaterialTheme.colorScheme

    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(top = 14.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_shield),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = c.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.onSurface,
                )
            }
            FilledTonalIconButton(
                onClick = onAppearance,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = adaptiveContainerColor(c.secondaryContainer, alphaMultiplier = 1.05f),
                    contentColor = c.onSecondaryContainer,
                ),
            ) {
                Icon(Icons.Rounded.Palette, stringResource(R.string.appearance), Modifier.size(20.dp))
            }
        }

        Spacer(Modifier.weight(1f))
        ConnectButton(vpn, onToggle)
        Spacer(Modifier.height(24.dp))
        StatusBlock(vpn)
        Spacer(Modifier.weight(1f))
        ServerCard(onServers)
        Spacer(Modifier.height(14.dp))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ConnectButton(state: VpnState, onClick: () -> Unit, size: Dp = 204.dp) {
    val on = state is VpnState.On
    val busy = state is VpnState.Connecting
    val failed = state is VpnState.Failed
    val c = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val idleToActiveMorph = remember { Morph(MaterialShapes.Circle, MaterialShapes.Cookie12Sided) }
    val idleToFailMorph = remember { Morph(MaterialShapes.Circle, MaterialShapes.Square) }
    val morphProgress by animateFloatAsState(
        targetValue = when {
            on -> 1f
            busy -> 0.58f
            failed -> 1f
            else -> 0f
        },
        animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "shieldMorph",
    )

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "shieldScale",
    )

    val infinite = rememberInfiniteTransition(label = "shieldLoop")
    val slowSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing)),
        label = "shieldSpin",
    )
    val haloPulse by infinite.animateFloat(
        initialValue = 1.04f,
        targetValue = 1.13f,
        animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Reverse),
        label = "haloPulse",
    )

    val rotation = when {
        on -> slowSpin
        busy -> slowSpin * 2.2f
        else -> 0f
    }
    val shape = remember(failed, morphProgress) {
        MorphingPolygonShape(
            morph = if (failed) idleToFailMorph else idleToActiveMorph,
            progress = morphProgress,
        )
    }

    val targetBg = when {
        on -> c.primary
        busy -> c.tertiaryContainer
        failed -> c.errorContainer
        else -> c.secondaryContainer
    }
    val targetFg = when {
        on -> c.onPrimary
        busy -> c.onTertiaryContainer
        failed -> c.onErrorContainer
        else -> c.onSecondaryContainer
    }
    val bg by animateColorAsState(targetBg, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "shieldBg")
    val fg by animateColorAsState(targetFg, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "shieldFg")
    val haloAlpha by animateFloatAsState(if (on) 0.24f else if (busy) 0.16f else 0f, label = "haloAlpha")
    val label = stringResource(if (on || busy) R.string.action_disconnect else R.string.action_connect)

    Box(Modifier.size(size + 36.dp), contentAlignment = Alignment.Center) {
        if (haloAlpha > 0.01f) {
            Box(
                Modifier
                    .size(size)
                    .graphicsLayer {
                        val s = if (on) haloPulse else 1.08f
                        scaleX = s
                        scaleY = s
                        rotationZ = rotation
                    }
                    .clip(shape)
                    .background(c.primary.copy(alpha = haloAlpha)),
            )
        }

        if (busy) {
            CircularWavyProgressIndicator(
                modifier = Modifier.size(size + 24.dp),
                color = c.primary,
                trackColor = c.primaryContainer.copy(alpha = 0.45f),
            )
        }

        Box(
            Modifier
                .size(size)
                .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClick()
                    },
                )
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            val badgeMod = if (on || failed || busy) {
                Modifier
                    .matchParentSize()
                    .graphicsLayer { rotationZ = rotation }
                    .clip(shape)
                    .background(bg, shape)
            } else {
                Modifier
                    .matchParentSize()
                    .graphicsLayer { rotationZ = rotation }
                    .glassSurface(shape = shape, color = bg, alphaMultiplier = 1.05f)
            }
            Box(badgeMod)
            if (busy) {
                LoadingIndicator(
                    modifier = Modifier.size(size * 0.36f),
                    color = fg,
                )
            } else {
                Icon(
                    painterResource(R.drawable.ic_shield),
                    contentDescription = null,
                    modifier = Modifier.size(size * 0.39f),
                    tint = fg,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatusBlock(state: VpnState) {
    val c = MaterialTheme.colorScheme
    val titleRes = when (state) {
        VpnState.Off -> R.string.status_off
        VpnState.Connecting -> R.string.status_connecting
        is VpnState.On -> R.string.status_on
        is VpnState.Failed -> R.string.status_failed
    }
    val online by SecurifyVpn.online.collectAsState()
    val broken = state is VpnState.Failed || (state is VpnState.On && !online)

    Column(
        Modifier.widthIn(max = 560.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(titleRes),
            style = MaterialTheme.typography.headlineMedium,
            color = if (broken) c.error else c.onSurface,
            textAlign = TextAlign.Center,
        )

        when (state) {
            is VpnState.On -> {
                val now by produceState(System.currentTimeMillis(), state.since) {
                    while (true) { value = System.currentTimeMillis(); delay(1000) }
                }
                val s = (now - state.since).coerceAtLeast(0) / 1000
                val timer = "%02d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)
                val pillBg = if (online) c.primaryContainer else c.errorContainer
                val pillFg = if (online) c.onPrimaryContainer else c.onErrorContainer

                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(pillBg)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Schedule, null, Modifier.size(15.dp), tint = pillFg)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (online) timer else "$timer · ${stringResource(R.string.status_no_link)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = pillFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            is VpnState.Failed -> {
                Text(
                    state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.error,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp, start = 8.dp, end = 8.dp),
                )
            }
            VpnState.Off -> {
                Text(
                    stringResource(R.string.status_off_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            VpnState.Connecting -> {}
        }

        AnimatedVisibility(
            visible = state is VpnState.On,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            ConnectionTelemetry()
        }
    }
}

@Composable
private fun ConnectionTelemetry() {
    val ctx = LocalContext.current
    val traffic by SecurifyVpn.traffic.collectAsState()
    val exit by SecurifyVpn.exit.collectAsState()
    val c = MaterialTheme.colorScheme

    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SpeedChip(
                icon = Icons.Rounded.ArrowUpward,
                speed = stringResource(R.string.speed, ctx.bytes(traffic.up)),
                total = ctx.bytes(traffic.upTotal),
                accentBg = c.primaryContainer,
                accentFg = c.onPrimaryContainer,
                modifier = Modifier.weight(1f),
            )
            SpeedChip(
                icon = Icons.Rounded.ArrowDownward,
                speed = stringResource(R.string.speed, ctx.bytes(traffic.down)),
                total = ctx.bytes(traffic.downTotal),
                accentBg = c.tertiaryContainer,
                accentFg = c.onTertiaryContainer,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            Modifier
                .glassSurface(CircleShape, c.surfaceContainer)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Public, null, Modifier.size(16.dp), tint = c.primary)
            Spacer(Modifier.width(8.dp))
            Text(
                exit ?: stringResource(R.string.exit_detecting),
                style = MaterialTheme.typography.labelMedium,
                color = c.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SpeedChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    speed: String,
    total: String,
    accentBg: androidx.compose.ui.graphics.Color,
    accentFg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier
            .glassSurface(RoundedCornerShape(20.dp), c.surfaceContainer)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(accentBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(17.dp), tint = accentFg)
        }
        Column(Modifier.padding(start = 10.dp)) {
            Text(
                speed,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = c.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                total,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = c.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ServerCard(onClick: () -> Unit) {
    val app by Store.state.collectAsState()
    val pings by Store.pings.collectAsState()
    val server = app.selected
    val c = MaterialTheme.colorScheme

    Row(
        Modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .glassSurface(RoundedCornerShape(24.dp), c.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (server == null) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(MaterialShapes.Cookie9Sided.toShape())
                    .background(c.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Add, null, Modifier.size(22.dp), tint = c.onPrimaryContainer)
            }
            Text(
                stringResource(R.string.add_first_sub),
                Modifier.weight(1f).padding(start = 14.dp),
                style = MaterialTheme.typography.titleMedium,
                color = c.onSurface,
            )
        } else {
            ProtocolBadge(server.protocol, selected = SecurifyVpn.isActive)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(
                    server.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (server.group.isNotEmpty()) stringResource(R.string.auto_hint, server.group.size)
                    else app.subs.firstOrNull { s -> s.servers.any { it.key == server.key } }?.let { subTitle(it) }.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PingLabel(pings[server.key])
        }
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            modifier = Modifier.padding(start = 8.dp).size(22.dp),
            tint = c.onSurfaceVariant,
        )
    }
}
