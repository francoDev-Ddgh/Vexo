package io.github.francodev_ddgh.vexo.data.backup

import androidx.room.withTransaction
import io.github.francodev_ddgh.vexo.data.IncognitoState
import io.github.francodev_ddgh.vexo.data.db.VexoDatabase
import io.github.francodev_ddgh.vexo.data.db.entity.DislikeEntity
import io.github.francodev_ddgh.vexo.data.db.entity.HistoryEntity
import io.github.francodev_ddgh.vexo.data.db.entity.LikeEntity
import io.github.francodev_ddgh.vexo.data.db.entity.SavedEntity
import io.github.francodev_ddgh.vexo.data.db.entity.SearchHistoryEntity
import io.github.francodev_ddgh.vexo.data.db.entity.SubscriptionEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement

enum class BackupList { HISTORY, LIKES, DISLIKES, SUBSCRIPTIONS, SEARCH_HISTORY, SAVED }

enum class ImportMode { MERGE, REPLACE }

@Serializable
data class BackupEnvelope(
    val app: String = "Vexo",
    val schemaVersion: Int = 1,
    val exportedAt: Long,
    val list: BackupList,
    val records: JsonElement,
)

data class ImportResult(
    val list: BackupList,
    val imported: Int,
    val blockedByIncognito: Boolean = false,
)

/**
 * Exports and imports one local list at a time. The file format is Vexo JSON, not a database dump.
 */
class BackupRepository(
    private val database: VexoDatabase,
    private val incognito: IncognitoState,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun export(list: BackupList, now: Long = System.currentTimeMillis()): String {
        val records: JsonElement = when (list) {
            BackupList.HISTORY -> json.encodeToJsonElement(
                ListSerializer(HistoryEntity.serializer()),
                database.historyDao().getAll(),
            )

            BackupList.LIKES -> json.encodeToJsonElement(
                ListSerializer(LikeEntity.serializer()),
                database.reactionDao().getAllLikes(),
            )

            BackupList.DISLIKES -> json.encodeToJsonElement(
                ListSerializer(DislikeEntity.serializer()),
                database.reactionDao().getAllDislikes(),
            )

            BackupList.SUBSCRIPTIONS -> json.encodeToJsonElement(
                ListSerializer(SubscriptionEntity.serializer()),
                database.subscriptionDao().getAll(),
            )

            BackupList.SEARCH_HISTORY -> json.encodeToJsonElement(
                ListSerializer(SearchHistoryEntity.serializer()),
                database.searchHistoryDao().getAll(),
            )

            BackupList.SAVED -> json.encodeToJsonElement(
                ListSerializer(SavedEntity.serializer()),
                database.savedDao().getAll(),
            )
        }

        return json.encodeToString(
            BackupEnvelope.serializer(),
            BackupEnvelope(exportedAt = now, list = list, records = records),
        )
    }

    fun peekList(text: String): BackupList? = runCatching {
        json.decodeFromString(BackupEnvelope.serializer(), text).list
    }.getOrNull()

    suspend fun importList(text: String, mode: ImportMode = ImportMode.MERGE): ImportResult {        val envelope = json.decodeFromString(BackupEnvelope.serializer(), text)
        require(envelope.app == "Vexo") { "El archivo no es un respaldo de Vexo." }
        require(envelope.schemaVersion == 1) { "Versión de respaldo no compatible." }
        if (incognito.isEnabled) {
            return ImportResult(envelope.list, imported = 0, blockedByIncognito = true)
        }

        val count = database.withTransaction {
            when (envelope.list) {
                BackupList.HISTORY -> {
                    val items = json.decodeFromJsonElement(
                        ListSerializer(HistoryEntity.serializer()),
                        envelope.records,
                    )
                    if (mode == ImportMode.REPLACE) database.historyDao().clear()
                    items.forEach { database.historyDao().upsert(it) }
                    items.size
                }

                BackupList.LIKES -> {
                    val items = json.decodeFromJsonElement(
                        ListSerializer(LikeEntity.serializer()),
                        envelope.records,
                    )
                    if (mode == ImportMode.REPLACE) database.reactionDao().clearLikes()
                    items.forEach { database.reactionDao().upsertLike(it) }
                    items.size
                }

                BackupList.DISLIKES -> {
                    val items = json.decodeFromJsonElement(
                        ListSerializer(DislikeEntity.serializer()),
                        envelope.records,
                    )
                    if (mode == ImportMode.REPLACE) database.reactionDao().clearDislikes()
                    items.forEach { database.reactionDao().upsertDislike(it) }
                    items.size
                }

                BackupList.SUBSCRIPTIONS -> {
                    val items = json.decodeFromJsonElement(
                        ListSerializer(SubscriptionEntity.serializer()),
                        envelope.records,
                    )
                    if (mode == ImportMode.REPLACE) database.subscriptionDao().clear()
                    items.forEach { database.subscriptionDao().upsert(it) }
                    items.size
                }

                BackupList.SEARCH_HISTORY -> {
                    val items = json.decodeFromJsonElement(
                        ListSerializer(SearchHistoryEntity.serializer()),
                        envelope.records,
                    )
                    if (mode == ImportMode.REPLACE) database.searchHistoryDao().clear()
                    items.forEach { database.searchHistoryDao().upsert(it) }
                    items.size
                }

                BackupList.SAVED -> {
                    val items = json.decodeFromJsonElement(
                        ListSerializer(SavedEntity.serializer()),
                        envelope.records,
                    )
                    if (mode == ImportMode.REPLACE) database.savedDao().clear()
                    items.forEach { database.savedDao().upsert(it) }
                    items.size
                }
            }
        }

        return ImportResult(envelope.list, count)
    }
}
