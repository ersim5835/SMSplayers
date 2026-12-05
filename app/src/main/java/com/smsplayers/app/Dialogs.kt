package com.smsplayers.app

import android.app.Activity
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------- PIN

@Composable
fun PinDialog(title: String, onSubmit: (String) -> Boolean, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val submit = {
        if (pin.length >= 4) {
            if (!onSubmit(pin)) { wrong = true; pin = "" }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Lock, null, tint = Brand.Amber) },
        title = { Text(title) },
        text = {
            Column {
                Text("Devam etmek için ebeveyn PIN kodunu girin.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { v -> pin = v.filter { it.isDigit() }.take(6); wrong = false },
                    singleLine = true,
                    label = { Text("PIN") },
                    isError = wrong,
                    supportingText = { if (wrong) Text("PIN hatalı") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus)
                )
            }
        },
        confirmButton = { TextButton(onClick = { submit() }, enabled = pin.length >= 4) { Text("Onayla") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
    )
}

@Composable
fun NewPinDialog(onSet: (String) -> Unit, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    val mismatch = again.length >= 4 && pin != again
    val ok = pin.length >= 4 && pin == again
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Lock, null, tint = Brand.Green) },
        title = { Text("Yeni PIN oluştur") },
        text = {
            Column {
                Text("4–6 haneli bir PIN belirleyin. Kilitli içerik ve korumalı ayarlar bu PIN ile açılır.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                val ko = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Next)
                OutlinedTextField(
                    value = pin, onValueChange = { pin = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("PIN") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = ko,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = again, onValueChange = { again = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("PIN (tekrar)") }, singleLine = true, isError = mismatch,
                    supportingText = { if (mismatch) Text("PIN'ler eşleşmiyor") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (ok) onSet(pin) }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSet(pin) }, enabled = ok) { Text("Kaydet") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
    )
}

// ---------------------------------------------------------------- Kullanıcı ekle / düzenle

@Composable
fun ProfileEditorDialog(
    initial: Profile?,
    defaultColor: Int,
    onDismiss: () -> Unit,
    onSave: (Profile, open: Boolean) -> Unit,
    onDelete: ((Profile) -> Unit)? = null
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var url by remember { mutableStateOf(initial?.url ?: "") }
    var epg by remember { mutableStateOf(initial?.epg ?: "") }
    var color by remember { mutableIntStateOf(initial?.color ?: defaultColor) }
    var confirmDelete by remember { mutableStateOf(false) }
    val urlOk = url.trim().let { it.startsWith("http://", true) || it.startsWith("https://", true) || it.startsWith("content://", true) }
    val ctx = LocalContext.current
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            url = uri.toString()
            if (name.isBlank()) name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')?.take(24).orEmpty()
        }
    }

    fun build() = Profile(
        id = initial?.id ?: ProfileStore.newId(),
        name = name.trim().ifBlank { "Liste" },
        url = url.trim(),
        epg = epg.trim(),
        color = color
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Kullanıcı ekle" else "Kullanıcıyı düzenle") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProfileAvatar(name.ifBlank { "?" }, color, 56.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Renk", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ProfileGradients.forEachIndexed { i, (a, b) ->
                                Box(
                                    Modifier.size(28.dp).clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(a, b)))
                                        .then(if (i == color) Modifier.border(2.dp, Color.White, CircleShape) else Modifier)
                                        .clickable { color = i }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(24) },
                    label = { Text("Ad (ör. Salon TV, Babam, Spor)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = url, onValueChange = { url = it },
                    label = { Text("M3U liste adresi") }, singleLine = true,
                    isError = url.isNotBlank() && !urlOk,
                    supportingText = { if (url.isNotBlank() && !urlOk) Text("Adres http://, https:// ile başlamalı ya da dosya seçilmeli") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next)
                )
                TextButton(onClick = { runCatching { filePicker.launch(arrayOf("*/*")) } }) {
                    Icon(Icons.Default.FolderOpen, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Cihazdan .m3u dosyası seç")
                }
                OutlinedTextField(
                    value = epg, onValueChange = { epg = it },
                    label = { Text("EPG (XMLTV) adresi — isteğe bağlı") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done)
                )
                if (initial != null && onDelete != null) {
                    Spacer(Modifier.height(12.dp))
                    TextButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.Delete, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Bu kullanıcıyı sil")
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onSave(build(), false) }, enabled = urlOk) { Text("Kaydet") }
                Button(onClick = { onSave(build(), true) }, enabled = urlOk) { Text("Kaydet ve aç") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
    )

    if (confirmDelete && initial != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("“${initial.name}” silinsin mi?") },
            text = { Text("Bu kullanıcının liste adresi, grup düzeni ve son izlenenleri silinir.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete(initial) }) { Text("Sil") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Vazgeç") } }
        )
    }
}

@Composable
fun SwitchLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onChange(!checked) }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
