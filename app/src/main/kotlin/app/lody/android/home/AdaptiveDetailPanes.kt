package app.lody.android.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.lody.android.R
import app.lody.android.auth.Workspace
import app.lody.android.auth.WorkspaceContentMode
import app.lody.android.create.CreationService
import app.lody.android.designsystem.LocalLodyBackdrop
import app.lody.android.designsystem.LocalLodyGlassPage
import app.lody.android.designsystem.LodyBarIconButton
import app.lody.android.designsystem.LodyIconButton
import app.lody.android.designsystem.LodyIconSize
import app.lody.android.designsystem.LodyIcons
import app.lody.android.designsystem.LodyLayout
import app.lody.android.designsystem.LodyMotion
import app.lody.android.designsystem.LodySize
import app.lody.android.designsystem.LodySpacing
import app.lody.android.designsystem.LodyTheme
import app.lody.android.designsystem.lodyBackdropSource
import app.lody.android.designsystem.lodyFloatingCapsule
import app.lody.android.designsystem.rememberLodyBackdrop
import app.lody.android.runtime.RuntimeScope
import app.lody.android.schedules.ScheduleEditorScreen
import app.lody.android.schedules.ScheduleService
import app.lody.android.schedules.SchedulesList
import app.lody.android.schedules.rememberSchedulesState
import kotlinx.coroutines.launch

private const val DETAIL_NEW_SCHEDULE = "+"

/** Standard top-bar button toggling the Chats sidebar in Wide, Tall, and Book-inspector layouts. */
@Composable
internal fun SidebarToggleButton(
    sidebarVisible: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LodyTheme.colors
    val label = stringResource(if (sidebarVisible) R.string.adaptive_sidebar_hide else R.string.adaptive_sidebar_show)
    LodyIconButton(
        onClick = onToggle,
        modifier = modifier.semantics { contentDescription = label },
    ) {
        Icon(
            LodyIcons.PanelLeft,
            contentDescription = null,
            tint = colors.iconPrimary,
            modifier = Modifier.size(LodyIconSize.md),
        )
    }
}

