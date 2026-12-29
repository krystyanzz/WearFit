package com.wearfit.app

import com.wearfit.app.data.ai.CoachPersonaCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CoachPersonaCatalogTest {

    private fun loadAssetPersonas() =
        CoachPersonaCatalog.parseJson(File("src/main/assets/coach-personas.json").readText(Charsets.UTF_8))

    @Test fun catalogContains100BalancedBrazilianAndInternationalPersonas() {
        val personas = loadAssetPersonas()
        assertEquals(100, personas.size)
        assertEquals(50, personas.count { it.region == "BR" })
        assertEquals(50, personas.count { it.region == "INTL" })
        assertTrue(personas.all { it.exercises.size >= 5 })
    }

    @Test fun matchesByNameOrAliasAccentInsensitively() {
        val personas = loadAssetPersonas()
        assertEquals("virginia-fonseca", CoachPersonaCatalog.findMatchingPersona("quero copiar o treino da virginia", personas)?.id)
        assertEquals("ramon-dino", CoachPersonaCatalog.findMatchingPersona("treino do dino", personas)?.id)
        assertEquals("chris-bumstead", CoachPersonaCatalog.findMatchingPersona("treino do cbum", personas)?.id)
        assertEquals("leanbeefpatty", CoachPersonaCatalog.findMatchingPersona("quero treinar igual a patty", personas)?.id)
        assertEquals("sam-sulek", CoachPersonaCatalog.findMatchingPersona("monta treino do sulek", personas)?.id)
    }

    @Test fun dynamicSuggestionsMixBrazilianAndInternationalAndRotate() {
        val personas = loadAssetPersonas()
        val batchA = CoachPersonaCatalog.pickDynamicSuggestions(personas, count = 8, seed = 101L)
        val batchB = CoachPersonaCatalog.pickDynamicSuggestions(personas, count = 8, seed = 202L)
        assertEquals(8, batchA.size)
        assertTrue(batchA.any { it.region == "BR" })
        assertTrue(batchA.any { it.region == "INTL" })
        assertNotNull(batchA.first().promptHint)
        assertTrue(batchA.map { it.id } != batchB.map { it.id })
    }
}
