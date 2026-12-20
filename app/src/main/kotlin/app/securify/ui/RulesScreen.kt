package app.securify.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import app.securify.R
import app.securify.core.Store

@Composable
fun RulesScreen(onBack: () -> Unit) {
    val start = Store.state.value.prefs
    var proxy by rememberSaveable { mutableStateOf(start.proxyRules) }
    var direct by rememberSaveable { mutableStateOf(start.directRules) }
    var block by rememberSaveable { mutableStateOf(start.blockRules) }
    val close = {
        Store.prefs { it.copy(proxyRules = proxy.trim(), directRules = direct.trim(), blockRules = block.trim()) }
        onBack()
    }
    BackHandler(onBack = close)
    val c = MaterialTheme.colorScheme
    val mono = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = c.onBackground,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.rules),
                navigationIcon = {
                    IconButton(onClick = close) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.close))
                    }
                },
                actions = {
                    FilledTonalIconButton(
                        onClick = close,
                        modifier = Modifier.padding(end = 6.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = c.primaryContainer,
                            contentColor = c.onPrimaryContainer,
                        ),
                    ) {
                        Icon(Icons.Rounded.Check, stringResource(R.string.save))
                    }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .centeredContent()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            Text(
                stringResource(R.string.rules_hint),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .glassSurface(RoundedCornerShape(20.dp), c.surfaceContainer)
                    .padding(14.dp),
            )
            listOf(
                Triple(R.string.rules_proxy, proxy) { v: String -> proxy = v },
                Triple(R.string.rules_direct, direct) { v: String -> direct = v },
                Triple(R.string.rules_block, block) { v: String -> block = v },
            ).forEach { (label, value, set) ->
                SectionTitle(stringResource(label))
                ExpressiveTextField(
                    value = value,
                    onValueChange = set,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    textStyle = mono,
                )
            }
        }
    }
}

fun ruleCount(text: String) = text.lines().count { it.isNotBlank() && !it.trim().startsWith("#") }
