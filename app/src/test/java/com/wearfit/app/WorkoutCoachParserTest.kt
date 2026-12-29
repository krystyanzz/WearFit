package com.wearfit.app

import com.wearfit.app.data.ai.WorkoutCoachParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutCoachParserTest {

    @Test fun parsesJsonWrappedInMarkdownFence() {
        val raw = """
            ```json
            {
              "reply": "Treino da Virgínia pronto.",
              "planName": "Virgínia Glúteos",
              "description": "Foco em glúteos",
              "exercises": [
                {"name": "Elevação Pélvica", "muscleGroup": "Glúteos", "sets": 4, "reps": "10-12", "restSeconds": 90},
                {"name": "Stiff", "muscleGroup": "Posteriores", "sets": 99, "reps": "10", "restSeconds": 5}
              ]
            }
            ```
        """.trimIndent()

        val parsed = requireNotNull(WorkoutCoachParser.parseAiJson(raw))
        val plan = requireNotNull(parsed.plan)
        assertEquals("Treino da Virgínia pronto.", parsed.reply)
        assertEquals("Virgínia Glúteos", plan.planName)
        assertEquals(2, plan.exercises.size)
        assertEquals(15, plan.exercises[1].sets)
        assertEquals(15, plan.exercises[1].restSeconds)
    }

    @Test fun matchesCuratedCelebrityPresetsAccentInsensitively() {
        val virginia = WorkoutCoachParser.matchCuratedPreset("Quero copiar o treino da Virgínia")
        assertNotNull(virginia?.plan)
        assertTrue(requireNotNull(virginia?.plan).exercises.size >= 5)

        val cbum = WorkoutCoachParser.matchCuratedPreset("monta o treino do CBum")
        assertNotNull(cbum?.plan)

        assertNull(WorkoutCoachParser.matchCuratedPreset("oi tudo bem"))
    }
}
