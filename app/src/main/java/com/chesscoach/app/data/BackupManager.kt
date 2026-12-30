package com.chesscoach.app.data

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

sealed class BackupResult {
    data class Success(val message: String) : BackupResult()
    data class Failure(val error: String) : BackupResult()
}

class BackupManager(
    private val context: Context,
    private val settingsStore: SettingsStore,
    private val gameStore: GameStore,
    private val drillStore: DrillDeckStore,
    private val reviewCacheStore: ReviewCacheStore? = null,
) {
    private val progressFile = File(File(context.filesDir, "chesscoach"), "progress.txt")

    suspend fun exportZip(uri: Uri): BackupResult {
        return try {
            val settings = settingsStore.current()
            val out = context.contentResolver.openOutputStream(uri)
                ?: return BackupResult.Failure("Could not open backup destination.")
            out.use { raw ->
                ZipOutputStream(raw).use { zip ->
                    // 1. progress.txt
                    if (progressFile.exists()) {
                        writeEntry(zip, "progress.txt", progressFile.readBytes())
                    }
                    // 2. settings.json (includes dismissedSuggestedLevel, confirmMove, etc.)
                    writeEntry(zip, "settings.json", settings.toJson().toString().toByteArray(Charsets.UTF_8))
                    // 3. drills.json (mistakes, threats, openings)
                    val (drills, _) = drillStore.load()
                    writeEntry(zip, "drills.json", drills.toJson().toString().toByteArray(Charsets.UTF_8))
                    // 4. games/*.json
                    for ((name, bytes) in gameStore.loadAllRawFiles()) {
                        writeEntry(zip, "games/$name", bytes)
                    }
                    // 5. reviews/*.review.json (up to 10 most recent saved reviews)
                    reviewCacheStore?.loadAllRawFiles()?.forEach { (name, bytes) ->
                        writeEntry(zip, "reviews/$name", bytes)
                    }
                }
            }
            BackupResult.Success("Backup exported.")
        } catch (e: Exception) {
            BackupResult.Failure("Export failed: ${e.message ?: "unknown error"}")
        }
    }

    suspend fun importZip(uri: Uri): BackupResult {
        return try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return BackupResult.Failure("Could not open backup file.")

            var progressBytes: ByteArray? = null
            var parsedSettings: CoachSettings? = null
            var parsedDrills: DrillDeckState? = null
            val parsedGames = mutableListOf<SavedGameRecord>()
            val parsedReviews = mutableListOf<GameReviewCache>()
            var hasReviewEntries = false
            var recognizedCount = 0

            // Read & validate everything before touching any live file!
            input.use { raw ->
                ZipInputStream(raw).use { zip ->
                    var entry: ZipEntry? = zip.nextEntry
                    while (entry != null) {
                        val name = entry.name
                        if (name.contains("..") || name.startsWith("/") || name.contains("\\")) {
                            return BackupResult.Failure("Invalid backup archive.")
                        }
                        if (!entry.isDirectory) {
                            val bytes = readLimited(zip, maxBytes = 16 * 1024 * 1024)
                                ?: return BackupResult.Failure("Backup archive contains a file that is too large.")
                            when {
                                name == "progress.txt" -> {
                                    // Basic sanity check: UTF-8 readable text
                                    bytes.toString(Charsets.UTF_8)
                                    progressBytes = bytes
                                    recognizedCount++
                                }
                                name == "settings.json" -> {
                                    parsedSettings = CoachSettings.fromJson(JSONObject(bytes.toString(Charsets.UTF_8)))
                                    recognizedCount++
                                }
                                name == "drills.json" -> {
                                    parsedDrills = DrillDeckState.fromJson(JSONObject(bytes.toString(Charsets.UTF_8)))
                                    recognizedCount++
                                }
                                name.startsWith("games/") && name.endsWith(".json") -> {
                                    val rec = SavedGameRecord.fromJson(JSONObject(bytes.toString(Charsets.UTF_8)))
                                    parsedGames += rec
                                    recognizedCount++
                                }
                                name.startsWith("reviews/") && name.endsWith(".review.json") -> {
                                    hasReviewEntries = true
                                    GameReviewCache.fromJson(JSONObject(bytes.toString(Charsets.UTF_8)))?.let {
                                        parsedReviews += it
                                    }
                                    recognizedCount++
                                }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            }

            if (recognizedCount == 0) {
                return BackupResult.Failure("This zip does not look like a Chess Coach backup.")
            }

            // Commit atomically after full validation
            progressBytes?.let { bytes ->
                val pDir = progressFile.parentFile ?: File(context.filesDir, "chesscoach")
                if (!pDir.exists()) pDir.mkdirs()
                val tmp = File(pDir, "progress.txt.tmp")
                tmp.writeBytes(bytes)
                if (!tmp.renameTo(progressFile)) {
                    if (progressFile.exists()) progressFile.delete()
                    if (!tmp.renameTo(progressFile)) {
                        progressFile.writeBytes(bytes)
                        tmp.delete()
                    }
                }
            }
            parsedSettings?.let { settingsStore.replaceAll(it) }
            parsedDrills?.let { drillStore.save(it) }
            if (parsedGames.isNotEmpty() || recognizedCount > 0) {
                gameStore.replaceAll(parsedGames)
            }
            if (hasReviewEntries) {
                reviewCacheStore?.replaceAll(parsedReviews)
            }

            BackupResult.Success("Backup restored.")
        } catch (_: Exception) {
            BackupResult.Failure("Invalid backup file. Nothing was changed.")
        }
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, data: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(data)
        zip.closeEntry()
    }

    private fun readLimited(input: ZipInputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
