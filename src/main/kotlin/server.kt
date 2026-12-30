import com.fasterxml.jackson.databind.MapperFeature
import com.fasterxml.jackson.databind.SerializationFeature
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.http.*
import io.ktor.serialization.jackson.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.util.*
import nest.processHomeAway
import org.slf4j.event.Level


fun main() {
    embeddedServer(Netty, port = 8080, host = "0.0.0.0") {
        module(HttpClient(CIO))
    }.start(wait = true)
}

fun Application.module(client: HttpClient) {
    install(ContentNegotiation) {
        jackson {
            enable(SerializationFeature.INDENT_OUTPUT)
            enable(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS)
        }
    }
    install(CallLogging) {
        level = Level.INFO
    }
    routing {
        patch("/users/{user}/structures/{structure}") {
            val user = call.parameters.getOrFail("user")
            val structureId = call.parameters.getOrFail("structure")
            val structure = call.receive<Structure>()
            val authorization = call.request.headers["authorization"]

            if (authorization == null) {
                call.respond(HttpStatusCode.Unauthorized, error("missing `authorization` header"))
                return@patch
            }

            val result = processHomeAway(
                client = client,
                user = user,
                structureId = structureId,
                structure = structure,
                authorization = authorization
            )

            val status = if (result.status == ResultStatus.SUCCESS) {
                HttpStatusCode.OK
            } else {
                HttpStatusCode.BadRequest
            }

            call.respond(status = status, message = result)
        }
    }
}

fun error(message: String) = ApiResult(status = ResultStatus.FAILURE, message = message)