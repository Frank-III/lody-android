package app.lody.android.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatInspectorHostTest {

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
}
