package app.lody.android.home

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowMetricsCalculator
import app.lody.android.designsystem.LodyBreakpoint

/**
 * Window presentation modes adapted from iOS `LodyHomeLayout` (`compact`, `tall`, `wide`, `book`)
 * plus Android's horizontal-hinge `Tabletop` posture. Unlike iOS (which uses `tall` for all
 * regular portrait windows), Android promotes `>=680dp` unfolded foldables to `Wide` so inner
 * square/portrait foldable displays keep a persistent collapsible sidebar beside the active chat.
 */
enum class HomeLayoutMode {
    /** Single-pane navigation stack: cover screen, standard phones, or compact-height windows. */
    Compact,
    /** Narrow regular portrait (`600..679dp` and `width < height`): full-width detail + overlay drawer. */
    Tall,
    /** Unfolded foldable, tablet, or wide window: persistent collapsible sidebar beside detail. */
    Wide,
    /** Half-opened vertical hinge (`FoldingFeature.Orientation.VERTICAL`): two panes aligned across the fold. */
    Book,
    /** Half-opened horizontal hinge (`FoldingFeature.Orientation.HORIZONTAL`): transcript above, composer below. */
    Tabletop,
}

enum class HingeOrientation { Vertical, Horizontal }

/** Pure display-independent snapshot of a Jetpack WindowManager [FoldingFeature]. */
data class HingeFeature(
    val orientation: HingeOrientation,
    val isSeparating: Boolean,
    val isHalfOpened: Boolean,
    val occludesContent: Boolean,
    val leftDp: Dp,
    val topDp: Dp,
    val rightDp: Dp,
    val bottomDp: Dp,
) {
    val widthDp: Dp get() = (rightDp - leftDp).coerceAtLeast(0.dp)
    val heightDp: Dp get() = (bottomDp - topDp).coerceAtLeast(0.dp)
}

/** Resolved layout metrics for the current window dimensions and foldable hinge state. */
data class AdaptiveHomeLayout(
    val mode: HomeLayoutMode,
    val widthDp: Dp,
    val heightDp: Dp,
    val sidebarWidthDp: Dp = 0.dp,
    val hingeLeadingDp: Dp = 0.dp,
    val hingeGapDp: Dp = 0.dp,
) {
    val isCompact: Boolean get() = mode == HomeLayoutMode.Compact
    val isTall: Boolean get() = mode == HomeLayoutMode.Tall
    val isWide: Boolean get() = mode == HomeLayoutMode.Wide
    val isBook: Boolean get() = mode == HomeLayoutMode.Book
    val isTabletop: Boolean get() = mode == HomeLayoutMode.Tabletop

    /** Multi-pane or overlay-drawer regular shell (everything except Compact phone and Tabletop). */
    val isRegular: Boolean get() = mode == HomeLayoutMode.Tall || mode == HomeLayoutMode.Wide || mode == HomeLayoutMode.Book

    /** Two panes sit side by side by default (`Wide` and `Book`). */
    val showsSideBySide: Boolean get() = mode == HomeLayoutMode.Wide || mode == HomeLayoutMode.Book

    /** Diffs, project files, PR details and previews dock beside the chat instead of opening as sheets. */
    val canDockInspector: Boolean get() = (mode == HomeLayoutMode.Wide && widthDp >= MinInspectorWindowWidth) || mode == HomeLayoutMode.Book

    /** Wide enough (`>= 1120 dp`) to keep the sidebar, the chat and a docked inspector side by side. */
    val supportsThreePanes: Boolean get() = mode == HomeLayoutMode.Wide && widthDp >= ThreePaneMinWidth

    companion object {
        val MinRegularHeight: Dp = 480.dp
        val WidePortraitThreshold: Dp = 680.dp
        val MinBookPaneWidth: Dp = 280.dp
        val MinTabletopPaneHeight: Dp = 200.dp
        val FoldableSidebarWidth: Dp = 288.dp
        val TabletSidebarWidth: Dp = 320.dp
        val TabletSidebarThreshold: Dp = 800.dp
        val OverlayDrawerWidth: Dp = 312.dp
        val MinSidebarWidth: Dp = 240.dp
        val MaxSidebarWidth: Dp = 460.dp
        val MinDetailWidth: Dp = 320.dp
        val MinInspectorWidth: Dp = 280.dp
        val MinInspectorWindowWidth: Dp = 680.dp
        val ThreePaneMinWidth: Dp = 1120.dp
        const val DefaultInspectorFraction: Float = 0.45f
        const val MinInspectorFraction: Float = 0.28f
        const val MaxInspectorFraction: Float = 0.68f
    }
}

