package com.wearfit.app

import com.wearfit.app.data.ai.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CoachUserProfileTest {
    @Test fun extractsPortugueseCues() {
        val profile = WorkoutCoachParser.extractProfileFromUserText(
            "Quero ganhar massa, 4x por semana. Sou intermediário, uso máquinas e tenho dor no joelho e ombro."
        )
        assertEquals(UserTrainingProfile("Hipertrofia", 4, "Intermediário", "Máquinas e polias", "joelho, ombro"), profile)
        assertTrue(profile.hasCoreInfo)
        assertTrue("4d/sem" in profile.toDisplayChips())
    }

    @Test fun handlesAliasesAndBoundaries() {
        assertEquals(UserTrainingProfile("Força", 3, "Iniciante", "Em casa", "Nenhuma"),
            WorkoutCoachParser.extractProfileFromUserText("Nunca treinei, quero força em casa 3 vezes. Sem lesão."))
        assertTrue(WorkoutCoachParser.extractProfileFromUserText("14 dias, 4x12").isEmpty)
        assertEquals("Definição", WorkoutCoachParser.extractProfileFromUserText("Recomposição").goal)
        assertEquals("Emagrecimento", WorkoutCoachParser.extractProfileFromUserText("Quero secar").goal)
    }

    @Test fun shoulderWorkoutIsNotAnInjury() {
        assertNull(WorkoutCoachParser.extractProfileFromUserText("Treino de ombros").limitations)
    }

    @Test fun offlineLearnsAndAsksOnlyForMissingDays() = runBlocking {
        val response = WorkoutCoachService().requestConversationTurn(
            "Quero definir", emptyList(), emptyList(), emptyList(), null, ""
        )
        assertEquals("Definição", response.profileUpdate?.goal)
        assertTrue(response.reply.contains("Quantos dias"))
        assertEquals(1, response.reply.count { it == '?' })
    }

    @Test fun mergePreservesKnownValues() {
        val old = UserTrainingProfile("Força", 5, equipmentFocus = "Halteres")
        assertEquals(old.copy(daysPerWeek = 4), old.mergedWith(UserTrainingProfile(" ", 4)))
    }

    @Test fun parsesPartialJson() {
        val response = WorkoutCoachParser.parseAiJson(
            """{"reply":"Certo","profileUpdate":{"goal":"Força","daysPerWeek":4,"limitations":null}}"""
        )
        assertEquals(UserTrainingProfile("Força", 4), response?.profileUpdate)
    }

    @Test fun offlineAdaptsStoredProfile() = runBlocking {
        val days = List(5) { CoachSuggestedPlan(planName = "Treino $it", exercises = emptyList()) }
        val persona = CoachPersona("1", "Ramon Dino", emptyList(), "BR", "", 5, "", "Plano", "", days)
        val response = WorkoutCoachService().requestConversationTurn(
            "Treinar como Ramon Dino", emptyList(), emptyList(), listOf(persona), null, "",
            userProfile = UserTrainingProfile(daysPerWeek = 3, limitations = "joelho")
        )
        assertEquals(3, response.split?.days?.size)
        assertTrue(response.reply.contains("joelho"))
        assertTrue(response.reply.endsWith("?"))
        assertNull(response.profileUpdate)
    }
}
