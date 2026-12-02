package com.hanan_bhatti.cobalt.util

import android.content.Context
import android.os.Build
import java.util.Locale
import java.util.TimeZone

data class FeedbackEnvironmentReport(
    val userEmail: String,
    val userId: String,
    val appVersion: String,
    val buildCode: Int,
    val buildTag: String,
    val deviceModel: String,
    val osVersion: String,
    val locale: String,
    val timezone: String
)

fun collectEnvironmentReport(
    context: Context,
    userEmail: String? = null,
    userId: String? = null
): FeedbackEnvironmentReport {
    var finalUserEmail = userEmail?.takeIf { it.isNotBlank() } ?: "Guest User"
    var finalUserId = userId?.takeIf { it.isNotBlank() } ?: "guest_session"

    val deviceModel = "${Build.MANUFACTURER.uppercase()} ${Build.MODEL}"
    val osVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    val locale = Locale.getDefault().toString()
    val timezone = TimeZone.getDefault().id

    return FeedbackEnvironmentReport(
        userEmail = finalUserEmail,
        userId = finalUserId,
        appVersion = AppVersionManager.currentVersionName,
        buildCode = AppVersionManager.currentVersionCode,
        buildTag = AppVersionManager.currentTag.label,
        deviceModel = deviceModel,
        osVersion = osVersion,
        locale = locale,
        timezone = timezone
    )
}
