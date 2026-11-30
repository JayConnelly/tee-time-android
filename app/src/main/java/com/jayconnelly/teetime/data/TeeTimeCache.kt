package com.jayconnelly.teetime.data

import android.content.Context
import com.jayconnelly.teetime.model.TeeTimeSnapshot
import com.jayconnelly.teetime.model.jsonParser
import java.io.File

class TeeTimeCache(context: Context) {
    private val file = File(context.filesDir, "tee-times.json")

    fun load(): TeeTimeSnapshot? {
        if (!file.exists()) return null
        return runCatching {
            jsonParser.decodeFromString(TeeTimeSnapshot.serializer(), file.readText())
        }.getOrNull()
    }

    fun save(snapshot: TeeTimeSnapshot) {
        val text = jsonParser.encodeToString(TeeTimeSnapshot.serializer(), snapshot)
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file)) {
            file.writeText(text)
            tmp.delete()
        }
    }
}
