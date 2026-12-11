package dev.ahnafnafee.pinnedcalendar.support

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability

/** Returns the version offered this launch so a dismissal survives subsequent resumes. */
internal fun AppUpdateManager.startImmediateUpdateIfAvailable(
    info: AppUpdateInfo,
    launcher: ActivityResultLauncher<IntentSenderRequest>,
    promptedVersion: Int,
): Int {
    val shouldStart = when (info.updateAvailability()) {
        UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> true
        UpdateAvailability.UPDATE_AVAILABLE ->
            info.availableVersionCode() != promptedVersion && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
        else -> false
    }
    if (!shouldStart) return promptedVersion

    val options = AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()
    return if (startUpdateFlowForResult(info, launcher, options)) info.availableVersionCode() else promptedVersion
}
