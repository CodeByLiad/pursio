package com.aevonex.pursio.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.dp
import com.aevonex.pursio.ui.theme.PT
import kotlinx.coroutines.launch
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Dates

/**
 * Opens the file picker for a backup, restore or spreadsheet. It sits above the app lock: a lock that
 * comes on while the picker is open must not drop what was being saved or read.
 */
@Composable
fun FileJobs(vm: MainVm) {
    val wanted by vm.fileWanted.collectAsState()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> if (uri != null) vm.writeCsv(uri) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.readCsv(uri) }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri -> vm.writeBackup(uri) }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.pickedRestore(uri) }
    LaunchedEffect(wanted) {
        val w = wanted ?: return@LaunchedEffect
        vm.fileWanted.value = null
        runCatching {
            when (w) {
                "export" -> export.launch("pursio-export.csv")
                "import" -> import.launch(arrayOf("text/*", "application/csv"))
                "backup" -> backup.launch("pursio-backup-${Dates.today()}.pursio")
                else -> restore.launch(arrayOf("*/*"))
            }
        }.onFailure { vm.fileMsg.value = "No app on this phone could open that." }
    }
}

/** Asks for the password of a picked backup. It sits inside the app lock, on whatever screen you come back to. */
@Composable
fun RestoreDialog(vm: MainVm) {
    val t = PT.c
    val scope = rememberCoroutineScope()
    val restoreBlob by vm.restoreBlob.collectAsState()
    restoreBlob?.let { blob ->
        var pw by remember { mutableStateOf("") }; var wrong by remember { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { vm.restoreBlob.value = null }, title = { Text("Restore backup?") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Everything on this phone is replaced by the backup. This cannot be undone.", style = MaterialTheme.typography.bodyMedium)
                Field(pw, { pw = it; wrong = false }, "Backup password", visual = true, isError = wrong, supporting = if (wrong) "Wrong password, or not a Pursio backup" else null)
            }
        }, confirmButton = {
            TextButton({ scope.launch { if (vm.restore(blob, pw.toCharArray())) { vm.restoreBlob.value = null; vm.fileMsg.value = "Restored" } else wrong = true } }, enabled = pw.isNotEmpty()) { Text("Restore", color = t.warn) }
        }, dismissButton = { TextButton({ vm.restoreBlob.value = null }) { Text("Cancel") } })
    }
}
