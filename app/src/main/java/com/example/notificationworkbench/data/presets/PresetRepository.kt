package com.example.notificationworkbench.data.presets

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import com.example.notificationworkbench.domain.model.NotificationDraft
import com.example.notificationworkbench.domain.model.NotificationStyle

data class Preset(val name: String, val draft: NotificationDraft)

class PresetRepository(context: Context) {
    private val prefs = context.getSharedPreferences("notification_presets", Context.MODE_PRIVATE)

    fun all(): List<Preset> = try {
        val array = JSONArray(prefs.getString(KEY_PRESETS, "[]"))
        (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { Preset(it.optString("name"), DraftJson.decode(it.getJSONObject("draft").toString())) }
        }
    } catch (e: Exception) {
        throw IllegalStateException("Saved presets could not be read: ${e.message ?: e.javaClass.simpleName}", e)
    }

    fun save(name: String, draft: NotificationDraft) {
        require(name.isNotBlank()) { "Preset name cannot be blank." }
        val entries = all().toMutableList()
        val existing = entries.indexOfFirst { it.name.equals(name.trim(), ignoreCase = true) }
        val preset = Preset(name.trim(), draft)
        if (existing >= 0) entries[existing] = preset else entries.add(preset)
        write(entries)
    }

    fun delete(name: String) = write(all().filterNot { it.name == name })

    fun exportOne(preset: Preset): String = JSONObject()
        .put("schemaVersion", DraftJson.CURRENT_VERSION)
        .put("name", preset.name)
        .put("draft", DraftJson.toObject(preset.draft)).toString(2)

    fun exportAll(): String = JSONObject()
        .put("schemaVersion", DraftJson.CURRENT_VERSION)
        .put("presets", JSONArray().also { array -> all().forEach { preset ->
            array.put(JSONObject().put("name", preset.name).put("draft", DraftJson.toObject(preset.draft)))
        } }).toString(2)

    fun decodeImport(json: String): List<Preset> {
        val root = JSONObject(json)
        require(root.has("schemaVersion")) { "schemaVersion: required field is missing." }
        val version = root.optInt("schemaVersion", -1)
        require(version in 1..DraftJson.CURRENT_VERSION) { "Unsupported preset file schemaVersion $version." }
        if (root.has("presets")) {
            val rows = root.getJSONArray("presets")
            return (0 until rows.length()).map { index ->
                val row = rows.getJSONObject(index)
                Preset(row.optString("name").ifBlank { "Imported ${index + 1}" }, DraftJson.decode(row.getJSONObject("draft").toString()))
            }
        }
        val draftObject = root.optJSONObject("draft")
        val draft = if (draftObject != null) DraftJson.decode(draftObject.toString()) else DraftJson.decode(json)
        return listOf(Preset(root.optString("name").ifBlank { "Imported preset" }, draft))
    }

    fun importPresets(presets: List<Preset>) {
        val merged = all().toMutableList()
        presets.forEach { incoming ->
            val index = merged.indexOfFirst { it.name.equals(incoming.name, ignoreCase = true) }
            if (index >= 0) merged[index] = incoming else merged.add(incoming)
        }
        write(merged)
    }

    private fun write(presets: List<Preset>) {
        val array = JSONArray()
        presets.forEach { array.put(JSONObject().put("name", it.name).put("draft", DraftJson.toObject(it.draft))) }
        prefs.edit().putString(KEY_PRESETS, array.toString()).apply()
    }

    private fun seedExamplesIfNeeded() {
        if (prefs.contains(KEY_PRESETS)) return
        val examples = listOf(
            Preset("Synthetic BigText token sample", NotificationDraft(
                title = "Token validation sample", body = "A synthetic alert for testing collapsed text.",
                bigText = "Synthetic laboratory data only.\nReference: WB-4821\nAmount: KES 1,250.00\nStatus: review required.",
                summary = "Synthetic example", style = NotificationStyle.BIG_TEXT)),
            Preset("Synthetic reversal alert", NotificationDraft(
                title = "Reversal test", body = "A short synthetic reversal-style alert.",
                summary = "Synthetic example", style = NotificationStyle.DEFAULT)),
            Preset("Inbox activity sample", NotificationDraft(
                title = "Workbench activity", summary = "3 synthetic events", style = NotificationStyle.INBOX,
                inboxLines = "Draft created\nChannel checked\nNotification posted")),
            Preset("Messaging conversation sample", NotificationDraft(
                title = "Local conversation", style = NotificationStyle.MESSAGING,
                conversationTitle = "Workbench test", isGroupConversation = true)),
            Preset("Decorated layout sample", NotificationDraft(
                title = "Custom view sample", body = "System UI still controls the notification shell.",
                style = NotificationStyle.CUSTOM,
                custom = com.example.notificationworkbench.domain.model.CustomLayoutDraft(
                    collapsedTitle = "Custom collapsed title", collapsedBody = "Short custom preview",
                    expandedTitle = "Expanded custom content", expandedBody = "A decorated RemoteViews example using flexible text and optional imagery.")))
        )
        write(examples)
    }

    companion object { private const val KEY_PRESETS = "presets_v1" }

    init { seedExamplesIfNeeded() }
}
