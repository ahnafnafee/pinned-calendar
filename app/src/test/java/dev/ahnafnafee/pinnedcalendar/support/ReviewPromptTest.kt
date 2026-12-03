package dev.ahnafnafee.pinnedcalendar.support

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewPromptTest {

    private val day = 86_400_000L
    private val start = 1_000_000_000_000L
    private val earned = ReviewState(firstSeenAt = start, completionsSinceAsk = 5)

    @Test fun asks_after_a_week_even_without_completions() {
        assertTrue(shouldAskForReview(earned.copy(completionsSinceAsk = 0), start + 7 * day))
    }

    @Test fun asks_after_five_completions_even_in_the_first_week() {
        assertTrue(shouldAskForReview(earned, start + 2 * day))
    }

    @Test fun waits_while_neither_has_happened() {
        assertFalse(shouldAskForReview(earned.copy(completionsSinceAsk = 4), start + 6 * day))
    }

    @Test fun completions_count_without_a_first_launch_record() {
        assertTrue(shouldAskForReview(earned.copy(firstSeenAt = 0), start + 2 * day))
        assertFalse(shouldAskForReview(earned.copy(firstSeenAt = 0, completionsSinceAsk = 0), start + 30 * day))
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
