package com.wearfit.app

import com.wearfit.app.data.ai.WorkoutCoachParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutCoachParserTest {

    @Test fun parsesMultiDaySplitJsonWrappedInMarkdownFence() {
        val raw = """
            ```json
            {
              "reply": "Gostei! A rotina do CR7 tem 5 dias e vocês já têm 2 exercícios em comum.",
              "splitName": "Carteira Cristiano Ronaldo (5 dias)",
              "personaName": "Cristiano Ronaldo",
              "summary": "Força, explosão e core em máquinas",
              "days": [
                {
                  "dayLabel": "Dia 1",
                  "planName": "CR7 — Dia 1: Inferiores",
                  "description": "Explosão",
                  "exercises": [
                    {"name": "Leg Press", "muscleGroup": "Quadríceps", "sets": 4, "reps": "10-12", "restSeconds": 90},
                    {"name": "Cadeira Extensora", "muscleGroup": "Quadríceps", "sets": 99, "reps": "12", "restSeconds": 5}
                  ]
                },
                {
                  "dayLabel": "Dia 2",
                  "planName": "CR7 — Dia 2: Push",
                  "description": "Peito e ombros",
                  "exercises": [
                    {"name": "Supino Máquina Sentado", "muscleGroup": "Peito", "sets": 4, "reps": "8-10", "restSeconds": 90}
                  ]
                }
              ]
            }
            ```
        """.trimIndent()

        val parsed = requireNotNull(WorkoutCoachParser.parseAiJson(raw))
        val split = requireNotNull(parsed.split)
        assertEquals("Carteira Cristiano Ronaldo (5 dias)", split.splitName)
        assertEquals(2, split.days.size)
        assertEquals(15, split.days[0].exercises[1].sets)
        assertEquals(15, split.days[0].exercises[1].restSeconds)
    }

    @Test fun detectsRequestedDaysCountInPortuguesePrompts() {
        assertEquals(4, WorkoutCoachParser.detectRequestedDaysCount("adapta para 4 dias"))
        assertEquals(3, WorkoutCoachParser.detectRequestedDaysCount("só consigo treinar 3x na semana"))
        assertNull(WorkoutCoachParser.detectRequestedDaysCount("quero treinar igual a Gracyanne"))
    }

    @Test fun triggersExplicitWebSearchOnlyWhenUserInsists() {
        assertEquals(true, WorkoutCoachParser.userExplicitlyAskedWebSearch("pesquisa o treino verdadeiro do Fulano"))
        assertEquals(true, WorkoutCoachParser.userExplicitlyAskedWebSearch("busca na internet o treino dele"))
        assertEquals(false, WorkoutCoachParser.userExplicitlyAskedWebSearch("quero treinar igual o Cristiano Ronaldo"))
    }
}
