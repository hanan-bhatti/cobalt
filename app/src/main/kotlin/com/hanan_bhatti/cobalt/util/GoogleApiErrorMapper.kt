/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.hanan_bhatti.cobalt.util

import android.content.Context
import com.hanan_bhatti.cobalt.R
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

object GoogleApiErrorMapper {

    /**
     * Maps an HTTP status code or Google API error reason to a concise, friendly 1-line message.
     * Grounded in official Google documentation:
     * - https://ai.google.dev/gemini-api/docs/troubleshooting
     * - https://cloud.google.com/apis/design/errors
     */
    fun getMessageForHttpCode(context: Context, code: Int): String {
        return when (code) {
            400 -> context.getString(R.string.ocr_error_invalid_request_or_region_please_select_the_area_again)
            401 -> context.getString(R.string.ocr_error_invalid_or_expired_gemini_api_key_please_update_it)
            402 -> context.getString(R.string.ocr_error_api_credit_balance_depleted_please_add_credits_to_your)
            403 -> context.getString(R.string.ocr_error_access_denied_check_your_gemini_api_key_permissions_in)
            404 -> context.getString(R.string.ocr_error_selected_ai_model_was_not_found_try_choosing_another)
            408 -> context.getString(R.string.ocr_error_request_timed_out_please_check_your_network_and_try)
            409 -> context.getString(R.string.ocr_error_request_was_interrupted_please_try_scanning_again)
            413 -> context.getString(R.string.ocr_error_selected_image_area_is_too_large_try_selecting_a)
            429 -> context.getString(R.string.ocr_error_usage_limit_reached_please_wait_a_moment_before_scanning)
            499 -> context.getString(R.string.ocr_error_extraction_was_cancelled)
            500 -> context.getString(R.string.ocr_error_google_ai_encountered_a_temporary_glitch_please_try_again)
            502 -> context.getString(R.string.ocr_error_network_gateway_error_please_try_again_in_a_few)
            503 -> context.getString(R.string.ocr_error_gemini_servers_are_temporarily_overloaded_please_try_again_shortly)
            504 -> context.getString(R.string.ocr_error_server_response_deadline_exceeded_try_selecting_a_smaller_region)
            else -> context.getString(R.string.ocr_error_google_ai_service_error_code_code_please_try_again, code)
        }
    }

