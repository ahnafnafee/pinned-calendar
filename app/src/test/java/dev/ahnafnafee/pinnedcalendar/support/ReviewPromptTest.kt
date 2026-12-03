package dev.ahnafnafee.pinnedcalendar.support

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewPromptTest {

    private val day = 86_400_000L
    private val start = 1_000_000_000_000L
    private val earned = ReviewState(firstSeenAt = start, completionsSinceAsk = 5)

    @Test fun asks_after_a_week_and_five_completions() {
        assertTrue(shouldAskForReview(earned, start + 7 * day))
    }

    @Test fun waits_for_the_first_week() {
        assertFalse(shouldAskForReview(earned, start + 6 * day))
    }

    @Test fun waits_for_enough_completions() {
        assertFalse(shouldAskForReview(earned.copy(completionsSinceAsk = 4), start + 30 * day))
    }

    @Test fun never_asks_without_a_first_launch_record() {
        assertFalse(shouldAskForReview(earned.copy(firstSeenAt = 0), start + 30 * day))
    }

    @Test fun spaces_asks_ninety_days_apart() {
        val asked = earned.copy(lastAskedAt = start + 10 * day, timesAsked = 1)
        assertFalse(shouldAskForReview(asked, start + 99 * day))
        assertTrue(shouldAskForReview(asked, start + 100 * day))
    }

    @Test fun stops_after_three_asks() {
        assertFalse(shouldAskForReview(earned.copy(timesAsked = 3), start + 400 * day))
    }
}
