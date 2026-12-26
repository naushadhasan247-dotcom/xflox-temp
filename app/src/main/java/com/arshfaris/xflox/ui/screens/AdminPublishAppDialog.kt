package com.arshfaris.xflox.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arshfaris.xflox.model.MyAppListing
import com.arshfaris.xflox.model.tr
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurfaceElevated
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonDanger
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.viewmodel.XfloxViewModel
import kotlinx.coroutines.launch

@Composable
fun AdminPublishAppDialog(
    viewModel: XfloxViewModel,
    onDismiss: () -> Unit
) {
    if (!viewModel.isStrictStoreAdmin()) {
        onDismiss()
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var version by remember { mutableStateOf("1.0.0") }
    var fileSize by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("App") }
    var packageName by remember { mutableStateOf("") }
    var iconUrl by remember { mutableStateOf("") }
    var apkUrl by remember { mutableStateOf("") }
    var downloadUrl by remember { mutableStateOf("") }
    var isUploadingIcon by remember { mutableStateOf(false) }
    var isUploadingApk by remember { mutableStateOf(false) }
    var isPublishing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun queryFileSizeLabel(uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val bytes = c.getLong(0)
                    if (bytes > 0L) String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0)) else ""
                } else ""
            }.orEmpty()
        }.getOrDefault("")
    }

    val iconPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isUploadingIcon = true
            errorMessage = null
            val res = viewModel.uploadStoreAssetToSupabase(
                uri = uri,
                folder = "icons",
                mimeType = "image/png",
                extension = "png"
            )
            res.onSuccess { url ->
                iconUrl = url
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Icon upload failed"
            }
            isUploadingIcon = false
        }
    }

    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isUploadingApk = true
            errorMessage = null
            val detectedSize = queryFileSizeLabel(uri)
            if (detectedSize.isNotBlank() && fileSize.isBlank()) {
                fileSize = detectedSize
            }
            val res = viewModel.uploadStoreAssetToSupabase(
                uri = uri,
                folder = "apks",
                mimeType = "application/vnd.android.package-archive",
                extension = "apk"
            )
            res.onSuccess { url ->
                apkUrl = url
                if (downloadUrl.isBlank()) downloadUrl = url
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "APK upload failed"
            }
            isUploadingApk = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isPublishing) onDismiss() },
        containerColor = GlassSurfaceElevated,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = NeonCyan)
                Text(
                    text = tr("Publish App"),
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Admin-only Mini Store publisher • Uploads directly to Supabase store_assets",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonMint
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("App Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("store_publish_name_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = version,
                        onValueChange = { version = it },
                        label = { Text("Version") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = fileSize,
                        onValueChange = { fileSize = it },
                        label = { Text("Size (e.g. 24 MB)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            iconPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isUploadingIcon && !isPublishing,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("store_upload_icon_button")
                    ) {
                        if (isUploadingIcon) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NeonCyan)
                        } else {
                            Icon(Icons.Rounded.Image, contentDescription = "Upload Icon", tint = NeonCyan, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Icon", color = NeonCyan, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { apkPickerLauncher.launch(arrayOf("*/*")) },
                        enabled = !isUploadingApk && !isPublishing,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NeonMagenta.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("store_upload_apk_button")
                    ) {
                        if (isUploadingApk) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NeonMagenta)
                        } else {
                            Icon(Icons.Rounded.Android, contentDescription = "Upload APK", tint = NeonMagenta, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(".apk", color = NeonMagenta, maxLines = 1)
                    }
                }
                OutlinedTextField(
                    value = iconUrl,
                    onValueChange = { iconUrl = it },
                    label = { Text("Icon URL (or uploaded)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = apkUrl,
                    onValueChange = { apkUrl = it },
                    label = { Text("APK URL * (or uploaded)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("store_publish_apk_url_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = downloadUrl,
                    onValueChange = { downloadUrl = it },
                    label = { Text("Download URL (optional mirror)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = packageName,
                        onValueChange = { packageName = it },
                        label = { Text("Package Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonDanger
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isPublishing,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(tr("Cancel"), color = TextSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val cleanApk = apkUrl.trim().ifBlank { downloadUrl.trim() }
                    val cleanDl = downloadUrl.trim().ifBlank { cleanApk }
                    if (cleanName.isBlank()) {
                        errorMessage = "App name is required"
                        return@Button
                    }
                    if (cleanApk.isBlank()) {
                        errorMessage = "Upload an .apk or paste a direct APK / download URL"
                        return@Button
                    }
                    isPublishing = true
                    errorMessage = null
                    val listing = MyAppListing(
                        id = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_'),
                        name = cleanName,
                        tagline = description.trim().take(60),
                        description = description.trim(),
                        versionName = version.trim().ifBlank { "1.0.0" },
                        fileSizeLabel = fileSize.trim(),
                        category = category.trim().ifBlank { "App" },
                        ratingLabel = "5.0",
                        iconUrl = iconUrl.trim(),
                        apkUrl = cleanApk,
                        packageName = packageName.trim(),
                        updatedAt = System.currentTimeMillis()
                    )
                    viewModel.publishMyApp(listing, downloadUrl = cleanDl) { res ->
                        isPublishing = false
                        res.onSuccess { onDismiss() }
                            .onFailure { err -> errorMessage = err.localizedMessage ?: "Publish failed" }
                    }
                },
                enabled = !isPublishing && !isUploadingApk && !isUploadingIcon,
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("store_publish_confirm_button")
            ) {
                if (isPublishing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.Black
                    )
                } else {
                    Text(tr("Publish App"), color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    )
}
