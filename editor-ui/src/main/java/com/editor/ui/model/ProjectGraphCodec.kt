package com.editor.ui.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Deterministic JSON codec for the immutable [ProjectGraph].
 * Ensures forward/backward compatibility across Layer 2 engines and iOS SwiftUI.
 */
object ProjectGraphCodec {
    val json: Json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun encode(project: ProjectGraph): String = json.encodeToString(project)

    fun decode(payload: String): Result<ProjectGraph> = runCatching {
        val graph = json.decodeFromString<ProjectGraph>(payload)
        require(graph.schemaVersion <= ProjectGraph.CURRENT_SCHEMA_VERSION) {
            "Unsupported schema version: ${graph.schemaVersion}"
        }
        graph
    }
}
