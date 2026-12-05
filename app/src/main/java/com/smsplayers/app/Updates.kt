package com.smsplayers.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Güncelleme denetiminin aşamaları (UpdateController: tam/APK sürümde gerçek, Play sürümlerinde boş). */
enum class UpdateState { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, READY, ERROR }

/** GitHub'daki en son yayın. */
class UpdateInfo(
    val tag: String,
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val size: Long,
    val sha256: String?,
    val pageUrl: String
)

/** "Yeni sürüm var" penceresi. Yalnızca UpdateController.supported iken gösterilir. */
@Composable
fun UpdateDialog(u: UpdateController) {
    val i = u.info ?: return
    val downloading = u.state == UpdateState.DOWNLOADING
    val notes = i.notes.replace(Regex("""[#*`>]"""), "").trim().take(600)
    AlertDialog(
        onDismissRequest = { if (!downloading) u.dismissDialog() },
        icon = { Icon(Icons.Default.SystemUpdate, null, tint = Brand.Orange) },
        title = { Text("Yeni sürüm: ${i.versionName}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Yüklü sürüm: ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (notes.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(notes, style = MaterialTheme.typography.bodySmall)
                }
                if (downloading) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(progress = { u.progress }, modifier = Modifier.fillMaxWidth())
                    Text("İndiriliyor… %${(u.progress * 100).toInt()}", style = MaterialTheme.typography.bodySmall)
                }
                u.message?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (!downloading) {
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { u.skipThisVersion() }) { Text("Bu sürümü atla") }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (u.state == UpdateState.READY) u.install() else u.startDownload() },
                enabled = !downloading
            ) { Text(if (u.state == UpdateState.READY) "Yükle" else "Güncelle") }
        },
        dismissButton = {
            TextButton(onClick = { u.dismissDialog() }, enabled = !downloading) { Text("Sonra") }
        }
    )
}
