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
    fun sidebarToggleActionMatchesPosture() {
        assertEquals(SidebarToggleAction.None, resolveSidebarToggleAction(compact))
        assertEquals(SidebarToggleAction.ToggleOverlayDrawer, resolveSidebarToggleAction(tall))
        assertEquals(SidebarToggleAction.ToggleInlineSidebar, resolveSidebarToggleAction(foldableWide))
        assertEquals(SidebarToggleAction.None, resolveSidebarToggleAction(book))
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
}
