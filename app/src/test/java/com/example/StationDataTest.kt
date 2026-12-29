package com.example

import com.example.data.StationJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StationDataTest {

    private fun loadStationsJson(): String {
        val candidates = listOf(
            File("src/main/assets/stations.json"),
            File("app/src/main/assets/stations.json"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate assets/stations.json from ${File(".").absolutePath}")
        return file.readText()
    }

    @Test
    fun `stations json has exactly 36 unique entries in exact order with intentional gaps`() {
        val stations = StationJsonParser.parse(loadStationsJson())
        assertEquals(36, stations.size)

        val codes = stations.map { it.code }
        assertEquals("All station codes must be unique", 36, codes.toSet().size)

        // Ensure intentional gaps are NOT present
        val forbidden = listOf("PY02", "PY25", "PY26", "PY30", "PY35")
        forbidden.forEach { gapCode ->
            assertFalse("Must not contain excluded code $gapCode", codes.contains(gapCode))
        }

        val expected = listOf(
            "PY01" to "Kwasa Damansara",
            "PY03" to "Kampung Selamat",
            "PY04" to "Sungai Buloh",
            "PY05" to "Damansara Damai",
            "PY06" to "Sri Damansara Barat",
            "PY07" to "Sri Damansara Sentral",
            "PY08" to "Sri Damansara Timur",
            "PY09" to "Metro Prima",
            "PY10" to "Kepong Baru",
            "PY11" to "Jinjang",
            "PY12" to "Sri Delima",
            "PY13" to "Kampung Batu",
            "PY14" to "Kentonmen",
            "PY15" to "Jalan Ipoh",
            "PY16" to "Sentul Barat",
            "PY17" to "Titiwangsa",
            "PY18" to "Hospital Kuala Lumpur",
            "PY19" to "Raja Uda",
            "PY20" to "Ampang Park",
            "PY21" to "Persiaran KLCC",
            "PY22" to "Conlay",
            "PY23" to "Tun Razak Exchange",
            "PY24" to "Chan Sow Lin",
            "PY27" to "Kuchai",
            "PY28" to "Taman Naga Emas",
            "PY29" to "Sungai Besi",
            "PY31" to "Serdang Raya Utara",
            "PY32" to "Serdang Raya Selatan",
            "PY33" to "Serdang Jaya",
            "PY34" to "UPM",
            "PY36" to "Taman Equine",
            "PY37" to "Putra Permai",
            "PY38" to "16 Sierra",
            "PY39" to "Cyberjaya Utara",
            "PY40" to "Cyberjaya City Centre",
            "PY41" to "Putrajaya Sentral",
        )

        expected.forEachIndexed { idx, (code, name) ->
            assertEquals("Index mismatch at $idx", idx, stations[idx].index)
            assertEquals("Code mismatch at $idx", code, stations[idx].code)
            assertEquals("Name mismatch at $idx", name, stations[idx].name)
        }
    }

    @Test
    fun `station search matches code and name case insensitively`() {
        val stations = StationJsonParser.parse(loadStationsJson())
        assertEquals(36, StationJsonParser.filterStations(stations, "   ").size)

        val byCode = StationJsonParser.filterStations(stations, "py23")
        assertEquals(1, byCode.size)
        assertEquals("Tun Razak Exchange", byCode.first().name)

        val byName = StationJsonParser.filterStations(stations, "cyberjaya")
        assertEquals(2, byName.size)
        assertTrue(byName.any { it.code == "PY39" })
        assertTrue(byName.any { it.code == "PY40" })
    }
}
