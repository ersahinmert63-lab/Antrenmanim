package com.antrenmanim.ui

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LottieAssetValidationTest {

    private fun loadRawJson(name: String): JSONObject {
        val candidates = listOf(
            File("src/main/res/raw/$name"),
            File("ui/src/main/res/raw/$name")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Lottie raw asset bulunamadı: $name")
        return JSONObject(file.readText())
    }

    @Test
    fun `lottie celebration dosyasi gecerli bodymovin semasina sahip`() {
        val json = loadRawJson("lottie_celebration.json")
        assertEquals("5.7.4", json.getString("v"))
        assertTrue(json.getInt("fr") >= 30)
        assertTrue(json.getInt("op") > json.getInt("ip"))
        assertTrue(json.getJSONArray("layers").length() >= 3)
    }

    @Test
    fun `lottie empty state dosyasi gecerli bodymovin semasina sahip`() {
        val json = loadRawJson("lottie_empty_state.json")
        assertEquals("5.7.4", json.getString("v"))
        assertTrue(json.getInt("w") > 0)
        assertTrue(json.getInt("h") > 0)
        assertTrue(json.getJSONArray("layers").length() >= 3)
    }
}
