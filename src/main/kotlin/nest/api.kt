package nest

import ApiResult
import RESOURCE_API_SEND_COMMAND_ENDPOINT
import ResultStatus
import USER_AGENT
import com.google.rpc.Status
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.*
import io.ktor.client.request.*
import nestlabs.gateway.v1.V1

suspend fun sendCommand(
    client: HttpClient,
    resourceCommandRequest: V1.ResourceCommandRequest,
    authorization: String
): ApiResult {
    val response = client.post(RESOURCE_API_SEND_COMMAND_ENDPOINT) {
        expectSuccess = true // an error page isn't an answer: without this, it could be read as a success
        header("Content-Type", "application/x-protobuf")
        header("X-Accept-Response-Streaming", "true")
        header("User-Agent", USER_AGENT)
        header("Authorization", authorization)
        setBody(resourceCommandRequest.toByteArray())
    }

    return parseResponse(response.body())
}

private fun parseResponse(response: ByteArray): ApiResult {
    val resourceCommandResponse = V1.ResourceCommandResponse.parseFrom(response)
    val status = Status.parseFrom(resourceCommandResponse.traitOperationsList[0].toByteArray())
    return if (status.message.isNullOrEmpty()) {
        ApiResult(status = ResultStatus.SUCCESS)
    } else {
        ApiResult(status = ResultStatus.FAILURE, message = status.message)
    }
}