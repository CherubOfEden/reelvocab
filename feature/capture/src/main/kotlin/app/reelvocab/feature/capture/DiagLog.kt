package app.reelvocab.feature.capture

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object DiagLog {
    private val logs = mutableListOf<String>()
    private val formatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")

    @Synchronized
    fun log(message: String) {
        val timestamp = LocalDateTime.now().format(formatter)
        logs.add("[$timestamp] $message")
        if (logs.size > 60) logs.removeAt(0)
    }

    @Synchronized
    fun getLogs(): List<String> = logs.toList()

    @Synchronized
    fun clear() {
        logs.clear()
    }
}
