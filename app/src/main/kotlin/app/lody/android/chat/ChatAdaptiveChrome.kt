package app.lody.android.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import app.lody.android.R
import app.lody.android.designsystem.LodyIconButton
import app.lody.android.designsystem.LodyIconSize
import app.lody.android.designsystem.LodyIcons
import app.lody.android.designsystem.LodySpacing
import app.lody.android.designsystem.LodyTheme

/** Leading navigation button shown in [ChatHeader] for the current window posture. */
sealed interface ChatLeadingChrome {
    /** Compact phone / Tabletop: pops back to Home. */
    data class Back(val onBack: () -> Unit) : ChatLeadingChrome
    /** Wide / Tall / Book-with-inspector: toggles the Chats sidebar. */
    data class SidebarToggle(val sidebarVisible: Boolean, val onToggle: () -> Unit) : ChatLeadingChrome
    /** Book List+Chat: sidebar is permanently shown on the left half across the hinge. */
    data object None : ChatLeadingChrome
}

/** Horizontal hinge geometry used by [ChatScreen] when the device is half-open in Tabletop posture. */
data class TabletopHinge(
    val topHeightDp: Dp,
    val hingeHeightDp: Dp,
)

/**
 * Host for an optional right-hand inspector column on Wide and Book layouts (diffs, project files,
 * PR details, and remote previews). Owned by [app.lody.android.home.HomeActivity] so opening or
 * closing an inspector coordinates pane geometry without tearing down the conversation.
 */
@Stable
class ChatInspectorHost {
    private var activeKey by mutableStateOf<Any?>(null)
    var content by mutableStateOf<(@Composable () -> Unit)?>(null)
        private set
    private var dismissAction by mutableStateOf<(() -> Unit)?>(null)

    val isOpen: Boolean get() = content != null

    internal fun attach(key: Any, panel: @Composable () -> Unit, onDismiss: () -> Unit) {
        val replacedDismiss = if (activeKey != null && activeKey != key) dismissAction else null
        activeKey = key
        content = panel
        dismissAction = onDismiss
        // Dismiss any previously docked panel after installing the new key so its state flag clears
        // (matching iOS `clearInspector()`) while its `onDispose` detach becomes a no-op.
        replacedDismiss?.invoke()
    }

    internal fun detach(key: Any) {
        if (activeKey == key) {
            activeKey = null
            content = null
            dismissAction = null
        }
    }

    /** Closes the active inspector through its owner callback so sheet/panel flags stay in sync. */
    fun close() {
        val action = dismissAction
        activeKey = null
        content = null
        dismissAction = null
        action?.invoke()
    }
}

/**
 * Renders [docked] into [host] when a side-by-side inspector column is available, or falls back to
 * [fallback] (modal sheet / full-screen dialog) on Compact, Tall, and Tabletop layouts. Switching
 * postures while open keeps the same panel open as it transitions between docked and modal.
 */
@Composable
internal fun InspectorSlot(
    host: ChatInspectorHost?,
    key: Any,
    onDismiss: () -> Unit,
    fallback: @Composable () -> Unit,
    docked: @Composable () -> Unit,
) {
    if (host == null) {
        fallback()
    } else {
        val currentDocked by rememberUpdatedState(docked)
        val currentDismiss by rememberUpdatedState(onDismiss)
        DisposableEffect(host, key) {
            val slotContent: @Composable () -> Unit = { currentDocked() }
            host.attach(key, slotContent) { currentDismiss() }
            onDispose { host.detach(key) }
        }
    }
}

/** Simple header bar used by docked inspector panels that do not provide their own close button. */
@Composable
internal fun DockedInspectorFrame(
    title: String? = null,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = LodyTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.bgBase)
            // Keep bottom clear of navigation bars / cutouts without reacting to the chat composer's IME.
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End))
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Bottom)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = LodySpacing.sm, vertical = LodySpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LodyIconButton(onClick = onClose) {
                Icon(
                    LodyIcons.Close,
                    contentDescription = stringResource(R.string.adaptive_close_panel),
                    tint = colors.iconPrimary,
                    modifier = Modifier.size(LodyIconSize.md),
                )
            }
            if (!title.isNullOrBlank()) {
                Text(
                    title,
                    style = LodyTheme.typography.headline,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = LodySpacing.xs),
                )
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            content()
        }
    }
}
