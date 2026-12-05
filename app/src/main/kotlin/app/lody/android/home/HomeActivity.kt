package app.lody.android.home

import app.lody.android.auth.WorkspaceContentMode

import app.lody.android.BackendEnvironment

import app.lody.android.auth.WorkspaceMember

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.delay
import app.lody.android.schedules.ScheduleEditorOverlay
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import app.lody.android.chat.ChatLeadingChrome
import app.lody.android.chat.ChatInspectorHost
import app.lody.android.chat.TabBrowsing
import app.lody.android.chat.TabletopHinge
import app.lody.android.runtime.StatusClock
import app.lody.android.chat.ChatRepository
import app.lody.android.chat.ChatScreen
import app.lody.android.create.CreateSessionScreen
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp
import app.lody.android.runtime.CatalogSession
import app.lody.android.runtime.RuntimeScope
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import app.lody.android.LodyApplication
import app.lody.android.R
import app.lody.android.auth.NativeSignInScreen
import app.lody.android.auth.AuthState
import app.lody.android.catalog.CatalogState
import app.lody.android.catalog.ConnectionPhase
import app.lody.android.designsystem.LodyMotion
import app.lody.android.designsystem.LodyLayout
import app.lody.android.designsystem.LodyRadius
import app.lody.android.designsystem.LodySize
import app.lody.android.designsystem.LodySpacing
import app.lody.android.designsystem.LodyTheme
import app.lody.android.runtime.StatusViewScope
import app.lody.android.today.TodayDateHelper
import app.lody.android.today.TodayDeepLink
import app.lody.android.today.TodayE2eeLockScreen
import app.lody.android.today.TodayExternalTarget
import app.lody.android.today.TodayTabHost
import app.lody.android.today.appendSessionToLocalToday

/** Launcher: sign-in when there is no account, otherwise the Home chat list. Reads app-owned state only. */
class HomeActivity : ComponentActivity() {
    private var pushIntent by mutableStateOf<Intent?>(null)
    private val notificationPermission = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {
        (application as LodyApplication).notifications.refresh()
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ingestSessionLinkIntent(intent)
        pushIntent = intent
    }

    private fun ingestSessionLinkIntent(incoming: Intent?) {
        if (incoming?.action != Intent.ACTION_VIEW) return
        val raw = incoming.dataString ?: return
        val parsed = SessionAppLinks.parse(raw)
        if (parsed != null) {
            (application as LodyApplication).pendingSessionLinks.value = parsed
            incoming.data = null
        } else if (SessionAppLinks.isWebFallbackCandidate(raw)) {
            incoming.data = null
            openInExternalBrowser(raw)
        }
    }

