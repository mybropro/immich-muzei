package dev.abdus.apps.immich.data

import dev.abdus.apps.immich.api.BoolFilterRequest
import dev.abdus.apps.immich.api.DateFilterRequest
import dev.abdus.apps.immich.api.IdsFilterRequest
import dev.abdus.apps.immich.api.ImmichAsset
import dev.abdus.apps.immich.api.ImmichClient
import dev.abdus.apps.immich.api.SearchFilterRequest
import dev.abdus.apps.immich.api.SearchRandomRequest
import dev.abdus.apps.immich.api.SmartSearchRequest
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class ImmichRepository(private val client: ImmichClient) {
    companion object {
        // Immich's /search/random "size" accepts at most 1000 results per request.
        const val MAX_RANDOM_ASSETS = 1000

        // How many of the closest Smart Search matches an exclusion phrase removes.
        const val EXCLUSION_MATCHES = 100

        private const val PEOPLE_PAGE_SIZE = 1000
        private const val MAX_PEOPLE_PAGES = 10

        /**
         * Search filter for the configured selections. Empty selections mean no filter; multiple
         * selections of one kind match any of them. Immich ANDs different fields, so selected albums
         * and selected people are combined with `or` to get photos from either, not only both.
         */
        fun buildFilter(config: ImmichConfig, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): SearchFilterRequest {
            val albums = config.selectedAlbumIds.takeIf { it.isNotEmpty() }?.let { IdsFilterRequest(any = it.sorted()) }
            val people = config.selectedPersonIds.takeIf { it.isNotEmpty() }?.let { IdsFilterRequest(any = it.sorted()) }
            val tags = config.selectedTagIds.takeIf { it.isNotEmpty() }?.let { IdsFilterRequest(any = it.sorted()) }
            val takenAt = config.filterPresetDaysBack?.let { days ->
                // Midnight local time, as an instant; the API rejects date-only strings.
                val start = today.minusDays(days.toLong()).atStartOfDay(zone).toInstant()
                DateFilterRequest(gte = DateTimeFormatter.ISO_INSTANT.format(start))
            }
            val bothSources = albums != null && people != null
            return SearchFilterRequest(
                albumIds = albums.takeUnless { bothSources },
                personIds = people.takeUnless { bothSources },
                or = if (bothSources) listOf(
                    SearchFilterRequest(albumIds = albums, type = null),
                    SearchFilterRequest(personIds = people, type = null),
                ) else null,
                tagIds = tags,
                isFavorite = if (config.favoritesOnly) BoolFilterRequest(eq = true) else null,
                takenAt = takenAt,
            )
        }
    }

    suspend fun fetchAlbums(): List<ImmichAlbumUiModel> =
        client.getAlbums().map { album ->
            ImmichAlbumUiModel(
                id = album.id,
                title = album.albumName,
                coverUrl = album.albumThumbnailAssetId?.let(client::buildAssetThumbnailUrl),
                assetCount = album.assetCount,
                updatedAt = album.updatedAt,
                lastModifiedAssetTimestamp = album.lastModifiedAssetTimestamp
            )
        }

    suspend fun fetchTags(): List<ImmichTagUiModel> =
        client.getTags().map { ImmichTagUiModel(id = it.id, name = it.name) }

    /** Every named, visible person. Unnamed faces can't be picked by name, so they're dropped. */
    suspend fun fetchPeople(): List<ImmichPersonUiModel> {
        val people = mutableListOf<ImmichPersonUiModel>()
        for (page in 1..MAX_PEOPLE_PAGES) {
            val response = client.getPeople(page = page, size = PEOPLE_PAGE_SIZE)
            response.people
                .filter { !it.isHidden && it.name.isNotBlank() }
                .mapTo(people) { ImmichPersonUiModel(it.id, it.name, client.buildPersonThumbnailUrl(it.id)) }
            if (!response.hasNextPage) break
        }
        return people
    }

    /**
     * Random assets matching the configured filters. With an exclusion phrase set, the closest
     * [EXCLUSION_MATCHES] Smart Search matches (within the same filters) are removed from the result.
     */
    suspend fun fetchRandomAssets(
        config: ImmichConfig,
        size: Int = MAX_RANDOM_ASSETS
    ): List<ImmichAsset> {
        val filter = buildFilter(config)
        val query = config.exclusionQuery.trim()
        // Searched first: if Smart Search fails, this throws rather than silently showing excluded photos.
        val excludedIds = if (query.isEmpty()) emptySet() else {
            client.searchSmart(SmartSearchRequest(query = query, size = EXCLUSION_MATCHES, filter = filter))
                .assets.items.mapTo(HashSet()) { it.id }
        }
        val assets = client.getRandomAssets(SearchRandomRequest(size = size, filter = filter))
        return if (excludedIds.isEmpty()) assets else assets.filter { it.id !in excludedIds }
    }
}
