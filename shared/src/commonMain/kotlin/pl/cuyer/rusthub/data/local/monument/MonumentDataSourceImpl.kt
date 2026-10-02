package pl.cuyer.rusthub.data.local.monument

import androidx.paging.PagingSource
import database.MonumentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.data.local.mapper.toEntity
import pl.cuyer.rusthub.data.local.mapper.toMonument
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.CctvCamera
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.Monument
import pl.cuyer.rusthub.domain.model.MonumentNpc
import pl.cuyer.rusthub.domain.model.MonumentPuzzle
import pl.cuyer.rusthub.domain.model.MonumentType
import pl.cuyer.rusthub.domain.model.RentingType
import pl.cuyer.rusthub.domain.model.UsableEntity
import pl.cuyer.rusthub.domain.model.VendingShop
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

class MonumentDataSourceImpl(
    db: RustHubDatabase,
    private val json: Json
) : MonumentDataSource, Queries(db) {
    private val monumentDao = db.monumentDao()

    override suspend fun upsertMonuments(monuments: List<Monument>): Boolean =
        withContext(Dispatchers.IO) {
            safeQueryAsync(false) {
                writeTransaction {
                    monuments.forEach { monument ->
                        monumentDao.upsert(
                            MonumentEntity(
                                slug = monument.slug ?: "",
                                name = monument.name,
                                type = monument.attributes?.type?.toDbValue(),
                                iconUrl = monument.iconUrl,
                                mapUrls = monument.mapUrls?.let {
                                    json.encodeToString(ListSerializer(String.serializer()), it)
                                },
                                attributes = monument.attributes?.let { json.encodeToString(it) },
                                spawns = monument.spawns?.let { json.encodeToString(it) },
                                cctv_cameras = monument.cctvCameras?.let {
                                    json.encodeToString(ListSerializer(CctvCamera.serializer()), it)
                                },
                                usable_entities = monument.usableEntities?.let {
                                    json.encodeToString(ListSerializer(UsableEntity.serializer()), it)
                                },
                                blockers = monument.blockers?.let {
                                    json.encodeToString(ListSerializer(UsableEntity.serializer()), it)
                                },
                                npcs = monument.npcs?.let {
                                    json.encodeToString(ListSerializer(MonumentNpc.serializer()), it)
                                },
                                vending_machines = monument.vendingMachines?.let {
                                    json.encodeToString(ListSerializer(VendingShop.serializer()), it)
                                },
                                renting = monument.renting?.let {
                                    json.encodeToString(ListSerializer(RentingType.serializer()), it)
                                },
                                mining = monument.mining?.let { json.encodeToString(it) },
                                puzzles = monument.puzzles?.let {
                                    json.encodeToString(ListSerializer(MonumentPuzzle.serializer()), it)
                                },
                                mechanics = monument.mechanics?.let { json.encodeToString(it) },
                                language = monument.language.toEntity(),
                            )
                        )
                    }
                }
                true
            }
        }

    override suspend fun isEmpty(language: Language): Boolean {
        val updatedLanguage = if (language == Language.POLISH) {
            Language.ENGLISH
        } else {
            language
        }
        return withContext(Dispatchers.IO) {
            safeQueryAsync(true) {
                monumentDao.count(updatedLanguage.toRequiredEntity()) == 0L
            }
        }
    }

    override fun getMonumentsPagingSource(
        name: String?,
        type: MonumentType?,
        language: Language,
    ): PagingSource<Int, MonumentEntity> {
        return monumentDao.findPagedFiltered(
            name = name ?: "",
            type = type?.toDbValue(),
            language = language.toRequiredEntity(),
        )
    }

    override fun getMonumentBySlug(slug: String, language: Language): Flow<Monument?> {
        return monumentDao.observeBySlug(slug = slug, language = language.toRequiredEntity())
            .map { it?.toMonument(json) }
            .flowOn(Dispatchers.Default)
            .catch { e ->
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                throw e
            }
    }

    private fun MonumentType.toDbValue(): String = when (this) {
        MonumentType.SMALL -> "Small"
        MonumentType.SAFE_ZONES -> "Safe Zones"
        MonumentType.OCEANSIDE -> "Oceanside"
        MonumentType.MEDIUM -> "Medium"
        MonumentType.ROADSIDE -> "Roadside"
        MonumentType.OFFSHORE -> "Offshore"
        MonumentType.DEEP_SEA -> "Deep Sea"
        MonumentType.LARGE -> "Large"
    }

}

private fun Language.toRequiredEntity() = requireNotNull(toEntity())
