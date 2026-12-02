package com.hanan_bhatti.cobalt.data.remote.trakt

internal class TraktIncompleteSnapshotException : java.io.IOException("Trakt returned incomplete episode history. Your saved progress is retained; retry sync.")

/** Capacity, permissions and invalid requests require user action, rather than endless background retries. */
internal object TraktFailurePolicy {
    fun retryable(failure: Throwable?) = when (failure) {
        is retrofit2.HttpException -> failure.code() in listOf(408, 425, 429) || failure.code() >= 500
        is java.io.IOException -> true
        else -> false
    }
    fun message(context: android.content.Context, failure: Throwable): String =
        context.getString(when ((failure as? retrofit2.HttpException)?.code()) {
            420 -> com.hanan_bhatti.cobalt.R.string.trakt_failure_capacity
            401 -> com.hanan_bhatti.cobalt.R.string.trakt_failure_authorization
            403 -> com.hanan_bhatti.cobalt.R.string.trakt_failure_permission
            429 -> com.hanan_bhatti.cobalt.R.string.trakt_failure_rate_limit
            400, 404, 409, 422 -> com.hanan_bhatti.cobalt.R.string.trakt_failure_request
            else -> when (failure) {
                is TraktIncompleteSnapshotException -> com.hanan_bhatti.cobalt.R.string.trakt_failure_incomplete
                is java.io.IOException -> com.hanan_bhatti.cobalt.R.string.trakt_failure_offline
                else -> com.hanan_bhatti.cobalt.R.string.trakt_failure_generic
            }
        })
}