    /**
     * Parses an arbitrary raw error string (e.g. "Error: HTTP 402", "HTTP 429", "RESOURCE_EXHAUSTED", etc.)
     * and maps it to a concise, user-friendly 1-line message.
     */
    fun formatUserFriendlyError(context: Context, rawError: String?): String {
        if (rawError.isNullOrBlank()) {
            return context.getString(R.string.ocr_error_unable_to_read_this_region_please_try_again)
        }

        val text = rawError.trim()
        val stripped = text.removePrefix("Error:").removePrefix("Error :").trim()

        // 1. Direct check for HTTP status codes embedded in error messages (e.g. "Error: HTTP 402", "HTTP 429 Too Many Requests")
        val httpMatch = Regex("""\b(?:HTTP\s*|code\s*[:=]?\s*)(\d{3})\b""", RegexOption.IGNORE_CASE).find(text)
        if (httpMatch != null) {
            val code = httpMatch.groupValues[1].toIntOrNull()
            if (code != null) {
                return getMessageForHttpCode(context, code)
            }
        }

        // Standalone numbers that match HTTP error codes (e.g. "402", "429", "403")
        val standaloneCode = text.filter { it.isDigit() }.toIntOrNull()
        if (standaloneCode != null && standaloneCode in 400..599) {
            return getMessageForHttpCode(context, standaloneCode)
        }

        // If it was already formatted as one of our friendly messages, return it directly without the "Error:" prefix
        if (stripped.endsWith(".") && !stripped.contains("Exception") && !stripped.contains("HTTP") && !stripped.contains("{") && stripped.length > 20) {
            return stripped
        }

        // 2. Google Canonical / gRPC status reason names
        val upper = text.uppercase()
        return when {
            upper.contains("NO SPEECH DETECTED") ->
                context.getString(R.string.ocr_error_no_speech_detected_in_the_audio_recording_please_speak)
            upper.contains("API KEY MISSING") || upper.contains("PLEASE SAVE A VALID GEMINI API KEY") ->
                context.getString(R.string.ocr_error_gemini_api_key_is_missing_please_configure_your_key)
            upper.contains("FAILED_PRECONDITION") ->
                context.getString(R.string.ocr_error_gemini_is_unavailable_in_this_region_without_an_enabled)
            upper.contains("UNAUTHENTICATED") || upper.contains("INVALID_API_KEY") ->
                context.getString(R.string.ocr_error_invalid_or_expired_gemini_api_key_please_update_it)
            upper.contains("PAYMENT_REQUIRED") || upper.contains("CREDIT") ->
                context.getString(R.string.ocr_error_api_credit_balance_depleted_please_add_credits_to_your)
            upper.contains("PERMISSION_DENIED") ->
                context.getString(R.string.ocr_error_access_denied_check_your_gemini_api_key_permissions_in)
            upper.contains("RESOURCE_EXHAUSTED") || upper.contains("RATE_LIMIT") || upper.contains("QUOTA") ->
                context.getString(R.string.ocr_error_usage_limit_reached_please_wait_a_moment_before_scanning)
            upper.contains("NOT_FOUND") || (upper.contains("MODEL") && upper.contains("NOT FOUND")) ->
                context.getString(R.string.ocr_error_selected_ai_model_was_not_found_try_choosing_another)
            upper.contains("DEADLINE_EXCEEDED") || upper.contains("TIMEOUT") ->
                context.getString(R.string.ocr_error_connection_timed_out_please_check_your_network_and_try)
            upper.contains("UNAVAILABLE") || upper.contains("OVERLOADED") ->
                context.getString(R.string.ocr_error_gemini_servers_are_temporarily_overloaded_please_try_again_shortly)
            upper.contains("INTERNAL") ->
                context.getString(R.string.ocr_error_google_ai_encountered_a_temporary_glitch_please_try_again)
            upper.contains("SAFETY") || upper.contains("BLOCKED") || upper.contains("HARM_CATEGORY") ->
                context.getString(R.string.ocr_error_selected_content_could_not_be_read_due_to_safety)
            upper.contains("EMPTY") || upper.contains("UNABLE TO READ") ->
                context.getString(R.string.ocr_error_no_readable_text_or_links_found_try_selecting_a)
            upper.contains("UNKNOWNHOST") || upper.contains("NO INTERNET") || upper.contains("UNABLE TO RESOLVE HOST") ->
                context.getString(R.string.ocr_error_no_internet_connection_please_check_your_wi_fi_or)
            upper.contains("CONNECT") && upper.contains("FAIL") ->
                context.getString(R.string.ocr_error_failed_to_connect_to_google_servers_please_check_your)
            upper.contains("SSL") || upper.contains("CERTIFICATE") ->
                context.getString(R.string.ocr_error_secure_connection_failed_please_check_your_network_and_device)
            else ->
                context.getString(R.string.ocr_error_unable_to_extract_text_from_this_area_try_selecting)
        }
    }

    /**
     * Formats an exception thrown during Gemini API operations into a 1-line friendly message.
     */
    fun formatException(context: Context, throwable: Throwable): String {
        return when (throwable) {
            is com.hanan_bhatti.cobalt.data.remote.ai.AiFailure -> throwable.message ?: context.getString(R.string.ocr_error_provider_request_failed_try_again)
            is retrofit2.HttpException -> {
                val errorBody = try {
                    throwable.response()?.errorBody()?.string()
                } catch (_: Exception) {
                    null
                }
                if (!errorBody.isNullOrBlank()) {
                    val messageMatch = Regex(""""message"\s*:\s*"([^"]+)"""").find(errorBody)
                    if (messageMatch != null) {
                        val serverMessage = messageMatch.groupValues[1]
                        formatUserFriendlyError(context, serverMessage)
                    } else {
                        getMessageForHttpCode(context, throwable.code())
                    }
                } else {
                    getMessageForHttpCode(context, throwable.code())
                }
            }
            is UnknownHostException -> context.getString(R.string.ocr_error_no_internet_connection_please_check_your_wi_fi_or)
            is SocketTimeoutException -> context.getString(R.string.ocr_error_connection_timed_out_please_check_your_network_and_try)
            is ConnectException -> context.getString(R.string.ocr_error_unable_to_reach_google_servers_please_check_your_internet)
            is SSLException -> context.getString(R.string.ocr_error_secure_connection_failed_please_check_your_network_and_device)
            else -> formatUserFriendlyError(context, throwable.message ?: throwable.localizedMessage)
        }
    }
}
