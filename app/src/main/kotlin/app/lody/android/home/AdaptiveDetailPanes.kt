package app.lody.android.home

import android.content.Context
import android.view.PointerIcon as AndroidPointerIcon
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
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
import app.lody.android.designsystem.LodyStroke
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

/** Standard top-bar button toggling the Chats sidebar or drawer in Wide and Tall layouts. */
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
 * Multi-pane host for regular windows:
 * - `Wide`: collapsible leading Chats sidebar beside the detail pane, plus a trailing docked
 *   [inspector] (which takes the sidebar's room below the three-pane width).
 * - `Book`: `[Sidebar | Hinge | Detail]`, or `[Detail | Hinge | Inspector]` while an inspector is open.
 * - `Tall`: full-width detail with the Chats list as an overlay drawer.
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
    val context = LocalContext.current
    val density = LocalDensity.current
    val startSafeInset = WindowInsets.safeDrawing.only(WindowInsetsSides.Start)
    val endSafeInset = WindowInsets.safeDrawing.only(WindowInsetsSides.End)
    val bookStartHalfWidth = bookLeadingHalfWidth(layout, LocalLayoutDirection.current)
    val showingInspector = layout.isWide && visibility.showInspectorInline && inspector != null
    var preferredSidebarWidth by remember { mutableStateOf(AdaptivePanePreferences.loadSidebarWidth(context)) }
    var draggingSidebar by remember { mutableStateOf(false) }
    var preferredInspectorFraction by remember { mutableStateOf(AdaptivePanePreferences.loadInspectorFraction(context)) }
    var draggingInspector by remember { mutableStateOf(false) }
    val reservedForInspector = if (showingInspector) AdaptiveHomeLayout.MinInspectorWidth else 0.dp
    val resolvedSidebarWidth = resolveSidebarPaneWidth(
        windowWidthDp = layout.widthDp,
        defaultWidthDp = layout.sidebarWidthDp,
        preferredWidthDp = preferredSidebarWidth,
        reservedTrailingDp = reservedForInspector,
    )
    val sidebarWidth = rememberSidebarWidth(layout, visibility.showSidebarInline, resolvedSidebarWidth, draggingSidebar)
    val sidebarHasWidth by remember(sidebarWidth) { derivedStateOf { sidebarWidth.value > 0.dp } }
    // `sidebar()` hosts the movable Chats list: it must never be composed in two places at once.
    val inlineSidebarMounted = when (layout.mode) {
        HomeLayoutMode.Wide -> !visibility.showSidebarOverlay && (visibility.showSidebarInline || sidebarHasWidth)
        HomeLayoutMode.Book -> !visibility.bookInspectorSwap && !visibility.showSidebarOverlay
        else -> false
    }

    Box(Modifier.fillMaxSize().background(colors.bgBase)) {
        when (layout.mode) {
            HomeLayoutMode.Book -> Row(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .width(bookStartHalfWidth)
                        .fillMaxHeight()
                        .consumeWindowInsets(endSafeInset),
                ) {
                    if (visibility.bookInspectorSwap) detail() else if (inlineSidebarMounted) sidebar()
                }
                HingeSeparator(layout.hingeGapDp.coerceAtLeast(LodyStroke.default))
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .consumeWindowInsets(startSafeInset),
                ) {
                    if (visibility.bookInspectorSwap && inspector != null) inspector() else detail()
                }
            }
            HomeLayoutMode.Wide -> {
                var wideWidthPx by remember { mutableIntStateOf(0) }
                val wideWidthDp = if (wideWidthPx > 0) with(density) { wideWidthPx.toDp() } else layout.widthDp
                val availableAfterSidebar = (wideWidthDp - if (visibility.showSidebarInline) resolvedSidebarWidth else 0.dp)
                    .coerceAtLeast(0.dp)
                val targetInspectorWidth = resolveInspectorPaneWidth(availableAfterSidebar, preferredInspectorFraction)
                val inspectorWidth = rememberInspectorWidth(targetInspectorWidth, availableAfterSidebar, draggingInspector)
                Box(
                    Modifier
                        .fillMaxSize()
                        .onSizeChanged { wideWidthPx = it.width },
                ) {
                    Row(Modifier.fillMaxSize()) {
                        if (inlineSidebarMounted) {
                            // The width animates in the layout phase only, so collapsing does not recompose
                            // the shell every frame.
                            Box(
                                Modifier
                                    .layout { measurable, constraints ->
                                        val width = sidebarWidth.value.roundToPx().coerceIn(0, constraints.maxWidth)
                                        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                                        layout(width, placeable.height) { placeable.place(0, 0) }
                                    }
                                    .fillMaxHeight()
                                    .clipToBounds()
                                    .consumeWindowInsets(endSafeInset),
                            ) {
                                Box(
                                    Modifier
                                        .requiredWidth(resolvedSidebarWidth)
                                        .fillMaxHeight(),
                                ) {
                                    sidebar()
                                }
                            }
                            VerticalDivider(color = colors.borderSubtle)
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
                            VerticalDivider(color = colors.borderSubtle)
                            Box(
                                Modifier
                                    .layout { measurable, constraints ->
                                        val width = inspectorWidth.value.roundToPx().coerceIn(0, constraints.maxWidth)
                                        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                                        layout(width, placeable.height) { placeable.place(0, 0) }
                                    }
                                    .fillMaxHeight()
                                    .consumeWindowInsets(startSafeInset),
                            ) {
                                inspector()
                            }
                        }
                    }
                    if (visibility.showSidebarInline) {
                        var dragOriginWidth by remember { mutableStateOf(resolvedSidebarWidth) }
                        var dragAccumulatedDp by remember { mutableStateOf(0.dp) }
                        SplitResizeSash(
                            seamOffsetPx = { with(density) { sidebarWidth.value.roundToPx() } },
                            onDragStart = {
                                draggingSidebar = true
                                dragOriginWidth = resolvedSidebarWidth
                                dragAccumulatedDp = 0.dp
                            },
                            onDragDelta = { logicalDeltaDp ->
                                dragAccumulatedDp += logicalDeltaDp
                                preferredSidebarWidth = resolveSidebarPaneWidth(
                                    windowWidthDp = wideWidthDp,
                                    defaultWidthDp = layout.sidebarWidthDp,
                                    preferredWidthDp = dragOriginWidth + dragAccumulatedDp,
                                    reservedTrailingDp = reservedForInspector,
                                )
                            },
                            onDragEnd = {
                                draggingSidebar = false
                                AdaptivePanePreferences.storeSidebarWidth(context, preferredSidebarWidth)
                            },
                            onDoubleTapReset = {
                                draggingSidebar = false
                                preferredSidebarWidth = null
                                AdaptivePanePreferences.storeSidebarWidth(context, null)
                            },
                            modifier = Modifier.align(Alignment.TopStart),
                        )
                    }
                    if (showingInspector && availableAfterSidebar > 0.dp) {
                        var dragOriginWidth by remember { mutableStateOf(targetInspectorWidth) }
                        var dragAccumulatedDp by remember { mutableStateOf(0.dp) }
                        SplitResizeSash(
                            seamOffsetPx = {
                                val totalPx = if (wideWidthPx > 0) wideWidthPx else with(density) { wideWidthDp.roundToPx() }
                                (totalPx - with(density) { inspectorWidth.value.roundToPx() }).coerceAtLeast(0)
                            },
                            onDragStart = {
                                draggingInspector = true
                                dragOriginWidth = targetInspectorWidth
                                dragAccumulatedDp = 0.dp
                            },
                            onDragDelta = { logicalDeltaDp ->
                                dragAccumulatedDp += logicalDeltaDp
                                // Moving the divider toward the leading side widens the trailing inspector.
                                val candidateWidth = dragOriginWidth - dragAccumulatedDp
                                if (availableAfterSidebar > 0.dp) {
                                    val rawFraction = (candidateWidth / availableAfterSidebar).coerceIn(
                                        AdaptiveHomeLayout.MinInspectorFraction,
                                        AdaptiveHomeLayout.MaxInspectorFraction,
                                    )
                                    val clampedWidth = resolveInspectorPaneWidth(availableAfterSidebar, rawFraction)
                                    preferredInspectorFraction = clampedWidth / availableAfterSidebar
                                }
                            },
                            onDragEnd = {
                                draggingInspector = false
                                AdaptivePanePreferences.storeInspectorFraction(context, preferredInspectorFraction)
                            },
                            onDoubleTapReset = {
                                draggingInspector = false
                                preferredInspectorFraction = null
                                AdaptivePanePreferences.storeInspectorFraction(context, null)
                            },
                            modifier = Modifier.align(Alignment.TopStart),
                        )
                    }
                }
            }
            HomeLayoutMode.Tall, HomeLayoutMode.Compact, HomeLayoutMode.Tabletop -> Box(Modifier.fillMaxSize()) {
                detail()
            }
        }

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
            Row(Modifier.fillMaxHeight()) {
                Box(
                    Modifier
                        .width(if (layout.isBook) bookStartHalfWidth else AdaptiveHomeLayout.OverlayDrawerWidth)
                        .fillMaxHeight()
                        .background(colors.bgBase)
                        .consumeWindowInsets(endSafeInset),
                ) {
                    if (!inlineSidebarMounted) sidebar()
                }
                VerticalDivider(color = colors.borderSubtle)
            }
        }
        // Registered when the drawer opens, so it outranks Back handlers already inside the detail.
        if (visibility.showSidebarOverlay) {
            BackHandler { onDismissOverlayDrawer() }
        }
    }
}

