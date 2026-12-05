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

    /** Diffs, project files, PR details, and previews can dock in a right-hand inspector column. */
    val canDockInspector: Boolean get() = (mode == HomeLayoutMode.Wide && widthDp >= MinInspectorWindowWidth) || mode == HomeLayoutMode.Book

    /** Extra-large displays (`>= 1120dp`) can keep Sidebar, Detail, and Inspector visible together. */
    val supportsThreePanes: Boolean get() = mode == HomeLayoutMode.Wide && widthDp >= ThreePaneMinWidth

    companion object {
        val MinRegularHeight: Dp = 480.dp
        val WidePortraitThreshold: Dp = 680.dp
        val MinBookPaneWidth: Dp = 280.dp
        val MinTabletopPaneHeight: Dp = 200.dp
        val FoldableSidebarWidth: Dp = 288.dp
        val TabletSidebarWidth: Dp = 320.dp
        val TabletSidebarThreshold: Dp = 800.dp
        val MinInspectorWindowWidth: Dp = 680.dp
        val ThreePaneMinWidth: Dp = 1120.dp
        val OverlayDrawerWidth: Dp = 312.dp
    }
}

/** Pure visibility plan for sidebar, detail, and inspector columns across every posture. */
data class AdaptivePaneVisibility(
    val showSidebarInline: Boolean,
    val showSidebarOverlay: Boolean,
    val showInspectorInline: Boolean,
    /** In Book mode with an open inspector, left half becomes Detail and right half becomes Inspector. */
    val bookInspectorSwap: Boolean,
    /** Whether the detail header should offer the sidebar toggle button (`LodyIcons.PanelLeft`). */
    val showSidebarToggle: Boolean,
    /** Whether the sidebar toggle currently represents a visible sidebar (for TalkBack label). */
    val sidebarCurrentlyVisible: Boolean,
)

/**
 * Pure layout classifier matching iOS `LodyHomeLayout` plus Android foldable hardware postures:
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

/**
 * Resolves which panes are visible for [layout] given the user's sidebar preference, transient
 * overlay drawer state, and whether an auxiliary inspector panel is active.
 */
fun resolveAdaptivePaneVisibility(
    layout: AdaptiveHomeLayout,
    sidebarUserOpen: Boolean,
    overlayDrawerOpen: Boolean,
    inspectorOpen: Boolean,
): AdaptivePaneVisibility = when (layout.mode) {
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
    HomeLayoutMode.Book -> {
        val dockedInspector = inspectorOpen && layout.canDockInspector
        AdaptivePaneVisibility(
            showSidebarInline = !dockedInspector,
            showSidebarOverlay = dockedInspector && overlayDrawerOpen,
            showInspectorInline = dockedInspector,
            bookInspectorSwap = dockedInspector,
            // In Book List+Chat the sidebar is already pinned on the left half; when swapped to
            // Chat+Inspector, expose the sidebar toggle so the user can still reach the list.
            showSidebarToggle = dockedInspector,
            sidebarCurrentlyVisible = !dockedInspector || overlayDrawerOpen,
        )
    }
    HomeLayoutMode.Wide -> {
        val dockedInspector = inspectorOpen && layout.canDockInspector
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

/** Settings sub-pages lifted to [HomeActivity] so fold/unfold preserves the open Settings route. */
enum class SettingsDestination {
    Agents,
    Preferences,
    Roles,
    Shortcuts,
    GitHub,
    Members,
    Projects,
}

/** Which sidebar surface toggling `PanelLeft` controls for the current layout and inspector state. */
enum class SidebarToggleAction {
    ToggleOverlayDrawer,
    ToggleInlineSidebar,
    None,
}

fun resolveSidebarToggleAction(
    layout: AdaptiveHomeLayout,
    visibility: AdaptivePaneVisibility,
    inspectorOpen: Boolean,
): SidebarToggleAction = when {
    layout.isTall || visibility.bookInspectorSwap || (layout.isWide && inspectorOpen && !layout.supportsThreePanes) ->
        SidebarToggleAction.ToggleOverlayDrawer
    layout.isWide -> SidebarToggleAction.ToggleInlineSidebar
    else -> SidebarToggleAction.None
}

/**
 * Compact / Tabletop navigation destination. Preserves an active create draft or non-Chats tab
 * when folding from a regular multi-pane window instead of dropping back into a kept `selectedId`.
 */
fun resolveCompactRoute(
    selectedId: String?,
    creating: Boolean,
    homeTab: HomeTab,
): String = when {
    creating -> "create"
    homeTab != HomeTab.Chats -> "home"
    selectedId != null -> selectedId
    else -> "home"
}

/**
 * The conversation id actually on screen right now, used for read receipts and Tab browsing so
 * backgrounded selections (e.g. while viewing Today/Schedules/Settings or creating a chat in a
 * regular split layout) are never silently marked read.
 */
fun visibleConversationId(
    selectedId: String?,
    creating: Boolean,
    homeTab: HomeTab,
): String? = selectedId?.takeIf { !creating && homeTab == HomeTab.Chats }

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
 * Observes window bounds and Jetpack WindowManager [FoldingFeature] postures reactively without
 * triggering Activity recreation.
 */
@Composable
fun rememberAdaptiveHomeLayout(overrideHinge: HingeFeature? = null): AdaptiveHomeLayout {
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

    val effectiveHinge = overrideHinge ?: detectedHinge
    return remember(widthDp, heightDp, effectiveHinge) {
        resolveAdaptiveHomeLayout(widthDp, heightDp, effectiveHinge)
    }
}
