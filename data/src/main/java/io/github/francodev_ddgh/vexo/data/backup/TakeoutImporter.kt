package io.github.francodev_ddgh.vexo.data.backup

import androidx.room.withTransaction
import io.github.francodev_ddgh.vexo.data.IncognitoState
import io.github.francodev_ddgh.vexo.data.db.VexoDatabase
import io.github.francodev_ddgh.vexo.data.db.entity.SubscriptionEntity

data class TakeoutImportResult(
    val imported: Int,
    val skipped: Int,
    val blockedByIncognito: Boolean = false,
)

/**
 * Imports the subscriptions.csv produced by Google Takeout.
 *
 * Expected headers (case-insensitive): Channel Id, Channel Url, Channel Title.
 */
class TakeoutImporter(
    private val database: VexoDatabase,
    private val incognito: IncognitoState,
) {
    suspend fun importCsv(csv: String, now: Long = System.currentTimeMillis()): TakeoutImportResult {
        if (incognito.isEnabled) {
            return TakeoutImportResult(imported = 0, skipped = 0, blockedByIncognito = true)
        }

        val rows = Csv.parse(csv).filter { row -> row.any { it.isNotBlank() } }
        if (rows.isEmpty()) return TakeoutImportResult(0, 0)

        val header = rows.first().map(::normalizeHeader)
        val idIndex = header.indexOfFirst { it == "channelid" || it == "id" }
        val urlIndex = header.indexOfFirst { it == "channelurl" || it == "url" }
        val titleIndex = header.indexOfFirst { it == "channeltitle" || it == "title" || it == "name" }
        if (idIndex < 0 && urlIndex < 0) return TakeoutImportResult(0, rows.size - 1)

        var imported = 0
        var skipped = 0
        database.withTransaction {
            rows.drop(1).forEach { row ->
                val channelUrl = row.getOrNull(urlIndex).orEmpty().trim()
                val rawId = row.getOrNull(idIndex).orEmpty().trim()
                val channelId = rawId.ifBlank { channelIdFromUrl(channelUrl) }
                val name = row.getOrNull(titleIndex).orEmpty().trim()

                if (channelId.isBlank() || name.isBlank()) {
                    skipped++
                } else {
                    database.subscriptionDao().upsert(
                        SubscriptionEntity(
                            channelId = channelId,
                            channelUrl = channelUrl.ifBlank { "https://www.youtube.com/channel/$channelId" },
                            name = name,
                            avatarUrl = null,
                            subscribedAt = now,
                            lastCheckedAt = null,
                        ),
                    )
                    imported++
                }
            }
        }
        return TakeoutImportResult(imported, skipped)
    }

    private fun normalizeHeader(value: String): String =
        value.trim().lowercase().filter { it.isLetterOrDigit() }

    private fun channelIdFromUrl(url: String): String {
        val segments = android.net.Uri.parse(url).pathSegments
        val index = segments.indexOf("channel")
        return if (index >= 0 && index + 1 < segments.size) segments[index + 1] else ""
    }
}

internal object Csv {
    /** Minimal RFC 4180 parser: quoted fields, escaped quotes and embedded newlines. */
    fun parse(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0

        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                    field.append('"')
                    i++
                }

                c == '"' -> quoted = !quoted
                !quoted && c == ',' -> {
                    row.add(field.toString())
                    field.clear()
                }

                !quoted && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(field.toString())
                    field.clear()
                    rows.add(row)
                    row = mutableListOf()
                }

                else -> field.append(c)
            }
            i++
        }

        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            rows.add(row)
        }
        return rows
    }
}
