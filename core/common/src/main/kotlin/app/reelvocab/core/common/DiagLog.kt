package app.reelvocab.core.common

import android.content.Context
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors

object DiagLog {
    private val logs = mutableListOf<String>()
    private val formatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    private var logFile: File? = null
    private val executor = Executors.newSingleThreadExecutor()
    private const val MAX_FILE_SIZE = 200 * 1024 // 200 KB
    private const val ROTATE_SIZE = 150 * 1024 // 150 KB

    fun init(context: Context) {
        logFile = File(context.filesDir, "diag.log")
        checkPreviousCrash(context)
    }

    private fun checkPreviousCrash(context: Context) {
        val files = context.filesDir.listFiles { _, name -> name.startsWith("crash_") }
        files?.forEach { file ->
            log("Previous crash detected: ${file.name}")
            file.useLines { lines ->
                lines.take(6).forEach { log("  $it") }
            }
        }
    }

    @Synchronized
    fun log(message: String) {
        val timestamp = LocalDateTime.now().format(formatter)
        val logLine = "[$timestamp] $message"
        logs.add(logLine)
        if (logs.size > 60) logs.removeAt(0)
        
        val currentFile = logFile
        if (currentFile != null) {
            executor.execute {
                try {
                    synchronized(this) {
                        if (currentFile.length() > MAX_FILE_SIZE) {
                            rotateLog(currentFile)
                        }
                        FileOutputStream(currentFile, true).use { out ->
                            out.write((logLine + "\n").toByteArray())
                            out.flush()
                        }
                    }
                } catch (e: Exception) {
                    Log.e("DiagLog", "Failed to write to diag.log", e)
                }
            }
        }
    }

    private fun rotateLog(file: File) {
        try {
            val content = file.readBytes()
            if (content.size > ROTATE_SIZE) {
                val lastPart = content.sliceArray((content.size - ROTATE_SIZE) until content.size)
                file.writeBytes(lastPart)
            }
        } catch (e: Exception) {
            Log.e("DiagLog", "Failed to rotate log", e)
        }
    }

    @Synchronized
    fun getLogs(): List<String> = logs.toList()

    @Synchronized
    fun clear() {
        logs.clear()
        executor.execute {
            logFile?.delete()
        }
    }
    
    fun getLogFile(): File? = logFile
}

