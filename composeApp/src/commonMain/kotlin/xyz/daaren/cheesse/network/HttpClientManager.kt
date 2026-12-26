package xyz.daaren.cheesse.network

import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.KotlinxWebsocketSerializationConverter
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import xyz.daaren.cheesse.api.ServerMessage

val clientJson =
    Json {
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
        ignoreUnknownKeys = true
        serializersModule =
            SerializersModule {
                // Newer servers may send message types this client does not know.
                polymorphic(ServerMessage::class) {
                    defaultDeserializer { ServerMessage.Unknown.serializer() }
                }
            }
    }

fun createHttpClient(baseUrl: String) =
    HttpClient {
        install(ContentNegotiation) {
            json(clientJson)
        }
        install(WebSockets) {
            contentConverter = KotlinxWebsocketSerializationConverter(clientJson)
        }
        defaultRequest {
            url(baseUrl)
        }
    }
