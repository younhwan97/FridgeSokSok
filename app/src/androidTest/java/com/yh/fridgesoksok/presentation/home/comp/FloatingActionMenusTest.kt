package com.yh.fridgesoksok.presentation.home.comp

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.theme.FridgeSokSokTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The add menu on a 360dp phone: every label on one line, whole, with the scans-left caption under it. */
@RunWith(AndroidJUnit4::class)
class FloatingActionMenusTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun showMenu(fontScale: Float) = composeTestRule.setContent {
        val density = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
            FridgeSokSokTheme {
                // 360dp less the 16dp the Scaffold keeps on each side of the button
                Box(Modifier.requiredWidth(360.dp).padding(horizontal = 16.dp)) {
                    Box(Modifier.testTag(MENU)) {
                        FloatingActionMenus(
                            expanded = true,
                            onCaptureClick = {},
                            onUploadClick = {},
                            onManualClick = {},
                            receiptRemaining = 3
                        )
                    }
                }
            }
        }
    }

    private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }

    /** One line, and all of it inside the space the text was given (rounded to whole pixels). */
    private fun assertWhole(name: String, layout: TextLayoutResult) {
        assertEquals("lines of $name", 1, layout.lineCount)
        assertTrue("$name is cut on the right", layout.getLineRight(0) <= layout.size.width + 1)
        assertTrue("$name is cut at the bottom", layout.multiParagraph.height <= layout.size.height + 1)
    }

    private fun assertLabelsFit(fontScale: Float) {
        showMenu(fontScale)
        val menu = composeTestRule.onNodeWithTag(MENU).getUnclippedBoundsInRoot()

        listOf(R.string.menu_capture_receipt, R.string.menu_upload_receipt, R.string.menu_add_manually).forEach {
            val label = composeTestRule.onNodeWithText(context.getString(it), useUnmergedTree = true)
            assertWhole(context.getString(it), label.layout())
            assertTrue("room after the label", label.getUnclippedBoundsInRoot().right <= menu.right - 12.dp)
        }
        // Both scan rows keep their caption, whole
        val captions = composeTestRule.onAllNodesWithText(
            context.getString(R.string.quota_receipt_remaining, 3), useUnmergedTree = true
        )
        assertEquals(2, captions.fetchSemanticsNodes().size)
        repeat(2) { assertWhole("caption", captions[it].layout()) }
        // Only the upload row takes several pictures
        assertWhole("limit", composeTestRule.onNodeWithText(context.getString(R.string.menu_upload_limit, 3), useUnmergedTree = true).layout())
    }

    @Test
    fun labelsStayOnOneLine_atNormalFontSize() = assertLabelsFit(1f)

    @Test
    fun labelsStayOnOneLine_at130PercentFontSize() = assertLabelsFit(1.3f)

    /** Every row is a full touch target and its texts keep clear of the box's edges, however large the font. */
    private fun assertRowsHaveRoom(fontScale: Float) {
        assertLabelsFit(fontScale)
        val menu = composeTestRule.onNodeWithTag(MENU).getUnclippedBoundsInRoot()
        val rows = composeTestRule.onAllNodes(hasClickAction())
        assertEquals(3, rows.fetchSemanticsNodes().size)
        repeat(3) { rows[it].assertHeightIsAtLeast(48.dp) }
        val first = composeTestRule.onNodeWithText(context.getString(R.string.menu_capture_receipt), useUnmergedTree = true)
        assertTrue("room above the first label", first.getUnclippedBoundsInRoot().top - menu.top >= 8.dp)
    }

    @Test
    fun rowsHaveRoom_at130PercentFontSize() = assertRowsHaveRoom(1.3f)

    @Test
    fun rowsHaveRoom_at200PercentFontSize() = assertRowsHaveRoom(2f)

    private companion object {
        const val MENU = "menu"
    }
}
