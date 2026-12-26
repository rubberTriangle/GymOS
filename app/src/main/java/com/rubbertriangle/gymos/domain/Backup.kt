@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.rubbertriangle.gymos.domain

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.*

val JSON = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true; coerceInputValues = true }

/** Un registro persistido. data es null si está borrado. */
data class Rec(val id: String, val kind: String, val u: Long, val del: Boolean, val data: Any?)

@Suppress("UNCHECKED_CAST")
fun serializerFor(kind: String): KSerializer<Any> = when (kind) {
    "workout", "active" -> Workout.serializer()
    "exercise" -> Exercise.serializer()
    "routine" -> Routine.serializer()
    "body" -> Body.serializer()
    "settings" -> Settings.serializer()
    else -> throw IllegalArgumentException("Tipo de registro desconocido: $kind")
} as KSerializer<Any>

fun encodeData(r: Rec): String = if (r.data == null) "null" else JSON.encodeToString(serializerFor(r.kind), r.data)
fun decodeData(kind: String, json: String): Any? = if (json == "null") null else JSON.decodeFromString(serializerFor(kind), json)

/** Mismo formato que la copia JSON de la versión web. */
fun writeBackup(records: Collection<Rec>): String = buildJsonObject {
    put("app", "gymos"); put("version", 1)
    put("records", buildJsonArray {
        for (r in records) add(buildJsonObject {
            put("id", r.id); put("kind", r.kind); put("u", r.u); put("del", r.del)
            put("data", JSON.parseToJsonElement(encodeData(r)))
        })
    })
}.toString()

/** Lee y valida la copia entera: si algo falla no se importa nada. */
fun readBackup(text: String): List<Rec> {
    val root = try { JSON.parseToJsonElement(text) as JsonObject } catch (e: Exception) { throw IllegalArgumentException(tx("El archivo no es un JSON válido.", "The file is not valid JSON.")) }
    require((root["app"] as? JsonPrimitive)?.content == "gymos" && root["records"] is JsonArray) { tx("No es una copia de GYM OS.", "This is not a GYM OS backup.") }
    return try {
        root["records"]!!.jsonArray.map { el ->
            val o = el.jsonObject
            val kind = o.getValue("kind").jsonPrimitive.content
            val del = o["del"]?.jsonPrimitive?.booleanOrNull ?: false
            val data = o["data"]?.takeIf { it !is JsonNull }
            require(del || data != null)
            serializerFor(kind)
            Rec(o.getValue("id").jsonPrimitive.content, kind, o.getValue("u").jsonPrimitive.double.toLong(), del, if (del) null else decodeData(kind, data.toString()))
        }
    } catch (e: Exception) { throw IllegalArgumentException(tx("La copia está dañada: no se ha importado nada.", "The backup is damaged: nothing was imported.")) }
}
