package app.lody.android.today

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.PaddingValues
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.lody.android.R
import app.lody.android.designsystem.LodyTheme
import app.lody.android.diagnostics.CreateSessionProbeActivity
import app.lody.android.runtime.RuntimeScope
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class TodayMoveDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val ui = instrumentation.uiAutomation
    private val context = instrumentation.targetContext

    @Test
    fun earlierNotesCanMoveToTheEndOfTodayAndStaySelected() {
        val moveTitle = context.getString(R.string.today_action_move_to_today)
        val deleteTitle = context.getString(R.string.today_action_delete)
        withToday(TodayMoveFixture()) {
            gesture("Today last note", hold = true)
            find(deleteTitle)
            ui.waitForIdle(200, 5_000)
            assertFalse(nodes().any { it.text?.toString() == moveTitle })
            capture("today-node-menu")
        }

        val service = TodayMoveFixture()
        withToday(service) {
            gesture("Earlier note one", hold = true)
            find(moveTitle)
            find(deleteTitle)
            ui.waitForIdle(200, 5_000)
            capture("earlier-node-menu")
            gesture(context.getString(R.string.today_action_multi_select))
            find(context.getString(R.string.today_batch_selected_count, 1))
            val secondRow = bounds(find("Earlier note two"))
            val treeSlot = nodes()
                .filter { it.isClickable && it.contentDescription?.toString() == context.getString(R.string.today_action_focus_node) }
                .minBy { abs(bounds(it).centerY() - secondRow.centerY()) }
            assertTrue(treeSlot.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            find(context.getString(R.string.today_batch_selected_count, 2))
            capture("earlier-batch-bar")

            var moveBatch = find(context.getString(R.string.today_batch_move_to_today))
            while (!moveBatch.isClickable) {
                moveBatch = checkNotNull(moveBatch.parent) { "The batch action needs a clickable parent" }
            }
            assertTrue(moveBatch.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            ui.waitForIdle(200, 5_000)
            find(context.getString(R.string.today_batch_selected_count, 2))
            val earlier = bounds(find("Earlier note one"))
            val original = bounds(find("Today last note"))
            assertTrue("Moved notes follow the original end of today", earlier.top > original.top)
            assertEquals(listOf("Today last note", "Earlier note one", "Earlier note two"), service.todayRows())
            capture("moved-to-today-selected")
        }
    }

    private fun withToday(service: TodayMoveFixture, check: () -> Unit) {
        ActivityScenario.launch(CreateSessionProbeActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    LodyTheme {
                        TodayTabHost(
                            scope = RuntimeScope("viewer", "workspace"),
                            service = service,
                            snapshot = null,
                            members = emptyMap(),
                            creation = null,
                            statusActions = null,
                            onToggleSessionRead = { _, _ -> },
                            onOpenSession = {},
                            onSubmitConvertedTask = {},
                            externalTarget = null,
                            onConsumedExternalTarget = {},
                            bottomBarPadding = PaddingValues(),
                            onChromeOccupancyChanged = {},
                        )
                    }
                }
            }
            check()
        }
    }

    private fun nodes(): List<AccessibilityNodeInfo> = buildList {
        fun collect(node: AccessibilityNodeInfo) {
            add(node)
            for (i in 0 until node.childCount) node.getChild(i)?.let(::collect)
        }
        ui.rootInActiveWindow?.let(::collect)
    }

    private fun find(text: String): AccessibilityNodeInfo {
        fun match() = nodes().lastOrNull {
            it.isVisibleToUser &&
                (it.text?.toString() == text || it.contentDescription?.toString() == text)
        }
        val changes = LinkedBlockingQueue<Unit>(1)
        ui.setOnAccessibilityEventListener { changes.offer(Unit) }
        try {
            val deadline = SystemClock.uptimeMillis() + 5_000
            do {
                if (Build.VERSION.SDK_INT >= 33) ui.clearCache()
                match()?.let { return it }
                val remaining = deadline - SystemClock.uptimeMillis()
                if (remaining <= 0) break
            } while (changes.poll(remaining, TimeUnit.MILLISECONDS) != null)
        } finally {
            ui.setOnAccessibilityEventListener(null)
        }
        if (Build.VERSION.SDK_INT >= 33) ui.clearCache()
        match()?.let { return it }
        capture("missing-label")
        return requireNotNull(match()) {
            "Missing Today label: $text. Visible labels: ${nodes().mapNotNull { it.text ?: it.contentDescription }}"
        }
    }

    private fun bounds(node: AccessibilityNodeInfo) = Rect().apply { node.getBoundsInScreen(this) }

    private fun gesture(text: String, hold: Boolean = false) {
        val rect = bounds(find(text))
        val x = rect.centerX()
        val y = rect.centerY()
        if (hold) input("input swipe $x $y $x $y 700") else tap(x, y)
    }

    private fun tap(x: Int, y: Int) = input("input tap $x $y")

    private fun input(command: String) {
        android.os.ParcelFileDescriptor.AutoCloseInputStream(ui.executeShellCommand(command)).use { it.readBytes() }
        ui.waitForIdle(100, 5_000)
    }

    private fun capture(name: String) {
        val directory = requireNotNull(context.getExternalFilesDir("today-move"))
        val bitmap = requireNotNull(ui.takeScreenshot())
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

private class TodayMoveFixture : TodayService {
    private val today = TodayDateHelper.localToday()
    private val earlier = requireNotNull(TodayDateHelper.offset(today, -1))
    private val rows = mutableMapOf(
        today to listOf(row("today-last", "Today last note")),
        earlier to listOf(row("earlier-1", "Earlier note one"), row("earlier-2", "Earlier note two")),
    )

    override val events = emptyFlow<app.lody.android.runtime.ScopedRuntimeEvent>()
    override val snapshotGeneration = 0L
    override fun isPlaintextWorkspace(workspaceId: String) = true
    override suspend fun listDates(scope: RuntimeScope, userId: String) = listOf(today, earlier)
    override suspend fun openPage(scope: RuntimeScope, userId: String, date: String, cachedSnapshotBase64: String?) =
        page(scope, userId, date)
    override suspend fun closePage(scope: RuntimeScope, userId: String, date: String) = Unit
    override suspend fun closeAll(scope: RuntimeScope) = Unit

    override suspend fun runCommand(scope: RuntimeScope, userId: String, date: String, command: TodayCommandInput): TodayCommandOutcome {
        check(command is TodayCommandInput.MoveAcross && command.targetDate == today)
        val moved = rows[date].orEmpty().filter { it.id in command.ids }
        rows[date] = rows[date].orEmpty() - moved.toSet()
        rows[today] = rows[today].orEmpty() + moved
        val target = page(scope, userId, today).copy(focusIntent = TodayFocusTarget.BlockSelect(moved.map { it.id }))
        return TodayCommandOutcome(true, page(scope, userId, date), target)
    }

    fun todayRows() = rows[today].orEmpty().map { it.text }

    private fun page(scope: RuntimeScope, userId: String, date: String): TodayPageModel {
        val visible = rows[date].orEmpty()
        return TodayPageModel(scope.workspaceId, userId, date, visible, visible.isEmpty(),
            canUndo = false, canRedo = false, syncState = TodaySyncStatus.Live, revision = 1)
    }

    private fun row(id: String, text: String) =
        TodayNodeRow(id, null, 0, text, emptyList(), false, false, 0)

    override suspend fun getSubtree(scope: RuntimeScope, userId: String, date: String, rootId: String): TodaySubtreeModel =
        error("Unexpected focus")
    override suspend fun extract(scope: RuntimeScope, userId: String, date: String, ids: List<String>, includeAncestors: Boolean): TodayExtractOutput =
        error("Unexpected copy")
    override suspend fun appendSession(scope: RuntimeScope, userId: String, date: String, sessionId: String, cachedSnapshotBase64: String?): TodayAppendResult =
        error("Unexpected session append")
    override suspend fun readLocalSnapshot(scope: RuntimeScope, ownerUserId: String, date: String): String? = null
    override suspend fun writeLocalSnapshot(scope: RuntimeScope, ownerUserId: String, date: String, snapshotBase64: String, generation: Long) = Unit
    override suspend fun listLocalDates(scope: RuntimeScope, ownerUserId: String) = emptyList<String>()
}
