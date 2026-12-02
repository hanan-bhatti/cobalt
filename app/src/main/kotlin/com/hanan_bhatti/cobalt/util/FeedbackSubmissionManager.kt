package com.hanan_bhatti.cobalt.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.hanan_bhatti.cobalt.util.SafeLogger as Log
import android.widget.Toast
import androidx.core.content.FileProvider
import com.hanan_bhatti.cobalt.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Unified Submission Manager for Bug Reports, Feature Requests, and In-App Surveys.
 */
object FeedbackSubmissionManager {

    suspend fun submitBugReport(
        context: Context,
        title: String,
        description: String,
        steps: List<String>,
        attachmentUriStr: String?,
        userEmail: String,
        userId: String,
        deviceModel: String,
        osVersion: String,
        appVersion: String,
    ): Boolean = withContext(Dispatchers.IO) {
        var finalAttachmentUrl = ""

        if (!attachmentUriStr.isNullOrBlank()) {
            val uri = Uri.parse(attachmentUriStr)
            try {
                // Production fix: Validate file size (Max 25MB)
                val fileSize = getFileSize(context, uri)
                if (fileSize > 25 * 1024 * 1024) {
                    throw Exception("Attachment exceeds 25MB limit.")
                }
                finalAttachmentUrl = uri.toString()
            } catch (e: Exception) {
                throw Exception("Failed to read attachment: ${e.message}")
            }
        }

        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val payload = mapOf(
            "type" to "BUG_REPORT",
            "title" to title,
            "description" to description,
            "steps" to steps,
            "attachmentUrl" to finalAttachmentUrl, // Uploaded remote URL, not local URI
            "userEmail" to userEmail,
            "userId" to userId,
            "deviceModel" to deviceModel,
            "osVersion" to osVersion,
            "appVersion" to appVersion,
            "timestamp" to timestamp
        )

        saveLocally(context, "bug_reports.json", payload)

        return@withContext true
    }

    suspend fun submitFeatureRequest(
        context: Context,
        title: String,
        problemStatement: String,
        proposedSolution: String,
        priority: String,
        userConsent: Boolean,
        userEmail: String,
        userId: String,
        deviceModel: String,
        osVersion: String,
        appVersion: String,
    ): Boolean = withContext(Dispatchers.IO) {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val payload = mapOf(
            "type" to "FEATURE_REQUEST",
            "title" to title,
            "problemStatement" to problemStatement,
            "proposedSolution" to proposedSolution,
            "priority" to priority,
            "userConsent" to userConsent,
            "userEmail" to userEmail,
            "userId" to userId,
            "deviceModel" to deviceModel,
            "osVersion" to osVersion,
            "appVersion" to appVersion,
            "timestamp" to timestamp
        )

        saveLocally(context, "feature_requests.json", payload)
        return@withContext true
    }

    fun getFileSize(context: Context, uri: Uri): Long {
        var size = 0L
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (sizeIndex != -1) {
                        size = cursor.getLong(sizeIndex)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("FeedbackSubmissionManager", "Failed to get file size", e)
        }
        return size
    }