/** Empty detail surface matching iOS `HomeController.placeholder()` when no conversation is selected. */
@Composable
internal fun AdaptiveDetailPlaceholder(
    showSidebarToggle: Boolean,
    sidebarVisible: Boolean,
    onToggleSidebar: () -> Unit,
) {
    val colors = LodyTheme.colors
    val type = LodyTheme.typography
    Box(
        Modifier
            .fillMaxSize()
            .background(colors.bgBase),
    ) {
        if (showSidebarToggle) {
            val toggleLabel = stringResource(if (sidebarVisible) R.string.adaptive_sidebar_hide else R.string.adaptive_sidebar_show)
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Start))
                    .padding(horizontal = LodySpacing.sm, vertical = LodySpacing.sm),
            ) {
                LodyIconButton(
                    onClick = onToggleSidebar,
                    modifier = Modifier.size(LodySize.touchTarget).semantics { contentDescription = toggleLabel },
                ) {
                    Box(
                        Modifier
                            .size(LodySize.controlMd)
                            .lodyFloatingCapsule(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            LodyIcons.PanelLeft,
                            contentDescription = null,
                            tint = colors.iconPrimary,
                            modifier = Modifier.size(LodyIconSize.md),
                        )
                    }
                }
            }
        }
        Column(
            Modifier
                .align(Alignment.Center)
                .padding(horizontal = LodySpacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LodySpacing.sm),
        ) {
            Icon(
                LodyIcons.Sessions,
                contentDescription = null,
                tint = colors.iconTertiary,
                modifier = Modifier.size(LodyIconSize.xl),
            )
            Text(
                stringResource(R.string.adaptive_detail_title),
                style = type.headline,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.adaptive_detail_message),
                style = type.subhead,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Multi-pane host for Regular windows (`Wide`, `Book`, `Tall`):
 * - `Wide`: persistent collapsible leading sidebar + detail + optional docked right-hand inspector.
 * - `Book`: hinge-aligned split (`[Sidebar | Hinge | Detail]` by default; `[Detail | Hinge | Inspector]` when an inspector opens).
 * - `Tall`: full-width detail with an overlay leading drawer for the Chats sidebar.
 */
@Composable
internal fun AdaptiveRegularShell(
    layout: AdaptiveHomeLayout,
    visibility: AdaptivePaneVisibility,
    onDismissOverlayDrawer: () -> Unit,
    sidebar: @Composable () -> Unit,
    detail: @Composable () -> Unit,
    inspector: (@Composable () -> Unit)?,
) {
    val colors = LodyTheme.colors
    val startSafeInset = WindowInsets.safeDrawing.only(WindowInsetsSides.Start)
    val endSafeInset = WindowInsets.safeDrawing.only(WindowInsetsSides.End)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val bookStartHalfWidth = if (layout.isBook) {
        if (isRtl) (layout.widthDp - layout.hingeLeadingDp - layout.hingeGapDp).coerceAtLeast(0.dp)
        else layout.hingeLeadingDp
    } else 0.dp
    // Keep target non-zero while inline sidebar is shown in Book so flattening Book -> Wide never
    // starts from 0dp and drops a frame or disposes `chatListSlot`.
    val animatedSidebarWidth by animateDpAsState(
        targetValue = if (visibility.showSidebarInline) layout.sidebarWidthDp else 0.dp,
        animationSpec = tween(LodyMotion.baseMillis, easing = LodyMotion.standard),
        label = "adaptive-sidebar-width",
    )
    // Guarantee `sidebar()` (which may host `movableContentOf`) is never composed simultaneously in
    // both the inline slot and the overlay drawer during transition frames.
    val inlineSidebarMounted = when (layout.mode) {
        HomeLayoutMode.Wide -> !visibility.showSidebarOverlay && (visibility.showSidebarInline || animatedSidebarWidth > 0.dp)
        HomeLayoutMode.Book -> !visibility.bookInspectorSwap && !visibility.showSidebarOverlay
        else -> false
    }

    Box(Modifier.fillMaxSize().background(colors.bgBase)) {
        when (layout.mode) {
            HomeLayoutMode.Book -> {
                val hingeWidth = layout.hingeGapDp.coerceAtLeast(1.dp)
                val showingInspector = visibility.bookInspectorSwap && inspector != null
                Row(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .width(bookStartHalfWidth)
                            .fillMaxHeight()
                            .consumeWindowInsets(endSafeInset),
                    ) {
                        if (visibility.bookInspectorSwap) detail()
                        else if (inlineSidebarMounted) sidebar()
                    }
                    HingeSeparator(hingeWidth)
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .consumeWindowInsets(startSafeInset),
                    ) {
                        if (showingInspector) inspector() else detail()
                    }
                }
            }
            HomeLayoutMode.Wide -> {
                val showingInspector = visibility.showInspectorInline && inspector != null
                Row(Modifier.fillMaxSize()) {
                    if (inlineSidebarMounted) {
                        val effectiveWidth = if (visibility.showSidebarInline && animatedSidebarWidth <= 0.dp) {
                            layout.sidebarWidthDp
                        } else {
                            animatedSidebarWidth
                        }
                        Row(
                            Modifier
                                .width(effectiveWidth)
                                .fillMaxHeight()
                                .clipToBounds()
                                .consumeWindowInsets(endSafeInset),
                        ) {
                            Box(
                                Modifier
                                    .requiredWidth(layout.sidebarWidthDp)
                                    .fillMaxHeight(),
                            ) {
                                sidebar()
                            }
                        }
                        VerticalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(if (inlineSidebarMounted) Modifier.consumeWindowInsets(startSafeInset) else Modifier)
                            .then(if (showingInspector) Modifier.consumeWindowInsets(endSafeInset) else Modifier),
                    ) {
                        detail()
                    }
                    if (showingInspector) {
                        VerticalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                        Box(
                            Modifier
                                .weight(0.92f)
                                .fillMaxHeight()
                                .consumeWindowInsets(startSafeInset),
                        ) {
                            inspector()
                        }
                    }
                }
            }
            HomeLayoutMode.Tall -> {
                Box(Modifier.fillMaxSize()) {
                    detail()
                }
            }
            HomeLayoutMode.Compact, HomeLayoutMode.Tabletop -> {
                Box(Modifier.fillMaxSize()) {
                    detail()
                }
            }
        }

        // Overlay sidebar drawer for `Tall` mode, `Book` mode with open inspector, or `Wide` < 1120dp with open inspector.
        AnimatedVisibility(
            visible = visibility.showSidebarOverlay,
            enter = fadeIn(tween(LodyMotion.baseMillis)),
            exit = fadeOut(tween(LodyMotion.baseMillis)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(colors.overlayScrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissOverlayDrawer,
                    ),
            )
        }
        AnimatedVisibility(
            visible = visibility.showSidebarOverlay,
            enter = slideInHorizontally(tween(LodyMotion.baseMillis, easing = LodyMotion.standard)) { -it },
            exit = slideOutHorizontally(tween(LodyMotion.baseMillis, easing = LodyMotion.standard)) { -it },
        ) {
            val drawerWidth = if (layout.isBook) bookStartHalfWidth else AdaptiveHomeLayout.OverlayDrawerWidth
            Row(Modifier.fillMaxHeight()) {
                Box(
                    Modifier
                        .width(drawerWidth)
                        .fillMaxHeight()
                        .background(colors.bgBase)
                        .consumeWindowInsets(endSafeInset),
                ) {
                    if (!inlineSidebarMounted) sidebar()
                }
                VerticalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
            }
        }
        // Register fresh whenever the drawer opens so it outranks BackHandlers inside docked
        // inspectors or ChatScreen.
        if (visibility.showSidebarOverlay) {
            BackHandler { onDismissOverlayDrawer() }
        }
    }
}

