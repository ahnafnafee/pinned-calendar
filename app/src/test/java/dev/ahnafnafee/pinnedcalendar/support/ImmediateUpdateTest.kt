package dev.ahnafnafee.pinnedcalendar.support

import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.play.core.appupdate.testing.FakeAppUpdateManager
import com.google.android.play.core.install.model.AppUpdateType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ImmediateUpdateTest {
    private val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
    private val launcher = activity.activityResultRegistry.register("update", ActivityResultContracts.StartIntentSenderForResult()) {}
    private val play = FakeAppUpdateManager(activity)

    private fun checkUpdate(promptedVersion: Int = -1): Int =
        play.startImmediateUpdateIfAvailable(play.appUpdateInfo.result, launcher, promptedVersion)

    @Test fun offers_an_immediate_update_once_and_respects_dismissal() {
        play.setUpdateAvailable(40201)
        val prompted = checkUpdate()
        assertEquals(40201, prompted)
        assertTrue(play.isImmediateFlowVisible)
        play.userRejectsUpdate()
        checkUpdate(prompted)
        assertFalse(play.isImmediateFlowVisible)
    }

    @Test fun skips_missing_and_flexible_only_updates() {
        assertEquals(-1, checkUpdate())
        play.setUpdateAvailable(40201, AppUpdateType.FLEXIBLE)
        assertEquals(-1, checkUpdate())
        assertFalse(play.isImmediateFlowVisible)
    }
}
