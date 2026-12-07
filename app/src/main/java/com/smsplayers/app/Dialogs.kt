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
    LaunchedEffect(Unit) { focus.requestFocusWhenReady() }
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

/** Xtream Codes bilgileri (sunucu, kullanıcı, şifre, çıktı biçimi). */
private class XtreamForm(val server: String, val user: String, val pass: String, val output: String)

/** Kayıtlı bir adres Xtream "get.php?username=…&password=…" biçimindeyse bilgileri geri çıkarır. */
private fun parseXtream(url: String): XtreamForm? = try {
    val u = java.net.URI(url.trim())
    if (!u.path.orEmpty().endsWith("get.php", ignoreCase = true)) null
    else {
        val q = (u.rawQuery ?: "").split("&").mapNotNull {
            val i = it.indexOf('=')
            if (i <= 0) null else it.substring(0, i) to java.net.URLDecoder.decode(it.substring(i + 1), "UTF-8")
        }.toMap()
        val user = q["username"]
        val pass = q["password"]
        if (user == null || pass == null) null
        else XtreamForm("${u.scheme}://${u.authority}", user, pass, q["output"] ?: "ts")
    }
} catch (e: Exception) {
    null
}

/** "sunucu:8080", "http://sunucu:8080/c/" → "http://sunucu:8080" */
private fun normalizeServer(raw: String): String {
    var s = raw.trim()
    if (s.isEmpty()) return ""
    if (!s.contains("://")) s = "http://$s"
    return try {
        val u = java.net.URI(s)
        if (u.host.isNullOrBlank()) s.trimEnd('/') else "${u.scheme}://${u.authority}"
    } catch (e: Exception) {
        s.trimEnd('/')
    }
}

/** M3U ve EPG adreslerini Xtream bilgilerinden üretir. */
private fun xtreamUrls(server: String, user: String, pass: String, output: String): Pair<String, String> {
    val base = normalizeServer(server)
    val q = "username=${java.net.URLEncoder.encode(user.trim(), "UTF-8")}&password=${java.net.URLEncoder.encode(pass.trim(), "UTF-8")}"
    return "$base/get.php?$q&type=m3u_plus&output=$output" to "$base/xmltv.php?$q"
}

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

    // Giriş yöntemi: 0 = M3U adresi / cihazdan dosya, 1 = Xtream Codes
    val xt0 = remember { initial?.url?.let { parseXtream(it) } }
    var method by remember { mutableIntStateOf(if (xt0 != null) 1 else 0) }
    var xServer by remember { mutableStateOf(xt0?.server ?: "") }
    var xUser by remember { mutableStateOf(xt0?.user ?: "") }
    var xPass by remember { mutableStateOf(xt0?.pass ?: "") }
    var xOut by remember { mutableStateOf(xt0?.output ?: "ts") }
    var showPass by remember { mutableStateOf(false) }

    val urlOk = url.trim().let { it.startsWith("http://", true) || it.startsWith("https://", true) || it.startsWith("content://", true) }
    val xtOk = normalizeServer(xServer).isNotBlank() && xUser.isNotBlank() && xPass.isNotBlank()
    val canSave = if (method == 1) xtOk else urlOk
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            url = uri.toString()
            if (name.isBlank()) name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')?.take(24).orEmpty()
        }
    }

    fun build(): Profile {
        val (u, e) = if (method == 1) xtreamUrls(xServer, xUser, xPass, xOut) else url.trim() to epg.trim()
        return Profile(
            id = initial?.id ?: ProfileStore.newId(),
            name = name.trim().ifBlank { if (method == 1) normalizeServer(xServer).substringAfter("://").substringBefore(":").take(24) else "Liste" }.ifBlank { "Liste" },
            url = u,
            epg = e,
            color = color
        )
    }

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

                // Giriş yöntemi
                Text("Giriş yöntemi", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = method == 0, onClick = { method = 0 }, label = { Text("M3U adresi / dosya") })
                    FilterChip(selected = method == 1, onClick = { method = 1 }, label = { Text("Xtream Codes") })
                }
                Spacer(Modifier.height(6.dp))

                if (method == 0) {
                    OutlinedTextField(
                        value = url, onValueChange = { url = it },
                        label = { Text("M3U liste adresi") }, singleLine = true,
                        isError = url.isNotBlank() && !urlOk,
                        supportingText = { if (url.isNotBlank() && !urlOk) Text("Adres http://, https:// ile başlamalı ya da dosya seçilmeli") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next)
                    )
                    Row {
                        TextButton(onClick = { runCatching { filePicker.launch(arrayOf("*/*")) } }) {
                            Icon(Icons.Default.FolderOpen, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Cihazdan .m3u dosyası seç")
                        }
                    }
                    TextButton(onClick = {
                        clipboard.getText()?.text?.trim()?.takeIf { it.isNotBlank() }?.let { url = it }
                    }) {
                        Icon(Icons.Default.ContentPaste, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Panodan yapıştır")
                    }
                    OutlinedTextField(
                        value = epg, onValueChange = { epg = it },
                        label = { Text("EPG (XMLTV) adresi — isteğe bağlı") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done)
                    )
                } else {
                    OutlinedTextField(
                        value = xServer, onValueChange = { xServer = it },
                        label = { Text("Sunucu adresi (ör. http://sunucu:8080)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next)
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = xUser, onValueChange = { xUser = it },
                        label = { Text("Kullanıcı adı") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next)
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = xPass, onValueChange = { xPass = it },
                        label = { Text("Şifre") }, singleLine = true,
                        visualTransformation = if (showPass) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility, "Şifreyi göster")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Çıktı biçimi", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = xOut == "ts", onClick = { xOut = "ts" }, label = { Text("ts") })
                        FilterChip(selected = xOut == "m3u8", onClick = { xOut = "m3u8" }, label = { Text("m3u8") })
                    }
                    Text(
                        "Sağlayıcınızın verdiği sunucu, kullanıcı adı ve şifreyi girin; M3U ve EPG adresleri otomatik oluşturulur. " +
                            "Kanallar açılmazsa çıktı biçimini değiştirmeyi deneyin.",
                        Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
                TextButton(onClick = { onSave(build(), false) }, enabled = canSave) { Text("Kaydet") }
                Button(onClick = { onSave(build(), true) }, enabled = canSave) { Text("Kaydet ve aç") }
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