/**
 * Pure layout classifier for the current window size and foldable hinge (see [HomeLayoutMode]):
 * - Vertical separating hinge with two usable halves (`>= 280dp`) -> [HomeLayoutMode.Book]
 * - Horizontal separating hinge with two usable halves (`>= 200dp`) -> [HomeLayoutMode.Tabletop]
 * - Narrow width (`< 600dp`) or compact height (`< 480dp`) -> [HomeLayoutMode.Compact]
 * - Narrow portrait regular (`600..679dp`, `width < height`) -> [HomeLayoutMode.Tall]
 * - Unfolded portrait (`>= 680dp`), landscape regular (`>= 600dp`), or tablet -> [HomeLayoutMode.Wide]
 */
fun resolveAdaptiveHomeLayout(
    widthDp: Dp,
    heightDp: Dp,
    hinge: HingeFeature? = null,
): AdaptiveHomeLayout {
    if (widthDp <= 0.dp || heightDp <= 0.dp) {
        return AdaptiveHomeLayout(HomeLayoutMode.Compact, widthDp.coerceAtLeast(0.dp), heightDp.coerceAtLeast(0.dp))
    }

    if (hinge != null && hinge.isSeparating) {
        when (hinge.orientation) {
            HingeOrientation.Vertical -> {
                val leftPane = hinge.leftDp
                val rightPane = widthDp - hinge.rightDp
                if (heightDp >= AdaptiveHomeLayout.MinRegularHeight &&
                    leftPane >= AdaptiveHomeLayout.MinBookPaneWidth &&
                    rightPane >= AdaptiveHomeLayout.MinBookPaneWidth
                ) {
                    return AdaptiveHomeLayout(
                        mode = HomeLayoutMode.Book,
                        widthDp = widthDp,
                        heightDp = heightDp,
                        sidebarWidthDp = leftPane,
                        hingeLeadingDp = leftPane,
                        hingeGapDp = hinge.widthDp,
                    )
                }
            }
            HingeOrientation.Horizontal -> {
                val topPane = hinge.topDp
                val bottomPane = heightDp - hinge.bottomDp
                if (topPane >= AdaptiveHomeLayout.MinTabletopPaneHeight &&
                    bottomPane >= AdaptiveHomeLayout.MinTabletopPaneHeight
                ) {
                    return AdaptiveHomeLayout(
                        mode = HomeLayoutMode.Tabletop,
                        widthDp = widthDp,
                        heightDp = heightDp,
                        hingeLeadingDp = topPane,
                        hingeGapDp = hinge.heightDp,
                    )
                }
            }
        }
    }

    if (widthDp < LodyBreakpoint.medium || heightDp < AdaptiveHomeLayout.MinRegularHeight) {
        return AdaptiveHomeLayout(HomeLayoutMode.Compact, widthDp, heightDp)
    }

    if (widthDp < AdaptiveHomeLayout.WidePortraitThreshold && widthDp < heightDp) {
        return AdaptiveHomeLayout(
            mode = HomeLayoutMode.Tall,
            widthDp = widthDp,
            heightDp = heightDp,
            sidebarWidthDp = AdaptiveHomeLayout.OverlayDrawerWidth,
        )
    }

    val sidebarWidth = if (widthDp >= AdaptiveHomeLayout.TabletSidebarThreshold) {
        AdaptiveHomeLayout.TabletSidebarWidth
    } else {
        AdaptiveHomeLayout.FoldableSidebarWidth
    }
    return AdaptiveHomeLayout(
        mode = HomeLayoutMode.Wide,
        widthDp = widthDp,
        heightDp = heightDp,
        sidebarWidthDp = sidebarWidth,
    )
}

/** Which Home columns are visible for a regular window (see [resolveAdaptivePaneVisibility]). */
data class AdaptivePaneVisibility(
    val showSidebarInline: Boolean,
    /** The Chats list as a drawer over the detail pane (`Tall`, or beside a docked inspector). */
    val showSidebarOverlay: Boolean,
    val showInspectorInline: Boolean,
    /** `Book` with a docked inspector: the chat moves to the leading half and the inspector takes the other. */
    val bookInspectorSwap: Boolean,
    /** Whether detail headers offer the sidebar toggle (`LodyIcons.PanelLeft`). */
    val showSidebarToggle: Boolean,
    /** Whether the list is on screen; drives the toggle's TalkBack label. */
    val sidebarCurrentlyVisible: Boolean,
)

