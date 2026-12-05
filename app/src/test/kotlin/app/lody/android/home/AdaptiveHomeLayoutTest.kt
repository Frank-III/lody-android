package app.lody.android.home

import androidx.compose.ui.unit.dp
import app.lody.android.chat.ChatInspectorHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveHomeLayoutTest {

    @Test
    fun compactCoverScreenAndZeroBoundsUseSinglePane() {
        val phone = resolveAdaptiveHomeLayout(widthDp = 412.dp, heightDp = 915.dp)
        assertEquals(HomeLayoutMode.Compact, phone.mode)
        assertFalse(phone.isRegular)
        assertFalse(phone.showsSideBySide)
        assertFalse(phone.canDockInspector)

        val cover = resolveAdaptiveHomeLayout(widthDp = 360.dp, heightDp = 820.dp)
        assertEquals(HomeLayoutMode.Compact, cover.mode)

        val zero = resolveAdaptiveHomeLayout(widthDp = 0.dp, heightDp = 0.dp)
        assertEquals(HomeLayoutMode.Compact, zero.mode)
    }

    @Test
    fun standardLandscapePhoneWithCompactHeightStaysCompact() {
        val landscapePhone = resolveAdaptiveHomeLayout(widthDp = 915.dp, heightDp = 412.dp)
        assertEquals(HomeLayoutMode.Compact, landscapePhone.mode)
        assertFalse(landscapePhone.isRegular)
    }

    @Test
    fun narrowPortraitRegularWindowUsesTallOverlayMode() {
        val splitWindow = resolveAdaptiveHomeLayout(widthDp = 640.dp, heightDp = 960.dp)
        assertEquals(HomeLayoutMode.Tall, splitWindow.mode)
        assertTrue(splitWindow.isRegular)
        assertFalse(splitWindow.showsSideBySide)
        assertFalse(splitWindow.canDockInspector)

        val visClosed = resolveAdaptivePaneVisibility(splitWindow, sidebarUserOpen = true, overlayDrawerOpen = false, inspectorOpen = false)
        assertFalse(visClosed.showSidebarInline)
        assertFalse(visClosed.showSidebarOverlay)
        assertTrue(visClosed.showSidebarToggle)
        assertFalse(visClosed.sidebarCurrentlyVisible)

        val visOpen = resolveAdaptivePaneVisibility(splitWindow, sidebarUserOpen = true, overlayDrawerOpen = true, inspectorOpen = false)
        assertTrue(visOpen.showSidebarOverlay)
        assertTrue(visOpen.sidebarCurrentlyVisible)
    }

    @Test
    fun unfoldedFoldablePortraitAndLandscapeUseWideSplit() {
        // Galaxy Z Fold / Pixel 9 Pro Fold unfolded portrait
        val zFoldPortrait = resolveAdaptiveHomeLayout(widthDp = 690.dp, heightDp = 800.dp)
        assertEquals(HomeLayoutMode.Wide, zFoldPortrait.mode)
        assertEquals(AdaptiveHomeLayout.FoldableSidebarWidth, zFoldPortrait.sidebarWidthDp)
        assertTrue(zFoldPortrait.showsSideBySide)
        assertTrue(zFoldPortrait.canDockInspector)
        assertFalse(zFoldPortrait.supportsThreePanes)

        val pixelFoldPortrait = resolveAdaptiveHomeLayout(widthDp = 760.dp, heightDp = 790.dp)
        assertEquals(HomeLayoutMode.Wide, pixelFoldPortrait.mode)
        assertEquals(AdaptiveHomeLayout.FoldableSidebarWidth, pixelFoldPortrait.sidebarWidthDp)

        // Flat non-separating vertical hinge must stay Wide (book alone follows a separating fold).
        val flatHinge = HingeFeature(
            orientation = HingeOrientation.Vertical,
            isSeparating = false,
            isHalfOpened = false,
            occludesContent = false,
            leftDp = 380.dp,
            topDp = 0.dp,
            rightDp = 380.dp,
            bottomDp = 790.dp,
        )
        assertEquals(HomeLayoutMode.Wide, resolveAdaptiveHomeLayout(760.dp, 790.dp, flatHinge).mode)

        // Landscape tablet and extra-large desktop
        val tablet = resolveAdaptiveHomeLayout(widthDp = 1280.dp, heightDp = 800.dp)
        assertEquals(HomeLayoutMode.Wide, tablet.mode)
        assertEquals(AdaptiveHomeLayout.TabletSidebarWidth, tablet.sidebarWidthDp)
        assertTrue(tablet.supportsThreePanes)
    }

    @Test
    fun verticalSeparatingHingeActivatesBookPostureWithHingeGeometry() {
        val hinge = HingeFeature(
            orientation = HingeOrientation.Vertical,
            isSeparating = true,
            isHalfOpened = true,
            occludesContent = false,
            leftDp = 410.dp,
            topDp = 0.dp,
            rightDp = 430.dp,
            bottomDp = 760.dp,
        )
        val layout = resolveAdaptiveHomeLayout(widthDp = 840.dp, heightDp = 760.dp, hinge = hinge)
        assertEquals(HomeLayoutMode.Book, layout.mode)
        assertEquals(410.dp, layout.hingeLeadingDp)
        assertEquals(20.dp, layout.hingeGapDp)
        assertEquals(410.dp, layout.sidebarWidthDp)
        assertTrue(layout.showsSideBySide)
        assertTrue(layout.canDockInspector)

        // Book without inspector: [Sidebar | Hinge | Detail], no redundant sidebar toggle
        val listChat = resolveAdaptivePaneVisibility(layout, sidebarUserOpen = true, overlayDrawerOpen = false, inspectorOpen = false)
        assertTrue(listChat.showSidebarInline)
        assertFalse(listChat.bookInspectorSwap)
        assertFalse(listChat.showInspectorInline)
        assertFalse(listChat.showSidebarToggle)

        // Book with inspector: swaps to [Detail | Hinge | Inspector] and exposes sidebar toggle
        val chatInspector = resolveAdaptivePaneVisibility(layout, sidebarUserOpen = true, overlayDrawerOpen = false, inspectorOpen = true)
        assertFalse(chatInspector.showSidebarInline)
        assertTrue(chatInspector.bookInspectorSwap)
        assertTrue(chatInspector.showInspectorInline)
        assertTrue(chatInspector.showSidebarToggle)
        assertFalse(chatInspector.showSidebarOverlay)

        // Tapping sidebar toggle in Book+Inspector opens overlay drawer on leading half
        val chatInspectorDrawer = resolveAdaptivePaneVisibility(layout, sidebarUserOpen = true, overlayDrawerOpen = true, inspectorOpen = true)
        assertTrue(chatInspectorDrawer.showSidebarOverlay)
        assertTrue(chatInspectorDrawer.sidebarCurrentlyVisible)
    }

    @Test
    fun narrowVerticalHingeDoesNotForceCrampedBookPanes() {
        val narrowHinge = HingeFeature(
            orientation = HingeOrientation.Vertical,
            isSeparating = true,
            isHalfOpened = true,
            occludesContent = false,
            leftDp = 220.dp,
            topDp = 0.dp,
            rightDp = 240.dp,
            bottomDp = 700.dp,
        )
        val layout = resolveAdaptiveHomeLayout(widthDp = 460.dp, heightDp = 700.dp, hinge = narrowHinge)
        assertEquals(HomeLayoutMode.Compact, layout.mode)
    }

    @Test
    fun horizontalSeparatingHingeActivatesTabletopPosture() {
        val hinge = HingeFeature(
            orientation = HingeOrientation.Horizontal,
            isSeparating = true,
            isHalfOpened = true,
            occludesContent = false,
            leftDp = 0.dp,
            topDp = 340.dp,
            rightDp = 840.dp,
            bottomDp = 356.dp,
        )
        val layout = resolveAdaptiveHomeLayout(widthDp = 840.dp, heightDp = 680.dp, hinge = hinge)
        assertEquals(HomeLayoutMode.Tabletop, layout.mode)
        assertTrue(layout.isTabletop)
        assertFalse(layout.isRegular)
        assertEquals(340.dp, layout.hingeLeadingDp)
        assertEquals(16.dp, layout.hingeGapDp)

        // Clamshell / flip phone in tabletop posture (412x874) also activates Tabletop
        val flipHinge = HingeFeature(
            orientation = HingeOrientation.Horizontal,
            isSeparating = true,
            isHalfOpened = true,
            occludesContent = false,
            leftDp = 0.dp,
            topDp = 430.dp,
            rightDp = 412.dp,
            bottomDp = 444.dp,
        )
        val flipLayout = resolveAdaptiveHomeLayout(widthDp = 412.dp, heightDp = 874.dp, hinge = flipHinge)
        assertEquals(HomeLayoutMode.Tabletop, flipLayout.mode)
    }

    @Test
    fun wideInspectorAutoHidesSidebarBelowThreePaneThresholdAndKeepsAllThreeAbove() {
        val foldableWide = resolveAdaptiveHomeLayout(widthDp = 840.dp, heightDp = 760.dp)
        val foldableWithInspector = resolveAdaptivePaneVisibility(foldableWide, sidebarUserOpen = true, overlayDrawerOpen = false, inspectorOpen = true)
        assertFalse(foldableWithInspector.showSidebarInline)
        assertTrue(foldableWithInspector.showInspectorInline)
        assertTrue(foldableWithInspector.showSidebarToggle)
        assertFalse(foldableWithInspector.sidebarCurrentlyVisible)

        val tabletWide = resolveAdaptiveHomeLayout(widthDp = 1280.dp, heightDp = 800.dp)
        val tabletWithInspector = resolveAdaptivePaneVisibility(tabletWide, sidebarUserOpen = true, overlayDrawerOpen = false, inspectorOpen = true)
        assertTrue(tabletWithInspector.showSidebarInline)
        assertTrue(tabletWithInspector.showInspectorInline)
        assertTrue(tabletWithInspector.sidebarCurrentlyVisible)

        // Wide < 1120dp with inspector open uses overlay drawer when user toggles sidebar
        val foldableWithInspectorDrawer = resolveAdaptivePaneVisibility(foldableWide, sidebarUserOpen = true, overlayDrawerOpen = true, inspectorOpen = true)
        assertFalse(foldableWithInspectorDrawer.showSidebarInline)
        assertTrue(foldableWithInspectorDrawer.showSidebarOverlay)
        assertTrue(foldableWithInspectorDrawer.showInspectorInline)
        assertTrue(foldableWithInspectorDrawer.sidebarCurrentlyVisible)
    }

    @Test
    fun thresholdBoundariesMatchSpec() {
        assertEquals(HomeLayoutMode.Compact, resolveAdaptiveHomeLayout(599.dp, 800.dp).mode)
        assertEquals(HomeLayoutMode.Compact, resolveAdaptiveHomeLayout(800.dp, 479.dp).mode)
        assertEquals(HomeLayoutMode.Tall, resolveAdaptiveHomeLayout(600.dp, 800.dp).mode)
        assertEquals(HomeLayoutMode.Tall, resolveAdaptiveHomeLayout(679.dp, 800.dp).mode)
        assertEquals(HomeLayoutMode.Wide, resolveAdaptiveHomeLayout(600.dp, 500.dp).mode)

        val foldableEdge = resolveAdaptiveHomeLayout(680.dp, 800.dp)
        assertEquals(HomeLayoutMode.Wide, foldableEdge.mode)
        assertEquals(AdaptiveHomeLayout.FoldableSidebarWidth, foldableEdge.sidebarWidthDp)

        val tabletEdge = resolveAdaptiveHomeLayout(800.dp, 800.dp)
        assertEquals(HomeLayoutMode.Wide, tabletEdge.mode)
        assertEquals(AdaptiveHomeLayout.TabletSidebarWidth, tabletEdge.sidebarWidthDp)

        assertFalse(resolveAdaptiveHomeLayout(1119.dp, 800.dp).supportsThreePanes)
        assertTrue(resolveAdaptiveHomeLayout(1120.dp, 800.dp).supportsThreePanes)

        // Landscape 600..679dp is Wide (sidebar + detail) but below the 720dp inspector dock threshold
        val narrowLandscape = resolveAdaptiveHomeLayout(640.dp, 500.dp)
        assertEquals(HomeLayoutMode.Wide, narrowLandscape.mode)
        assertTrue(narrowLandscape.showsSideBySide)
        assertFalse(narrowLandscape.canDockInspector)
    }

    @Test
    fun hingeEdgeCasesAndWideCollapsedSidebar() {
        // Non-separating horizontal hinge must not trigger Tabletop
        val flatHorizontal = HingeFeature(
            orientation = HingeOrientation.Horizontal,
            isSeparating = false,
            isHalfOpened = false,
            occludesContent = false,
            leftDp = 0.dp,
            topDp = 380.dp,
            rightDp = 760.dp,
            bottomDp = 380.dp,
        )
        assertEquals(HomeLayoutMode.Wide, resolveAdaptiveHomeLayout(760.dp, 760.dp, flatHorizontal).mode)

        // Horizontal hinge with a pane < 200dp must not trigger cramped Tabletop
        val crampedTabletop = HingeFeature(
            orientation = HingeOrientation.Horizontal,
            isSeparating = true,
            isHalfOpened = true,
            occludesContent = false,
            leftDp = 0.dp,
            topDp = 180.dp,
            rightDp = 840.dp,
            bottomDp = 196.dp,
        )
        assertEquals(HomeLayoutMode.Wide, resolveAdaptiveHomeLayout(840.dp, 680.dp, crampedTabletop).mode)

        // Vertical separating hinge with compact height (< 480dp) stays Compact
        val shortBook = HingeFeature(
            orientation = HingeOrientation.Vertical,
            isSeparating = true,
            isHalfOpened = true,
            occludesContent = false,
            leftDp = 400.dp,
            topDp = 0.dp,
            rightDp = 416.dp,
            bottomDp = 440.dp,
        )
        assertEquals(HomeLayoutMode.Compact, resolveAdaptiveHomeLayout(816.dp, 440.dp, shortBook).mode)

        // Out-of-bounds hinge (negative trailing half) falls back cleanly instead of Book
        val outOfBoundsHinge = HingeFeature(
            orientation = HingeOrientation.Vertical,
            isSeparating = true,
            isHalfOpened = true,
            occludesContent = false,
            leftDp = 700.dp,
            topDp = 0.dp,
            rightDp = 900.dp,
            bottomDp = 760.dp,
        )
        assertEquals(HomeLayoutMode.Wide, resolveAdaptiveHomeLayout(840.dp, 760.dp, outOfBoundsHinge).mode)

        // Wide with sidebar explicitly collapsed by user
        val wide = resolveAdaptiveHomeLayout(1280.dp, 800.dp)
        val collapsed = resolveAdaptivePaneVisibility(wide, sidebarUserOpen = false, overlayDrawerOpen = false, inspectorOpen = false)
        assertFalse(collapsed.showSidebarInline)
        assertFalse(collapsed.showSidebarOverlay)
        assertTrue(collapsed.showSidebarToggle)
        assertFalse(collapsed.sidebarCurrentlyVisible)
    }

    @Test
    fun chatInspectorHostReplacesPreviousPanelAndHandlesStaleKeyDetach() {
        val host = ChatInspectorHost()
        assertFalse(host.isOpen)
        assertNull(host.content)

        var dismissedA = 0
        var dismissedB = 0
        host.attach("diff:s1", panel = {}, onDismiss = { dismissedA++ })
        assertTrue(host.isOpen)
        assertNotNull(host.content)

        // Replacing with a different panel immediately dismisses the old panel so its flag never sticks,
        // and detaching the old key afterward must not clear the newly attached panel.
        host.attach("files:s1", panel = {}, onDismiss = { dismissedB++ })
        assertEquals(1, dismissedA)
        assertEquals(0, dismissedB)
        host.detach("diff:s1")
        assertTrue(host.isOpen)

        // Closing invokes only the active owner's callback and resets open state.
        host.close()
        assertFalse(host.isOpen)
        assertNull(host.content)
        assertEquals(1, dismissedA)
        assertEquals(1, dismissedB)
    }

    @Test
    fun compactRouteAndVisibleConversationRespectCreateAndNonChatTabs() {
        // Creating a chat wins over a kept background selectedId when folding to Compact.
        assertEquals("create", resolveCompactRoute(selectedId = "s1", creating = true, homeTab = HomeTab.Chats))
        assertNull(visibleConversationId(selectedId = "s1", creating = true, homeTab = HomeTab.Chats))

        // Viewing Today / Schedules / Settings stays on Home when folding and never marks selectedId read.
        assertEquals("home", resolveCompactRoute(selectedId = "s1", creating = false, homeTab = HomeTab.Today))
        assertEquals("home", resolveCompactRoute(selectedId = "s1", creating = false, homeTab = HomeTab.Schedules))
        assertEquals("home", resolveCompactRoute(selectedId = "s1", creating = false, homeTab = HomeTab.Settings))
        assertNull(visibleConversationId(selectedId = "s1", creating = false, homeTab = HomeTab.Today))
        assertNull(visibleConversationId(selectedId = "s1", creating = false, homeTab = HomeTab.Schedules))
        assertNull(visibleConversationId(selectedId = "s1", creating = false, homeTab = HomeTab.Settings))

        // Active chat on Chats tab routes to the chat and counts as visible for read receipts.
        assertEquals("s1", resolveCompactRoute(selectedId = "s1", creating = false, homeTab = HomeTab.Chats))
        assertEquals("s1", visibleConversationId(selectedId = "s1", creating = false, homeTab = HomeTab.Chats))
        assertEquals("home", resolveCompactRoute(selectedId = null, creating = false, homeTab = HomeTab.Chats))
        assertNull(visibleConversationId(selectedId = null, creating = false, homeTab = HomeTab.Chats))
    }

    @Test
    fun sidebarToggleActionMatchesPostureAndInspectorState() {
        val compact = resolveAdaptiveHomeLayout(412.dp, 915.dp)
        assertEquals(
            SidebarToggleAction.None,
            resolveSidebarToggleAction(compact, resolveAdaptivePaneVisibility(compact, true, false, false), false),
        )

        val tall = resolveAdaptiveHomeLayout(640.dp, 960.dp)
        assertEquals(
            SidebarToggleAction.ToggleOverlayDrawer,
            resolveSidebarToggleAction(tall, resolveAdaptivePaneVisibility(tall, true, false, false), false),
        )

        val foldableWide = resolveAdaptiveHomeLayout(760.dp, 790.dp)
        assertEquals(
            SidebarToggleAction.ToggleInlineSidebar,
            resolveSidebarToggleAction(foldableWide, resolveAdaptivePaneVisibility(foldableWide, true, false, false), false),
        )
        assertEquals(
            SidebarToggleAction.ToggleOverlayDrawer,
            resolveSidebarToggleAction(foldableWide, resolveAdaptivePaneVisibility(foldableWide, true, false, true), true),
        )

        val tabletWide = resolveAdaptiveHomeLayout(1280.dp, 800.dp)
        assertEquals(
            SidebarToggleAction.ToggleInlineSidebar,
            resolveSidebarToggleAction(tabletWide, resolveAdaptivePaneVisibility(tabletWide, true, false, true), true),
        )

        val bookHinge = HingeFeature(HingeOrientation.Vertical, true, true, false, 410.dp, 0.dp, 430.dp, 760.dp)
        val book = resolveAdaptiveHomeLayout(840.dp, 760.dp, bookHinge)
        assertEquals(
            SidebarToggleAction.None,
            resolveSidebarToggleAction(book, resolveAdaptivePaneVisibility(book, true, false, false), false),
        )
        assertEquals(
            SidebarToggleAction.ToggleOverlayDrawer,
            resolveSidebarToggleAction(book, resolveAdaptivePaneVisibility(book, true, false, true), true),
        )
    }
}
