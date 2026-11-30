package com.jayconnelly.teetime.data

import com.jayconnelly.teetime.model.BookLane
import com.jayconnelly.teetime.model.BookRequest
import com.jayconnelly.teetime.model.BookResult
import com.jayconnelly.teetime.model.CancelRequest
import com.jayconnelly.teetime.model.CancelResult
import com.jayconnelly.teetime.model.Preview
import com.jayconnelly.teetime.model.TeeTimeSnapshot

class TeeTimeRepository(
    private val api: TeeTimeApi,
    private val cache: TeeTimeCache,
    private val settings: SettingsStore,
) {
    fun cached(): TeeTimeSnapshot? = cache.load()

    fun sync(): TeeTimeSnapshot {
        val snapshot = withSettings { url, token -> api.teeTimes(url, token) }
        cache.save(snapshot)
        return snapshot
    }

    fun refreshFromClub(): TeeTimeSnapshot {
        val snapshot = withSettings { url, token -> api.refreshTeeTimes(url, token) }
        cache.save(snapshot)
        return snapshot
    }

    fun preview(course: String, date: String): Preview =
        withSettings { url, token -> api.preview(url, token, course, date) }

    fun book(confirm: Boolean, lanes: List<BookLane>): BookResult =
        withSettings { url, token ->
            api.book(url, token, BookRequest(confirm = confirm, lanes = lanes))
        }

    fun cancel(race: String?): CancelResult =
        withSettings { url, token -> api.cancel(url, token, CancelRequest(race = race)) }

    fun testConnection(): String =
        withSettings { url, token ->
            val health = api.health(url, token)
            if (health.ok) "Connected. API ${health.version}." else "The PC answered, but it is not ok."
        }

    private fun <T> withSettings(block: (String, String) -> T): T {
        val current = settings.load()
        return block(current.baseUrl, current.apiToken)
    }
}
