package com.wearfit.app

import com.wearfit.app.data.ai.CoachPersonaCatalog
import com.wearfit.app.data.ai.CoachSplitComparator
import com.wearfit.app.data.local.ExerciseTemplateEntity
import com.wearfit.app.data.local.WorkoutPlanEntity
import com.wearfit.app.data.local.WorkoutPlanWithExercises
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CoachPersonaCatalogTest {

    private fun loadAssetPersonas() =
        CoachPersonaCatalog.parseJson(File("src/main/assets/coach-personas.json").readText(Charsets.UTF_8))

    @Test fun catalogContains100BalancedMultiDayMachineSplits() {
        val personas = loadAssetPersonas()
        assertEquals(100, personas.size)
        assertEquals(50, personas.count { it.region == "BR" })
        assertEquals(50, personas.count { it.region == "INTL" })
        assertTrue(personas.all { it.days.size in 3..6 })
        assertTrue(personas.any { it.days.size == 3 })
        assertTrue(personas.all { p -> p.days.all { it.exercises.size >= 5 } })

        val gracyanne = personas.first { it.id == "gracyanne-barbosa" }
        assertEquals(5, gracyanne.days.size)
        val cr7 = personas.first { it.id == "cristiano-ronaldo" }
        assertEquals(5, cr7.days.size)
        val cbum = personas.first { it.id == "chris-bumstead" }
        assertEquals(6, cbum.days.size)
    }

    @Test fun comparesUserCurrentSplitWithAthleteSplitAndBuildsConversationalReply() {
        val personas = loadAssetPersonas()
        val gracyanne = requireNotNull(CoachPersonaCatalog.findMatchingPersona("quero treinar igual a Gracyanne", personas))

        val userPlans = listOf(
            WorkoutPlanWithExercises(
                plan = WorkoutPlanEntity(id = 1, name = "Treino A"),
                exercises = listOf(
                    ExerciseTemplateEntity(planId = 1, name = "Leg Press"),
                    ExerciseTemplateEntity(planId = 1, name = "Extensão de Pernas")
                )
            ),
            WorkoutPlanWithExercises(
                plan = WorkoutPlanEntity(id = 2, name = "Treino B"),
                exercises = listOf(ExerciseTemplateEntity(planId = 2, name = "Remada Sentada no Pulley"))
            ),
            WorkoutPlanWithExercises(
                plan = WorkoutPlanEntity(id = 3, name = "Treino C"),
                exercises = listOf(ExerciseTemplateEntity(planId = 3, name = "Supino Reto com Barra"))
            )
        )

        val split = gracyanne.toWorkoutSplit()
        val cmp = CoachSplitComparator.compare(userPlans, split)
        assertEquals(3, cmp.userDaysCount)
        assertEquals(5, cmp.targetDaysCount)
        assertTrue(cmp.commonExercises.size >= 3)

        val reply = CoachSplitComparator.buildConversationalReply(gracyanne.name, gracyanne.tagline, cmp)
        assertTrue(reply.contains("5 dias"))
        assertTrue(reply.contains("3 dias"))
        assertTrue(reply.contains("em comum"))
    }

    @Test fun adaptsMultiDaySplitToRequestedDaysCount() {
        val personas = loadAssetPersonas()
        val cbum = personas.first { it.id == "chris-bumstead" }.toWorkoutSplit()
        val adapted = CoachSplitComparator.adaptSplitToDays(cbum, 4)
        assertEquals(4, adapted.days.size)
        assertEquals(listOf("Dia 1", "Dia 2", "Dia 3", "Dia 4"), adapted.days.map { it.dayLabel })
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
