package com.example.notificationworkbench.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.notificationworkbench.MainActivity
import com.example.notificationworkbench.data.presets.Preset
import com.example.notificationworkbench.data.presets.DraftJson
import com.example.notificationworkbench.data.presets.PresetRepository
import com.example.notificationworkbench.domain.model.ActionDraft
import com.example.notificationworkbench.domain.model.ActionKind
import com.example.notificationworkbench.domain.model.ChannelSound
import com.example.notificationworkbench.domain.model.ConversationMessageDraft
import com.example.notificationworkbench.domain.model.ConversationParticipantDraft
import com.example.notificationworkbench.domain.model.CustomLayoutDraft
import com.example.notificationworkbench.domain.model.NotificationDraft
import com.example.notificationworkbench.domain.model.NotificationStyle
import com.example.notificationworkbench.domain.model.NotificationVisibility
import com.example.notificationworkbench.domain.model.SELF_SENDER_ID
import com.example.notificationworkbench.domain.validation.DraftValidator
import com.example.notificationworkbench.platform.notifications.ChannelManager
import com.example.notificationworkbench.platform.notifications.ChannelState
import com.example.notificationworkbench.platform.notifications.NotificationPoster
import com.example.notificationworkbench.platform.notifications.PostResult
import com.example.notificationworkbench.receiver.NotificationActionReceiver
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Page(val label: String) { COMPOSE("Compose"), PRESETS("Presets"), CHANNELS("Channels"), POSTED("Posted"), CAPABILITIES("Capabilities") }
private data class PostedRecord(val tag: String, val id: Int, val channelId: String, val style: String, val time: Long)