/**
 * Physical width of the leading Book half: the hinge is measured from the window's left edge, so in
 * RTL (where the leading half is on the right) it is the remainder past the fold.
 */
private fun bookLeadingHalfWidth(layout: AdaptiveHomeLayout, direction: LayoutDirection): Dp = when {
    !layout.isBook -> 0.dp
    direction == LayoutDirection.Rtl -> (layout.widthDp - layout.hingeLeadingDp - layout.hingeGapDp).coerceAtLeast(0.dp)
    else -> layout.hingeLeadingDp
}

/**
 * Inline sidebar width: tracks the user's finger directly while dragging, snaps when the posture
 * changes (e.g. flattening Book into Wide), and animates on collapse/expand or double-tap reset.
 */
@Composable
private fun rememberSidebarWidth(
    layout: AdaptiveHomeLayout,
    shown: Boolean,
    expandedWidth: Dp,
    dragging: Boolean,
): Animatable<Dp, AnimationVector1D> {
    val target = if (shown) expandedWidth else 0.dp
    val width = remember { Animatable(target, Dp.VectorConverter) }
    var mode by remember { mutableStateOf(layout.mode) }
    LaunchedEffect(target, layout.mode, dragging) {
        if (dragging || mode != layout.mode) {
            mode = layout.mode
            width.snapTo(target)
        } else {
            width.animateTo(target, tween(LodyMotion.baseMillis, easing = LodyMotion.standard))
        }
    }
    return width
}

