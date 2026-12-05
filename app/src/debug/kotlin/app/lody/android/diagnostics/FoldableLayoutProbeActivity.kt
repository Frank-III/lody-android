package app.lody.android.diagnostics

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import app.lody.android.auth.Workspace
import app.lody.android.auth.WorkspaceContentMode
import app.lody.android.auth.WorkspaceMember
import app.lody.android.chat.ChatHeader
import app.lody.android.chat.ChatLeadingChrome
import app.lody.android.chat.DockedInspectorFrame
import app.lody.android.designsystem.LodyButton
import app.lody.android.designsystem.LodyIconSize
import app.lody.android.designsystem.LodyIcons
import app.lody.android.designsystem.LodyRadius
import app.lody.android.designsystem.LodySpacing
import app.lody.android.designsystem.LodyTheme
import app.lody.android.home.AdaptiveDetailPlaceholder
import app.lody.android.home.AdaptiveRegularShell
import app.lody.android.home.ChatListModel
import app.lody.android.home.ChatListScreen
import app.lody.android.home.ChatListUiState
import app.lody.android.home.HingeFeature
import app.lody.android.home.HingeOrientation
import app.lody.android.home.HomeSyncState
import app.lody.android.home.HomeTab
import app.lody.android.home.SidebarToggleAction
import app.lody.android.home.rememberAdaptiveHomeLayout
import app.lody.android.home.resolveAdaptivePaneVisibility
import app.lody.android.home.resolveSidebarToggleAction
import app.lody.android.runtime.CatalogProject
import app.lody.android.runtime.CatalogSession
import app.lody.android.runtime.CatalogSnapshot

/**
 * Offline probe for verifying adaptive foldable layouts (`Compact`, `Tall`, `Wide`, `Book`,
 * `Tabletop`) on phones, foldables, and tablets without touching login or persisted state.
 *
 * Intent extras:
 * - `dark` (Boolean): force dark or light theme
 * - `hinge` ("book" | "tabletop"): simulate a separating vertical or horizontal hinge
 * - `selected` (String): pre-select a fixture session id (or empty for placeholder)
 * - `inspector` (Boolean): start with the docked diff inspector open
 */
