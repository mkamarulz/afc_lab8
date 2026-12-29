package com.example.data

import com.example.model.Station

/**
 * Lightweight pure-JVM parser for assets/stations.json so unit tests run directly on the JVM
 * without requiring Android's mocked org.json runtime.
 */
object StationJsonParser {
    private val OBJECT_REGEX = Regex("\\{[^}]*\\}")
    private val CODE_REGEX = Regex("\"code\"\\s*:\\s*\"([^\"]+)\"")
    private val NAME_REGEX = Regex("\"name\"\\s*:\\s*\"([^\"]+)\"")

    fun parse(jsonText: String): List<Station> {
        val matches = OBJECT_REGEX.findAll(jsonText).toList()
        require(matches.isNotEmpty()) { "stations.json contains no station entries" }

        return matches.mapIndexed { index, match ->
            val obj = match.value
            val code = CODE_REGEX.find(obj)?.groupValues?.get(1)?.trim()
                ?: error("Missing station code at index $index")
            val name = NAME_REGEX.find(obj)?.groupValues?.get(1)?.trim()
                ?: error("Missing station name at index $index")
            Station(index = index, code = code, name = name)
        }
    }

    fun filterStations(stations: List<Station>, query: String): List<Station> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return stations
        return stations.filter { station ->
            station.code.contains(trimmed, ignoreCase = true) ||
                station.name.contains(trimmed, ignoreCase = true)
        }
    }
}