/** Keeps content out of a physical fold crease; draws a subtle hairline when the fold has zero occlusion width. */
@Composable
private fun HingeSeparator(width: Dp) {
    val colors = LodyTheme.colors
    Box(
        Modifier
            .width(width)
            .fillMaxHeight()
            .background(colors.bgBase),
        contentAlignment = Alignment.Center,
    ) {
        VerticalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
    }
}

/**
 * Schedules hosted in the regular-width detail column (matching iOS `SchedulesController.inDetailColumn`):
 * plain title, sidebar toggle, search, and view menu without the workspace capsule or bottom bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdaptiveSchedulesDetailPane(
    state: ChatListUiState,
    schedules: ScheduleService?,
    creation: CreationService?,
    scope: RuntimeScope?,
    onSelectWorkspace: (Workspace) -> Unit,
    onOpenSession: (String) -> Unit,
    showSidebarToggle: Boolean,
    sidebarVisible: Boolean,
    onToggleSidebar: () -> Unit,
    scheduleEditorId: String?,
    onScheduleEditorIdChange: (String?) -> Unit,
) {
    val colors = LodyTheme.colors
    val snackbar = remember { SnackbarHostState() }
    val notices = rememberCoroutineScope()
    val notice: (String) -> Unit = { text -> notices.launch { snackbar.showSnackbar(text) } }
    val scheduleList = rememberSchedulesState(schedules, scope)
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var showFinished by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(scheduleList, state.sync) {
        scheduleList?.refresh()
    }
    BackHandler(enabled = searching) { searching = false; query = "" }

    val editing = scheduleEditorId
    if (editing != null && scheduleList != null) {
        ScheduleEditorScreen(
            scheduleList,
            editing.takeUnless { it == DETAIL_NEW_SCHEDULE },
            state.snapshot,
            creation,
            onClose = { onScheduleEditorIdChange(null) },
            onNotice = notice,
            onOpenSession = { onScheduleEditorIdChange(null); onOpenSession(it) },
        )
        return
    }

    val selectedWorkspace = state.workspaces.firstOrNull { it.id == state.workspaceId }
    val backdrop = rememberLodyBackdrop(colors.bgBase)
    CompositionLocalProvider(LocalLodyBackdrop provides backdrop, LocalLodyGlassPage provides colors.bgBase) {
        Scaffold(
            containerColor = colors.bgBase,
            contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                CompositionLocalProvider(LocalLodyBackdrop provides null) {
                    if (searching) {
                        SearchTopBar(query, onQueryChange = { query = it }, onClose = { searching = false; query = "" })
                    } else {
                        TopAppBar(
                            expandedHeight = LodySize.touchTarget + LodySpacing.sm,
                            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                            navigationIcon = {
                                if (showSidebarToggle) {
                                    SidebarToggleButton(sidebarVisible = sidebarVisible, onToggle = onToggleSidebar)
                                }
                            },
                            title = {
                                Text(
                                    stringResource(R.string.home_tab_schedules),
                                    style = LodyTheme.typography.headline,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            actions = {
                                val viewLabel = stringResource(R.string.home_view)
                                val searchLabel = stringResource(R.string.home_search)
                                Box(Modifier.padding(end = LodyLayout.screenPaddingX - LodySpacing.xs)) {
                                    Box {
                                        Row(
                                            modifier = Modifier
                                                .height(LodySize.touchTarget)
                                                .lodyFloatingCapsule()
                                                .padding(horizontal = LodySpacing.xxs),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(LodySpacing.md),
                                        ) {
                                            LodyBarIconButton(onClick = { menuOpen = true }, modifier = Modifier.semantics { contentDescription = viewLabel }) {
                                                Icon(LodyIcons.Filter, contentDescription = null, tint = colors.iconPrimary, modifier = Modifier.size(LodyIconSize.lg))
                                            }
                                            LodyBarIconButton(onClick = { searching = true }, modifier = Modifier.semantics { contentDescription = searchLabel }) {
                                                Icon(LodyIcons.Search, contentDescription = null, tint = colors.iconPrimary, modifier = Modifier.size(LodyIconSize.lg))
                                            }
                                        }
                                        ScheduleViewMenu(menuOpen, onDismiss = { menuOpen = false }, showFinished = showFinished) { showFinished = it }
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.bgBase, scrolledContainerColor = colors.bgBase),
                        )
                    }
                }
            },
        ) { padding ->
            if (selectedWorkspace?.contentMode != WorkspaceContentMode.PLAINTEXT) {
                Column(
                    Modifier.fillMaxSize().padding(padding).lodyBackdropSource(backdrop),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(state.placeholder, style = LodyTheme.typography.body, modifier = Modifier.padding(horizontal = LodySpacing.lg))
                    if (selectedWorkspace?.contentMode == WorkspaceContentMode.UNKNOWN) {
                        TextButton(onClick = { onSelectWorkspace(selectedWorkspace) }) { Text(stringResource(R.string.workspace_mode_retry)) }
                    }
                }
            } else {
                Box(Modifier.fillMaxSize().lodyBackdropSource(backdrop)) {
                    SchedulesList(
                        scheduleList,
                        if (searching) query else "",
                        showFinished,
                        { showFinished = true },
                        padding,
                        onOpen = { onScheduleEditorIdChange(it.scheduleId) },
                        onNew = { onScheduleEditorIdChange(DETAIL_NEW_SCHEDULE) },
                        onOpenSession = onOpenSession,
                        onNotice = notice,
                        snapshot = state.snapshot,
                    )
                }
            }
        }
    }
}

/** Settings and its sub-screens hosted in the regular-width detail pane. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdaptiveSettingsDetailPane(
    state: ChatListUiState,
    scope: RuntimeScope?,
    creation: CreationService?,
    agentProviders: AgentProviderService?,
    roleSettings: RoleSettingsService?,
    shortcutSettings: ShortcutSettingsService?,
    settingsCache: SettingsSnapshotStore?,
    githubSettings: GitHubSettingsService?,
    workspaceMembers: WorkspaceMembersService?,
    projectVisibility: ProjectVisibilityService?,
    onSelectWorkspace: (Workspace) -> Unit,
    onSignOut: () -> Unit,
    showSidebarToggle: Boolean,
    sidebarVisible: Boolean,
    onToggleSidebar: () -> Unit,
    settingsDestination: SettingsDestination?,
    onSettingsDestinationChange: (SettingsDestination?) -> Unit,
) {
    val colors = LodyTheme.colors
    val snackbar = remember { SnackbarHostState() }
    val notices = rememberCoroutineScope()
    val deferredMessage = stringResource(R.string.settings_deferred)

    when (settingsDestination) {
        SettingsDestination.Preferences -> PreferencesScreen(accountId = scope?.accountId, onBack = { onSettingsDestinationChange(null) })
        SettingsDestination.Shortcuts -> ShortcutsScreen(state, shortcutSettings, scope, settingsCache, onBack = { onSettingsDestinationChange(null) })
        SettingsDestination.GitHub -> GitHubSettingsScreen(githubSettings, scope, onBack = { onSettingsDestinationChange(null) })
        SettingsDestination.Members -> WorkspaceMembersScreen(workspaceMembers, scope, state.workspaces.firstOrNull { it.id == scope?.workspaceId }, onBack = { onSettingsDestinationChange(null) })
        SettingsDestination.Projects -> ProjectGroupsScreen(state, creation, scope, projectVisibility, settingsCache, onBack = { onSettingsDestinationChange(null) })
        SettingsDestination.Roles -> RolesScreen(state, roleSettings, scope, settingsCache, onBack = { onSettingsDestinationChange(null) })
        SettingsDestination.Agents -> AgentSettingsScreen(state, agentProviders, scope, onBack = { onSettingsDestinationChange(null) })
        null -> {
            Scaffold(
                containerColor = colors.bgBase,
                contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                snackbarHost = { SnackbarHost(snackbar) },
                topBar = {
                    TopAppBar(
                        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        navigationIcon = {
                            if (showSidebarToggle) {
                                SidebarToggleButton(sidebarVisible = sidebarVisible, onToggle = onToggleSidebar)
                            }
                        },
                        title = {
                            Text(
                                stringResource(R.string.home_tab_settings),
                                style = LodyTheme.typography.headline,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.bgBase, scrolledContainerColor = colors.bgBase),
                    )
                },
            ) { padding ->
                SettingsHome(
                    state = state,
                    padding = padding,
                    onSelectWorkspace = onSelectWorkspace,
                    onSignOut = onSignOut,
                    onAgents = { onSettingsDestinationChange(SettingsDestination.Agents) },
                    onPreferences = { onSettingsDestinationChange(SettingsDestination.Preferences) },
                    onRoles = { onSettingsDestinationChange(SettingsDestination.Roles) },
                    onShortcuts = { onSettingsDestinationChange(SettingsDestination.Shortcuts) },
                    onGitHub = { onSettingsDestinationChange(SettingsDestination.GitHub) },
                    onProjects = { onSettingsDestinationChange(SettingsDestination.Projects) },
                    onMembers = { onSettingsDestinationChange(SettingsDestination.Members) },
                    onDeferred = { notices.launch { snackbar.showSnackbar(deferredMessage) } },
                )
            }
        }
    }
}