class FoldableLayoutProbeActivity : ComponentActivity() {
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        Log.i("FoldableProbe", "onConfigurationChanged instance=${System.identityHashCode(this)} w=${newConfig.screenWidthDp}dp h=${newConfig.screenHeightDp}dp")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val darkExtra = if (intent.hasExtra("dark")) intent.getBooleanExtra("dark", true) else null
        when (darkExtra) {
            true -> enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            )
            false -> enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            )
            null -> enableEdgeToEdge()
        }
        super.onCreate(savedInstanceState)
        Log.i("FoldableProbe", "onCreate instance=${System.identityHashCode(this)}")
        val hingeExtra = intent.getStringExtra("hinge")
        val initialSelected = intent.getStringExtra("selected")
        val initialInspector = intent.getBooleanExtra("inspector", false)

        val nowMs = System.currentTimeMillis()
        val now = java.time.Instant.ofEpochMilli(nowMs).toString()
        val hourAgo = java.time.Instant.ofEpochMilli(nowMs - 3_600_000L).toString()
        val yesterday = java.time.Instant.ofEpochMilli(nowMs - 90_000_000L).toString()
        val workspace = Workspace(id = "ws-lody", name = "LodyAI", slug = "lodyai", contentMode = WorkspaceContentMode.PLAINTEXT)
        val snapshot = CatalogSnapshot(
            revision = 1,
            projects = listOf(
                CatalogProject("github:LodyAI/lody-android", "m1", "lody-android", "LodyAI/lody-android"),
                CatalogProject("github:LodyAI/lody-ios", "m1", "lody-ios", "LodyAI/lody-ios"),
            ),
            machineIds = listOf("m1"),
            machineNames = mapOf("m1" to "dev-workstation"),
            sessions = listOf(
                CatalogSession(
                    id = "s1",
                    machineId = "m1",
                    projectId = "github:LodyAI/lody-android",
                    title = "Adaptive foldable shell & hinge layout",
                    status = "running",
                    archived = false,
                    pinned = true,
                    createdAt = now,
                    branchName = "feat/foldable-layout",
                    lastMessageAt = nowMs - 120_000L,
                    userId = "u1",
                ),
                CatalogSession(
                    id = "s2",
                    machineId = "m1",
                    projectId = "github:LodyAI/lody-android",
                    title = "Inline diff review comments",
                    status = "waiting",
                    archived = false,
                    pinned = false,
                    createdAt = now,
                    branchName = "feat/diff-comments",
                    lastMessageAt = nowMs - 300_000L,
                    openedBySessionId = "s1",
                    userId = "u1",
                ),
                CatalogSession(
                    id = "s3",
                    machineId = "m1",
                    projectId = "github:LodyAI/lody-android",
                    title = "Adopt Coil 3 for conversation images",
                    status = "idle",
                    archived = false,
                    pinned = false,
                    createdAt = hourAgo,
                    branchName = "feat/coil3-images",
                    lastMessageAt = nowMs - 3_600_000L,
                    lastReadAt = nowMs - 7_200_000L,
                    userId = "u1",
                ),
                CatalogSession(
                    id = "s4",
                    machineId = "m1",
                    projectId = "github:LodyAI/lody-ios",
                    title = "Verify iPhone Duo book-fold transitions",
                    status = "idle",
                    archived = false,
                    pinned = false,
                    createdAt = yesterday,
                    branchName = "fix/duo-hinge",
                    lastMessageAt = nowMs - 90_000_000L,
                    lastReadAt = nowMs - 80_000_000L,
                    userId = "u1",
                ),
                CatalogSession(
                    id = "s5",
                    machineId = "m1",
                    projectId = "github:LodyAI/lody-android",
                    title = "Schedule timezone picker polish",
                    status = "idle",
                    archived = false,
                    pinned = false,
                    createdAt = yesterday,
                    branchName = "fix/schedule-tz",
                    lastMessageAt = nowMs - 95_000_000L,
                    lastReadAt = nowMs - 85_000_000L,
                    userId = "u2",
                ),
            ),
        )
        val members = mapOf(
            "u1" to WorkspaceMember("u1", "Frank", null),
            "u2" to WorkspaceMember("u2", "Edger", null),
            "u3" to WorkspaceMember("u3", "Leon", null),
        )
        val uiState = ChatListUiState(
            workspaceName = workspace.name,
            initial = "L",
            sync = HomeSyncState.Live,
            accountName = "Frank",
            accountEmail = "frank@lody.ai",
            timeline = ChatListModel.timeline(snapshot),
            snapshot = snapshot,
            userId = "u1",
            projects = ChatListModel.groups(snapshot),
            placeholder = "",
            workspaces = listOf(workspace),
            workspaceId = workspace.id,
            members = members,
        )

        setContent {
            LodyTheme(darkTheme = darkExtra ?: androidx.compose.foundation.isSystemInDarkTheme()) {
                val density = LocalDensity.current
                val container = LocalWindowInfo.current.containerSize
                val winW = with(density) { container.width.toDp() }
                val winH = with(density) { container.height.toDp() }
                val simulatedHinge = remember(hingeExtra, winW, winH) {
                    when (hingeExtra) {
                        "book" -> HingeFeature(
                            orientation = HingeOrientation.Vertical,
                            isSeparating = true,
                            isHalfOpened = true,
                            occludesContent = false,
                            leftDp = (winW / 2) - 8.dp,
                            topDp = 0.dp,
                            rightDp = (winW / 2) + 8.dp,
                            bottomDp = winH,
                        )
                        "tabletop" -> HingeFeature(
                            orientation = HingeOrientation.Horizontal,
                            isSeparating = true,
                            isHalfOpened = true,
                            occludesContent = false,
                            leftDp = 0.dp,
                            topDp = (winH / 2) - 8.dp,
                            rightDp = winW,
                            bottomDp = (winH / 2) + 8.dp,
                        )
                        else -> null
                    }
                }
                val layout = rememberAdaptiveHomeLayout(overrideHinge = simulatedHinge)
                var selectedId by rememberSaveable { mutableStateOf(initialSelected) }
                var homeTab by rememberSaveable { mutableStateOf(HomeTab.Chats) }
                var sidebarOpen by rememberSaveable { mutableStateOf(true) }
                var drawerOpen by rememberSaveable { mutableStateOf(false) }
                var inspectorOpen by rememberSaveable { mutableStateOf(initialInspector) }

                val visibility = resolveAdaptivePaneVisibility(layout, sidebarOpen, drawerOpen, inspectorOpen)
                val toggleSidebar = {
                    when (resolveSidebarToggleAction(layout, visibility, inspectorOpen)) {
                        SidebarToggleAction.ToggleOverlayDrawer -> drawerOpen = !drawerOpen
                        SidebarToggleAction.ToggleInlineSidebar -> sidebarOpen = !sidebarOpen
                        SidebarToggleAction.None -> Unit
                    }
                }

                val selectedSession = snapshot.sessions.firstOrNull { it.id == selectedId }
                val detailContent: @Composable () -> Unit = {
                    if (selectedSession == null) {
                        AdaptiveDetailPlaceholder(
                            showSidebarToggle = visibility.showSidebarToggle,
                            sidebarVisible = visibility.sidebarCurrentlyVisible,
                            onToggleSidebar = toggleSidebar,
                        )
                    } else {
                        ProbeConversationPane(
                            session = selectedSession,
                            modeLabel = "${layout.mode.name} · ${layout.widthDp.value.toInt()}×${layout.heightDp.value.toInt()}dp",
                            leadingChrome = when {
                                !layout.isRegular -> ChatLeadingChrome.Back { selectedId = null }
                                visibility.showSidebarToggle -> ChatLeadingChrome.SidebarToggle(visibility.sidebarCurrentlyVisible, toggleSidebar)
                                else -> ChatLeadingChrome.None
                            },
                            tabletopTopDp = if (layout.isTabletop) layout.hingeLeadingDp else null,
                            tabletopGapDp = layout.hingeGapDp,
                            inspectorOpen = inspectorOpen,
                            onToggleInspector = { inspectorOpen = !inspectorOpen },
                        )
                    }
                }

                if (layout.isRegular) {
                    AdaptiveRegularShell(
                        layout = layout,
                        visibility = visibility,
                        onDismissOverlayDrawer = { drawerOpen = false },
                        sidebar = {
                            ChatListScreen(
                                state = uiState,
                                onSelectWorkspace = {},
                                onSignOut = {},
                                onOpenChat = { selectedId = it.id; homeTab = HomeTab.Chats; drawerOpen = false },
                                onNewChat = {},
                                selectedTab = homeTab,
                                onSelectTab = { homeTab = it },
                                selectedSessionId = selectedId,
                                sidebarMode = true,
                            )
                        },
                        detail = detailContent,
                        inspector = if (inspectorOpen) {
                            {
                                DockedInspectorFrame(title = "Workspace changes", onClose = { inspectorOpen = false }) {
                                    ProbeDiffBody(selectedSession?.branchName ?: "main")
                                }
                            }
                        } else null,
                    )
                } else {
                    if (selectedSession != null) {
                        detailContent()
                    } else {
                        ChatListScreen(
                            state = uiState,
                            onSelectWorkspace = {},
                            onSignOut = {},
                            onOpenChat = { selectedId = it.id },
                            onNewChat = {},
                            selectedTab = homeTab,
                            onSelectTab = { homeTab = it },
                            selectedSessionId = null,
                            sidebarMode = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProbeConversationPane(
    session: CatalogSession,
    modeLabel: String,
    leadingChrome: ChatLeadingChrome,
    tabletopTopDp: androidx.compose.ui.unit.Dp?,
    tabletopGapDp: androidx.compose.ui.unit.Dp,
    inspectorOpen: Boolean,
    onToggleInspector: () -> Unit,
) {
    val colors = LodyTheme.colors
    val type = LodyTheme.typography
    Box(Modifier.fillMaxSize().background(colors.bgBase)) {
        val topModifier = if (tabletopTopDp != null) {
            Modifier.fillMaxWidth().height(tabletopTopDp)
        } else {
            Modifier.fillMaxSize()
        }
        Box(topModifier) {
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                    .padding(top = 68.dp, start = LodySpacing.lg, end = LodySpacing.lg),
                verticalArrangement = Arrangement.spacedBy(LodySpacing.md),
            ) {
                Text(modeLabel, style = type.footnote, color = colors.accentFg)
                Box(
                    Modifier
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(LodyRadius.xl))
                        .background(colors.fillSecondary)
                        .padding(horizontal = LodySpacing.md, vertical = LodySpacing.sm),
                ) {
                    Text("Wire Jetpack WindowManager FoldingFeature into HomeActivity so book posture splits across the hinge.", style = type.body, color = colors.textPrimary)
                }
                Text(
                    "Added AdaptiveHomeLayout using WindowInfoTracker and lifted selectedId + movableContentOf slots so folding preserves transcript scroll, drafts, and open inspector panels.",
                    style = type.body,
                    color = colors.textPrimary,
                )
                LodyButton(onClick = onToggleInspector) {
                    Icon(LodyIcons.WorkspaceChanges, contentDescription = null, modifier = Modifier.size(LodyIconSize.sm))
                    Spacer(Modifier.size(LodySpacing.xs))
                    Text(if (inspectorOpen) "Close Diff Inspector" else "Open Diff Inspector")
                }
            }
            ChatHeader(
                title = session.title,
                tabs = emptyList(),
                closedTabs = emptyList(),
                currentId = session.id,
                creating = false,
                busy = null,
                onBack = {},
                onSelectTab = {},
                onNewTab = {},
                onChangeTab = { _, _ -> },
                machine = "dev-workstation",
                machineOnline = true,
                leadingChrome = leadingChrome,
            )
        }
        if (tabletopTopDp != null) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(top = tabletopTopDp)
                    .fillMaxWidth()
                    .height(tabletopGapDp.coerceAtLeast(1.dp)),
                contentAlignment = Alignment.Center,
            ) {
                HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(top = tabletopTopDp + tabletopGapDp)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(LodySpacing.lg),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LodyRadius.xl))
                        .background(colors.bgRaised)
                        .padding(LodySpacing.lg),
                ) {
                    Text("Tabletop lower deck · Composer & Action Bar", style = type.subhead, color = colors.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun ProbeDiffBody(branch: String) {
    val colors = LodyTheme.colors
    val type = LodyTheme.typography
    Column(
        Modifier.fillMaxSize().padding(LodySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(LodySpacing.sm),
    ) {
        Text(branch, style = type.footnote, color = colors.textSecondary)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(LodyRadius.lg)).background(colors.bgSunken).padding(LodySpacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("home/AdaptiveHomeLayout.kt", style = type.subhead, color = colors.textPrimary)
            Text("+218 −0", style = type.footnote, color = colors.diffAddedText)
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(LodyRadius.lg)).background(colors.bgSunken).padding(LodySpacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("home/HomeActivity.kt", style = type.subhead, color = colors.textPrimary)
            Text("+184 −46", style = type.footnote, color = colors.diffAddedText)
        }
    }
}