/**
 * Resolves which Home columns are visible for [layout] given the user's inline sidebar preference
 * (`Wide`), the transient drawer state and whether a conversation has an inspector panel open.
 * A docked inspector takes the sidebar's room below [AdaptiveHomeLayout.ThreePaneMinWidth] and the
 * trailing half in `Book`; the list then stays reachable as a drawer.
 */
fun resolveAdaptivePaneVisibility(
    layout: AdaptiveHomeLayout,
    sidebarUserOpen: Boolean,
    overlayDrawerOpen: Boolean,
    inspectorOpen: Boolean = false,
): AdaptivePaneVisibility {
    val dockedInspector = inspectorOpen && layout.canDockInspector
    return when (layout.mode) {
        HomeLayoutMode.Compact, HomeLayoutMode.Tabletop -> AdaptivePaneVisibility(
            showSidebarInline = false,
            showSidebarOverlay = false,
            showInspectorInline = false,
            bookInspectorSwap = false,
            showSidebarToggle = false,
            sidebarCurrentlyVisible = false,
        )
        HomeLayoutMode.Tall -> AdaptivePaneVisibility(
            showSidebarInline = false,
            showSidebarOverlay = overlayDrawerOpen,
            showInspectorInline = false,
            bookInspectorSwap = false,
            showSidebarToggle = true,
            sidebarCurrentlyVisible = overlayDrawerOpen,
        )
        HomeLayoutMode.Book -> AdaptivePaneVisibility(
            showSidebarInline = !dockedInspector,
            showSidebarOverlay = dockedInspector && overlayDrawerOpen,
            showInspectorInline = dockedInspector,
            bookInspectorSwap = dockedInspector,
            showSidebarToggle = dockedInspector,
            sidebarCurrentlyVisible = !dockedInspector || overlayDrawerOpen,
        )
        HomeLayoutMode.Wide -> {
            val inlineSidebar = sidebarUserOpen && (!dockedInspector || layout.supportsThreePanes)
            val overlaySidebar = dockedInspector && !layout.supportsThreePanes && overlayDrawerOpen
            AdaptivePaneVisibility(
                showSidebarInline = inlineSidebar,
                showSidebarOverlay = overlaySidebar,
                showInspectorInline = dockedInspector,
                bookInspectorSwap = false,
                showSidebarToggle = true,
                sidebarCurrentlyVisible = inlineSidebar || overlaySidebar,
            )
        }
    }
}

/** Settings sub-pages, lifted to [HomeActivity] so fold/unfold keeps the open Settings page. */
enum class SettingsDestination {
    Agents,
    Preferences,
    Roles,
    Shortcuts,
    GitHub,
    Members,
    Projects,
}

/** What the `PanelLeft` toggle controls for the current layout. */
enum class SidebarToggleAction {
    ToggleOverlayDrawer,
    ToggleInlineSidebar,
    None,
}

fun resolveSidebarToggleAction(
    layout: AdaptiveHomeLayout,
    visibility: AdaptivePaneVisibility,
): SidebarToggleAction = when (layout.mode) {
    HomeLayoutMode.Tall -> SidebarToggleAction.ToggleOverlayDrawer
    // A docked inspector below the three-pane width has taken the sidebar's room.
    HomeLayoutMode.Wide -> if (visibility.showInspectorInline && !layout.supportsThreePanes) {
        SidebarToggleAction.ToggleOverlayDrawer
    } else {
        SidebarToggleAction.ToggleInlineSidebar
    }
    HomeLayoutMode.Book -> if (visibility.bookInspectorSwap) SidebarToggleAction.ToggleOverlayDrawer else SidebarToggleAction.None
    HomeLayoutMode.Compact, HomeLayoutMode.Tabletop -> SidebarToggleAction.None
}

/**
 * Compact / Tabletop navigation destination. Folding from a regular window keeps an open New chat
 * or a non-Chats tab instead of dropping back into the selection kept behind it.
 */
fun resolveCompactRoute(
    selectedId: String?,
    creating: Boolean,
    homeTab: HomeTab,
): String = when {
    creating -> COMPACT_ROUTE_CREATE
    homeTab != HomeTab.Chats -> COMPACT_ROUTE_HOME
    selectedId != null -> selectedId
    else -> COMPACT_ROUTE_HOME
}

internal const val COMPACT_ROUTE_HOME = "home"
internal const val COMPACT_ROUTE_CREATE = "create"

/**
 * The conversation actually on screen, for read receipts and Tab browsing: a selection kept behind
 * Today, Schedules, Settings or New chat in a regular window is never marked read.
 */