@Composable
fun WorkbenchApp(activity: MainActivity) {
    val context = LocalContext.current
    val repository = remember { PresetRepository(context) }
    val draftSaver = remember {
        Saver<NotificationDraft, String>(
            save = { draft -> DraftJson.encode(draft) },
            restore = { json -> DraftJson.decode(json) },
        )
    }
    var draft by rememberSaveable(stateSaver = draftSaver) { mutableStateOf(NotificationDraft()) }
    var page by remember { mutableStateOf(Page.COMPOSE) }
    var presets by remember { mutableStateOf(emptyList<Preset>()) }
    var presetName by remember { mutableStateOf("My notification") }
    var selectedPreset by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var diagnostics by remember { mutableStateOf<PostResult?>(null) }
    var posted by remember { mutableStateOf(emptyList<PostedRecord>()) }
    var channels by remember { mutableStateOf(emptyList<ChannelState>()) }
    var permissionSummary by remember { mutableStateOf(permissionSummary(context)) }
    var lastAction by remember { mutableStateOf("") }
    var lastDelete by remember { mutableStateOf("") }
    var resetChannelId by remember { mutableStateOf<String?>(null) }
    var imageTarget by remember { mutableStateOf("picture") }
    var exportPayload by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }
    var isPosting by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val validation = DraftValidator.validate(draft)

    fun refreshPermission() { permissionSummary = permissionSummary(context) }
    fun refreshChannels() {
        try { channels = ChannelManager.list(context) }
        catch (e: Exception) { status = "Could not read channels: ${e.message ?: e.javaClass.simpleName}" }
    }
    SideEffect {
        activity.refreshOnResume = {
            refreshPermission()
            refreshChannels()
            lastAction = context.getSharedPreferences("workbench", Context.MODE_PRIVATE)
                .getString(NotificationActionReceiver.KEY_LAST_ACTION, "").orEmpty()
            lastDelete = context.getSharedPreferences("workbench", Context.MODE_PRIVATE)
                .getString("last_delete_result", "").orEmpty()
        }
    }
    DisposableEffect(activity) { onDispose { activity.refreshOnResume = null } }

    LaunchedEffect(Unit) {
        try { presets = repository.all() }
        catch (e: Exception) { status = e.message ?: "Saved presets could not be loaded." }
        refreshChannels()
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refreshPermission()
        status = if (granted) "Notification permission granted. Tap Post notification again to post this draft." else
            "Notification permission was denied. No notification was posted. You can enable it in Android Settings."
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val permissionNote = persistReadPermission(context, uri)
            val value = uri.toString()
            draft = when (imageTarget) {
                "picture" -> draft.copy(pictureUri = value)
                "custom" -> draft.copy(custom = draft.custom.copy(imageUri = value))
                "self" -> draft.copy(selfAvatarUri = value)
                else -> if (imageTarget.startsWith("participant:")) {
                    val participantId = imageTarget.removePrefix("participant:")
                    draft.copy(participants = draft.participants.map { participant ->
                        if (participant.id == participantId) participant.copy(avatarUri = value) else participant
                    })
                } else draft
            }
            status = permissionNote ?: "Image URI selected for ${imageTarget} image."
        }
    }
    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val permissionNote = persistReadPermission(context, uri)
            draft = draft.copy(channel = draft.channel.copy(sound = ChannelSound.CUSTOM, soundUri = uri.toString()))
            status = listOfNotNull(permissionNote, "Custom channel sound selected. Existing channels retain their current sound until reset or a new channel ID is used.").joinToString(" ")
        }
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val imported = try {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IOException("The selected document could not be opened.")
            } catch (e: Exception) {
                status = "Import failed: ${e.message ?: e.javaClass.simpleName}"
                null
            }
            if (imported != null) try {
                val rows = repository.decodeImport(imported)
                val errors = rows.flatMap { row -> DraftValidator.validate(row.draft).errors.map { "${row.name}: ${it.key} — ${it.value}" } }
                if (errors.isNotEmpty()) status = "Import validation failed:\n${errors.joinToString("\n")}"
                else {
                    repository.importPresets(rows)
                    presets = repository.all()
                    draft = rows.first().draft
                    presetName = rows.first().name
                    selectedPreset = rows.first().name
                    status = "Imported ${rows.size} preset${if (rows.size == 1) "" else "s"} from JSON."
                }
            } catch (e: Exception) { status = "Import failed: ${e.message ?: e.javaClass.simpleName}" }
        }
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) try {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(exportPayload) }
                ?: throw IOException("The selected destination could not be opened.")
            status = "JSON export completed."
        } catch (e: Exception) { status = "Export failed: ${e.message ?: e.javaClass.simpleName}" }
    }

    fun postCurrent() {
        if (!validation.isValid) {
            status = "Fix the validation errors shown in the composer before posting."
            page = Page.COMPOSE
            return
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            status = "Android requires notification permission before posting."
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        if (isPosting) return
        val postingDraft = draft
        isPosting = true
        status = "Preparing notification…"
        coroutineScope.launch {
            val result = withContext(Dispatchers.IO) { NotificationPoster.post(context, postingDraft) }
            isPosting = false
            diagnostics = result
            status = result.message
            if (result.success) {
                val id = postingDraft.id.toInt()
                posted = posted.filterNot { it.id == id && it.tag == postingDraft.tag } +
                    PostedRecord(postingDraft.tag, id, postingDraft.channel.id, postingDraft.style.name, System.currentTimeMillis())
                refreshChannels()
                page = Page.POSTED
            }
        }
    }
    fun loadComposition(name: String) {
        val preset = presets.firstOrNull { it.name == name }
        if (preset == null) {
            status = "Choose a saved composition to load."
            return
        }
        draft = preset.draft
        presetName = preset.name
        selectedPreset = preset.name
        status = "Loaded '${preset.name}'. Edit it in Compose, then post when ready."
    }
    fun saveComposition() {
        val name = presetName.trim()
        if (name.isBlank()) {
            status = "Enter a name for this composition."
            return
        }
        if (!validation.isValid) {
            status = "Fix the composer validation errors before saving this composition."
            page = Page.COMPOSE
            return
        }
        try {
            repository.save(name, draft)
            presets = repository.all()
            presetName = name
            selectedPreset = name
            status = "Saved '$name' on this device. Saving under an existing name updates that composition."
        } catch (e: Exception) {
            status = "Composition save failed: ${e.message ?: e.javaClass.simpleName}"
        }
    }
    fun exportCurrent() {
        exportPayload = repository.exportOne(Preset(presetName.ifBlank { "Notification draft" }, draft))
        exportPicker.launch("notification-workbench-${draft.id}.json")
    }
    fun exportAll() {
        exportPayload = repository.exportAll()
        exportPicker.launch("notification-workbench-presets.json")
    }
    fun openAppNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= 26) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        context.startActivity(intent)
    }

    if (resetChannelId != null) AlertDialog(
        onDismissRequest = { resetChannelId = null },
        title = { Text("Delete and recreate channel?") },
        text = { Text("Deleting '${resetChannelId}' discards Android's user-modified settings and channel history for that channel. The channel will be recreated with the current draft the next time you post.") },
        confirmButton = { TextButton(onClick = {
            val id = resetChannelId.orEmpty()
            try {
                ChannelManager.reset(context, id)
                status = "Channel '$id' deleted. Post again to recreate it from the current channel draft."
                refreshChannels()
            } catch (e: Exception) { status = "Channel reset failed: ${e.message ?: e.javaClass.simpleName}" }
            resetChannelId = null
        }) { Text("Delete channel") } },
        dismissButton = { TextButton(onClick = { resetChannelId = null }) { Text("Keep channel") } },
    )

    Scaffold(
        topBar = {
            Column(Modifier.fillMaxWidth().statusBarsPadding().background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Messages", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Native Android notification laboratory · API ${Build.VERSION.SDK_INT}+", style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Page.entries.forEach { item ->
                        TextButton(onClick = { page = item }) {
                            Text(if (page == item) "● ${item.label}" else item.label, fontWeight = if (page == item) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (page == Page.COMPOSE) Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Button(onClick = ::postCurrent, enabled = !isPosting, modifier = Modifier.fillMaxWidth()) { Text(if (isPosting) "Posting…" else "Post notification") }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val id = draft.id.toIntOrNull()
                        if (id == null) status = "Enter a valid notification ID before updating."
                        else postCurrent()
                    }, modifier = Modifier.weight(1f)) { Text("Update same ID") }
                    OutlinedButton(onClick = {
                        val id = draft.id.toIntOrNull()
                        if (id == null) status = "Enter a valid notification ID before cancelling."
                        else {
                            NotificationPoster.cancel(context, draft.tag, id)
                            posted = posted.filterNot { it.id == id && it.tag == draft.tag }
                            status = "Cancelled ${draft.tag.ifBlank { "(no tag)" }} / $id."
                        }
                    }, modifier = Modifier.weight(1f)) { Text("Cancel this ID") }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (status.isNotBlank()) InfoCard("Workbench status", status)
            when (page) {
                Page.COMPOSE -> ComposerPage(
                    draft = draft, onDraft = { draft = it }, validationErrors = validation.errors,
                    showAdvanced = showAdvanced, onAdvanced = { showAdvanced = it },
                    presets = presets, presetName = presetName, selectedPreset = selectedPreset,
                    onPresetName = { presetName = it }, onLoadPreset = ::loadComposition,
                    onSavePreset = ::saveComposition,
                    onPickImage = { target -> imageTarget = target; imagePicker.launch(arrayOf("image/*")) },
                )
                Page.PRESETS -> PresetsPage(
                    presets = presets, name = presetName, selected = selectedPreset,
                    onName = { presetName = it }, onSelect = { preset -> draft = preset.draft; presetName = preset.name; selectedPreset = preset.name; status = "Loaded '${preset.name}'." },
                    onSave = ::saveComposition,
                    onUpdate = {
                        try {
                            val chosen = presets.firstOrNull { it.name == selectedPreset }
                            if (chosen == null) status = "Choose a saved preset to update."
                            else if (!validation.isValid) status = "Fix composer validation errors before saving this preset."
                            else {
                                repository.save(chosen.name, draft); presets = repository.all(); status = "Updated '${chosen.name}'."
                            }
                        } catch (e: Exception) { status = "Preset update failed: ${e.message ?: e.javaClass.simpleName}" }
                    },
                    onDuplicate = {
                        val base = presetName.ifBlank { "Notification" }
                        val copyName = "$base copy"
                        presetName = copyName
                        try {
                            repository.save(copyName, draft); presets = repository.all(); selectedPreset = copyName
                            status = "Created '$copyName'."
                        } catch (e: Exception) { status = "Preset duplicate failed: ${e.message ?: e.javaClass.simpleName}" }
                    },
                    onDelete = {
                        if (selectedPreset.isBlank()) status = "Select a saved preset to delete."
                        else try {
                            repository.delete(selectedPreset); presets = repository.all(); status = "Deleted '$selectedPreset'."; selectedPreset = ""
                        } catch (e: Exception) { status = "Preset delete failed: ${e.message ?: e.javaClass.simpleName}" }
                    },
                    onImport = { importPicker.launch(arrayOf("application/json", "text/json", "text/plain")) },
                    onExportCurrent = ::exportCurrent, onExportAll = ::exportAll,
                )
                Page.CHANNELS -> ChannelsPage(
                    draft = draft, onDraft = { draft = it }, channels = channels,
                    onRefresh = ::refreshChannels, onSettings = { openChannelSettings(context, it) },
                    onReset = { resetChannelId = it }, onPickSound = { soundPicker.launch(arrayOf("audio/*")) },
                )
                Page.POSTED -> PostedPage(
                    posted = posted, diagnostics = diagnostics, lastAction = lastAction, lastDelete = lastDelete,
                    onCancelOne = { record -> NotificationPoster.cancel(context, record.tag, record.id); posted = posted - record; status = "Cancelled ${record.tag.ifBlank { "(no tag)" }} / ${record.id}." },
                    onCancelAll = { NotificationPoster.cancelAll(context); posted = emptyList(); status = "Cancelled all notifications posted by this app." },
                    onEdit = { record ->
                        draft = draft.copy(id = record.id.toString(), tag = record.tag, channel = draft.channel.copy(id = record.channelId))
                        page = Page.COMPOSE
                    },
                )
                Page.CAPABILITIES -> CapabilitiesPage(
                    permissionSummary = permissionSummary,
                    notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled(),
                    channels = channels,
                    onSettings = ::openAppNotificationSettings,
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ComposerPage(
    draft: NotificationDraft,
    onDraft: (NotificationDraft) -> Unit,
    validationErrors: Map<String, String>,
    showAdvanced: Boolean,
    onAdvanced: (Boolean) -> Unit,
    presets: List<Preset>,
    presetName: String,
    selectedPreset: String,
    onPresetName: (String) -> Unit,
    onLoadPreset: (String) -> Unit,
    onSavePreset: () -> Unit,
    onPickImage: (String) -> Unit,
) {
    var participantToRemove by remember { mutableStateOf<ConversationParticipantDraft?>(null) }
    val color = DraftValidator.parseColor(draft.appearance.accentColor)
    participantToRemove?.let { participant ->
        AlertDialog(
            onDismissRequest = { participantToRemove = null },
            title = { Text("Remove conversation participant?") },
            text = { Text("Remove ${participant.name} and their messages from this composition?") },
            confirmButton = {
                TextButton(onClick = {
                    onDraft(draft.copy(
                        participants = draft.participants.filterNot { it.id == participant.id },
                        messages = draft.messages.filterNot { it.senderId == participant.id },
                    ))
                    participantToRemove = null
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { participantToRemove = null }) { Text("Keep") } },
        )
    }
    if (validationErrors.isNotEmpty()) InfoCard("Check these fields", validationErrors.entries.joinToString("\n") { "${it.key}: ${it.value}" })

    SectionCard("Reusable compositions") {
        Text("Save a named copy of this notification setup, including its ID. Loading fills the composer and does not post.", style = MaterialTheme.typography.bodySmall)
        if (presets.isEmpty()) {
            Text("No saved compositions yet. Give this one a name and save it below.", style = MaterialTheme.typography.bodySmall)
        } else {
            ChoiceField("Load saved composition", selectedPreset.ifBlank { "Choose a composition" }, presets.map { it.name }, onLoadPreset)
        }
        TextInput("Composition name", presetName, onPresetName, help = "Saving with an existing name updates that saved composition.")
        Button(onClick = onSavePreset, modifier = Modifier.fillMaxWidth()) { Text("Save composition") }
    }

    SectionCard("Notification identity and channel") {
        TextInput("Notification ID", draft.id, { onDraft(draft.copy(id = it)) }, error = validationErrors["id"], keyboard = KeyboardType.Number)
        TextInput("Optional tag", draft.tag, { onDraft(draft.copy(tag = it)) }, help = "The posting identity is (tag, integer ID). A title never changes this app's package identity.")
        TextInput("Channel ID", draft.channel.id, { onDraft(draft.copy(channel = draft.channel.copy(id = it))) })
        TextInput("Channel display name", draft.channel.name, { onDraft(draft.copy(channel = draft.channel.copy(name = it))) }, error = validationErrors["channel.name"])
        ChoiceField("Channel importance", importanceName(draft.channel.importance), IMPORTANCES.map { it.second }) { label ->
            val value = IMPORTANCES.first { it.second == label }.first
            onDraft(draft.copy(channel = draft.channel.copy(importance = value)))
        }
        Text("API 26+ channel settings become system and user owned after channel creation. Use Channels to inspect, open settings, or reset one explicitly.", style = MaterialTheme.typography.bodySmall)
    }

    SectionCard("Basic content") {
        TextInput("Title", draft.title, { onDraft(draft.copy(title = it)) })
        TextInput("Content / body", draft.body, { onDraft(draft.copy(body = it)) }, multiline = true)
        TextInput("Subtext", draft.subtext, { onDraft(draft.copy(subtext = it)) })
        TextInput("Summary text", draft.summary, { onDraft(draft.copy(summary = it)) })
        ChoiceField("Category", draft.appearance.category, CATEGORIES) { onDraft(draft.copy(appearance = draft.appearance.copy(category = it))) }
        ChoiceField("Small icon (app-owned monochrome resource)", draft.appearance.smallIcon, listOf("ic_notification", "ic_bell")) {
            onDraft(draft.copy(appearance = draft.appearance.copy(smallIcon = it)))
        }
        validationErrors["smallIcon"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text("The accent color fills the square default person avatar used by standard styles. Android usually places that notification-level large icon on the right. MessagingStyle attaches the avatar to each sender's Person entry; Android controls how those conversation avatars are shaped and placed.", style = MaterialTheme.typography.bodySmall)
        TextInput("Accent color", draft.appearance.accentColor, { onDraft(draft.copy(appearance = draft.appearance.copy(accentColor = it))) }, error = validationErrors["accentColor"], help = "#RRGGBB or #AARRGGBB; the system may ignore or constrain colorization.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (color != null) Box(Modifier.size(28.dp).background(Color(color)))
            Spacer(Modifier.width(8.dp))
            ToggleRow("Show timestamp", draft.appearance.showWhen) { onDraft(draft.copy(appearance = draft.appearance.copy(showWhen = it))) }
        }
        TextInput("Timestamp in milliseconds (optional)", draft.appearance.timestamp, { onDraft(draft.copy(appearance = draft.appearance.copy(timestamp = it))) }, error = validationErrors["timestamp"], keyboard = KeyboardType.Number)
        TextInput("Notification number (optional)", draft.appearance.number, { onDraft(draft.copy(appearance = draft.appearance.copy(number = it))) }, error = validationErrors["number"], keyboard = KeyboardType.Number)
    }

    SectionCard("Notification style") {
        ChoiceField("Style", draft.style.name.replace('_', ' '), NotificationStyle.entries.map { it.name.replace('_', ' ') }) { label ->
            onDraft(draft.copy(style = NotificationStyle.valueOf(label.replace(' ', '_'))))
        }
        when (draft.style) {
            NotificationStyle.DEFAULT -> Text("Standard collapsed content. Android System UI chooses truncation and layout.", style = MaterialTheme.typography.bodySmall)
            NotificationStyle.BIG_TEXT -> {
                TextInput("Expanded long text", draft.bigText, { onDraft(draft.copy(bigText = it)) }, multiline = true, error = validationErrors["bigText"])
                Text("The collapsed row still uses the basic body; System UI controls the expanded transition.", style = MaterialTheme.typography.bodySmall)
            }
            NotificationStyle.INBOX -> TextInput("Ordered inbox lines (one per line)", draft.inboxLines, { onDraft(draft.copy(inboxLines = it)) }, multiline = true, error = validationErrors["inboxLines"])
            NotificationStyle.BIG_PICTURE -> {
                TextInput("Selected image content URI", draft.pictureUri, { onDraft(draft.copy(pictureUri = it)) }, error = validationErrors["pictureUri"])
                OutlinedButton(onClick = { onPickImage("picture") }) { Text("Choose BigPicture image") }
                Text("The image is loaded when posting; inaccessible or undecodable images produce an error.", style = MaterialTheme.typography.bodySmall)
            }
            NotificationStyle.MESSAGING -> {
                TextInput("Conversation title", draft.conversationTitle, { onDraft(draft.copy(conversationTitle = it)) })
                TextInput("Local user / self name", draft.selfName, { onDraft(draft.copy(selfName = it)) }, error = validationErrors["selfName"])
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { onPickImage("self") }) {
                        Text(if (draft.selfAvatarUri.isBlank()) "Choose your avatar" else "Change your avatar")
                    }
                    if (draft.selfAvatarUri.isNotBlank()) {
                        TextButton(onClick = { onDraft(draft.copy(selfAvatarUri = "")) }) { Text("Use default") }
                    }
                }
                validationErrors["selfAvatarUri"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                ToggleRow("Group conversation", draft.isGroupConversation) { onDraft(draft.copy(isGroupConversation = it)) }
                Text("Participants", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("Each participant has a stable identity and optional avatar. Messages refer to participants by ID, so repeated messages keep the same sender icon.", style = MaterialTheme.typography.bodySmall)
                draft.participants.forEachIndexed { index, participant ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Participant ${index + 1}", style = MaterialTheme.typography.labelLarge)
                            TextInput(
                                "Display name", participant.name,
                                { value -> onDraft(draft.copy(participants = draft.participants.mapIndexed { i, current -> if (i == index) current.copy(name = value) else current })) },
                                error = validationErrors["participants.$index.name"],
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(onClick = { onPickImage("participant:${participant.id}") }) {
                                    Text(if (participant.avatarUri.isBlank()) "Choose avatar" else "Change avatar")
                                }
                                if (participant.avatarUri.isNotBlank()) {
                                    TextButton(onClick = {
                                        onDraft(draft.copy(participants = draft.participants.map { current ->
                                            if (current.id == participant.id) current.copy(avatarUri = "") else current
                                        }))
                                    }) { Text("Use default") }
                                }
                            }
                            validationErrors["participants.$index.avatarUri"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            TextButton(onClick = { participantToRemove = participant }) { Text("Remove participant and their messages") }
                        }
                    }
                }
                Button(onClick = {
                    onDraft(draft.copy(participants = draft.participants + ConversationParticipantDraft(name = "New sender")))
                }) { Text("Add participant") }

                Text("Messages", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                draft.messages.forEachIndexed { index, message ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Message ${index + 1}", style = MaterialTheme.typography.labelLarge)
                                TextButton(onClick = {
                                    onDraft(draft.copy(messages = draft.messages.filterNot { it.id == message.id }))
                                }) { Text("Remove") }
                            }
                            ConversationSenderField(
                                selectedId = message.senderId,
                                selfName = draft.selfName,
                                participants = draft.participants,
                                onSelect = { senderId ->
                                    onDraft(draft.copy(messages = draft.messages.map { current ->
                                        if (current.id == message.id) current.copy(senderId = senderId) else current
                                    }))
                                },
                            )
                            validationErrors["messages.$index.senderId"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            TextInput(
                                "Timestamp in milliseconds (optional)", message.timestampMillis,
                                { value -> onDraft(draft.copy(messages = draft.messages.map { current ->
                                    if (current.id == message.id) current.copy(timestampMillis = value) else current
                                })) },
                                error = validationErrors["messages.$index.timestampMillis"], keyboard = KeyboardType.Number,
                            )
                            TextInput(
                                "Message text", message.text,
                                { value -> onDraft(draft.copy(messages = draft.messages.map { current ->
                                    if (current.id == message.id) current.copy(text = value) else current
                                })) },
                                error = validationErrors["messages.$index.text"], multiline = true,
                            )
                        }
                    }
                }
                validationErrors["messages"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(
                    enabled = draft.messages.size < 25,
                    onClick = {
                        val senderId = draft.participants.firstOrNull()?.id ?: SELF_SENDER_ID
                        onDraft(draft.copy(messages = draft.messages + ConversationMessageDraft(
                            senderId = senderId,
                            timestampMillis = System.currentTimeMillis().toString(),
                        )))
                    },
                ) { Text(if (draft.messages.size < 25) "Add message" else "Maximum 25 messages") }
                Text("MessagingStyle gives Android one Person per participant and uses the participant avatar for their messages. The system may still limit how many messages and how much text it displays.", style = MaterialTheme.typography.bodySmall)
            }
            NotificationStyle.CUSTOM -> {
                TextInput("Collapsed title", draft.custom.collapsedTitle, { onDraft(draft.copy(custom = draft.custom.copy(collapsedTitle = it))) }, error = validationErrors["custom"])
                TextInput("Collapsed body", draft.custom.collapsedBody, { onDraft(draft.copy(custom = draft.custom.copy(collapsedBody = it))) }, multiline = true)
                TextInput("Expanded title", draft.custom.expandedTitle, { onDraft(draft.copy(custom = draft.custom.copy(expandedTitle = it))) })
                TextInput("Expanded body", draft.custom.expandedBody, { onDraft(draft.copy(custom = draft.custom.copy(expandedBody = it))) }, multiline = true)
                TextInput("Optional custom image URI", draft.custom.imageUri, { onDraft(draft.copy(custom = draft.custom.copy(imageUri = it))) })
                OutlinedButton(onClick = { onPickImage("custom") }) { Text("Choose custom layout image") }
                Text("Uses separate collapsed/expanded decorated RemoteViews. Android 12+ constrains custom content and owns the surrounding template.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    SectionCard("Appearance and behavior") {
        ToggleRow("Auto-cancel when tapped", draft.appearance.autoCancel) { onDraft(draft.copy(appearance = draft.appearance.copy(autoCancel = it))) }
        ToggleRow("Ongoing flag", draft.appearance.ongoing) { onDraft(draft.copy(appearance = draft.appearance.copy(ongoing = it))) }
        ToggleRow("Only alert once", draft.appearance.onlyAlertOnce) { onDraft(draft.copy(appearance = draft.appearance.copy(onlyAlertOnce = it))) }
        ToggleRow("Local only", draft.appearance.localOnly) { onDraft(draft.copy(appearance = draft.appearance.copy(localOnly = it))) }
        ChoiceField("Lock-screen visibility", draft.appearance.visibility.name, NotificationVisibility.entries.map { it.name }) {
            onDraft(draft.copy(appearance = draft.appearance.copy(visibility = NotificationVisibility.valueOf(it))))
        }
        ToggleRow("Show advanced display and grouping controls", showAdvanced, onAdvanced)
        if (showAdvanced) {
            TextInput("Public title (optional)", draft.appearance.publicTitle, { onDraft(draft.copy(appearance = draft.appearance.copy(publicTitle = it))) })
            TextInput("Public body (optional)", draft.appearance.publicBody, { onDraft(draft.copy(appearance = draft.appearance.copy(publicBody = it))) })
            ChoiceField("Priority (legacy API 25 and earlier)", priorityName(draft.appearance.priority), PRIORITIES.map { it.second }) {
                onDraft(draft.copy(appearance = draft.appearance.copy(priority = PRIORITIES.first { row -> row.second == it }.first)))
            }
            validationErrors["priority"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            ToggleRow("Colorized hint", draft.appearance.colorized) { onDraft(draft.copy(appearance = draft.appearance.copy(colorized = it))) }
            ToggleRow("Chronometer", draft.appearance.chronometer) { onDraft(draft.copy(appearance = draft.appearance.copy(chronometer = it))) }
            if (draft.appearance.chronometer) ToggleRow("Countdown chronometer (API 24+)", draft.appearance.countdown) { onDraft(draft.copy(appearance = draft.appearance.copy(countdown = it))) }
            TextInput("Timeout after (milliseconds)", draft.appearance.timeoutMillis, { onDraft(draft.copy(appearance = draft.appearance.copy(timeoutMillis = it))) }, error = validationErrors["timeoutMillis"], keyboard = KeyboardType.Number)
            TextInput("Remote input history (one line per previous reply)", draft.appearance.remoteInputHistory, { onDraft(draft.copy(appearance = draft.appearance.copy(remoteInputHistory = it))) }, multiline = true)
            ToggleRow("Allow system-generated contextual actions", draft.appearance.allowSystemGeneratedActions) { onDraft(draft.copy(appearance = draft.appearance.copy(allowSystemGeneratedActions = it))) }
        }
    }

    SectionCard("Progress and grouping · advanced") {
        if (showAdvanced) {
            ToggleRow("Indeterminate progress", draft.appearance.progressIndeterminate) { onDraft(draft.copy(appearance = draft.appearance.copy(progressIndeterminate = it))) }
            TextInput("Progress maximum", draft.appearance.progressMax, { onDraft(draft.copy(appearance = draft.appearance.copy(progressMax = it))) }, error = validationErrors["progressMax"], keyboard = KeyboardType.Number)
            TextInput("Progress current value", draft.appearance.progress, { onDraft(draft.copy(appearance = draft.appearance.copy(progress = it))) }, error = validationErrors["progress"], keyboard = KeyboardType.Number)
            TextInput("Group key", draft.appearance.groupKey, { onDraft(draft.copy(appearance = draft.appearance.copy(groupKey = it))) })
            ToggleRow("Group summary", draft.appearance.groupSummary) { onDraft(draft.copy(appearance = draft.appearance.copy(groupSummary = it))) }
            TextInput("Sort key", draft.appearance.sortKey, { onDraft(draft.copy(appearance = draft.appearance.copy(sortKey = it))) })
            ChoiceField("Group alert behavior", groupAlertName(draft.appearance.groupAlertBehavior), GROUP_ALERTS.map { it.second }) {
                onDraft(draft.copy(appearance = draft.appearance.copy(groupAlertBehavior = GROUP_ALERTS.first { row -> row.second == it }.first)))
            }
            validationErrors["groupAlertBehavior"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            ChoiceField("Badge icon", badgeName(draft.appearance.badgeIconType), BADGE_TYPES.map { it.second }) {
                onDraft(draft.copy(appearance = draft.appearance.copy(badgeIconType = BADGE_TYPES.first { row -> row.second == it }.first)))
            }
            validationErrors["badgeIconType"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            TextInput("Settings text", draft.appearance.settingsText, { onDraft(draft.copy(appearance = draft.appearance.copy(settingsText = it))) })
            Text("Shortcuts, bubbles, full-screen intents, CallStyle, MediaStyle and foreground-service behavior require real platform prerequisites and are not generic switches here.", style = MaterialTheme.typography.bodySmall)
        } else Text("Open advanced controls in Appearance and behavior to edit progress, grouping, badge style, timeout, and legacy hints.", style = MaterialTheme.typography.bodySmall)
    }

    SectionCard("Actions · up to three") {
        Text("Actions are explicit, app-owned local receivers. Inline reply uses a mutable PendingIntent only for that reply action; other actions are immutable.", style = MaterialTheme.typography.bodySmall)
        Text("Tapping the notification body opens this workbench. Dismissing it records a local dismissal event.", style = MaterialTheme.typography.bodySmall)
        draft.actions.forEachIndexed { index, action -> key(action.key) {
            Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Action ${index + 1}", fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { onDraft(draft.copy(actions = draft.actions.filterIndexed { i, _ -> i != index })) }) { Text("Remove") }
                    }
                    TextInput("Button label", action.label, { onDraft(updateAction(draft, index) { copy(label = it) }) }, error = validationErrors["actions.$index.label"])
                    ChoiceField("App-owned action icon", action.icon, listOf("ic_action", "ic_bell", "ic_notification")) {
                        onDraft(updateAction(draft, index) { copy(icon = it) })
                    }
                    validationErrors["actions.$index.icon"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    ChoiceField("Action kind", if (action.kind == ActionKind.REPLY) "Inline reply" else "Local demo action", listOf("Local demo action", "Inline reply")) {
                        onDraft(updateAction(draft, index) { copy(kind = if (it == "Inline reply") ActionKind.REPLY else ActionKind.DEMO) })
                    }
                    TextInput("Unique request code (optional integer)", action.requestCode, { onDraft(updateAction(draft, index) { copy(requestCode = it) }) }, error = validationErrors["actions.requestCode"], keyboard = KeyboardType.Number)
                    if (action.kind == ActionKind.REPLY) {
                        TextInput("Reply input label", action.replyLabel, { onDraft(updateAction(draft, index) { copy(replyLabel = it) }) }, error = validationErrors["actions.$index.replyLabel"])
                        TextInput("Reply choices (one per line)", action.replyChoices, { onDraft(updateAction(draft, index) { copy(replyChoices = it) }) }, multiline = true)
                        ToggleRow("Allow free-form reply", action.allowFreeForm) { onDraft(updateAction(draft, index) { copy(allowFreeForm = it) }) }
                        ToggleRow("Allow generated replies", action.allowGeneratedReplies) { onDraft(updateAction(draft, index) { copy(allowGeneratedReplies = it) }) }
                        ToggleRow("Require device authentication where supported", action.requireAuth) { onDraft(updateAction(draft, index) { copy(requireAuth = it) }) }
                    }
                }
            }
        } }
        if (draft.actions.size < 3) OutlinedButton(onClick = { onDraft(draft.copy(actions = draft.actions + ActionDraft())) }) { Text("Add action") }
        validationErrors["actions"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }

    SectionCard("Editor preview") {
        Text("Approximation only · Android System UI and OEMs choose the final header, truncation, placement, and expanded layout.", style = MaterialTheme.typography.bodySmall)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text("Messages · ${draft.channel.id}", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(4.dp))
                Text(draft.title.ifBlank { "Notification title" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(draft.body.ifBlank { "Notification body preview" }, style = MaterialTheme.typography.bodyMedium)
                if (draft.summary.isNotBlank()) Text(draft.summary, style = MaterialTheme.typography.bodySmall)
                val expansion = when (draft.style) {
                    NotificationStyle.BIG_TEXT -> draft.bigText
                    NotificationStyle.INBOX -> draft.inboxLines
                    NotificationStyle.MESSAGING -> draft.messages.joinToString("\n") { message ->
                        val sender = if (message.senderId == SELF_SENDER_ID) draft.selfName
                            else draft.participants.firstOrNull { it.id == message.senderId }?.name.orEmpty()
                        "$sender: ${message.text}"
                    }
                    NotificationStyle.CUSTOM -> draft.custom.expandedBody
                    NotificationStyle.BIG_PICTURE -> "Big picture image: ${if (draft.pictureUri.isBlank()) "not selected" else "selected URI"}"
                    NotificationStyle.DEFAULT -> ""
                }
                if (expansion.isNotBlank()) { HorizontalDivider(Modifier.padding(vertical = 8.dp)); Text(expansion.take(420), style = MaterialTheme.typography.bodySmall) }
                if (draft.actions.isNotEmpty()) Text("Actions: ${draft.actions.joinToString(" · ") { it.label.ifBlank { "Untitled" } }}", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun updateAction(draft: NotificationDraft, index: Int, transform: ActionDraft.() -> ActionDraft): NotificationDraft =
    draft.copy(actions = draft.actions.mapIndexed { i, action -> if (i == index) action.transform() else action })

@Composable
private fun PresetsPage(
    presets: List<Preset>, name: String, selected: String,
    onName: (String) -> Unit, onSelect: (Preset) -> Unit,
    onSave: () -> Unit, onUpdate: () -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit,
    onImport: () -> Unit, onExportCurrent: () -> Unit, onExportAll: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete preset?") },
        text = { Text("Delete '$selected' from this device? This does not delete an exported JSON file.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep") } },
    )
    SectionCard("On-device JSON presets") {
        Text("Presets stay in app-private storage. Export creates a JSON file only when you choose a destination. Example content is synthetic.", style = MaterialTheme.typography.bodySmall)
        TextInput("Preset name", name, onName)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onSave, modifier = Modifier.weight(1f)) { Text("Save as") }
            OutlinedButton(onClick = onUpdate, modifier = Modifier.weight(1f)) { Text("Update selected") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onDuplicate, modifier = Modifier.weight(1f)) { Text("Duplicate") }
            OutlinedButton(onClick = { if (selected.isBlank()) onDelete() else confirmDelete = true }, modifier = Modifier.weight(1f)) { Text("Delete selected") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onImport, modifier = Modifier.weight(1f)) { Text("Import JSON") }
            OutlinedButton(onClick = onExportCurrent, modifier = Modifier.weight(1f)) { Text("Export current") }
        }
        OutlinedButton(onClick = onExportAll, modifier = Modifier.fillMaxWidth()) { Text("Export all presets") }
    }
    SectionCard("Saved definitions (${presets.size})") {
        if (presets.isEmpty()) Text("No presets saved yet.")
        presets.forEach { preset ->
            Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, if (preset.name == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(preset.name, fontWeight = FontWeight.SemiBold)
                        Text("${preset.draft.style.name} · ID ${preset.draft.id} · channel ${preset.draft.channel.id}", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { onSelect(preset) }) { Text(if (preset.name == selected) "Loaded" else "Load") }
                }
            }
        }
    }
    InfoCard("JSON behavior", "Schema version 2 stores structured participants/messages and avatar URIs, never Android framework objects. Version 1 sender|timestamp|text rows migrate when loaded. Unknown fields are ignored; unsupported future schema versions are rejected.")
}

@Composable
private fun ChannelsPage(
    draft: NotificationDraft, onDraft: (NotificationDraft) -> Unit, channels: List<ChannelState>,
    onRefresh: () -> Unit, onSettings: (String) -> Unit, onReset: (String) -> Unit, onPickSound: () -> Unit,
) {
    val channel = draft.channel
    val effective = channels.firstOrNull { it.id == channel.id }
    SectionCard("Channel editor · API 26+") {
        Text("Most channel fields are immutable after creation. The values below describe a proposed initial configuration; Android's existing readback is shown separately. For material changes, prefer a new channel ID; reset deletes prior user settings and channel history.", style = MaterialTheme.typography.bodySmall)
        TextInput("Channel ID", channel.id, { onDraft(draft.copy(channel = channel.copy(id = it))) })
        TextInput("Display name", channel.name, { onDraft(draft.copy(channel = channel.copy(name = it))) })
        TextInput("Description", channel.description, { onDraft(draft.copy(channel = channel.copy(description = it))) }, multiline = true)
        TextInput("Group ID (optional)", channel.groupId, { onDraft(draft.copy(channel = channel.copy(groupId = it))) })
        TextInput("Group display name", channel.groupName, { onDraft(draft.copy(channel = channel.copy(groupName = it))) })
        ChoiceField("Importance", importanceName(channel.importance), IMPORTANCES.map { it.second }) { label ->
            onDraft(draft.copy(channel = channel.copy(importance = IMPORTANCES.first { it.second == label }.first)))
        }
        ChoiceField("Sound", channel.sound.name, ChannelSound.entries.map { it.name }) { value ->
            val sound = ChannelSound.valueOf(value)
            onDraft(draft.copy(channel = channel.copy(sound = sound)))
            if (sound == ChannelSound.CUSTOM) onPickSound()
        }
        if (channel.sound == ChannelSound.CUSTOM) {
            Text("Selected URI: ${channel.soundUri.ifBlank { "none" }}", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = onPickSound) { Text("Choose custom sound") }
        }
        ToggleRow("Vibration enabled", channel.vibration) { onDraft(draft.copy(channel = channel.copy(vibration = it))) }
        if (channel.vibration) TextInput("Vibration pattern in milliseconds", channel.vibrationPattern, { onDraft(draft.copy(channel = channel.copy(vibrationPattern = it))) }, help = "Comma-separated values, for example 0,250,150,250.")
        ToggleRow("Notification light enabled", channel.lights) { onDraft(draft.copy(channel = channel.copy(lights = it))) }
        if (channel.lights) TextInput("Light color", channel.lightColor, { onDraft(draft.copy(channel = channel.copy(lightColor = it))) }, error = DraftValidator.validate(draft).errors["channel.lightColor"])
        ToggleRow("Show app badge", channel.badge) { onDraft(draft.copy(channel = channel.copy(badge = it))) }
        ChoiceField("Channel lock-screen visibility", channel.visibility.name, NotificationVisibility.entries.map { it.name }) {
            onDraft(draft.copy(channel = channel.copy(visibility = NotificationVisibility.valueOf(it))))
        }
        ToggleRow("Allow bubbles (channel hint only)", channel.allowBubbles) { onDraft(draft.copy(channel = channel.copy(allowBubbles = it))) }
        Text("A working bubble still needs valid conversation metadata, a published shortcut, and user/system approval. This editor does not create a shortcut.", style = MaterialTheme.typography.bodySmall)
        if (effective != null) {
            HorizontalDivider()
            Text("Effective Android channel", fontWeight = FontWeight.Bold)
            Text(effective.summary(), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onSettings(channel.id) }) { Text("Open channel settings") }
                OutlinedButton(onClick = { onReset(channel.id) }) { Text("Reset / recreate") }
            }
        } else Text("No channel with this ID exists yet. It will be created from the draft on first post.", style = MaterialTheme.typography.bodySmall)
    }

    SectionCard("Channels on this device (${channels.size})") {
        OutlinedButton(onClick = onRefresh) { Text("Refresh from Android") }
        if (channels.isEmpty()) Text("No channels have been created by this app yet.")
        channels.forEach { state ->
            Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(state.name, fontWeight = FontWeight.SemiBold)
                    Text(state.summary(), style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onSettings(state.id) }) { Text("System settings") }
                        OutlinedButton(onClick = { onReset(state.id) }) { Text("Reset") }
                    }
                }
            }
        }
    }
    InfoCard("Channel ownership", "Android Settings and the user's choices take precedence. The workbench reads effective channel values and never silently deletes or rewrites an existing channel. Android does not expose the user-locked field mask to ordinary apps.")
}

@Composable
private fun PostedPage(
    posted: List<PostedRecord>, diagnostics: PostResult?, lastAction: String, lastDelete: String,
    onCancelOne: (PostedRecord) -> Unit, onCancelAll: () -> Unit, onEdit: (PostedRecord) -> Unit,
) {
    SectionCard("Notifications posted this app session") {
        Text("This list is in-memory for the current UI session. Content text is not written to notification history.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = onCancelAll, modifier = Modifier.fillMaxWidth()) { Text("Cancel all app notifications") }
        if (posted.isEmpty()) Text("No successful post is recorded in this session.")
        posted.asReversed().forEach { record ->
            Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${record.tag.ifBlank { "(no tag)" }} / ${record.id}", fontWeight = FontWeight.SemiBold)
                    Text("${record.style} · channel ${record.channelId} · ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(record.time))}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onEdit(record) }) { Text("Load identity") }
                        OutlinedButton(onClick = { onCancelOne(record) }) { Text("Cancel") }
                    }
                }
            }
        }
    }
    if (diagnostics != null) {
        SectionCard(if (diagnostics.success) "Last post diagnostics" else "Last post result") {
            Text(diagnostics.message)
            if (diagnostics.identity.isNotBlank()) Text("Identity: ${diagnostics.identity}", style = MaterialTheme.typography.bodySmall)
            if (diagnostics.styleName.isNotBlank()) Text("Style: ${diagnostics.styleName}", style = MaterialTheme.typography.bodySmall)
            if (diagnostics.success) Text("Input title: ${diagnostics.inputTitle}\nInput body: ${diagnostics.inputBody}", style = MaterialTheme.typography.bodySmall)
            if (diagnostics.permissionState.isNotBlank()) Text("Permission state: ${diagnostics.permissionState}", style = MaterialTheme.typography.bodySmall)
            diagnostics.channel?.let { Text("Effective channel: ${it.summary()}", style = MaterialTheme.typography.bodySmall) }
            if (diagnostics.apiPath.isNotBlank()) Text("API path: ${diagnostics.apiPath}", style = MaterialTheme.typography.bodySmall)
            if (diagnostics.warnings.isNotEmpty()) Text("Warnings:\n${diagnostics.warnings.joinToString("\n") { "• $it" }}", style = MaterialTheme.typography.bodySmall)
        }
    }
    if (lastAction.isNotBlank()) InfoCard("Latest local action", lastAction)
    if (lastDelete.isNotBlank()) InfoCard("Latest dismissal", lastDelete)
}

@Composable
private fun CapabilitiesPage(
    permissionSummary: String, notificationsEnabled: Boolean, channels: List<ChannelState>, onSettings: () -> Unit,
) {
    SectionCard("Posting capability") {
        Text("Android version: API ${Build.VERSION.SDK_INT}")
        Text("Runtime permission: $permissionSummary")
        Text("App notifications enabled: $notificationsEnabled")
        Text("Created channels: ${channels.size}")
        OutlinedButton(onClick = onSettings) { Text("Open app notification settings") }
    }
    InfoCard("Package identity", "Every notification is posted by ${LocalContext.current.packageName}. The title is editable text and does not change the originating package, app label, or verified sender identity.")
    InfoCard("System UI owns rendering", "Android and OEM System UI choose the notification header, app icon and name, row height, typography, grouping, placement, action arrangement, heads-up presentation, and collapsed/expanded transition. The editor preview is approximate.")
    InfoCard("Channels and interruption", "API 26+ channels own importance and alert settings after creation. Existing channel values are read back. High importance requests attention but does not guarantee heads-up display; user settings, DND, ranking, device behavior, and OEM policy apply. Channel reset deletes user-modified settings and channel history.")
    InfoCard("Permission and lock screen", "API 33+ requires POST_NOTIFICATIONS for ordinary notifications. Visibility and public-version values are requests interpreted with lock-screen policy and user settings. Sound, vibration, lights, badges, and channel blocks remain system-controlled.")
    InfoCard("Custom views and advanced styles", "API 31+ decorates and constrains RemoteViews. Bubble, CallStyle, MediaStyle, full-screen intents, and foreground-service notifications require real platform prerequisites; they are intentionally not exposed as generic switches here.")
    InfoCard("Privacy", "Drafts and presets remain in app-private storage. No SMS, contacts, call log, notification-listener access, analytics, or network service is used. Export is an explicit document-picker action. Test text can appear on the lock screen or connected devices depending on Android settings.")
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun InfoCard(title: String, message: String) {
    Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun TextInput(
    label: String, value: String, onValue: (String) -> Unit,
    error: String? = null, help: String? = null, multiline: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text, singleLine: Boolean = !multiline,
) {
    OutlinedTextField(
        value = value, onValueChange = onValue, label = { Text(label) },
        modifier = Modifier.fillMaxWidth(), singleLine = singleLine,
        minLines = if (multiline) 3 else 1, maxLines = if (multiline) 6 else 1,
        isError = error != null,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
    )
    if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    if (help != null) Text(help, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun ChoiceField(label: String, value: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text(value) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { expanded = false; onSelect(option) }) }
            }
        }
    }
}

@Composable
private fun ConversationSenderField(
    selectedId: String,
    selfName: String,
    participants: List<ConversationParticipantDraft>,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = if (selectedId == SELF_SENDER_ID) {
        "$selfName (you)"
    } else {
        participants.firstOrNull { it.id == selectedId }?.name?.ifBlank { "Unnamed participant" }
            ?: "Choose a participant"
    }
    Column {
        Text("Sender", style = MaterialTheme.typography.labelLarge)
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text(selectedName) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text("$selfName (you)") },
                    onClick = { expanded = false; onSelect(SELF_SENDER_ID) },
                )
                participants.forEachIndexed { index, participant ->
                    DropdownMenuItem(
                        text = { Text(participant.name.ifBlank { "Unnamed participant ${index + 1}" }) },
                        onClick = { expanded = false; onSelect(participant.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChecked)
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
}

private fun permissionSummary(context: Context): String {
    val granted = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    return if (Build.VERSION.SDK_INT >= 33) {
        if (granted) "POST_NOTIFICATIONS granted" else "POST_NOTIFICATIONS not granted"
    } else "Not a runtime permission on API ${Build.VERSION.SDK_INT}"
}

private fun persistReadPermission(context: Context, uri: Uri): String? {
    try {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return null
    } catch (e: SecurityException) {
        return "This document provider gave temporary read access only; the selected URI may need to be picked again after the app restarts."
    }
}

private fun openChannelSettings(context: Context, channelId: String) {
    val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
    context.startActivity(intent)
}

private fun importanceName(value: Int): String = IMPORTANCES.firstOrNull { it.first == value }?.second ?: "DEFAULT"
private fun priorityName(value: Int): String = PRIORITIES.firstOrNull { it.first == value }?.second ?: "DEFAULT"
private fun groupAlertName(value: Int): String = GROUP_ALERTS.firstOrNull { it.first == value }?.second ?: "ALL"
private fun badgeName(value: Int): String = BADGE_TYPES.firstOrNull { it.first == value }?.second ?: "SMALL"

private val IMPORTANCES = listOf(0 to "NONE", 1 to "MIN", 2 to "LOW", 3 to "DEFAULT", 4 to "HIGH", 5 to "MAX")
private val PRIORITIES = listOf(-2 to "MIN", -1 to "LOW", 0 to "DEFAULT", 1 to "HIGH", 2 to "MAX")
private val GROUP_ALERTS = listOf(0 to "ALL", 1 to "CHILDREN", 2 to "SUMMARY")
private val BADGE_TYPES = listOf(1 to "SMALL", 2 to "LARGE", 0 to "NONE")
private val CATEGORIES = listOf("none", "alarm", "call", "email", "error", "event", "message", "navigation", "progress", "promo", "recommendation", "reminder", "service", "social", "status", "system", "transport")
