package com.jayconnelly.teetime.voice

import android.Manifest
import android.app.Application
import android.util.Log
import androidx.annotation.RequiresPermission
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import com.jayconnelly.teetime.data.TeeTimeRepository
import com.jayconnelly.teetime.model.BookLane
import com.jayconnelly.teetime.model.jsonParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Gemini Live session. Tool calls run on the phone. Booking still happens on the PC.
 * Requires google-services.json and a Firebase AI Logic setup. Until that file is
 * present, [start] reports that voice is not connected.
 */
@OptIn(PublicPreviewAPI::class)
class GeminiVoice(
    private val app: Application,
    private val repository: TeeTimeRepository,
    private val scope: CoroutineScope,
) {
    private var session: LiveSession? = null

    val ready: Boolean
        get() = FirebaseApp.getApps(app).isNotEmpty()

    fun start(onReady: () -> Unit, onError: (String) -> Unit) {
        if (!ready) {
            onError(
                "Gemini voice needs a Firebase config. Add google-services.json to the app module, then rebuild.",
            )
            return
        }
        scope.launch {
            try {
                val live = withContext(Dispatchers.IO) {
                    model().connect()
                }
                session = live
                startAudio(live)
                onReady()
            } catch (error: Exception) {
                Log.e(TAG, "Gemini Live failed to start", error)
                onError(error.message ?: "Gemini Live failed to start.")
            }
        }
    }

    fun stop() {
        val live = session ?: return
        session = null
        scope.launch(Dispatchers.IO) {
            runCatching { live.stopAudioConversation() }
            runCatching { live.close() }
        }
    }

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    private fun startAudio(live: LiveSession) {
        live.startAudioConversation(::onToolCall)
    }

    private fun model() = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
        modelName = MODEL,
        generationConfig = liveGenerationConfig {
            responseModality = ResponseModality.AUDIO
            speechConfig = SpeechConfig(voice = Voice("FENRIR"))
        },
        systemInstruction = content { text(SYSTEM_PROMPT) },
        tools = listOf(Tool.functionDeclarations(declarations)),
    )

    private fun onToolCall(call: FunctionCallPart): FunctionResponsePart {
        val payload = runCatching { dispatch(call) }.getOrElse { error ->
            buildJsonObject { put("error", error.message ?: "Tool failed.") }
        }
        return FunctionResponsePart(call.name, payload)
    }

    private fun dispatch(call: FunctionCallPart): JsonObject {
        val args = call.args
        return when (call.name) {
            "list_tee_times" -> {
                val snapshot = repository.cached()
                if (snapshot == null) {
                    buildJsonObject {
                        put("empty", true)
                        put("spoken", "I don't have any tee times saved on this phone yet.")
                    }
                } else {
                    buildJsonObject {
                        put("spoken", snapshot.spoken())
                        put("fetched_at", snapshot.fetchedAt)
                        put("count", snapshot.teeTimes.size)
                    }
                }
            }
            "refresh_tee_times" -> {
                val snapshot = repository.refreshFromClub()
                buildJsonObject {
                    put("spoken", snapshot.spoken())
                    put("fetched_at", snapshot.fetchedAt)
                }
            }
            "preview_booking" -> {
                val preview = repository.preview(args.string("course"), args.string("date"))
                buildJsonObject {
                    put("action", preview.action)
                    put("days_out", preview.daysOut)
                    put("summary", preview.summary)
                }
            }
            "book" -> {
                val confirm = args.bool("confirm")
                val lane = BookLane(
                    race = args.string("race"),
                    course = args.string("course"),
                    date = args.string("date"),
                    time = args.string("time"),
                    multiGrab = args.bool("multi_grab"),
                )
                val result = repository.book(confirm, listOf(lane))
                if (result.executed) {
                    runCatching { repository.sync() }
                }
                buildJsonObject {
                    put("executed", result.executed)
                    put("action", result.action)
                    put("summary", result.summary)
                }
            }
            "cancel" -> {
                val race = args.optional("race")
                val result = repository.cancel(race)
                runCatching { repository.sync() }
                buildJsonObject { put("summary", result.summary) }
            }
            else -> buildJsonObject { put("error", "Unknown tool ${call.name}") }
        }
    }

    private fun Map<String, kotlinx.serialization.json.JsonElement>.string(key: String): String =
        this[key]?.jsonPrimitive?.content?.trim().orEmpty().ifEmpty {
            throw IllegalArgumentException("Missing $key.")
        }

    private fun Map<String, kotlinx.serialization.json.JsonElement>.optional(key: String): String? =
        this[key]?.jsonPrimitive?.content?.trim()?.ifEmpty { null }

    private fun Map<String, kotlinx.serialization.json.JsonElement>.bool(key: String): Boolean =
        this[key]?.jsonPrimitive?.content.equals("true", ignoreCase = true)

    private companion object {
        const val TAG = "GeminiVoice"
        const val MODEL = "gemini-2.5-flash-native-audio-preview-12-2025"
        const val SYSTEM_PROMPT = """
            You are the voice for a household tee-time booker at The Hills of Lakeway.
            Speak in short sentences. Lane a is Jay. Lane b is Rhona.
            Courses: hills is Signature Course, flintrock is Flintrock Falls, live-oak is Live Oak, yaupon is Yaupon.
            When asked when we are playing, call list_tee_times and speak that result. Do not invent a tee time.
            Call refresh_tee_times only when asked to check the club page again. Tell them you are checking, then speak the result.
            To book, call preview_booking first and say the plan, including whether the PC will wake later or book now.
            Call book with confirm true only after the person agrees to that exact person, course, date, and time.
            confirm false asks the PC for the plan and does not book.
            Times are 24-hour HH:MM. Dates are YYYY-MM-DD.
            If a tool returns an error, say it in plain language. The club password is not on this phone.
        """

        val declarations = listOf(
            FunctionDeclaration(
                name = "list_tee_times",
                description = "Read tee times already saved on the phone. Fast. Use this for when are we playing.",
                parameters = emptyMap(),
            ),
            FunctionDeclaration(
                name = "refresh_tee_times",
                description = "Ask the PC to rebuild the snapshot from the club page. Slow. Use only when asked to check again.",
                parameters = emptyMap(),
            ),
            FunctionDeclaration(
                name = "preview_booking",
                description = "Ask the PC whether a date would schedule a wake or book now. Does not book.",
                parameters = mapOf(
                    "course" to Schema.string("Course key: hills, flintrock, live-oak, or yaupon"),
                    "date" to Schema.string("Play date YYYY-MM-DD"),
                ),
            ),
            FunctionDeclaration(
                name = "book",
                description = "Plan or run a booking for one lane. confirm true runs it. confirm false only returns the plan.",
                parameters = mapOf(
                    "race" to Schema.string("a for Jay or b for Rhona"),
                    "course" to Schema.string("Course key: hills, flintrock, live-oak, or yaupon"),
                    "date" to Schema.string("Play date YYYY-MM-DD"),
                    "time" to Schema.string("Tee time HH:MM, 24-hour"),
                    "multi_grab" to Schema.string("true to book two consecutive times, otherwise false"),
                    "confirm" to Schema.string("true only after the person agrees to this exact booking"),
                ),
            ),
            FunctionDeclaration(
                name = "cancel",
                description = "Cancel a wake scheduled on the PC. Does not cancel a tee time already booked at the club.",
                parameters = mapOf(
                    "race" to Schema.string("a, b, or empty to cancel both"),
                ),
            ),
        )
    }
}
