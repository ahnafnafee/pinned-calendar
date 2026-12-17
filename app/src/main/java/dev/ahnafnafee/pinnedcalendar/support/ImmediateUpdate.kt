package dev.ahnafnafee.pinnedcalendar.support

import android.content.Context
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability

/** Whether Google Play installed this copy of the app. */
internal fun installedFromPlay(context: Context): Boolean = runCatching {
    val pm = context.packageManager
    val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        pm.getInstallSourceInfo(context.packageName).installingPackageName
    } else {
        @Suppress("DEPRECATION")
        pm.getInstallerPackageName(context.packageName)
    }
    installer == "com.android.vending"
}.getOrDefault(false)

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
