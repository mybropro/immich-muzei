package dev.abdus.apps.immich.data

import dev.abdus.apps.immich.api.ImmichClient
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class ImmichRepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var repository: ImmichRepository

    private val base = ImmichConfig(serverUrl = "http://immich.local", apiKey = "k")
    private val album = "11111111-1111-4111-8111-111111111111"
    private val person = "22222222-2222-4222-8222-222222222222"
    private val tag = "33333333-3333-4333-8333-333333333333"

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        repository = ImmichRepository(ImmichClient.create(server.url("/api/").toString(), "test-key"))
    }

    @After
    fun teardown() { server.shutdown() }

    private fun respond(body: String, code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body))
    }

    private fun asset(id: String) = """{"id":"$id","originalFileName":"$id.jpg"}"""

    private fun nextBody(path: String): JsonObject {
        val request = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals(path, request.path)
        return Json.parseToJsonElement(request.body.readUtf8()).jsonObject
    }

    private fun json(s: String): JsonElement = Json.parseToJsonElement(s)

    @Test
    fun `albums and people are unioned with or, not intersected`() = runBlocking {
        respond("[${asset("a")}]")
        repository.fetchRandomAssets(base.copy(selectedAlbumIds = setOf(album), selectedPersonIds = setOf(person), selectedTagIds = setOf(tag)), size = 6)

        val body = nextBody("/api/search/random")
        val filter = body["filter"]!!.jsonObject
        assertEquals(json("6"), body["size"])
        assertNull(filter["albumIds"])
        assertNull(filter["personIds"])
        assertEquals(json("""[{"albumIds":{"any":["$album"]}},{"personIds":{"any":["$person"]}}]"""), filter["or"])
        assertEquals(json("""{"any":["$tag"]}"""), filter["tagIds"])
        assertEquals(json("""{"eq":"IMAGE"}"""), filter["type"])
        // Deprecated flat params must not be mixed with `filter`.
        listOf("albumIds", "personIds", "tagIds", "type", "isFavorite", "createdAfter", "takenAfter").forEach {
            assertFalse("top-level $it", body.containsKey(it))
        }
    }

    @Test
    fun `a single kind of source needs no or`() = runBlocking {
        respond("[]")
        repository.fetchRandomAssets(base.copy(selectedPersonIds = setOf(person)))
        val filter = nextBody("/api/search/random")["filter"]!!.jsonObject
        assertEquals(json("""{"any":["$person"]}"""), filter["personIds"])
        assertNull(filter["or"])
        assertNull(filter["albumIds"])
    }

    @Test
    fun `taken-since is a full instant on takenAt and favorites is a bool filter`() {
        val filter = ImmichRepository.buildFilter(
            base.copy(filterPresetDaysBack = 7, favoritesOnly = true),
            today = LocalDate.of(2026, 8, 9),
            zone = ZoneId.of("America/New_York")
        )
        assertEquals("2026-08-02T04:00:00Z", filter.takenAt?.gte)
        assertEquals(true, filter.isFavorite?.eq)
    }

    @Test
    fun `no filters selected means the whole library, images only`() {
        val filter = ImmichRepository.buildFilter(base)
        assertNull(filter.albumIds); assertNull(filter.personIds); assertNull(filter.or)
        assertNull(filter.tagIds); assertNull(filter.takenAt); assertNull(filter.isFavorite)
        assertEquals("IMAGE", filter.type?.eq)
    }

    @Test
    fun `exclusion phrase searches with the same filter and drops the matches`() = runBlocking {
        respond("""{"assets":{"items":[{"id":"bath"}],"nextPage":"2"}}""")
        respond("[${asset("bath")},${asset("kept")}]")

        val result = repository.fetchRandomAssets(
            base.copy(selectedAlbumIds = setOf(album), exclusionQuery = "  bath or tub  "), size = 6
        )
        assertEquals(listOf("kept"), result.map { it.id })

        val smart = nextBody("/api/search/smart")
        val random = nextBody("/api/search/random")
        assertEquals(json("\"bath or tub\""), smart["query"])
        assertEquals(json("100"), smart["size"])
        assertEquals(json("1"), smart["page"])
        assertEquals(random["filter"], smart["filter"])
    }

    @Test
    fun `no exclusion phrase skips smart search`() = runBlocking {
        respond("[${asset("a")}]")
        assertEquals(listOf("a"), repository.fetchRandomAssets(base).map { it.id })
        nextBody("/api/search/random")
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `failed smart search does not fall back to unfiltered photos`() = runBlocking {
        respond("""{"message":"Smart search is not enabled"}""", code = 400)
        val error = runCatching { repository.fetchRandomAssets(base.copy(exclusionQuery = "tub")) }.exceptionOrNull()
        assertTrue(error is HttpException)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `people are paged, and hidden or unnamed faces are dropped`() = runBlocking {
        respond("""{"people":[{"id":"p1","name":"Dean"},{"id":"p2","name":""},{"id":"p3","name":"X","isHidden":true}],"hasNextPage":true}""")
        respond("""{"people":[{"id":"p4","name":"Myles"}],"hasNextPage":false}""")

        val people = repository.fetchPeople()
        assertEquals(listOf("Dean", "Myles"), people.map { it.name })
        assertTrue(people.first().thumbnailUrl!!.endsWith("people/p1/thumbnail?apiKey=test-key"))
        assertEquals("/api/people?page=1&size=1000&withHidden=false", server.takeRequest().path)
        assertEquals("/api/people?page=2&size=1000&withHidden=false", server.takeRequest().path)
    }
}
