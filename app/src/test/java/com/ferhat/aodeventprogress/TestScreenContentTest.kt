package com.ferhat.aodeventprogress

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TestScreenContentTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private fun str(@StringRes id: Int, vararg args: Any): String = context.getString(id, *args)

    private fun show(state: TestScreenState, callbacks: TestScreenCallbacks = TestScreenCallbacks()) {
        compose.setContent { TestScreenContent(state, callbacks) }
    }

    @Test
    fun statusLines_showYesAndNoFromResources() {
        show(TestScreenState(notificationsEnabled = true, liveUpdatesAllowed = false))

        compose.onNodeWithText(str(R.string.status_notifications, str(R.string.status_yes))).assertExists()
        compose.onNodeWithText(str(R.string.status_live_updates, str(R.string.status_no))).assertExists()
    }

    @Test
    fun lastPost_notPostedYet() {
        show(TestScreenState(lastPostPromoted = null))
        compose.onNodeWithText(str(R.string.status_last_post, str(R.string.status_not_posted))).assertExists()
    }

    @Test
    fun lastPost_promotedAndNotPromoted() {
        var state by mutableStateOf(TestScreenState(lastPostPromoted = true))
        compose.setContent { TestScreenContent(state, TestScreenCallbacks()) }
        compose.onNodeWithText(str(R.string.status_last_post, str(R.string.status_yes))).assertExists()

        state = state.copy(lastPostPromoted = false)
        compose.onNodeWithText(str(R.string.status_last_post, str(R.string.status_no))).assertExists()
    }

    @Test
    fun progressLabel_showsClampedPercent() {
        show(TestScreenState(percent = 42))
        compose.onNodeWithText(str(R.string.progress_label, 42)).assertExists()
    }

    @Test
    fun progressLabel_outOfRangeIsClamped() {
        show(TestScreenState(percent = 150))
        compose.onNodeWithText(str(R.string.progress_label, 100)).assertExists()
    }

    @Test
    fun slider_reportsRoundedPercent() {
        var reported = -1
        show(TestScreenState(percent = 50), TestScreenCallbacks(onPercentChange = { reported = it }))

        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(74.6f) }

        assertEquals(75, reported)
    }

    @Test
    fun slider_showsCurrentValue() {
        show(TestScreenState(percent = 30))
        compose.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo(30f, 0f..100f))).assertExists()
    }

    @Test
    fun theme_selectedOptionIsMarked() {
        show(TestScreenState(theme = BarTheme.BLACK))

        compose.onNodeWithText(str(R.string.theme_black)).performScrollTo().assertIsSelected()
        compose.onNodeWithText(str(R.string.theme_gray)).performScrollTo().assertIsNotSelected()
    }

    @Test
    fun theme_tapReportsChoice() {
        var picked: BarTheme? = null
        show(TestScreenState(theme = BarTheme.GRAY), TestScreenCallbacks(onThemeSelect = { picked = it }))

        compose.onNodeWithText(str(R.string.theme_black)).performScrollTo().performClick()
        assertEquals(BarTheme.BLACK, picked)

        compose.onNodeWithText(str(R.string.theme_gray)).performScrollTo().performClick()
        assertEquals(BarTheme.GRAY, picked)
    }

    @Test
    fun mode_selectedOptionIsMarked_andTapReportsChoice() {
        var picked: DisplayMode? = null
        show(TestScreenState(mode = DisplayMode.DETAILED), TestScreenCallbacks(onModeSelect = { picked = it }))

        compose.onNodeWithText(str(R.string.mode_detailed)).performScrollTo().assertIsSelected()
        compose.onNodeWithText(str(R.string.mode_bar_only)).performScrollTo().assertIsNotSelected().performClick()

        assertEquals(DisplayMode.BAR_ONLY, picked)
    }

    @Test
    fun buttons_callTheirCallbacks() {
        val calls = mutableListOf<String>()
        show(
            TestScreenState(),
            TestScreenCallbacks(
                onPost = { calls += "post" },
                onRemove = { calls += "remove" },
                onOpenLiveUpdateSettings = { calls += "settings" },
            ),
        )

        compose.onNodeWithText(str(R.string.open_live_update_settings)).performScrollTo().performClick()
        compose.onNodeWithText(str(R.string.post_update)).performScrollTo().performClick()
        compose.onNodeWithText(str(R.string.remove)).performScrollTo().performClick()

        assertEquals(listOf("settings", "post", "remove"), calls)
    }

    @Test
    fun staticTexts_areShown() {
        show(TestScreenState())

        listOf(
            R.string.test_title,
            R.string.theme_heading,
            R.string.mode_heading,
            R.string.lock_hint,
        ).forEach { id -> compose.onNodeWithText(str(id)).performScrollTo().assertExists() }
    }

    @Test
    fun samsungMode_selectedOptionIsMarked_andTapReportsChoice() {
        var picked: SamsungNowBarMode? = null
        show(
            TestScreenState(samsungMode = SamsungNowBarMode.TEXT_BAR),
            TestScreenCallbacks(onSamsungModeSelect = { picked = it }),
        )

        compose.onNodeWithText(str(R.string.samsung_heading)).performScrollTo().assertExists()
        compose.onNodeWithText(str(R.string.samsung_text_bar)).performScrollTo().assertIsSelected()
        compose.onNodeWithText(str(R.string.samsung_off)).performScrollTo().assertIsNotSelected()

        compose.onNodeWithText(str(R.string.samsung_custom_view)).performScrollTo().performClick()
        assertEquals(SamsungNowBarMode.CUSTOM_VIEW, picked)

        compose.onNodeWithText(str(R.string.samsung_off)).performScrollTo().performClick()
        assertEquals(SamsungNowBarMode.OFF, picked)
    }

    @Test
    fun defaultState_usesTextBarForSamsung() {
        assertEquals(SamsungNowBarMode.TEXT_BAR, TestScreenState().samsungMode)
    }

    @Test
    fun thickness_selectedOptionIsMarked_andTapReportsChoice() {
        var picked: BarThickness? = null
        show(TestScreenState(thickness = BarThickness.THICK), TestScreenCallbacks(onThicknessSelect = { picked = it }))

        compose.onNodeWithText(str(R.string.thickness_heading)).performScrollTo().assertExists()
        compose.onNodeWithText(str(R.string.thickness_thick)).performScrollTo().assertIsSelected()
        compose.onNodeWithText(str(R.string.thickness_thin)).performScrollTo().assertIsNotSelected()

        compose.onNodeWithText(str(R.string.thickness_medium)).performScrollTo().performClick()
        assertEquals(BarThickness.MEDIUM, picked)
    }

    @Test
    fun defaultState_usesThickBar() {
        assertEquals(BarThickness.THICK, TestScreenState().thickness)
    }
}
