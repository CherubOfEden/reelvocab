package app.reelvocab.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import android.content.Intent
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.reelvocab.core.common.DiagLog

@Composable
fun DiagScreen(onBack: () -> Unit) {
    val logs = remember { mutableStateOf(DiagLog.getLogs()) }
    val clipboardManager: ClipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Button(onClick = { 
            clipboardManager.setText(AnnotatedString(logs.value.joinToString("\n"))) 
        }) { Text("Copy All") }
        
        Button(onClick = {
            DiagLog.getLogFile()?.let { file ->
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share Log"))
            }
        }) { Text("Export diag.log") }

        Button(onClick = { 
            DiagLog.clear()
            logs.value = DiagLog.getLogs()
        }) { Text("Clear") }
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(logs.value) { Text(it) }
        }
    }
}
