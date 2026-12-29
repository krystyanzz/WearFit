package com.wearfit.app

import com.wearfit.app.data.catalog.ExerciseCatalogImporter
import com.wearfit.app.ui.components.MovementPattern
import com.wearfit.app.ui.components.MovementPattern.*
import com.wearfit.app.ui.components.MovementPatternMapper.resolve
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class MovementPatternMapperTest {
    private fun checkNames(pattern: MovementPattern, vararg exercises: String) {
        exercises.forEach { assertEquals(it, pattern, resolve(it)) }
    }

    @Test
    fun catalogExercisesReachAllPatternsAndKeepSpecificVariants() {
        val exercises = ExerciseCatalogImporter.parseCatalogJson(
            File("src/main/assets/exercises-ptbr.json").readText()
        )
        val patterns = exercises.associate {
            it.name to resolve(it.name, it.primaryMuscle, it.equipment)
        }
        assertEquals(MovementPattern.entries.toSet(), patterns.values.toSet())
        assertEquals(ROW, patterns["Crucifixo Invertido com Banda"])
        assertEquals(CORE_CRUNCH, patterns["Flexão de Joelhos na Bola Suíça"])
        assertEquals(LEG_EXTENSION_CURL, patterns["Flexão de Pernas com Bola"])
        assertEquals(HIP_THRUST, patterns["Elevação de Quadril no Smith Machine"])
    }

    @Test
    fun virginiaAndLowerBodyPlan() {
        checkNames(HIP_THRUST, "Elevação Pélvica com Barra", "Hip Thrust", "Ponte de Glúteos", "Elevacao de Quadril")
        checkNames(SQUAT, "Agachamento Sumô com Halter", "Agachamento Búlgaro", "Búlgaro",
            "Agachamento Livre com Barra", "Leg Press", "Afundo")
        checkNames(DEADLIFT_HINGE, "Stiff com Barra", "Levantamento Terra Romeno", "Bom Dia")
        checkNames(LEG_EXTENSION_CURL, "Cadeira Abdutora", "Extensão de Pernas", "Mesa Flexora",
            "Cadeira Adutora", "Panturrilha", "Extensora", "Flexão de Pernas em Pé")
    }

    @Test
    fun cbumAndPushPullPlans() {
        checkNames(BENCH_PRESS, "Supino Inclinado com Halteres", "Crucifixo com Halteres", "Flexão",
            "Supino Reto com Barra - Pegada Média", "Supino Inclinado com Barra - Pegada Média")
        checkNames(LAT_PULLDOWN, "Pulldown com Pegada Larga", "Puxada", "Barra Fixa")
        checkNames(ROW, "Remada Curvada com Barra", "Remada Sentada no Pulley")
        checkNames(BICEP_CURL, "Rosca Direta com Barra", "Rosca Martelo", "Flexão de Punho")
        checkNames(TRICEP_EXTENSION, "Tríceps Pulley com Corda", "Tríceps Francês na Polia Deitado", "Francês", "Testa")
        checkNames(OVERHEAD_PRESS, "Desenvolvimento de Ombros com Halteres", "Militar")
        checkNames(LATERAL_RAISE, "Elevação Lateral com Halteres", "Elevação Frontal")
    }

    @Test
    fun accentsWhitespaceAndContext() {
        checkNames(CORE_CRUNCH, "Abdominal", "Prancha", "Crunch", "Abdominal Sentado com Flexão de Joelhos")
        checkNames(HIP_THRUST, "  ELEVAÇÃO    PÉLVICA ", "hip-thrust")
        assertEquals(SQUAT, resolve("Afundo", "Glúteos"))
        assertEquals(ROW, resolve("Exercício livre", "meio-das-costas"))
        assertEquals(LEG_EXTENSION_CURL, resolve("", "Posteriores", "Máquina"))
        assertEquals(DEADLIFT_HINGE, resolve("", "isquiotibiais", "barra"))
    }
}
