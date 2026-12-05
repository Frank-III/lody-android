package app.lody.android.chat

/** Leading navigation button shown in [ChatHeader] for the current window posture. */
sealed interface ChatLeadingChrome {
    /** Compact phone / Tabletop: pops back to Home. */
    data class Back(val onBack: () -> Unit) : ChatLeadingChrome
    /** Wide / Tall: toggles the Chats sidebar or drawer. */
    data class SidebarToggle(val sidebarVisible: Boolean, val onToggle: () -> Unit) : ChatLeadingChrome
    /** Book: the list is already pinned on the leading half across the hinge. */
    data object None : ChatLeadingChrome
}
