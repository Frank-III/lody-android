package app.lody.android.home

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptivePaneVisibilityTest {

    private val compact = resolveAdaptiveHomeLayout(412.dp, 915.dp)
    private val tall = resolveAdaptiveHomeLayout(640.dp, 960.dp)
    private val foldableWide = resolveAdaptiveHomeLayout(760.dp, 790.dp)
    private val tabletWide = resolveAdaptiveHomeLayout(1280.dp, 800.dp)
    private val narrowLandscape = resolveAdaptiveHomeLayout(640.dp, 500.dp)
    private val book = resolveAdaptiveHomeLayout(
        840.dp,
        760.dp,
        HingeFeature(
            orientation = HingeOrientation.Vertical,
            isSeparating = true,
            isHalfOpened = true,
            occludesContent = false,
            leftDp = 410.dp,
            topDp = 0.dp,
            rightDp = 430.dp,
            bottomDp = 760.dp,
        ),
    )

    @Test
    fun compactShowsNoSidebarChrome() {
        val visibility = resolveAdaptivePaneVisibility(compact, sidebarUserOpen = true, overlayDrawerOpen = true)
        assertFalse(visibility.showSidebarInline)
        assertFalse(visibility.showSidebarOverlay)
        assertFalse(visibility.showSidebarToggle)
        assertFalse(visibility.sidebarCurrentlyVisible)
    }

    @Test
    fun tallUsesTheOverlayDrawerOnly() {
        val closed = resolveAdaptivePaneVisibility(tall, sidebarUserOpen = true, overlayDrawerOpen = false)
        assertFalse(closed.showSidebarInline)
        assertFalse(closed.showSidebarOverlay)
        assertTrue(closed.showSidebarToggle)
        assertFalse(closed.sidebarCurrentlyVisible)

        val open = resolveAdaptivePaneVisibility(tall, sidebarUserOpen = true, overlayDrawerOpen = true)
        assertFalse(open.showSidebarInline)
        assertTrue(open.showSidebarOverlay)
        assertTrue(open.sidebarCurrentlyVisible)
    }

    @Test
    fun wideFollowsTheUserSidebarPreference() {
        val shown = resolveAdaptivePaneVisibility(foldableWide, sidebarUserOpen = true, overlayDrawerOpen = false)
        assertTrue(shown.showSidebarInline)
        assertTrue(shown.showSidebarToggle)
        assertTrue(shown.sidebarCurrentlyVisible)

        val collapsed = resolveAdaptivePaneVisibility(foldableWide, sidebarUserOpen = false, overlayDrawerOpen = true)
        assertFalse(collapsed.showSidebarInline)
        assertFalse(collapsed.showSidebarOverlay)
        assertTrue(collapsed.showSidebarToggle)
        assertFalse(collapsed.sidebarCurrentlyVisible)
    }

    @Test
    fun bookPinsTheListToTheLeadingHalf() {
        val visibility = resolveAdaptivePaneVisibility(book, sidebarUserOpen = false, overlayDrawerOpen = true)
        assertTrue(visibility.showSidebarInline)
        assertFalse(visibility.showSidebarOverlay)
        assertFalse(visibility.showSidebarToggle)
        assertTrue(visibility.sidebarCurrentlyVisible)
    }

    @Test
    fun sidebarToggleActionMatchesPostureAndInspector() {
        fun action(layout: AdaptiveHomeLayout, inspectorOpen: Boolean) = resolveSidebarToggleAction(
            layout,
            resolveAdaptivePaneVisibility(layout, sidebarUserOpen = true, overlayDrawerOpen = false, inspectorOpen = inspectorOpen),
        )
        assertEquals(SidebarToggleAction.None, action(compact, inspectorOpen = false))
        assertEquals(SidebarToggleAction.ToggleOverlayDrawer, action(tall, inspectorOpen = false))
        // Tall never docks, so an open (modal) inspector changes nothing.
        assertEquals(SidebarToggleAction.ToggleOverlayDrawer, action(tall, inspectorOpen = true))
        assertEquals(SidebarToggleAction.ToggleInlineSidebar, action(foldableWide, inspectorOpen = false))
        assertEquals(SidebarToggleAction.ToggleOverlayDrawer, action(foldableWide, inspectorOpen = true))
        assertEquals(SidebarToggleAction.ToggleInlineSidebar, action(tabletWide, inspectorOpen = true))
        assertEquals(SidebarToggleAction.None, action(book, inspectorOpen = false))
        assertEquals(SidebarToggleAction.ToggleOverlayDrawer, action(book, inspectorOpen = true))
        // Wide landscape below the docking width keeps sheets, so the toggle stays inline.
        assertEquals(SidebarToggleAction.ToggleInlineSidebar, action(narrowLandscape, inspectorOpen = true))
    }

    @Test
    fun inspectorDockingThresholds() {
        assertTrue(resolveAdaptiveHomeLayout(690.dp, 800.dp).canDockInspector)
        assertFalse(resolveAdaptiveHomeLayout(690.dp, 800.dp).supportsThreePanes)
        assertFalse(resolveAdaptiveHomeLayout(1119.dp, 800.dp).supportsThreePanes)
        assertTrue(resolveAdaptiveHomeLayout(1120.dp, 800.dp).supportsThreePanes)
        assertFalse(narrowLandscape.canDockInspector)
        assertFalse(tall.canDockInspector)
        assertFalse(compact.canDockInspector)
        assertTrue(book.canDockInspector)
    }

    @Test
    fun dockedInspectorTakesTheSidebarRoomBelowThreePanes() {
        val docked = resolveAdaptivePaneVisibility(foldableWide, sidebarUserOpen = true, overlayDrawerOpen = false, inspectorOpen = true)
        assertFalse(docked.showSidebarInline)
        assertTrue(docked.showInspectorInline)
        assertTrue(docked.showSidebarToggle)
        assertFalse(docked.sidebarCurrentlyVisible)

        val drawer = resolveAdaptivePaneVisibility(foldableWide, sidebarUserOpen = true, overlayDrawerOpen = true, inspectorOpen = true)
        assertFalse(drawer.showSidebarInline)
        assertTrue(drawer.showSidebarOverlay)
        assertTrue(drawer.showInspectorInline)
        assertTrue(drawer.sidebarCurrentlyVisible)

        val threePanes = resolveAdaptivePaneVisibility(tabletWide, sidebarUserOpen = true, overlayDrawerOpen = false, inspectorOpen = true)
        assertTrue(threePanes.showSidebarInline)
        assertTrue(threePanes.showInspectorInline)
        assertTrue(threePanes.sidebarCurrentlyVisible)

        val notDockable = resolveAdaptivePaneVisibility(narrowLandscape, sidebarUserOpen = true, overlayDrawerOpen = false, inspectorOpen = true)
        assertTrue(notDockable.showSidebarInline)
        assertFalse(notDockable.showInspectorInline)
    }

    @Test
    fun bookSwapsToDetailAndInspectorWhileAnInspectorIsOpen() {
        val swapped = resolveAdaptivePaneVisibility(book, sidebarUserOpen = true, overlayDrawerOpen = false, inspectorOpen = true)
        assertFalse(swapped.showSidebarInline)
        assertTrue(swapped.bookInspectorSwap)
        assertTrue(swapped.showInspectorInline)
        assertTrue(swapped.showSidebarToggle)
        assertFalse(swapped.showSidebarOverlay)

        val drawer = resolveAdaptivePaneVisibility(book, sidebarUserOpen = true, overlayDrawerOpen = true, inspectorOpen = true)
        assertTrue(drawer.showSidebarOverlay)
        assertTrue(drawer.sidebarCurrentlyVisible)
    }

    @Test
    fun compactRouteAndVisibleConversationRespectCreateAndNonChatTabs() {
        // Creating a chat wins over a kept background selection when folding to Compact.
        assertEquals(COMPACT_ROUTE_CREATE, resolveCompactRoute(selectedId = "s1", creating = true, homeTab = HomeTab.Chats))
        assertNull(visibleConversationId(selectedId = "s1", creating = true, homeTab = HomeTab.Chats))

        // Today / Schedules / Settings stay on Home when folding and never mark the selection read.
        for (tab in listOf(HomeTab.Today, HomeTab.Schedules, HomeTab.Settings)) {
            assertEquals(COMPACT_ROUTE_HOME, resolveCompactRoute(selectedId = "s1", creating = false, homeTab = tab))
            assertNull(visibleConversationId(selectedId = "s1", creating = false, homeTab = tab))
        }

        // An open chat on the Chats tab is the route and counts as visible for read receipts.
        assertEquals("s1", resolveCompactRoute(selectedId = "s1", creating = false, homeTab = HomeTab.Chats))
        assertEquals("s1", visibleConversationId(selectedId = "s1", creating = false, homeTab = HomeTab.Chats))
        assertEquals(COMPACT_ROUTE_HOME, resolveCompactRoute(selectedId = null, creating = false, homeTab = HomeTab.Chats))
        assertNull(visibleConversationId(selectedId = null, creating = false, homeTab = HomeTab.Chats))
    }

    @Test
    fun sidebarPaneWidthClampsToUsableRangeAndRespectsReservedTrailingRoom() {
        // Default width passes through unchanged when no override is stored.
        assertEquals(288.dp, resolveSidebarPaneWidth(760.dp, 288.dp, preferredWidthDp = null))
        assertEquals(320.dp, resolveSidebarPaneWidth(1280.dp, 320.dp, preferredWidthDp = null))

        // Dragged width clamps to [MinSidebarWidth, min(MaxSidebarWidth, window - MinDetailWidth)].
        assertEquals(AdaptiveHomeLayout.MinSidebarWidth, resolveSidebarPaneWidth(760.dp, 288.dp, preferredWidthDp = 160.dp))
        assertEquals(440.dp, resolveSidebarPaneWidth(760.dp, 288.dp, preferredWidthDp = 500.dp))
        assertEquals(AdaptiveHomeLayout.MaxSidebarWidth, resolveSidebarPaneWidth(1280.dp, 320.dp, preferredWidthDp = 600.dp))

        // Reserved trailing room (e.g. a docked inspector) shrinks the upper bound cleanly.
        assertEquals(460.dp, resolveSidebarPaneWidth(1280.dp, 320.dp, preferredWidthDp = 500.dp, reservedTrailingDp = 280.dp))
        assertEquals(300.dp, resolveSidebarPaneWidth(900.dp, 320.dp, preferredWidthDp = 420.dp, reservedTrailingDp = 280.dp))
    }

    @Test
    fun inspectorPaneWidthDefaultsToIosFractionAndClampsBothPanes() {
        // Default uses iOS 0.45 fraction when no override is stored.
        assertEquals(450.dp, resolveInspectorPaneWidth(1000.dp, preferredFraction = null))
        assertEquals(0.dp, resolveInspectorPaneWidth(0.dp, preferredFraction = null))

        // Dragged fraction clamps within [0.28, 0.68] and keeps detail >= 320dp, inspector >= 280dp.
        assertEquals(280.dp, resolveInspectorPaneWidth(1000.dp, preferredFraction = 0.10f))
        assertEquals(680.dp, resolveInspectorPaneWidth(1000.dp, preferredFraction = 0.90f))
        assertEquals(440.dp, resolveInspectorPaneWidth(760.dp, preferredFraction = 0.68f))
        assertEquals(280.dp, resolveInspectorPaneWidth(680.dp, preferredFraction = 0.30f))
    }
}