fun visibleConversationId(
    selectedId: String?,
    creating: Boolean,
    homeTab: HomeTab,
): String? = selectedId?.takeIf { !creating && homeTab == HomeTab.Chats }

/**
 * Clamps a user-dragged sidebar width to keep both the sidebar (`>= 240dp`, `<= 460dp`) and the
 * detail pane (`>= 320dp`, plus any [reservedTrailingDp]) usable inside [windowWidthDp].
 */
fun resolveSidebarPaneWidth(
    windowWidthDp: Dp,
    defaultWidthDp: Dp,
    preferredWidthDp: Dp?,
    reservedTrailingDp: Dp = 0.dp,
): Dp {
    val maxAllowed = (windowWidthDp - AdaptiveHomeLayout.MinDetailWidth - reservedTrailingDp)
        .coerceAtMost(AdaptiveHomeLayout.MaxSidebarWidth)
        .coerceAtLeast(AdaptiveHomeLayout.MinSidebarWidth)
    return (preferredWidthDp ?: defaultWidthDp).coerceIn(AdaptiveHomeLayout.MinSidebarWidth, maxAllowed)
}

/**
 * Resolves the docked right-hand inspector width inside [availableWidthDp] (the detail + inspector
 * area after any visible inline sidebar), defaulting to iOS's 0.45 fraction and clamping so both
 * detail (`>= 320dp`) and inspector (`>= 280dp`) remain usable.
 */
fun resolveInspectorPaneWidth(
    availableWidthDp: Dp,
    preferredFraction: Float?,
): Dp {
    if (availableWidthDp <= 0.dp) return 0.dp
    val fraction = (preferredFraction ?: AdaptiveHomeLayout.DefaultInspectorFraction)
        .coerceIn(AdaptiveHomeLayout.MinInspectorFraction, AdaptiveHomeLayout.MaxInspectorFraction)
    val minAllowed = AdaptiveHomeLayout.MinInspectorWidth.coerceAtMost(availableWidthDp)
    val maxAllowed = (availableWidthDp - AdaptiveHomeLayout.MinDetailWidth)
        .coerceIn(minAllowed, availableWidthDp)
    return (availableWidthDp * fraction).coerceIn(minAllowed, maxAllowed)
}

internal fun FoldingFeature.toHingeFeature(density: Density): HingeFeature = with(density) {
    HingeFeature(
        orientation = if (orientation == FoldingFeature.Orientation.VERTICAL) {
            HingeOrientation.Vertical
        } else {
            HingeOrientation.Horizontal
        },
        isSeparating = isSeparating,
        isHalfOpened = state == FoldingFeature.State.HALF_OPENED,
        occludesContent = occlusionType == FoldingFeature.OcclusionType.FULL,
        leftDp = bounds.left.toDp(),
        topDp = bounds.top.toDp(),
        rightDp = bounds.right.toDp(),
        bottomDp = bounds.bottom.toDp(),
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Observes window bounds and Jetpack WindowManager [FoldingFeature] postures reactively. Hosts
 * declare size `configChanges` (see `HomeActivity` in the manifest) so folding, unfolding and
 * resizing recompose in place instead of recreating the Activity.
 */
@Composable
fun rememberAdaptiveHomeLayout(): AdaptiveHomeLayout {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val density = LocalDensity.current
    val windowInfo = LocalWindowInfo.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var detectedHinge by remember(activity) { mutableStateOf<HingeFeature?>(null) }
    LaunchedEffect(activity, lifecycleOwner, density) {
        if (activity == null) return@LaunchedEffect
        val tracker = WindowInfoTracker.getOrCreate(activity)
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            tracker.windowLayoutInfo(activity).collect { info ->
                val feature = info.displayFeatures
                    .filterIsInstance<FoldingFeature>()
                    .firstOrNull { it.isSeparating }
                detectedHinge = feature?.toHingeFeature(density)
            }
        }
    }

    val containerSize = windowInfo.containerSize
    val fallbackBounds = if (containerSize.width <= 0 || containerSize.height <= 0) {
        activity?.let { WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(it).bounds }
    } else null
    val widthPx = if (containerSize.width > 0) containerSize.width else (fallbackBounds?.width() ?: 0)
    val heightPx = if (containerSize.height > 0) containerSize.height else (fallbackBounds?.height() ?: 0)
    val widthDp = with(density) { widthPx.toDp() }
    val heightDp = with(density) { heightPx.toDp() }

    val hinge = detectedHinge
    return remember(widthDp, heightDp, hinge) {
        resolveAdaptiveHomeLayout(widthDp, heightDp, hinge)
    }
}
