package com.chetrao.figoobd.ui.shell

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.icon.outlined.AutoAwesome
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import com.chetrao.figoobd.core.designsystem.icon.outlined.DirectionsCar
import com.chetrao.figoobd.core.designsystem.icon.outlined.FolderOpen
import com.chetrao.figoobd.core.designsystem.icon.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Home
import com.chetrao.figoobd.core.designsystem.icon.outlined.Route
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import com.chetrao.figoobd.core.designsystem.theme.CarPulseTheme
import androidx.compose.foundation.isSystemInDarkTheme

// The host supplies the same car-scoped chat to every tab. Previews have no navigation.
internal val LocalAskAI = staticCompositionLocalOf<() -> Unit> { {} }
internal val tabPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp)

/** The five top-level destinations. "Car file" holds service history, documents and fuel. */
enum class Tab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Outlined.Home),
    Trips("Trips", Icons.Outlined.Route),
    Health("Health", Icons.Outlined.HealthAndSafety),
    CarFile("Car file", Icons.Outlined.FolderOpen),
    Garage("Garage", Icons.Outlined.DirectionsCar),
}

/**
 * Top-level frame: bottom bar on phones, navigation rail on tablets and landscape
 * (NavigationSuiteScaffold picks from the window size).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(
    selected: Tab,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onSelect: (Tab) -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (Modifier) -> Unit,
) {
    NavigationSuiteScaffold(
        modifier = modifier,
        navigationSuiteItems = {
            Tab.entries.forEach { tab ->
                item(
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    icon = { Icon(tab.icon, contentDescription = null) },
                    label = { Text(tab.label) },
                )
            }
        },
    ) {
        Scaffold(
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = LocalAskAI.current,
                    modifier = Modifier.semantics { contentDescription = "Ask AI" },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                    text = { Text("Ask AI") },
                )
            },
            topBar = {
                TopAppBar(
                    title = {
                        androidx.compose.foundation.layout.Column {
                            Text(title, style = MaterialTheme.typography.headlineSmall)
                            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    actions = actions,
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            },
            containerColor = MaterialTheme.colorScheme.background,
        ) { padding -> content(Modifier.fillMaxSize().padding(padding)) }
    }
}

/** A pushed screen (detail, editor, chat): back arrow, no tab bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailShell(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (Modifier) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    androidx.compose.foundation.layout.Column {
                        Text(title, style = MaterialTheme.typography.titleLarge)
                        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") } },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = bottomBar,
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding -> content(Modifier.fillMaxSize().padding(padding)) }
}

/** Theme wrapper for screen previews (follows the preview's dark-mode setting). */
@Composable
fun ScreenPreview(content: @Composable () -> Unit) {
    CarPulseTheme(darkTheme = isSystemInDarkTheme()) { content() }
}

internal val SettingsIcon = Icons.Outlined.Settings