    private fun openInExternalBrowser(url: String) {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
        val openedCustomTab = runCatching {
            CustomTabsIntent.Builder().build().launchUrl(this, uri)
            true
        }.getOrDefault(false)
        if (openedCustomTab) return
        // Avoid re-entering Lody's verified App Link filter by selecting a non-self browser package.
        val probe = Intent(Intent.ACTION_VIEW, Uri.parse("https://lody.ai"))
        val browserPackage = packageManager.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY)
            .firstOrNull { it.activityInfo?.packageName != null && it.activityInfo.packageName != packageName }
            ?.activityInfo?.packageName
        if (browserPackage != null) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage(browserPackage)) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) ingestSessionLinkIntent(intent)
        pushIntent = intent
        val app = application as LodyApplication
        val auth = app.account.state.value
        if (savedInstanceState == null && auth.account == null && !auth.busy && auth.failure == null && auth.notice == null) app.account.restore()
        setContent {
            LodyTheme {
                val account by app.account.state.collectAsState()
                val remoteCatalog by app.cloud.state.collectAsState()
                val outbox by app.sessionOutbox.state.collectAsState()
                val activeScope = account.account?.id?.let { userId -> remoteCatalog.workspace?.id?.let { RuntimeScope(userId, it) } }
                var members by remember(activeScope) { mutableStateOf(emptyMap<String, WorkspaceMember>()) }
                LaunchedEffect(activeScope) {
                    activeScope?.let { scope -> app.members.observe(scope).collect { members = it } }
                }
                val browsing = remember {
                    val prefs = getSharedPreferences("tab-browsing-v1" + BackendEnvironment.storageSuffix, MODE_PRIVATE)
                    TabBrowsing({ prefs.getString(it, null) }) { key, value -> prefs.edit().putString(key, value).apply() }
                }
                val browsingRevision by browsing.revision.collectAsState()
                var resumed by remember { mutableStateOf(lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) }
                DisposableEffect(Unit) {
                    val observer = androidx.lifecycle.LifecycleEventObserver { _, _ ->
                        resumed = lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
                    }
                    lifecycle.addObserver(observer)
                    onDispose { lifecycle.removeObserver(observer) }
                }
                // Once the catalog carries a created session, stop projecting its optimistic row:
                // otherwise a deleted session would reappear from the persisted outbox record.
                val catalogSessionIds = remember(remoteCatalog.snapshot) {
                    remoteCatalog.snapshot?.sessions?.mapTo(mutableSetOf()) { it.id }
                }
                LaunchedEffect(activeScope, catalogSessionIds) {
                    val scope = activeScope ?: return@LaunchedEffect
                    if (catalogSessionIds != null) app.sessionOutbox.cataloged(scope, catalogSessionIds)
                }
                val pending = outbox.values.filter { it.scope == activeScope && !it.cataloged }.mapNotNull { it.optimisticSession }
                val catalog = remember(remoteCatalog, pending, activeScope, browsingRevision) {
                    remoteCatalog.copy(snapshot = remoteCatalog.snapshot?.let { snapshot ->
                        val rows = snapshot.sessions + pending.filter { local -> snapshot.sessions.none { it.id == local.id } }
                        snapshot.copy(sessions = rows.map { session -> activeScope?.let { browsing.viewed(it, session) } ?: session })
                    })
                }
                val user = account.account
                val pushClick by app.notifications.click.collectAsState()
                val pendingSessionLink by app.pendingSessionLinks.collectAsState()
                val activityScope = rememberCoroutineScope()
                val routeSnackbar = remember { SnackbarHostState() }
                var pendingTodayDeepLink by remember { mutableStateOf<TodayDeepLink?>(null) }
                var externalTodayTarget by remember { mutableStateOf<TodayExternalTarget?>(null) }
                fun showSessionRouteFailure(failure: SessionRouteFailure, fallbackUrl: String?) {
                    val message = when (failure) {
                        SessionRouteFailure.ENCRYPTED_WORKSPACE -> getString(R.string.workspace_e2ee_unsupported)
                        SessionRouteFailure.NO_WORKSPACE -> getString(R.string.session_link_no_workspace)
                        SessionRouteFailure.SESSION_MISSING -> getString(R.string.session_link_unavailable)
                    }
                    val actionLabel = if (fallbackUrl != null) getString(R.string.preview_open_browser) else null
                    activityScope.launch {
                        routeSnackbar.currentSnackbarData?.dismiss()
                        val result = routeSnackbar.showSnackbar(
                            message = message,
                            actionLabel = actionLabel,
                            duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
                        )
                        if (result == SnackbarResult.ActionPerformed && fallbackUrl != null) {
                            openInExternalBrowser(fallbackUrl)
                        }
                    }
                }
                LaunchedEffect(account.verified, pushIntent) {
                    if (account.verified) {
                        pushIntent?.let { incoming ->
                            incoming.dataString?.let { TodayDateHelper.parseDeepLink(it) }?.let { link ->
                                pendingTodayDeepLink = link
                                incoming.data = null
                            }
                            app.notifications.acceptClick(incoming.getStringExtra("route"), incoming.getStringExtra("recipientUserId"))
                            incoming.removeExtra("route"); incoming.removeExtra("recipientUserId")
                        }
                        pushIntent = null
                        if (android.os.Build.VERSION.SDK_INT >= 33) {
                            val prefs = getSharedPreferences("push-permission-v1", MODE_PRIVATE)
                            if (!prefs.getBoolean("requested", false)) {
                                prefs.edit().putBoolean("requested", true).apply()
                                notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    }
                }
                var selectedId by rememberSaveable(user?.id, catalog.workspace?.id) { mutableStateOf<String?>(null) }
                var selectedTitle by rememberSaveable(user?.id, catalog.workspace?.id) { mutableStateOf("") }
                var creating by rememberSaveable(user?.id, catalog.workspace?.id) { mutableStateOf(false) }
                var homeTab by rememberSaveable(user?.id, catalog.workspace?.id) { mutableStateOf(HomeTab.Chats) }
                var settingsDestination by rememberSaveable(user?.id, catalog.workspace?.id) { mutableStateOf<SettingsDestination?>(null) }
                var scheduleEditorId by rememberSaveable(user?.id, catalog.workspace?.id) { mutableStateOf<String?>(null) }
                var sidebarUserOpen by rememberSaveable { mutableStateOf(true) }
                var overlayDrawerOpen by rememberSaveable { mutableStateOf(false) }
                val layout = rememberAdaptiveHomeLayout()
                val inspectorHost = remember(user?.id, catalog.workspace?.id) { ChatInspectorHost() }
                val visibility = resolveAdaptivePaneVisibility(
                    layout = layout,
                    sidebarUserOpen = sidebarUserOpen,
                    overlayDrawerOpen = overlayDrawerOpen,
                    inspectorOpen = inspectorHost.isOpen,
                )
                LaunchedEffect(layout.mode, inspectorHost.isOpen) {
                    if (!visibility.showSidebarOverlay && overlayDrawerOpen) {
                        overlayDrawerOpen = false
                    }
                }
                LaunchedEffect(pendingTodayDeepLink, account.verified, catalog.workspace?.id, user) {
                    val link = pendingTodayDeepLink ?: return@LaunchedEffect
                    if (!account.verified) return@LaunchedEffect
                    val requestedWorkspace = link.workspaceId?.let { wid ->
                        user?.workspaces?.firstOrNull { it.id == wid }
                    }
                    if (link.workspaceId != null && requestedWorkspace == null) {
                        pendingTodayDeepLink = null
                        return@LaunchedEffect
                    }
                    val targetWorkspace = requestedWorkspace ?: catalog.workspace ?: user?.workspaces?.firstOrNull()
                    if (targetWorkspace != null && catalog.workspace?.id != targetWorkspace.id) {
                        app.cloud.select(targetWorkspace)
                        return@LaunchedEffect
                    }
                    if (!layout.isRegular) {
                        selectedId = null; selectedTitle = ""
                    }
                    creating = false
                    settingsDestination = null
                    scheduleEditorId = null
                    homeTab = HomeTab.Today
                    overlayDrawerOpen = false
                    externalTodayTarget = TodayExternalTarget(
                        ownerUserId = link.ownerUserId,
                        anchorDate = link.date,
                    )
                    pendingTodayDeepLink = null
                }
                LaunchedEffect(pushClick, account.verified, catalog.workspace?.id, catalog.snapshot) {
                    val target = pushClick ?: return@LaunchedEffect
                    if (!account.verified) return@LaunchedEffect
                    val workspace = user?.workspaces?.firstOrNull { it.id == target.workspaceId } ?: return@LaunchedEffect
                    if (catalog.workspace?.id != workspace.id) { app.cloud.select(workspace); return@LaunchedEffect }
                    if (catalog.snapshot?.sessions?.any { it.id == target.sessionId } == true) {
                        selectedId = target.sessionId; selectedTitle = ""; creating = false; homeTab = HomeTab.Chats; overlayDrawerOpen = false
                        app.notifications.consumeClick()
                    }
                }
                LaunchedEffect(pendingSessionLink, account.verified, user, catalog.workspace, catalog.phase, catalog.snapshot) {
                    val link = pendingSessionLink ?: return@LaunchedEffect
                    val signedInUser = user ?: return@LaunchedEffect
                    if (!account.verified) return@LaunchedEffect
                    val decision = SessionRouteResolver.resolve(
                        link = link,
                        context = SessionRouteResolver.Context(
                            ready = !account.busy,
                            workspaces = signedInUser.workspaces,
                            selectedWorkspaceId = catalog.workspace?.id,
                            loading = catalog.phase == ConnectionPhase.CONNECTING || catalog.phase == ConnectionPhase.SYNCING || catalog.snapshot == null,
                            connected = catalog.phase == ConnectionPhase.LIVE,
                            sessionIds = catalog.snapshot?.sessions?.mapTo(HashSet()) { it.id }.orEmpty(),
                        ),
                    )
                    when (decision) {
                        SessionRouteDecision.Wait -> Unit
                        is SessionRouteDecision.SwitchWorkspace -> {
                            app.cloud.select(decision.workspace)
                            if (decision.workspace.contentMode == WorkspaceContentMode.UNKNOWN) {
                                app.account.refreshWorkspaceModes()
                            }
                        }
                        is SessionRouteDecision.OpenSession -> {
                            selectedId = decision.sessionId
                            selectedTitle = ""
                            creating = false
                            homeTab = HomeTab.Chats
                            overlayDrawerOpen = false
                            app.pendingSessionLinks.value = null
                        }
                        is SessionRouteDecision.Discard -> {
                            app.pendingSessionLinks.value = null
                            showSessionRouteFailure(decision.failure, link.fallbackUrl)
                        }
                    }
                }
                LaunchedEffect(pendingSessionLink?.requestId, account.verified) {
                    val link = pendingSessionLink ?: return@LaunchedEffect
                    if (!account.verified) return@LaunchedEffect
                    delay(15_000L)
                    if (app.pendingSessionLinks.value?.requestId == link.requestId) {
                        app.pendingSessionLinks.value = null
                        showSessionRouteFailure(SessionRouteFailure.SESSION_MISSING, link.fallbackUrl)
                    }
                }
                val repository = remember { ChatRepository(app.runtimeOwner, app.pullRequests, app.attachments, app.mergeStates, app.branches, app.pullRequestDetails) }
                val visibleChatId = visibleConversationId(selectedId, creating, homeTab)
                val selectedSession = catalog.snapshot?.sessions?.firstOrNull { it.id == visibleChatId }
                LaunchedEffect(selectedSession, activeScope, resumed) {
                    if (resumed && activeScope != null && selectedSession != null) {
                        browsing.visit(activeScope, selectedSession, catalog.snapshot?.sessions.orEmpty())
                    }
                }
                // Read receipts: only a conversation actually on screen is marked read through the
                // runtime (`markSessionRead`); a kept selection hidden behind Today/Schedules/Settings
                // or New chat stays unread until viewed again.
                val receipts = remoteCatalog.snapshot?.let { ChatListModel.readReceipts(it, visibleChatId, StatusClock.now()) }.orEmpty()
                val live = remoteCatalog.phase == ConnectionPhase.LIVE
                LaunchedEffect(receipts, activeScope, resumed, live) {
                    val scope = activeScope ?: return@LaunchedEffect
                    if (!resumed || !live) return@LaunchedEffect
                    for (receipt in receipts) {
                        try { repository.markRead(scope, receipt.sessionId, receipt.lastReadAt, receipt.seenFailedUserMsgId) }
                        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                        catch (_: Exception) { /* Retried when the catalog is live again or the receipt changes. */ }
                    }
                }
                val statusView = remember(repository, activeScope) { activeScope?.let { scope -> RuntimeStatusViewService(repository, scope) } }
                // Local unsent Tab (Web draftTabs): kept in memory until the first message creates the session.
                var draftTab by remember(user?.id, catalog.workspace?.id) { mutableStateOf<CatalogSession?>(null) }
                val creator = app.creation
                val screens = rememberSaveableStateHolder()
                // The repository restores the cached workspace; a first sign-in picks the first one.
                LaunchedEffect(user, catalog.workspace) {
                    val first = user?.workspaces?.firstOrNull()
                    if (first != null && catalog.workspace == null && !account.busy) app.cloud.select(first)
                }
                val agentProviders = remember { RuntimeAgentProviderService(app.runtimeOwner) }
                val roleSettings = remember { RuntimeRoleSettingsService(app.runtimeOwner) }
                val shortcutSettings = remember { RuntimeShortcutSettingsService(app.runtimeOwner) }
                val githubSettings = remember { LiveGitHubSettingsService(app.account) }
                val workspaceMembers = remember { LiveWorkspaceMembersService(app.account, select = { app.cloud.select(it) }) }
                val projectVisibility = remember { LiveProjectVisibilityService(app.account) }
                Box(Modifier.fillMaxSize()) {
                    if (user == null) {
                        NativeSignInScreen(account, app.account, this@HomeActivity, layout)
                    } else {
                    val workspace = catalog.workspace
                    val listUiState = uiState(account, catalog).copy(
                        members = members + listOfNotNull(user.let { it.id to (members[it.id] ?: WorkspaceMember(it.id, it.name, it.image)) }).toMap(),
                    )
                    val toggleSidebar: () -> Unit = {
                        when (resolveSidebarToggleAction(layout, visibility)) {
                            SidebarToggleAction.ToggleOverlayDrawer -> overlayDrawerOpen = !overlayDrawerOpen
                            SidebarToggleAction.ToggleInlineSidebar -> sidebarUserOpen = !sidebarUserOpen
                            SidebarToggleAction.None -> Unit
                        }
                    }
                    val toggleSessionRead: ((String, Boolean) -> Unit)? = workspace?.let { selected ->
                        val toggleScope = RuntimeScope(user.id, selected.id)
                        val toggle: (String, Boolean) -> Unit = { sessionId, markAsRead ->
                            activityScope.launch {
                                try {
                                    if (markAsRead) {
                                        val target = remoteCatalog.snapshot?.sessions?.firstOrNull { it.id == sessionId }
                                        val seenFailed = target?.takeIf(ChatListModel::latestTurnFailed)?.lastFailedUserMsgId
                                        repository.markRead(toggleScope, sessionId, StatusClock.now(), seenFailed)
                                    } else repository.markUnread(toggleScope, sessionId)
                                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) { }
                            }
                        }
                        toggle
                    }
                    val submitConvertedTask: ((app.lody.android.runtime.CreateRequest) -> Unit)? = workspace?.let { selected ->
                        { request -> app.sessionOutbox.submitCreation(RuntimeScope(user.id, selected.id), request) }
                    }

                    // Movable slots preserve transcript scroll, composer drafts, pending attachments,
                    // list scroll, and active runtime observations across fold/unfold posture changes.
                    val chatListSlot = remember(user.id, workspace?.id) {
                        movableContentOf<ChatListSlotArgs> { args ->
                            screens.SaveableStateProvider("list/${user.id}/${workspace?.id}") {
                                ChatListScreen(
                                    state = args.uiState,
                                    onSelectWorkspace = {
                                        app.cloud.select(it)
                                        if (it.contentMode == WorkspaceContentMode.UNKNOWN) app.account.refreshWorkspaceModes()
                                    },
                                    onSignOut = { app.account.logout() },
                                    onOpenChat = { row ->
                                        val session = args.catalog.snapshot?.sessions?.firstOrNull { it.id == row.id }
                                        selectedId = if (args.activeScope != null && session != null) {
                                            browsing.resolve(args.activeScope, session, args.catalog.snapshot?.sessions.orEmpty())
                                        } else row.id
                                        selectedTitle = if (selectedId == row.id) row.title else ""
                                        creating = false
                                        homeTab = HomeTab.Chats
                                        overlayDrawerOpen = false
                                    },
                                    onNewChat = {
                                        creating = true
                                        homeTab = HomeTab.Chats
                                        overlayDrawerOpen = false
                                    },
                                    schedules = app.schedules,
                                    creation = creator,
                                    agentProviders = agentProviders,
                                    roleSettings = roleSettings,
                                    shortcutSettings = shortcutSettings,
                                    settingsCache = app.settingsCache,
                                    githubSettings = githubSettings,
                                    workspaceMembers = workspaceMembers,
                                    projectVisibility = projectVisibility,
                                    scope = args.workspace?.let { RuntimeScope(user.id, it.id) },
                                    onOpenSession = { id ->
                                        selectedId = id
                                        selectedTitle = ""
                                        creating = false
                                        homeTab = HomeTab.Chats
                                        overlayDrawerOpen = false
                                    },
                                    statusView = args.statusView,
                                    onSetArchived = args.workspace?.let { selected ->
                                        val write: suspend (String, Boolean) -> Unit = { id, archived -> repository.setArchived(RuntimeScope(user.id, selected.id), id, archived) }
                                        write
                                    },
                                    onRenameSession = args.workspace?.let { selected ->
                                        val write: suspend (String, String) -> Unit = { id, title -> repository.rename(RuntimeScope(user.id, selected.id), id, title) }
                                        write
                                    },
                                    onGenerateSessionTitle = args.workspace?.let { selected ->
                                        val generate: suspend (String) -> app.lody.android.runtime.GeneratedSessionTitleResult = { id -> repository.generateSessionTitle(RuntimeScope(user.id, selected.id), id) }
                                        generate
                                    },
                                    todayService = app.today,
                                    onToggleSessionRead = args.onToggleSessionRead,
                                    onSubmitConvertedTask = args.onSubmitConvertedTask,
                                    onAddToToday = args.workspace?.takeIf { it.contentMode == WorkspaceContentMode.PLAINTEXT }?.let { selected ->
                                        val write: suspend (String) -> Unit = { sessionId ->
                                            app.today.appendSessionToLocalToday(RuntimeScope(user.id, selected.id), sessionId)
                                        }
                                        write
                                    },
                                    externalTodayTarget = args.externalTodayTarget,
                                    onConsumedExternalTodayTarget = { externalTodayTarget = null },
                                    selectedTab = args.selectedTab,
                                    onSelectTab = { next ->
                                        homeTab = next
                                        if (next != HomeTab.Chats) {
                                            creating = false
                                            overlayDrawerOpen = false
                                        }
                                    },
                                    selectedSessionId = args.selectedSessionId,
                                    sidebarMode = args.sidebarMode,
                                    onNewSchedule = {
                                        homeTab = HomeTab.Schedules
                                        creating = false
                                        overlayDrawerOpen = false
                                        scheduleEditorId = NEW_SCHEDULE
                                    },
                                    settingsDestination = args.settingsDestination,
                                    onSettingsDestinationChange = { settingsDestination = it },
                                    scheduleEditorId = args.scheduleEditorId,
                                    onScheduleEditorIdChange = { scheduleEditorId = it },
                                )
                            }
                        }
                    }

                    // One movable slot per conversation (a few, least recently used evicted): the outgoing
                    // chat keeps its own state through Compact's slide-out while the incoming one
                    // composes, and the open chat moves between Compact and the regular shell intact.
                    val chatSlots = remember(user.id, workspace?.id) {
                        LinkedHashMap<String, @Composable (ActiveChatSlotArgs) -> Unit>(8, 0.75f, true)
                    }
                    val chatSlotFor: (String) -> @Composable (ActiveChatSlotArgs) -> Unit = { sessionId ->
                        chatSlots.getOrPut(sessionId) {
                            movableContentOf<ActiveChatSlotArgs> { args ->
                                val id = args.id
                                val ws = args.workspace
                                val chatScope = RuntimeScope(user.id, ws.id)
                                // A proposal card's Open: that schedule's editor over the conversation, which stays composed underneath.
                                var openSchedule by rememberSaveable(id) { mutableStateOf<String?>(null) }
                                var scheduleClosed by remember(id) { mutableIntStateOf(0) }
                                val activeDraft = args.draftTab?.takeIf { it.id == id }
                                Box(Modifier.fillMaxSize()) {
                                    ChatScreen(
                                        repository, chatScope, id,
                                        chatContext(args.catalog, id, args.selectedTitle, user, activeDraft).copy(readOnly = args.members[user.id]?.readOnly == true),
                                        onBack = { if (draftTab?.id == id) draftTab = null; selectedId = null },
                                        onSelectTab = { if (draftTab?.id == id) draftTab = null; selectedId = it; selectedTitle = "" },
                                        persistDraft = ws.contentMode == WorkspaceContentMode.PLAINTEXT,
                                        statusView = args.statusView,
                                        onOpenSchedule = { openSchedule = it },
                                        proposalRefresh = scheduleClosed,
                                        isDraftTab = activeDraft != null,
                                        onNewTab = { draft -> draftTab = draft; selectedId = draft.id; selectedTitle = draft.title },
                                        onSubmitDraftTab = { request -> draftTab = null; app.sessionOutbox.submitCreation(chatScope, request); selectedTitle = request.optimisticTitle.take(200) },
                                        onAddToToday = if (ws.contentMode == WorkspaceContentMode.PLAINTEXT && activeDraft == null) {
                                            { app.today.appendSessionToLocalToday(chatScope, id) }
                                        } else null,
                                        onOpenToday = {
                                            if (draftTab?.id == id) draftTab = null
                                            if (!args.keepSelectionOnToday) selectedId = null
                                            homeTab = HomeTab.Today
                                            externalTodayTarget = TodayExternalTarget(
                                                ownerUserId = user.id,
                                                anchorDate = TodayDateHelper.localToday(),
                                            )
                                        },
                                        onOpenSessionLink = { link ->
                                            if (draftTab?.id == id) draftTab = null
                                            app.pendingSessionLinks.value = link
                                        },
                                        leadingChrome = args.leadingChrome,
                                        handleBack = args.handleBack,
                                        inspectorHost = args.inspectorHost,
                                        tabletopHinge = args.tabletopHinge,
                                    )
                                    openSchedule?.let { editing ->
                                        ScheduleEditorOverlay(app.schedules, chatScope, editing, args.catalog.snapshot, creator,
                                            onClose = { openSchedule = null; scheduleClosed += 1 },
                                            onOpenSession = { openSchedule = null; scheduleClosed += 1; selectedId = it; selectedTitle = "" })
                                    }
                                }
                            }
                        }.also {
                            while (chatSlots.size > 4) {
                                val oldest = chatSlots.keys.firstOrNull { it != selectedId && it != sessionId } ?: break
                                chatSlots.remove(oldest)
                            }
                        }
                    }

                    val createSlot = remember(user.id, workspace?.id) {
                        movableContentOf<CreateSlotArgs> { args ->
                            val ws = args.workspace
                            BackHandler(enabled = args.handleBack) { creating = false }
                            CreateSessionScreen(
                                args.catalog.snapshot,
                                creator,
                                RuntimeScope(user.id, ws.id),
                                onSubmit = { request ->
                                    app.sessionOutbox.submitCreation(RuntimeScope(user.id, ws.id), request)
                                    selectedId = request.sessionId
                                    selectedTitle = request.optimisticTitle.take(200)
                                    creating = false
                                    homeTab = HomeTab.Chats
                                },
                                onBack = { creating = false },
                                persistDraft = ws.contentMode == WorkspaceContentMode.PLAINTEXT,
                            )
                        }
                    }

                    val listArgs = ChatListSlotArgs(
                        uiState = listUiState,
                        catalog = catalog,
                        workspace = workspace,
                        activeScope = activeScope,
                        statusView = statusView,
                        onToggleSessionRead = toggleSessionRead,
                        onSubmitConvertedTask = submitConvertedTask,
                        externalTodayTarget = if (layout.isRegular) null else externalTodayTarget,
                        selectedTab = homeTab,
                        selectedSessionId = if (layout.isRegular && homeTab == HomeTab.Chats && !creating) selectedId else null,
                        sidebarMode = layout.isRegular,
                        settingsDestination = settingsDestination,
                        scheduleEditorId = scheduleEditorId,
                    )

                    if (layout.isRegular) {
                        val backCanRevealSidebar = homeTab == HomeTab.Chats && !creating && selectedId != null &&
                            !visibility.sidebarCurrentlyVisible && visibility.showSidebarToggle
                        BackHandler(enabled = inspectorHost.isOpen || creating || homeTab != HomeTab.Chats || backCanRevealSidebar) {
                            when {
                                inspectorHost.isOpen -> inspectorHost.close()
                                creating -> creating = false
                                homeTab != HomeTab.Chats -> homeTab = HomeTab.Chats
                                backCanRevealSidebar -> toggleSidebar()
                            }
                        }
                        val chatLeadingChrome = if (visibility.showSidebarToggle) {
                            ChatLeadingChrome.SidebarToggle(visibility.sidebarCurrentlyVisible, toggleSidebar)
                        } else {
                            ChatLeadingChrome.None
                        }
                        AdaptiveRegularShell(
                            layout = layout,
                            visibility = visibility,
                            onDismissOverlayDrawer = { overlayDrawerOpen = false },
                            sidebar = { chatListSlot(listArgs) },
                            detail = {
                                val openChatId = selectedId
                                when {
                                    creating && workspace != null -> createSlot(CreateSlotArgs(catalog, workspace, handleBack = false))
                                    homeTab == HomeTab.Today && workspace != null -> {
                                        if (workspace.contentMode == WorkspaceContentMode.E2EE) {
                                            Box(Modifier.fillMaxSize()) {
                                                TodayE2eeLockScreen()
                                                if (visibility.showSidebarToggle) {
                                                    Box(Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(LodySpacing.xs)) {
                                                        SidebarToggleButton(visibility.sidebarCurrentlyVisible, toggleSidebar)
                                                    }
                                                }
                                            }
                                        } else if (workspace.contentMode != WorkspaceContentMode.PLAINTEXT) {
                                            AdaptiveDetailPlaceholder(visibility.showSidebarToggle, visibility.sidebarCurrentlyVisible, toggleSidebar)
                                        } else {
                                            val todayScope = RuntimeScope(user.id, workspace.id)
                                            val todaySnackbar = remember { SnackbarHostState() }
                                            val readOnly = members[user.id]?.readOnly == true
                                            val todayStatusActions = rememberStatusActions(
                                                statusView.takeUnless { readOnly },
                                                todaySnackbar,
                                                StatusViewScope.Mine,
                                            ) { catalog.snapshot?.sessions.orEmpty() }
                                            Box(Modifier.fillMaxSize()) {
                                                TodayTabHost(
                                                    scope = todayScope,
                                                    service = app.today,
                                                    snapshot = catalog.snapshot,
                                                    members = listUiState.members,
                                                    creation = creator,
                                                    statusActions = todayStatusActions,
                                                    onToggleSessionRead = { sid, markAsRead -> toggleSessionRead?.invoke(sid, markAsRead) },
                                                    onOpenSession = { sid ->
                                                        selectedId = sid
                                                        selectedTitle = ""
                                                        creating = false
                                                        homeTab = HomeTab.Chats
                                                    },
                                                    onSubmitConvertedTask = { req -> submitConvertedTask?.invoke(req) },
                                                    externalTarget = externalTodayTarget,
                                                    onConsumedExternalTarget = { externalTodayTarget = null },
                                                    bottomBarPadding = PaddingValues(0.dp),
                                                    onChromeOccupancyChanged = {},
                                                    leadingNavAction = if (visibility.showSidebarToggle) {
                                                        { SidebarToggleButton(visibility.sidebarCurrentlyVisible, toggleSidebar) }
                                                    } else null,
                                                )
                                                SnackbarHost(todaySnackbar, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
                                            }
                                        }
                                    }
                                    homeTab == HomeTab.Schedules -> AdaptiveSchedulesDetailPane(
                                        state = listUiState,
                                        schedules = app.schedules,
                                        creation = creator,
                                        scope = workspace?.let { RuntimeScope(user.id, it.id) },
                                        onSelectWorkspace = {
                                            app.cloud.select(it)
                                            if (it.contentMode == WorkspaceContentMode.UNKNOWN) app.account.refreshWorkspaceModes()
                                        },
                                        onOpenSession = { sid ->
                                            selectedId = sid
                                            selectedTitle = ""
                                            creating = false
                                            homeTab = HomeTab.Chats
                                        },
                                        showSidebarToggle = visibility.showSidebarToggle,
                                        sidebarVisible = visibility.sidebarCurrentlyVisible,
                                        onToggleSidebar = toggleSidebar,
                                        scheduleEditorId = scheduleEditorId,
                                        onScheduleEditorIdChange = { scheduleEditorId = it },
                                    )
                                    homeTab == HomeTab.Settings -> AdaptiveSettingsDetailPane(
                                        state = listUiState,
                                        scope = workspace?.let { RuntimeScope(user.id, it.id) },
                                        creation = creator,
                                        agentProviders = agentProviders,
                                        roleSettings = roleSettings,
                                        shortcutSettings = shortcutSettings,
                                        settingsCache = app.settingsCache,
                                        githubSettings = githubSettings,
                                        workspaceMembers = workspaceMembers,
                                        projectVisibility = projectVisibility,
                                        onSelectWorkspace = {
                                            app.cloud.select(it)
                                            if (it.contentMode == WorkspaceContentMode.UNKNOWN) app.account.refreshWorkspaceModes()
                                        },
                                        onSignOut = { app.account.logout() },
                                        showSidebarToggle = visibility.showSidebarToggle,
                                        sidebarVisible = visibility.sidebarCurrentlyVisible,
                                        onToggleSidebar = toggleSidebar,
                                        settingsDestination = settingsDestination,
                                        onSettingsDestinationChange = { settingsDestination = it },
                                    )
                                    openChatId != null && workspace != null -> chatSlotFor(openChatId)(
                                        ActiveChatSlotArgs(
                                            id = openChatId,
                                            workspace = workspace,
                                            catalog = catalog,
                                            selectedTitle = selectedTitle,
                                            members = members,
                                            draftTab = draftTab,
                                            statusView = statusView,
                                            leadingChrome = chatLeadingChrome,
                                            handleBack = false,
                                            inspectorHost = inspectorHost.takeIf { layout.canDockInspector },
                                            tabletopHinge = null,
                                            keepSelectionOnToday = true,
                                        ),
                                    )
                                    else -> AdaptiveDetailPlaceholder(
                                        showSidebarToggle = visibility.showSidebarToggle,
                                        sidebarVisible = visibility.sidebarCurrentlyVisible,
                                        onToggleSidebar = toggleSidebar,
                                    )
                                }
                            },
                            inspector = inspectorHost.content,
                        )
                    } else {
                        val route = resolveCompactRoute(selectedId, creating, homeTab)
                        val tabletopHinge = if (layout.isTabletop) {
                            TabletopHinge(layout.hingeLeadingDp, layout.hingeGapDp)
                        } else null
                        AnimatedContent(
                            targetState = route, modifier = Modifier.fillMaxSize(),
                            transitionSpec = {
                                val motion = tween<androidx.compose.ui.unit.IntOffset>(LodyMotion.slowMillis)
                                if (targetState == COMPACT_ROUTE_HOME) {
                                    (slideInHorizontally(motion) { -it / 4 } + fadeIn(tween(LodyMotion.baseMillis))) togetherWith
                                        slideOutHorizontally(motion) { it }
                                } else {
                                    slideInHorizontally(motion) { it } togetherWith
                                        (slideOutHorizontally(motion) { -it / 4 } + fadeOut(tween(LodyMotion.baseMillis)))
                                }.using(null) // Full-screen pages; IME resizing must not animate the route's size again.
                            }, label = "session-navigation",
                        ) { destination ->
                            val id = destination.takeUnless { it == COMPACT_ROUTE_CREATE || it == COMPACT_ROUTE_HOME }
                            if (id != null && workspace != null) {
                                chatSlotFor(id)(
                                    ActiveChatSlotArgs(
                                        id = id,
                                        workspace = workspace,
                                        catalog = catalog,
                                        selectedTitle = selectedTitle,
                                        members = members,
                                        draftTab = draftTab,
                                        statusView = statusView,
                                        leadingChrome = ChatLeadingChrome.Back {
                                            if (draftTab?.id == id) draftTab = null
                                            selectedId = null
                                        },
                                        handleBack = true,
                                        inspectorHost = null,
                                        tabletopHinge = tabletopHinge,
                                        keepSelectionOnToday = false,
                                    ),
                                )
                            } else if (destination == COMPACT_ROUTE_CREATE && workspace != null) {
                                // Like web, new session is its own full screen over Home; back returns.
                                createSlot(CreateSlotArgs(catalog, workspace, handleBack = true))
                            } else {
                                chatListSlot(listArgs)
                            }
                        }
                    }
                }
                SnackbarHost(
                    hostState = routeSnackbar,
                    modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding(),
                )
            }
            }
        }
    }
}

/**
 * Reduces account verification and catalog sync state to Home's top-bar status pill, matching iOS
 * `InboxController.syncState`: syncing while restoring or catching up, connecting when offline or
 * paused, and live only once verified and synchronized (or when no sync runs for the workspace).
 */
internal fun homeSyncState(auth: AuthState, catalog: CatalogState): HomeSyncState {
    val workspace = catalog.workspace
    if (workspace != null && workspace.contentMode != WorkspaceContentMode.PLAINTEXT) return HomeSyncState.Live
    if (!auth.verified) return if (auth.busy) HomeSyncState.Syncing else HomeSyncState.Connecting
    return when (catalog.phase) {
        ConnectionPhase.CONNECTING, ConnectionPhase.SYNCING -> HomeSyncState.Syncing
        ConnectionPhase.UNAVAILABLE, ConnectionPhase.PAUSED -> HomeSyncState.Connecting
        ConnectionPhase.DISCONNECTED -> if (workspace != null) HomeSyncState.Syncing else HomeSyncState.Live
        ConnectionPhase.LIVE -> HomeSyncState.Live
    }
}

@Composable
private fun uiState(auth: AuthState, catalog: CatalogState): ChatListUiState {
    val user = auth.account
    val workspace = catalog.workspace
    val snapshot = catalog.snapshot
    // Only actionable connection state reaches the sync pill; a live list shows none.
    val sync = homeSyncState(auth, catalog)
    val placeholder = when {
        workspace?.contentMode == app.lody.android.auth.WorkspaceContentMode.E2EE -> stringResource(R.string.workspace_e2ee_unsupported)
        workspace?.contentMode == app.lody.android.auth.WorkspaceContentMode.UNKNOWN -> stringResource(R.string.workspace_mode_unconfirmed)
        snapshot == null && catalog.phase in setOf(ConnectionPhase.UNAVAILABLE, ConnectionPhase.PAUSED) -> stringResource(R.string.home_offline)
        snapshot == null && user?.workspaces?.isEmpty() == true -> stringResource(R.string.home_no_workspaces)
        snapshot == null -> stringResource(R.string.home_loading)
        else -> stringResource(R.string.home_empty)
    }
    val name = workspace?.name ?: stringResource(R.string.app_name)
    return ChatListUiState(
        workspaceName = name,
        initial = name.take(1).uppercase(),
        // The selected workspace's logo comes from the account's list (the catalog may hold an older copy).
        workspaceImage = user?.workspaces?.firstOrNull { it.id == workspace?.id }?.image ?: workspace?.image,
        accountImage = user?.image,
        sync = sync,
        accountName = user?.name.orEmpty(),
        accountEmail = user?.email.orEmpty(),
        timeline = snapshot?.let { ChatListModel.timeline(it) }.orEmpty(),
        snapshot = snapshot,
        userId = user?.id,
        projects = snapshot?.let(ChatListModel::groups).orEmpty(),
        placeholder = placeholder,
        workspaces = user?.workspaces.orEmpty(),
        workspaceId = workspace?.id,
    )
}

/** The conversation's header and sending context from the catalog (title, project · branch). */
private fun chatContext(catalog: CatalogState, id: String, title: String, user: app.lody.android.auth.Account, draftTab: CatalogSession? = null): app.lody.android.chat.ChatContext {
    val snapshot = catalog.snapshot
    val session = snapshot?.sessions?.firstOrNull { it.id == id } ?: draftTab
    val allSessions = if (draftTab != null && snapshot?.sessions?.none { it.id == draftTab.id } == true) snapshot.sessions + draftTab else snapshot?.sessions.orEmpty()
    val project = snapshot?.projects?.firstOrNull { it.id == session?.projectId && !it.id.endsWith(":unassigned") }
    val subtitle = listOfNotNull(project?.name, session?.branchName).joinToString(" · ")
    val repository = project?.repoFullName ?: session?.projectId?.removePrefix("github:")?.takeIf { session.projectId.startsWith("github:") }
    return app.lody.android.chat.ChatContext(
        session?.title?.ifBlank { null } ?: title, subtitle, session, user,
        relatedSessions = snapshot?.sessions.orEmpty(),
        closedTabs = session?.let { app.lody.android.chat.DirectoryTabs.closed(it, allSessions) }.orEmpty(),
        tabs = session?.let { app.lody.android.chat.DirectoryTabs.sessions(it, allSessions) }.orEmpty(),
        repository = repository.orEmpty(),
        repositories = (listOfNotNull(repository?.takeIf { it.isNotEmpty() }) + project?.repositories.orEmpty()).distinctBy { it.lowercase() },
        machineName = session?.let { snapshot?.machineNames?.get(it.machineId) }.orEmpty(),
        machineSimulator = session?.let { snapshot?.machineSimulators?.get(it.machineId) },
        machineEmulator = session?.let { snapshot?.machineEmulators?.get(it.machineId) } == "available",
        machineCapabilities = session?.let { snapshot?.machineCapabilities?.get(it.machineId) }.orEmpty(),
        machineKind = snapshot?.let { app.lody.android.create.CreateSessionModel.machineKind(it, session?.machineId) }
            ?: app.lody.android.create.CreateSessionModel.MachineKind.Laptop,
        agentConfigName = session?.agentConfigId?.let { config ->
            snapshot?.agentUsage?.get(session.machineId)?.configs?.firstOrNull { it.id == config }?.name?.ifBlank { null }
        },
        statusRow = snapshot?.let { ChatListModel.layoutRow(it, id) },
    )
}

/** Status view writes through the selected workspace's runtime lease. */
private class RuntimeStatusViewService(private val repository: ChatRepository, private val scope: RuntimeScope) : StatusViewService {
    override suspend fun run(command: app.lody.android.runtime.StatusViewCommand, list: app.lody.android.runtime.StatusViewScope?) = repository.statusView(scope, command, list)
    override suspend fun presets() = repository.snoozePresets(scope)
}

private data class ChatListSlotArgs(
    val uiState: ChatListUiState,
    val catalog: CatalogState,
    val workspace: app.lody.android.auth.Workspace?,
    val activeScope: RuntimeScope?,
    val statusView: StatusViewService?,
    val onToggleSessionRead: ((String, Boolean) -> Unit)?,
    val onSubmitConvertedTask: ((app.lody.android.runtime.CreateRequest) -> Unit)?,
    val externalTodayTarget: TodayExternalTarget?,
    val selectedTab: HomeTab,
    val selectedSessionId: String?,
    val sidebarMode: Boolean,
    val settingsDestination: SettingsDestination?,
    val scheduleEditorId: String?,
)

private data class ActiveChatSlotArgs(
    val id: String,
    val workspace: app.lody.android.auth.Workspace,
    val catalog: CatalogState,
    val selectedTitle: String,
    val members: Map<String, WorkspaceMember>,
    val draftTab: CatalogSession?,
    val statusView: StatusViewService?,
    val leadingChrome: ChatLeadingChrome,
    val handleBack: Boolean,
    val inspectorHost: ChatInspectorHost?,
    val tabletopHinge: TabletopHinge?,
    val keepSelectionOnToday: Boolean,
)

private data class CreateSlotArgs(
    val catalog: CatalogState,
    val workspace: app.lody.android.auth.Workspace,
    val handleBack: Boolean,
)