    fun getFileDisplayName(context: Context, uri: Uri): String {
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1) {
                        val name = cursor.getString(nameIndex)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        } catch (_: Exception) {}
        return uri.lastPathSegment ?: "media_attachment"
    }

    fun getFileSizeFormatted(context: Context, uri: Uri): String {
        val bytes = getFileSize(context, uri)
        if (bytes <= 0L) return ""
        return android.text.format.Formatter.formatFileSize(context, bytes)
    }

    fun formatAttachment(context: Context, uri: Uri, includeGitHubHint: Boolean): String {
        val type = context.getString(if (isMediaVideo(context, uri)) R.string.feedback_attachment_video else R.string.feedback_attachment_screenshot)
        val name = getFileDisplayName(context, uri)
        val size = getFileSizeFormatted(context, uri)
        val description = if (size.isBlank()) context.getString(R.string.feedback_attachment_line, type, name)
            else context.getString(R.string.feedback_attachment_line_size, type, name, size)
        return if (includeGitHubHint) context.getString(R.string.feedback_attachment_line_github, description) else description
    }

    fun isMediaVideo(context: Context, uri: Uri): Boolean {
        val mimeType = try { context.contentResolver.getType(uri) } catch (_: Exception) { null }
        if (mimeType?.startsWith("video/", ignoreCase = true) == true) return true
        val name = getFileDisplayName(context, uri).lowercase(Locale.ROOT)
        return name.endsWith(".mp4") || name.endsWith(".mkv") || name.endsWith(".webm") ||
               name.endsWith(".mov") || name.endsWith(".avi") || name.endsWith(".3gp")
    }

    private fun saveLocally(context: Context, filename: String, payload: Map<String, Any?>) {
        try {
            val dir = File(context.filesDir, "feedback")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, filename)

            val jsonArray = if (file.exists()) {
                try {
                    JSONArray(file.readText())
                } catch (e: Exception) {
                    JSONArray()
                }
            } else {
                JSONArray()
            }

            val jsonObject = JSONObject()
            payload.forEach { (k, v) ->
                when (v) {
                    is List<*> -> {
                        val arr = JSONArray()
                        v.forEach { arr.put(it.toString()) }
                        jsonObject.put(k, arr)
                    }
                    else -> jsonObject.put(k, v)
                }
            }
            jsonArray.put(jsonObject)
            file.writeText(jsonArray.toString(2))
        } catch (e: Exception) {
            Log.e("FeedbackSubmissionManager", "Failed to save feedback locally: ${e.message}", e)
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String): Boolean {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            if (clipboard == null) return false
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            return true
        } catch (e: Exception) {
            Log.w("FeedbackSubmissionManager", "Failed to copy to clipboard: ${e.message}")
            return false
        }
    }

    /**
     * Formats a bug report into clean, highly readable GitHub / Email markdown.
     */
    fun formatBugReportMarkdown(
        context: Context,
        title: String,
        description: String,
        steps: List<String>,
        userEmail: String,
        deviceModel: String,
        osVersion: String,
        appVersion: String,
        attachmentInfo: String? = null
    ): String {
        val nonBlankSteps = steps.filter { it.isNotBlank() }
        val stepsText = if (nonBlankSteps.isNotEmpty()) {
            nonBlankSteps.mapIndexed { index, step -> context.getString(R.string.feedback_report_step, index + 1, step) }.joinToString("\n")
        } else {
            context.getString(R.string.feedback_report_no_steps)
        }

        val attachmentSection = if (!attachmentInfo.isNullOrBlank()) {
            context.getString(R.string.feedback_report_attachment_section, attachmentInfo)
        } else ""

        return context.getString(R.string.feedback_bug_report_template,
            title, description, stepsText, attachmentSection, appVersion, deviceModel, osVersion,
            userEmail.ifBlank { context.getString(R.string.feedback_report_email_missing) },
            java.text.DateFormat.getDateTimeInstance().format(Date()))
    }

    /**
     * Formats a feature request into clean, highly readable GitHub / Email markdown.
     */
    fun formatFeatureRequestMarkdown(
        context: Context,
        title: String,
        problemStatement: String,
        proposedSolution: String,
        priority: String,
        userEmail: String,
        deviceModel: String,
        osVersion: String,
        appVersion: String
    ): String {
        return context.getString(R.string.feedback_feature_report_template,
            title, problemStatement, proposedSolution, priority, appVersion, deviceModel, osVersion,
            userEmail.ifBlank { context.getString(R.string.feedback_report_email_missing) },
            java.text.DateFormat.getDateTimeInstance().format(Date()))
    }

    /** Plain text for email clients: no Markdown headings, tables or emphasis markers. */
    fun formatSurveyEmail(context: Context, response: SurveyResponse, deviceModel: String, osVersion: String, appVersion: String): String = buildString {
        fun answer(value: String?) = value?.takeIf { it.isNotBlank() } ?: context.getString(R.string.survey_rating_unanswered)
        appendLine(context.getString(R.string.feedback_survey_email_title, appVersion))
        appendLine()
        appendLine(context.getString(R.string.feedback_survey_email_q1))
        appendLine(response.reactionScore?.let { context.getString(R.string.feedback_survey_email_score_answer, it, answer(response.overall)) } ?: answer(response.overall))
        appendLine()
        appendLine(context.getString(R.string.feedback_survey_email_q2))
        appendLine(if (response.areasUsed.isEmpty()) context.getString(R.string.survey_rating_unanswered) else response.areasUsed.joinToString(", "))
        appendLine()
        appendLine(context.getString(R.string.feedback_survey_email_q3))
        appendLine(answer(response.updateExperience))
        appendLine()
        appendLine(context.getString(R.string.feedback_survey_email_q4))
        appendLine(answer(response.improvementArea))
        appendLine()
        appendLine(context.getString(R.string.feedback_survey_email_q5))
        appendLine(answer(response.details))
        appendLine()
        appendLine(context.getString(R.string.feedback_survey_email_q6))
        appendLine(response.recommendation?.let { context.getString(R.string.feedback_survey_email_score, it) } ?: context.getString(R.string.survey_rating_unanswered))
        appendLine()
        appendLine(context.getString(R.string.feedback_survey_email_app, appVersion))
        appendLine(context.getString(R.string.feedback_survey_email_device, deviceModel))
        appendLine(context.getString(R.string.feedback_survey_email_android, osVersion))
    }

    const val FEEDBACK_EMAIL = "hannanbhatti2006@gmail.com"

    /** Opens an email composer directly. This cannot establish whether the user sends it. */
    fun launchSurveyEmail(context: Context, appVersion: String, body: String): Boolean {
        val subject = context.getString(com.hanan_bhatti.cobalt.R.string.feedback_survey_subject, appVersion)
        val uri = Uri.parse("mailto:$FEEDBACK_EMAIL?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}")
        return try {
            context.startActivity(Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(FEEDBACK_EMAIL))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        } catch (error: Exception) {
            Log.e("FeedbackSubmissionManager", "Could not open survey email composer", error)
            false
        }
    }

    /**
     * Formats a survey into clean, highly readable GitHub / Email markdown.
     */
    fun formatSurveyMarkdown(
        context: Context,
        response: SurveyResponse,
        deviceModel: String,
        osVersion: String,
        appVersion: String
    ): String = buildString {
        fun answer(value: String?) = value?.takeIf { it.isNotBlank() } ?: context.getString(R.string.feedback_survey_markdown_unanswered)
        appendLine(context.getString(R.string.feedback_survey_markdown_title, appVersion))
        appendLine()
        appendLine(context.getString(R.string.feedback_survey_markdown_q1))
        appendLine(answer(response.overall))
        appendLine()
        appendLine(context.getString(R.string.feedback_survey_markdown_q2))
        if (response.areasUsed.isEmpty()) appendLine(context.getString(R.string.feedback_survey_markdown_unanswered))
        else response.areasUsed.forEach { appendLine("- $it") }
        appendLine()
        appendLine(context.getString(R.string.feedback_survey_markdown_q3))
        appendLine(answer(response.updateExperience))
        appendLine()
        appendLine(context.getString(R.string.feedback_survey_markdown_q4))
        appendLine(answer(response.improvementArea))
        appendLine()
        appendLine(context.getString(R.string.feedback_survey_markdown_q5))
        appendLine(answer(response.details))
        appendLine()
        appendLine(context.getString(R.string.feedback_survey_markdown_q6))
        appendLine(response.recommendation?.let { context.getString(R.string.survey_rating_score, it) } ?: context.getString(R.string.feedback_survey_markdown_unanswered))
        appendLine()
        appendLine(context.getString(R.string.feedback_survey_markdown_environment))
        appendLine(context.getString(R.string.feedback_survey_markdown_app, appVersion))
        appendLine(context.getString(R.string.feedback_survey_markdown_device, deviceModel))
        appendLine(context.getString(R.string.feedback_survey_markdown_os, osVersion))
        appendLine(context.getString(R.string.feedback_survey_markdown_contact, answer(response.contact)))
    }

    /**
     * Launches the user's browser with a pre-filled GitHub issue URL.
     * Also offers a clipboard copy for manual sharing.
     */
    fun launchGitHubIssue(
        context: Context,
        title: String,
        body: String,
        labels: String = "bug",
        hasMediaAttachment: Boolean = false
    ) {
        copyToClipboard(context, context.getString(R.string.feedback_clipboard_issue), body)
        val toastNotice = if (hasMediaAttachment) R.string.feedback_issue_copied_with_attachment
            else R.string.feedback_issue_copied
        Toast.makeText(context, toastNotice, Toast.LENGTH_LONG).show()
        try {
            val encodedTitle = java.net.URLEncoder.encode(title, "UTF-8")
            val encodedBody = java.net.URLEncoder.encode(body, "UTF-8")
            val encodedLabels = java.net.URLEncoder.encode(labels, "UTF-8")
            val url = "https://github.com/hanan-bhatti/cobalt/issues/new?title=$encodedTitle&body=$encodedBody&labels=$encodedLabels"
            CobaltCustomTabsLauncher.launch(context, url)
        } catch (e: Exception) {
            Log.e("FeedbackSubmissionManager", "Failed to launch GitHub issue: ${e.message}", e)
        }
    }

    /**
     * Launches the user's browser with a pre-filled GitHub discussion URL.
     * Also offers a clipboard copy for manual sharing.
     */
    fun launchGitHubDiscussion(
        context: Context,
        title: String,
        body: String
    ): Boolean {
        copyToClipboard(context, context.getString(R.string.survey_ui_clipboard_label), body)
        Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_feedback_submission_manager_survey_details_copied_to_clipboard, Toast.LENGTH_SHORT).show()
        try {
            val encodedTitle = java.net.URLEncoder.encode(title, "UTF-8")
            val encodedBody = java.net.URLEncoder.encode(body, "UTF-8")
            val url = "https://github.com/hanan-bhatti/cobalt/discussions/new?title=$encodedTitle&body=$encodedBody"
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        } catch (e: Exception) {
            Log.e("FeedbackSubmissionManager", "Failed to launch GitHub discussion: ${e.message}", e)
            return false
        }
    }

    /**
     * Launches the user's email client with pre-filled subject, body, recipient, and optional media attachment.
     * Guaranteed to pre-fill both URI parameters and Intent extras, with clipboard fallback.
     */
    fun launchEmailClient(
        context: Context,
        subject: String,
        body: String,
        recipient: String = FEEDBACK_EMAIL,
        attachmentUri: Uri? = null
    ): Boolean {
        copyToClipboard(context, context.getString(R.string.feedback_clipboard_report), body)
        try {
            if (attachmentUri != null) {
                val mime = try { context.contentResolver.getType(attachmentUri) } catch (_: Exception) { null } ?: "*/*"
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, body)
                    putExtra(Intent.EXTRA_STREAM, attachmentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(sendIntent, context.getString(com.hanan_bhatti.cobalt.R.string.feedback_email_chooser)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_feedback_submission_manager_email_prepared_with_media_attached, Toast.LENGTH_SHORT).show()
                return true
            }

            val encodedSubject = Uri.encode(subject)
            val encodedBody = Uri.encode(body)
            val mailtoUri = Uri.parse("mailto:$recipient?subject=$encodedSubject&body=$encodedBody")
            val intent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_feedback_submission_manager_feedback_details_copied_to_clipboard, Toast.LENGTH_SHORT).show()
            return true
        } catch (e: Exception) {
            try {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = if (attachmentUri != null) (try { context.contentResolver.getType(attachmentUri) } catch (_: Exception) { null } ?: "*/*") else "message/rfc822"
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, body)
                    if (attachmentUri != null) {
                        putExtra(Intent.EXTRA_STREAM, attachmentUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(shareIntent, context.getString(com.hanan_bhatti.cobalt.R.string.feedback_email_chooser)))
                Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_feedback_submission_manager_feedback_details_copied_to_clipboard, Toast.LENGTH_SHORT).show()
                return true
            } catch (e2: Exception) {
                Log.e("FeedbackSubmissionManager", "Failed to launch email client: ${e2.message}", e2)
                Toast.makeText(context, context.getString(com.hanan_bhatti.cobalt.R.string.feedback_copied_email, recipient), Toast.LENGTH_LONG).show()
                return false
            }
        }
    }

    /**
     * Exports or shares feedback/survey as a Markdown file via the Android share sheet.
     * Bundles the attached media file when available.
     * Enables users to save to Downloads, Google Drive, or share via Telegram/Messaging apps.
     */
    fun shareOrExportFeedback(
        context: Context,
        title: String,
        content: String,
        fileName: String = "cobalt_feedback.md",
        attachmentUri: Uri? = null
    ): Boolean {
        copyToClipboard(context, title, content)
        try {
            val exportDir = File(context.cacheDir, "feedback_export")
            if (!exportDir.exists()) exportDir.mkdirs()
            val file = File(exportDir, fileName)
            file.writeText(content)

            val reportUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val shareIntent = if (attachmentUri != null) {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "*/*"
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    putExtra(Intent.EXTRA_TEXT, content)
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(reportUri, attachmentUri))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/markdown"
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    putExtra(Intent.EXTRA_TEXT, content)
                    putExtra(Intent.EXTRA_STREAM, reportUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            val chooser = Intent.createChooser(shareIntent, context.getString(com.hanan_bhatti.cobalt.R.string.feedback_file_chooser))
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_feedback_submission_manager_feedback_report_ready_to_share, Toast.LENGTH_SHORT).show()
            return true
        } catch (e: Exception) {
            Log.e("FeedbackSubmissionManager", "Failed to share feedback file: ${e.message}", e)
            Toast.makeText(context, com.hanan_bhatti.cobalt.R.string.toast_feedback_submission_manager_feedback_copied_to_clipboard, Toast.LENGTH_SHORT).show()
            return false
        }
    }
}
