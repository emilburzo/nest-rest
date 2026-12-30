import com.google.protobuf.Any
import com.google.rpc.Status
import io.ktor.client.*
import io.ktor.client.engine.mock.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import nest.trait.occupancy.OccupancyOuterClass.StructureModeTrait.StructureMode
import nest.trait.occupancy.OccupancyOuterClass.StructureModeTrait.StructureModeChangeRequest
import nest.trait.occupancy.OccupancyOuterClass.StructureModeTrait.StructureModeReason
import nestlabs.gateway.v1.V1
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class ServerTest {
    private val accepted = answer(Status.getDefaultInstance())

    // Nest's answer holds the status where the schema has the trait operation
    private fun answer(status: Status): ByteArray = V1.ResourceCommandResponse.newBuilder()
        .addTraitOperations(V1.TraitOperation.parseFrom(status.toByteArray()))
        .build().toByteArray()

    private class Result(val status: HttpStatusCode, val body: String, val sent: List<HttpRequestData>)

    private fun patch(
        body: String,
        authorization: String? = "Basic token",
        nestStatus: HttpStatusCode = HttpStatusCode.OK,
        nestAnswer: ByteArray = accepted
    ): Result {
        val nest = MockEngine { respond(nestAnswer, nestStatus) }
        lateinit var result: Result
        testApplication {
            application { module(HttpClient(nest)) }
            val response = client.patch("/users/U1/structures/S1") {
                contentType(ContentType.Application.Json)
                authorization?.let { header(HttpHeaders.Authorization, it) }
                setBody(body)
            }
            result = Result(response.status, response.bodyAsText(), nest.requestHistory)
        }
        return result
    }

    private fun sentMode(result: Result): StructureModeChangeRequest {
        val request = V1.ResourceCommandRequest.parseFrom((result.sent.single().body as io.ktor.http.content.OutgoingContent.ByteArrayContent).bytes())
        assertEquals("STRUCTURE_S1", request.resourceRequest.resourceId)
        val command = request.resourceCommandsList.single()
        assertEquals("structure_mode", command.traitLabel)
        val any: Any = command.command
        assertEquals("type.nestlabs.com/nest.trait.occupancy.StructureModeTrait.StructureModeChangeRequest", any.typeUrl)
        return StructureModeChangeRequest.parseFrom(any.value)
    }

    @Test
    fun `sends the mode to Nest`() {
        for ((json, mode) in listOf(
            "home" to StructureMode.STRUCTURE_MODE_HOME,
            "AWAY" to StructureMode.STRUCTURE_MODE_AWAY
        )) {
            val result = patch("""{"mode":"$json"}""")

            assertEquals(HttpStatusCode.OK, result.status)
            assertContains(result.body, "\"SUCCESS\"")
            val change = sentMode(result)
            assertEquals(mode, change.structureMode)
            assertEquals(StructureModeReason.STRUCTURE_MODE_REASON_EXPLICIT_INTENT, change.reason)
            assertEquals("U1", change.userId.resourceId)
        }
    }

    @Test
    fun `sends the headers Nest expects`() {
        val request = patch("""{"mode":"home"}""").sent.single()

        assertEquals(RESOURCE_API_SEND_COMMAND_ENDPOINT, request.url.toString())
        assertEquals("Basic token", request.headers["Authorization"])
        assertEquals("true", request.headers["X-Accept-Response-Streaming"])
        assertEquals(USER_AGENT, request.headers["User-Agent"])
        assertEquals("application/x-protobuf", (request.headers["Content-Type"] ?: request.body.contentType).toString())
    }

    @Test
    fun `passes on Nest's refusal`() {
        val refusal = answer(Status.newBuilder().setCode(7).setMessage("User does not have permission").build())
        val result = patch("""{"mode":"home"}""", nestAnswer = refusal)

        assertEquals(HttpStatusCode.BadRequest, result.status)
        assertContains(result.body, "User does not have permission")
    }

    @Test
    fun `an HTTP error from Nest is not a success`() {
        val result = patch("""{"mode":"home"}""", nestStatus = HttpStatusCode.Unauthorized)

        assertEquals(HttpStatusCode.InternalServerError, result.status)
    }

    @Test
    fun `needs the authorization header`() {
        val result = patch("""{"mode":"home"}""", authorization = null)

        assertEquals(HttpStatusCode.Unauthorized, result.status)
        assertEquals(0, result.sent.size)
    }
}
