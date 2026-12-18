package bg.hunter.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class ScreensTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) = rule.onAllNodes(isRoot()).onFirst().captureRoboImage("../screenshots/$name.png")

    @OptIn(ExperimentalRoborazziApi::class)
    private fun screen(name: String) = captureScreenRoboImage("../screenshots/$name.png")

    @Test
    fun contentIsValid() {
        Content.load(ApplicationProvider.getApplicationContext())
        assertEquals(8, Content.sections.size)
        assertEquals(104, Content.examSize)
        repeat(20) {
            val exam = Content.buildExam()
            assertEquals(104, exam.size)
            assertEquals(104, exam.map { it.q.id }.toSet().size)
            Content.sections.forEach { s -> assertEquals(s.examCount, exam.count { it.q.section == s.id }) }
            exam.forEach { assertEquals(it.q.answers[0], it.options[it.correct]) }
        }
        assertTrue(Content.questions.all { it.answers.toSet().size == 4 })
    }

    @Test
    fun walkThroughScreens() {
        shot("01_home")
        rule.onNodeWithText("Учебна програма").performClick()
        shot("02_program")
        rule.onNodeWithText("I. ДИВЕЧОЗНАНИЕ", substring = true).performClick()
        shot("03_section")
        rule.onNodeWithText("Благороден елен").performClick()
        shot("04_topic")
        rule.onNodeWithText("Следваща ›").performClick()
        rule.onNodeWithText("Следваща ›").performClick()
        rule.onNodeWithText("Следваща ›").performClick()
        shot("05_topic_boar")
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("Тест по раздела", substring = true).performClick()
        shot("06_quiz")
        rule.onAllNodesWithText("А").onFirst().performClick()
        shot("07_quiz_answered")
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        screen("08_exit_dialog")
    }

    @Test
    fun exam() {
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Изпит-симулация").performClick()
        rule.mainClock.advanceTimeBy(2_000)
        shot("10_exam")
        repeat(3) {
            rule.onAllNodesWithText("Б").onFirst().performClick()
            rule.onNodeWithText("Напред ›").performClick()
            rule.mainClock.advanceTimeBy(500)
        }
        shot("11_exam_progress")
        rule.onNodeWithText("Предай").performClick()
        rule.mainClock.advanceTimeBy(500)
        screen("12_exam_confirm")
        rule.onAllNodesWithText("Предай").onLast().performClick()
        rule.mainClock.advanceTimeBy(1_000)
        shot("13_exam_result")
        rule.onNodeWithText("Прегледай грешките", substring = true).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        shot("14_exam_review")
    }

    @Test
    fun photos() {
        rule.onNodeWithText("Атлас на дивеча").performClick()
        shot("30_atlas")
        rule.onNodeWithText("Дива свиня").performClick()
        shot("31_topic_photo")
        rule.onNode(hasScrollAction()).performTouchInput { swipeUp(); swipeUp(); swipeUp() }
        shot("32_topic_track")
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("Упражнения").performClick()
        rule.onNodeWithText("Разпознай вида").performClick()
        rule.onAllNodesWithText("А").onFirst().performClick()
        shot("33_photo_quiz")
    }

    @Test
    fun infoScreens() {
        rule.onNodeWithText("Как протича изпитът").performScrollTo().performClick()
        shot("20_exam_info")
    }
}
