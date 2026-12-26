package com.arshfaris.xflox.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyListItems
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.arshfaris.xflox.ads.AdManager
import com.arshfaris.xflox.data.MusicAttachment
import com.arshfaris.xflox.data.OnlineMusicService
import com.arshfaris.xflox.data.findActivity
import com.arshfaris.xflox.model.CameraFilterPreset
import com.arshfaris.xflox.model.StoryItem
import com.arshfaris.xflox.model.UserProfile
import com.arshfaris.xflox.model.UsernameQuotaManager
import com.arshfaris.xflox.model.bakeColorFilterToJpeg
import com.arshfaris.xflox.ui.components.AnimatedMusicSticker
import com.arshfaris.xflox.ui.components.FilteredVideoPlayerView
import com.arshfaris.xflox.ui.components.GlassCard
import com.arshfaris.xflox.ui.components.HeartUserAvatar
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.components.MusicPickerDialog
import com.arshfaris.xflox.ui.components.NeonHeartStoryFrame
import com.arshfaris.xflox.ui.components.UserAvatar
import com.arshfaris.xflox.ui.theme.CosmicBgTop
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurface
import com.arshfaris.xflox.ui.theme.GlassSurfaceElevated
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonDanger
import com.arshfaris.xflox.ui.theme.NeonGold
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.NeonViolet
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.theme.XfloxPrimaryButtonGradient
import com.arshfaris.xflox.ui.viewmodel.UsernameCheckStatus
import com.arshfaris.xflox.ui.viewmodel.XfloxViewModel
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun StoryStripRow(
    currentUser: UserProfile,
    stories: List<StoryItem>,
    onCreateStory: () -> Unit,
    onOpenStory: (StoryItem) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
        item(key = "your_story_add") {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onCreateStory)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("your_story_add_button"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier.size(width = 66.dp, height = 62.dp),
                    contentAlignment = Alignment.Center
                ) {
                    NeonHeartStoryFrame(
                        ringColors = listOf(NeonCyan, NeonMagenta, NeonOrange),
                        widthDp = 64.dp,
                        heightDp = 59.dp
                    ) {
                        HeartUserAvatar(
                            photoUrl = currentUser.photoUrl,
                            displayName = currentUser.displayName.ifBlank { "You" }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            .background(NeonMagenta)
                            .border(1.5.dp, CosmicBgTop, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add 24h Story",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = "Your Story (+)",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        items(stories, key = { it.id }) { story ->
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onOpenStory(story) }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("story_item_${story.id}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NeonHeartStoryFrame(
                    ringColors = if (story.audience == "CLOSE_FRIENDS") {
                        listOf(Color(0xFF10B981), NeonMint, NeonCyan)
                    } else {
                        listOf(NeonOrange, NeonMagenta, NeonViolet)
                    },
                    widthDp = 64.dp,
                    heightDp = 59.dp
                ) {
                    HeartUserAvatar(
                        photoUrl = story.authorPhotoUrl,
                        displayName = story.authorName.ifBlank { story.authorHandle }
                    )
                }
                Text(
                    text = story.authorName.ifBlank { story.authorHandle.ifBlank { "Story" } },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun EditProfileDialog(
    viewModel: XfloxViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val profile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val usernameStatus by viewModel.usernameCheckStatus.collectAsStateWithLifecycle()
    val selectedAdNetwork by viewModel.selectedAdNetwork.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var username by remember(profile.handle) {
        mutableStateOf(profile.handle.removePrefix("@"))
    }
    var bio by remember(profile.bio) { mutableStateOf(profile.bio) }
    var pickedAvatarUri by remember { mutableStateOf<Uri?>(null) }
    var adRewardStatus by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedAvatarUri = uri
            saveError = null
        }
    }

    LaunchedEffect(Unit) {
        viewModel.resetUsernameCheck()
    }

    val quota = remember(profile) { UsernameQuotaManager.computeQuota(profile) }
    val oldHandleClean = profile.handle.trim().removePrefix("@").lowercase()
    val newHandleClean = username.trim().removePrefix("@").lowercase()
    val isUsernameChanged = oldHandleClean.isNotBlank() && newHandleClean != oldHandleClean
    val quotaBlocked = isUsernameChanged && !quota.canChangeUsername

    val canSave = !isSaving &&
        !isBusy &&
        !quotaBlocked &&
        displayName.isNotBlank() &&
        newHandleClean.length >= 3 &&
        usernameStatus !is UsernameCheckStatus.Taken &&
        usernameStatus !is UsernameCheckStatus.Invalid &&
        usernameStatus !is UsernameCheckStatus.Checking

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            shape = RoundedCornerShape(26.dp),
            color = Color(0xF0080C18),
            border = BorderStroke(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(
                        NeonCyan.copy(alpha = 0.72f),
                        Color(0xFF8B5CF6).copy(alpha = 0.55f),
                        NeonMagenta.copy(alpha = 0.72f)
                    )
                )
            )
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Edit Profile",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (pickedAvatarUri != null) {
                        AsyncImage(
                            model = pickedAvatarUri,
                            contentDescription = "New avatar preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .border(
                                    width = 2.dp,
                                    brush = Brush.linearGradient(
                                        listOf(Color(0xFFFF6B00), Color(0xFFFF007F), Color(0xFF00F5FF))
                                    ),
                                    shape = CircleShape
                                )
                        )
                    } else {
                        UserAvatar(
                            photoUrl = profile.photoUrl,
                            displayName = displayName.ifBlank { profile.displayName },
                            size = 62.dp
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("pick_profile_photo_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = NeonCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Change Photo", color = NeonCyan)
                    }
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_display_name_input"),
                    colors = dialogFieldColors()
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = { raw ->
                        val cleaned = raw.lowercase().replace(" ", "")
                        username = cleaned
                        viewModel.checkUsernameAvailability(cleaned)
                    },
                    label = { Text("Username") },
                    supportingText = {
                        Text(
                            text = "Letters, numbers, underscores (_) and periods (.)",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_username_input"),
                    colors = dialogFieldColors()
                )

                when (val status = usernameStatus) {
                    UsernameCheckStatus.Checking -> {
                        Text(
                            text = "Checking username availability...",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan
                        )
                    }
                    UsernameCheckStatus.Available -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NeonMint, modifier = Modifier.size(16.dp))
                            Text(
                                text = "$username is available",
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonMint
                            )
                        }
                    }
                    UsernameCheckStatus.Taken -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = NeonDanger, modifier = Modifier.size(16.dp))
                            Text(
                                text = "$username is already taken",
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonDanger
                            )
                        }
                    }
                    is UsernameCheckStatus.Invalid -> {
                        Text(
                            text = status.reason,
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonOrange
                        )
                    }
                    UsernameCheckStatus.Idle -> Unit
                }

                // Monthly Username Change Quota (3 free / month + Rewarded Ad unlock)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (quota.canChangeUsername) Color.White.copy(alpha = 0.05f)
                    else NeonGold.copy(alpha = 0.14f),
                    border = BorderStroke(
                        1.dp,
                        if (quota.canChangeUsername) GlassBorderLight else NeonGold.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("username_quota_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val creditSuffix = if (quota.extraCredits > 0) {
                            " + ${quota.extraCredits} ad credit${if (quota.extraCredits > 1) "s" else ""}"
                        } else ""
                        Text(
                            text = "Monthly username limit: ${quota.freeRemaining}/3 free left$creditSuffix",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (quota.canChangeUsername) NeonCyan else NeonGold
                        )

                        if (!quota.canChangeUsername) {
                            Text(
                                text = "Free monthly limit (3/3) used. Watch an ad to unlock +1 username change.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Button(
                                onClick = {
                                    if (activity == null) {
                                        adRewardStatus = "Unable to open ad from this context"
                                    } else {
                                        AdManager.showRewarded(
                                            activity = activity,
                                            network = selectedAdNetwork,
                                            onReward = {
                                                adRewardStatus = "+1 username change unlocked!"
                                                viewModel.grantExtraUsernameCredit()
                                            },
                                            onStatus = { status ->
                                                adRewardStatus = status
                                            }
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("watch_ad_unlock_username_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(XfloxPrimaryButtonGradient, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OndemandVideo,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Watch Ad (+1 Change)",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (!adRewardStatus.isNullOrBlank()) {
                                Text(
                                    text = adRewardStatus.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Bio") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_bio_input"),
                    colors = dialogFieldColors()
                )
                    }

                    if (!saveError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NeonDanger.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, NeonDanger.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = "Save error",
                                    tint = NeonDanger,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = saveError.orEmpty(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NeonDanger,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            enabled = !isSaving,
                            onClick = onDismiss
                        ) {
                            Text("Cancel", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        TextButton(
                            enabled = canSave,
                            onClick = {
                                saveError = null
                                isSaving = true
                                viewModel.saveFullProfile(
                                    displayName = displayName,
                                    rawUsername = username,
                                    bio = bio,
                                    newAvatarUri = pickedAvatarUri,
                                    onComplete = {
                                        isSaving = false
                                        onDismiss()
                                    },
                                    onError = { errMsg ->
                                        isSaving = false
                                        saveError = errMsg
                                    },
                                    onFinally = {
                                        isSaving = false
                                    }
                                )
                            },
                            modifier = Modifier.testTag("save_profile_button")
                        ) {
                            Text(
                                text = if (isSaving) "Saving..." else "Save",
                                color = if (canSave) NeonMint else TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    val alertErr = saveError
    if (alertErr != null) {
        AlertDialog(
            onDismissRequest = { saveError = null },
            containerColor = GlassSurfaceElevated,
            title = {
                Text("Could Not Save Profile", color = NeonDanger, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(alertErr, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
            },
            confirmButton = {
                TextButton(onClick = { saveError = null }) {
                    Text("OK", color = NeonCyan)
                }
            }
        )
    }
}

@Composable
fun StoryCreatorDialog(
    viewModel: XfloxViewModel,
    onDismiss: () -> Unit,
    onOpenArCamera: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var mediaUri by remember { mutableStateOf<Uri?>(null) }
    var isVideo by remember { mutableStateOf(false) }
    var publishAsReel by remember { mutableStateOf(false) }
    var caption by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(CameraFilterPreset.ORIGINAL) }
    var storyAudience by remember { mutableStateOf("PUBLIC") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var selectedMusic by remember { mutableStateOf<MusicAttachment?>(null) }
    var showMusicPicker by remember { mutableStateOf(false) }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            isVideo = mime.startsWith("video/")
            mediaUri = uri
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (ok && uri != null) {
            isVideo = false
            mediaUri = uri
        }
    }

    fun launchCameraCapture(ctx: Context) {
        val file = File(ctx.cacheDir, "story_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture(context)
        } else {
            viewModel.postStatusMessage("Camera permission required to take story photo")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text("New Story", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            galleryPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("story_gallery_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = NeonCyan)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gallery", color = NeonCyan)
                    }

                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                launchCameraCapture(context)
                            } else {
                                cameraPermLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("story_camera_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NeonMagenta.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = NeonMagenta)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Camera", color = NeonMagenta)
                    }
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenArCamera()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("story_open_ar_camera_studio"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(NeonCyan, NeonMagenta)))
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = NeonCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open In-App AR Camera Studio", color = Color.White, fontWeight = FontWeight.SemiBold)
                }

                val selected = mediaUri
                if (selected != null) {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                        if (isVideo) {
                            val previewPlayer = remember(selected) {
                                com.arshfaris.xflox.media.DevicePerformanceOptimizer.buildExoPlayer(context).apply {
                                    repeatMode = Player.REPEAT_MODE_ONE
                                    setMediaItem(MediaItem.fromUri(selected))
                                    volume = 0f
                                    prepare()
                                    playWhenReady = true
                                }
                            }
                            DisposableEffect(previewPlayer) {
                                onDispose { previewPlayer.release() }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                            ) {
                                FilteredVideoPlayerView(
                                    exoPlayer = previewPlayer,
                                    filter = selectedFilter,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (selectedFilter.overlayAlpha > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(selectedFilter.overlayTint.copy(alpha = selectedFilter.overlayAlpha))
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                            ) {
                                AsyncImage(
                                    model = selected,
                                    contentDescription = "Selected story preview",
                                    contentScale = ContentScale.Crop,
                                    colorFilter = selectedFilter.toComposeColorFilter(),
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (selectedFilter.overlayAlpha > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(selectedFilter.overlayTint.copy(alpha = selectedFilter.overlayAlpha))
                                    )
                                }
                            }
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(CameraFilterPreset.entries, key = { it.name }) { preset ->
                            FilterChip(
                                selected = selectedFilter == preset,
                                onClick = { selectedFilter = preset },
                                label = { Text(preset.displayName, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = GlassSurface,
                                    selectedContainerColor = preset.glowAccent.copy(alpha = 0.25f),
                                    labelColor = TextSecondary,
                                    selectedLabelColor = preset.glowAccent
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                if (isVideo) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !publishAsReel,
                            onClick = { publishAsReel = false },
                            label = { Text("24h Story") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = GlassSurface,
                                selectedContainerColor = NeonCyan.copy(alpha = 0.22f),
                                labelColor = TextSecondary,
                                selectedLabelColor = NeonCyan
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("creator_dest_story")
                        )
                        FilterChip(
                            selected = publishAsReel,
                            onClick = { publishAsReel = true },
                            label = { Text("Reel") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = GlassSurface,
                                selectedContainerColor = NeonMagenta.copy(alpha = 0.24f),
                                labelColor = TextSecondary,
                                selectedLabelColor = NeonMagenta
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("creator_dest_reel")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isPublic = storyAudience != "CLOSE_FRIENDS"
                    FilterChip(
                        selected = isPublic,
                        onClick = { storyAudience = "PUBLIC" },
                        leadingIcon = {
                            Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Everyone") },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = GlassSurface,
                            selectedContainerColor = NeonCyan.copy(alpha = 0.22f),
                            labelColor = TextSecondary,
                            selectedLabelColor = NeonCyan
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("story_dialog_audience_everyone")
                    )
                    val closeColor = Color(0xFF10B981)
                    FilterChip(
                        selected = !isPublic,
                        onClick = { storyAudience = "CLOSE_FRIENDS" },
                        leadingIcon = {
                            Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Close Friends") },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = GlassSurface,
                            selectedContainerColor = closeColor.copy(alpha = 0.24f),
                            labelColor = TextSecondary,
                            selectedLabelColor = closeColor
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("story_dialog_audience_close_friends")
                    )
                }

                // Add Music (Device Gallery or Online Search)
                Surface(
                    onClick = { showMusicPicker = true },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selectedMusic != null) NeonMagenta.copy(alpha = 0.18f) else GlassSurface,
                    border = BorderStroke(
                        1.dp,
                        if (selectedMusic != null) NeonCyan else GlassBorderLight
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("story_dialog_add_music_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = "Add Music",
                            tint = if (selectedMusic != null) NeonCyan else NeonMagenta,
                            modifier = Modifier.size(18.dp)
                        )
                        val musicSummary = selectedMusic?.let {
                            "${it.title} • ${it.artist} (${it.clipDurationMs / 1000L}s)"
                        }
                        Text(
                            text = musicSummary ?: "Add Music (Online / Device)",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (musicSummary != null) Color.White else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (selectedMusic != null) {
                            IconButton(
                                onClick = { selectedMusic = null },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove music", tint = TextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Story Caption (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = dialogFieldColors()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = mediaUri != null && !isBusy,
                onClick = {
                    val target = mediaUri ?: return@Button
                    scope.launch {
                        val bakedPhoto = !isVideo && selectedFilter != CameraFilterPreset.ORIGINAL
                        val finalUri = if (bakedPhoto) {
                            bakeColorFilterToJpeg(context, target, selectedFilter)
                        } else {
                            target
                        }
                        val publishFilter = if (bakedPhoto) {
                            "${CameraFilterPreset.BAKED_PREFIX}${selectedFilter.displayName}"
                        } else {
                            selectedFilter.displayName
                        }
                        if (publishAsReel && isVideo) {
                            viewModel.uploadAndPublishReel(
                                videoUri = finalUri,
                                caption = caption,
                                filterName = publishFilter,
                                music = selectedMusic,
                                onComplete = onDismiss
                            )
                        } else {
                            viewModel.publishStory(
                                mediaUri = finalUri,
                                isVideo = isVideo,
                                caption = caption,
                                filterName = publishFilter,
                                audience = storyAudience,
                                music = selectedMusic,
                                onComplete = onDismiss
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("publish_story_button")
            ) {
                Box(
                    modifier = Modifier
                        .background(XfloxPrimaryButtonGradient, RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text(
                            text = if (publishAsReel && isVideo) "Publish Reel" else "Publish Story",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )

    if (showMusicPicker) {
        MusicPickerDialog(
            currentMusic = selectedMusic,
            onSelectMusic = { selectedMusic = it },
            onDismiss = { showMusicPicker = false }
        )
    }
}

@Composable
fun StoryViewerDialog(
    story: StoryItem,
    currentUserId: String = "",
    allUsers: List<UserProfile> = emptyList(),
    onViewed: (StoryItem) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showViewersSheet by remember(story.id) { mutableStateOf(false) }

    LaunchedEffect(story.id) {
        onViewed(story)
    }

    val isAuthor = currentUserId.isNotBlank() && story.authorUid == currentUserId
    val viewerProfiles = remember(story.viewers, allUsers) {
        val byUid = allUsers.associateBy { it.uid }
        story.viewers.entries
            .sortedByDescending { it.value }
            .map { (uid, ts) -> byUid[uid] to Pair(uid, ts) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            val hasMusic = story.musicUrl.isNotBlank()
            if (hasMusic) {
                val musicPlayer = remember(story.musicUrl, story.musicStartMs, story.musicDurationMs) {
                    com.arshfaris.xflox.media.DevicePerformanceOptimizer.buildExoPlayer(context).apply {
                        repeatMode = Player.REPEAT_MODE_ONE
                        setMediaItem(
                            OnlineMusicService.buildClippedMediaItem(
                                url = story.musicUrl,
                                startMs = story.musicStartMs,
                                clipDurationMs = story.musicDurationMs
                            )
                        )
                        prepare()
                        playWhenReady = true
                    }
                }
                DisposableEffect(musicPlayer) {
                    onDispose {
                        runCatching { musicPlayer.stop() }
                        runCatching { musicPlayer.release() }
                    }
                }
            }

            val storyFilter = CameraFilterPreset.fromName(story.filterName)
            if (story.isVideo) {
                val player = remember(story.mediaUrl) {
                    com.arshfaris.xflox.media.DevicePerformanceOptimizer.buildExoPlayer(context).apply {
                        repeatMode = Player.REPEAT_MODE_ONE
                        setMediaItem(MediaItem.fromUri(story.mediaUrl))
                        volume = if (hasMusic) 0.22f else 1f
                        prepare()
                        playWhenReady = true
                    }
                }
                DisposableEffect(player) {
                    onDispose { player.release() }
                }
                FilteredVideoPlayerView(
                    exoPlayer = player,
                    filter = storyFilter,
                    modifier = Modifier.fillMaxSize()
                )
                if (storyFilter.overlayAlpha > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(storyFilter.overlayTint.copy(alpha = storyFilter.overlayAlpha))
                    )
                }
            } else {
                AsyncImage(
                    model = story.mediaUrl,
                    contentDescription = "Story by ${story.authorName}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    UserAvatar(
                        photoUrl = story.authorPhotoUrl,
                        displayName = story.authorName.ifBlank { story.authorHandle },
                        size = 40.dp
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = story.authorName.ifBlank { story.authorHandle },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            if (story.audience == "CLOSE_FRIENDS") {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(0xFF10B981))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Close Friends",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (story.audience == "CLOSE_FRIENDS") "Close Friends • 24h" else "Live 24h Story",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (story.audience == "CLOSE_FRIENDS") Color(0xFF10B981) else NeonCyan
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Story", tint = Color.White)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .safeDrawingPadding()
                    .padding(20.dp)
                    .align(Alignment.BottomCenter),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasMusic) {
                    AnimatedMusicSticker(
                        title = story.musicTitle.ifBlank { "Story Soundtrack" },
                        artist = story.musicArtist,
                        artworkUrl = story.musicArtworkUrl,
                        isPlaying = true
                    )
                }

                if (story.caption.isNotBlank()) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = story.caption,
                            color = TextPrimary,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                if (isAuthor) {
                    Surface(
                        onClick = { showViewersSheet = true },
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("story_viewers_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = "Story viewers",
                                tint = NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${story.viewers.size} viewer${if (story.viewers.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }

    if (showViewersSheet) {
        AlertDialog(
            onDismissRequest = { showViewersSheet = false },
            containerColor = GlassSurfaceElevated,
            title = {
                Text(
                    text = "Story Viewers (${viewerProfiles.size})",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (viewerProfiles.isEmpty()) {
                    Text(
                        text = "No views yet. Once someone views your story, they'll appear here.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        lazyListItems(viewerProfiles, key = { it.second.first }) { (profile, pair) ->
                            val (uid, _) = pair
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                UserAvatar(
                                    photoUrl = profile?.photoUrl.orEmpty(),
                                    displayName = profile?.displayName ?: uid.take(8),
                                    size = 38.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile?.displayName?.ifBlank { profile.handle } ?: uid.take(10),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = profile?.handle?.ifBlank { profile.shortCode } ?: "Xflox user",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showViewersSheet = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close", color = NeonCyan)
                }
            }
        )
    }
}

@Composable
internal fun dialogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NeonMagenta,
    unfocusedBorderColor = GlassBorderLight,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)
