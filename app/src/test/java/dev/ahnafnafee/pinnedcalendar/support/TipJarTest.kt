package dev.ahnafnafee.pinnedcalendar.support

import com.android.billingclient.api.Purchase
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TipJarTest {

    // purchaseState in Play's purchase JSON: 0 purchased, 4 pending.
    private fun purchase(product: String, state: Int) =
        Purchase("""{"productId":"$product","purchaseToken":"token-$product-$state","purchaseState":$state}""", "sig")

    @Test fun only_paid_tips_are_consumed() {
        val paid = purchase("tip_medium", 0)
        val pending = purchase("tip_large", 4)
        val other = purchase("something_else", 0)

        assertEquals(listOf(paid.purchaseToken), tipsToConsume(listOf(paid, pending, other)).map { it.purchaseToken })
    }

    @Test fun tip_ids_run_small_to_large() {
        assertEquals(listOf("tip_small", "tip_medium", "tip_large"), TIP_PRODUCT_IDS)
    }
}
