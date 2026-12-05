package app.reelvocab.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.reelvocab.feature.capture.DiagLog

@Composable
fun DiagScreen(onBack: () -> Unit) {
    val logs = remember { mutableStateOf(DiagLog.getLogs()) }
    val clipboardManager: ClipboardManager = LocalClipboardManager.current
    
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Button(onClick = { 
            clipboardManager.setText(AnnotatedString(logs.value.joinToString("\n"))) 
        }) { Text("Copy All") }
        Button(onClick = { 
            DiagLog.clear()
            logs.value = DiagLog.getLogs()
        }) { Text("Clear") }
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(logs.value) { Text(it) }
        }
    }
}
