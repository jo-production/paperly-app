package com.example.data.uniconvert

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class UniConvertRecentStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val outputDir: File
        get() = File(appContext.filesDir, "uniconvert").apply { mkdirs() }

    fun loadRecentFiles(): List<UniConvertedFile> {
        val raw = prefs.getString(KEY_RECENT_ITEMS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val dedupedByPath = LinkedHashMap<String, UniConvertedFile>(MAX_RECENT_ITEMS)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val filePath = obj.optString("filePath")
                if (filePath.isBlank() || dedupedByPath.containsKey(filePath) || !File(filePath).exists()) continue
                val srcFmt = runCatching { UniSourceFormat.valueOf(obj.optString("sourceFormat")) }
                    .getOrNull() ?: continue
                val tgtFmt = runCatching { UniTargetFormat.valueOf(obj.optString("targetFormat")) }
                    .getOrNull() ?: continue
                dedupedByPath[filePath] = UniConvertedFile(
                    id = obj.optString("id"),
                    displayName = obj.optString("displayName"),
                    filePath = filePath,
                    sourceName = obj.optString("sourceName"),
                    sourceFormat = srcFmt,
                    targetFormat = tgtFmt,
                    sizeBytes = obj.optLong("sizeBytes"),
                    mimeType = obj.optString("mimeType", tgtFmt.mimeType),
                    createdAtMillis = obj.optLong("createdAtMillis"),
                    pageCount = if (obj.has("pageCount") && !obj.isNull("pageCount")) obj.optInt("pageCount") else null,
                    previewText = if (obj.has("previewText") && !obj.isNull("previewText")) obj.optString("previewText") else null
                )
                if (dedupedByPath.size >= MAX_RECENT_ITEMS) break
            }
            dedupedByPath.values.sortedByDescending { it.createdAtMillis }
        }.getOrDefault(emptyList())
    }

    fun addConvertedFile(item: UniConvertedFile): List<UniConvertedFile> {
        val existing = loadRecentFiles().filterNot { it.id == item.id || it.filePath == item.filePath }
        val combined = listOf(item) + existing
        val updated = combined.take(MAX_RECENT_ITEMS)
        val trimmed = combined.drop(MAX_RECENT_ITEMS)
        trimmed.forEach { old ->
            runCatching { File(old.filePath).delete() }
        }
        saveList(updated)
        return updated
    }

    fun removeItem(id: String): List<UniConvertedFile> {
        val current = loadRecentFiles()
        current.firstOrNull { it.id == id }?.let { removed ->
            runCatching { File(removed.filePath).delete() }
        }
        val updated = current.filterNot { it.id == id }
        saveList(updated)
        return updated
    }

    fun clearAll(): List<UniConvertedFile> {
        prefs.edit().remove(KEY_RECENT_ITEMS).apply()
        runCatching {
            outputDir.listFiles()?.forEach { file ->
                file.deleteRecursively()
            }
        }
        return emptyList()
    }

    private fun saveList(items: List<UniConvertedFile>) {
        val arr = JSONArray()
        items.take(MAX_RECENT_ITEMS).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("displayName", item.displayName)
                    put("filePath", item.filePath)
                    put("sourceName", item.sourceName)
                    put("sourceFormat", item.sourceFormat.name)
                    put("targetFormat", item.targetFormat.name)
                    put("sizeBytes", item.sizeBytes)
                    put("mimeType", item.mimeType)
                    put("createdAtMillis", item.createdAtMillis)
                    if (item.pageCount != null) put("pageCount", item.pageCount)
                    if (item.previewText != null) put("previewText", item.previewText.take(1_200))
                }
            )
        }
        prefs.edit().putString(KEY_RECENT_ITEMS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "uniconvert_recent_files"
        private const val KEY_RECENT_ITEMS = "recent_items_json"
        const val MAX_RECENT_ITEMS = 10
    }
}