/** Docked inspector width: snaps while dragging or resizing the window, animates on double-tap reset. */
@Composable
private fun rememberInspectorWidth(
    targetWidth: Dp,
    availableWidth: Dp,
    dragging: Boolean,
): Animatable<Dp, AnimationVector1D> {
    val width = remember { Animatable(targetWidth, Dp.VectorConverter) }
    var lastAvailable by remember { mutableStateOf(availableWidth) }
    LaunchedEffect(targetWidth, availableWidth, dragging) {
        if (dragging || lastAvailable != availableWidth) {
            lastAvailable = availableWidth
            width.snapTo(targetWidth)
        } else {
            width.animateTo(targetWidth, tween(LodyMotion.baseMillis, easing = LodyMotion.standard))
        }
    }
    return width
}

/** Device-local storage for user-dragged split divider widths (matches iOS `UserDefaults`). */
internal object AdaptivePanePreferences {
    private const val PREFS = "adaptive-pane-widths"
    private const val KEY_SIDEBAR_WIDTH_DP = "sidebar_width_dp"
    private const val KEY_INSPECTOR_FRACTION = "inspector_fraction"

    fun loadSidebarWidth(context: Context): Dp? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat(KEY_SIDEBAR_WIDTH_DP, -1f)
        return if (raw > 0f) raw.dp else null
    }

    fun storeSidebarWidth(context: Context, width: Dp?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            if (width == null) remove(KEY_SIDEBAR_WIDTH_DP) else putFloat(KEY_SIDEBAR_WIDTH_DP, width.value)
        }
    }

    fun loadInspectorFraction(context: Context): Float? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat(KEY_INSPECTOR_FRACTION, -1f)
        return if (raw > 0f) raw else null
    }

    fun storeInspectorFraction(context: Context, fraction: Float?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            if (fraction == null) remove(KEY_INSPECTOR_FRACTION) else putFloat(KEY_INSPECTOR_FRACTION, fraction)
        }
    }
}

private val SashHitWidth = 24.dp
private val SashTopClearance = 56.dp

/**
 * Interactive resize sash overlaid on a vertical split divider (matching iOS
 * `PinnedTodaySplitController` sash UX):
 * - Invisible at rest so the hairline stays crisp; highlights with a 2 dp accent line and centered
 *   grabber pill while dragged or hovered.
 * - Starts below the top bar so it never steals taps from header navigation controls.
 * - Double-tap resets the split to its default width.
 */
@Composable
internal fun SplitResizeSash(
    seamOffsetPx: () -> Int,
    onDragStart: () -> Unit,
    onDragDelta: (Dp) -> Unit,
    onDragEnd: () -> Unit,
    onDoubleTapReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LodyTheme.colors
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val hoverSource = remember { MutableInteractionSource() }
    val hovered by hoverSource.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (dragging || hovered) 1f else 0f,
        animationSpec = tween(LodyMotion.fastMillis),
        label = "split-sash-indicator",
    )
    val resizeIcon = remember(context) {
        PointerIcon(AndroidPointerIcon.getSystemIcon(context, AndroidPointerIcon.TYPE_HORIZONTAL_DOUBLE_ARROW))
    }
    val resizeLabel = stringResource(R.string.adaptive_resize_pane)
    val currentDragStart by rememberUpdatedState(onDragStart)
    val currentDragDelta by rememberUpdatedState(onDragDelta)
    val currentDragEnd by rememberUpdatedState(onDragEnd)
    val currentReset by rememberUpdatedState(onDoubleTapReset)
    val currentIsRtl by rememberUpdatedState(isRtl)
    val halfHitPx = with(density) { (SashHitWidth / 2).roundToPx() }

    Box(
        modifier = modifier
            .offset { IntOffset(x = seamOffsetPx() - halfHitPx, y = 0) }
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Bottom))
            .padding(top = SashTopClearance, bottom = LodySpacing.md)
            .width(SashHitWidth)
            .hoverable(hoverSource)
            .pointerHoverIcon(resizeIcon)
            .semantics { contentDescription = resizeLabel }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentReset()
                    },
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragging = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentDragStart()
                    },
                    onDragEnd = {
                        dragging = false
                        currentDragEnd()
                    },
                    onDragCancel = {
                        dragging = false
                        currentDragEnd()
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val signedPx = if (currentIsRtl) -dragAmount else dragAmount
                        currentDragDelta(with(density) { signedPx.toDp() })
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .alpha(indicatorAlpha)
                .fillMaxHeight()
                .width(2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(colors.accentFg),
        )
        Box(
            Modifier
                .alpha(indicatorAlpha)
                .size(width = 4.dp, height = 36.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(colors.accentFg),
        )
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
        VerticalDivider(color = colors.borderSubtle)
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
            editing.takeUnless { it == NEW_SCHEDULE },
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
                        onNew = { onScheduleEditorIdChange(NEW_SCHEDULE) },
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
