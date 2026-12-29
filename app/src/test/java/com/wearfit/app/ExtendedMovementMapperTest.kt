package com.wearfit.app

import com.wearfit.app.ui.components.ExtendedMovementMapper.resolveOrNull
import com.wearfit.app.ui.components.ExtendedMovementPattern
import com.wearfit.app.ui.components.ExtendedMovementPattern.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExtendedMovementMapperTest {
    private fun checkNames(expected: ExtendedMovementPattern, vararg names: String) {
        names.forEach { assertEquals(it, expected, resolveOrNull(it)) }
    }

    @Test
    fun recognizesPortugueseAndEnglishVariants() {
        checkNames(INCLINE_BENCH_PRESS, "Supino Inclinado com Barra", "Supino Inclinado com Halteres")
        checkNames(CHEST_FLY, "Crucifixo com Halteres", "Butterfly", "Peck Deck", "Crossover")
        checkNames(PUSH_UP, "Flexão de Braços", "Push-up", "  FLEXÃO   DE BRAÇOS  ")
        checkNames(LUNGE_SPLIT_SQUAT, "Agachamento Búlgaro", "Afundo com Halteres", "Passada")
        checkNames(LEG_PRESS, "Leg Press", "Leg Press 45°")
        checkNames(CALF_RAISE, "Panturrilha em Pé", "Elevação de Panturrilha", "Gêmeos")
        checkNames(HIP_ABDUCTION, "Cadeira Abdutora", "Abdução de Quadril", "Cadeira Adutora")
        checkNames(FACE_PULL_REAR_DELT, "Face Pull", "Crucifixo Inverso", "Voador Invertido")
        checkNames(SHRUG, "Encolhimento", "Trapézio")
        checkNames(DIP, "Paralelas", "Mergulho", "Dip")
        checkNames(PULL_UP, "Barra Fixa", "Pull-up", "Chin-up")
        checkNames(LEG_RAISE_CORE, "Elevação de Pernas", "Abdominal Infra", "Prancha")
    }

    @Test
    fun prioritizesMovementOverEquipmentAndGenericNames() {
        checkNames(SHRUG, "Encolhimento de Ombros na Máquina de Panturrilha")
        checkNames(CALF_RAISE, "Press de Panturrilha na Máquina de Leg Press")
        checkNames(FACE_PULL_REAR_DELT, "Crucifixo Invertido na Máquina", "Peck Deck Inverso")
        checkNames(LEG_RAISE_CORE, "Elevação de Joelhos/Quadril nas Barras Paralelas")
        assertEquals(PUSH_UP, resolveOrNull("Flexão Unilateral", "Peito"))
        assertEquals(HIP_ABDUCTION, resolveOrNull("Adutora", equipment = "Máquina"))
    }

    @Test
    fun preservesBasePatternsAndUnrelatedNames() {
        listOf(
            "Elevação Pélvica com Barra", "Supino Reto com Barra", "Agachamento Livre com Barra",
            "Levantamento Terra", "Desenvolvimento com Halteres", "Puxada na Polia",
            "Remada Curvada", "Rosca Direta com Barra", "Tríceps Testa", "Elevação Lateral",
            "Flexão de Pernas", "Abdominal Tradicional", "Flexão de Punho", "Abdução de Ombros",
            "Alongamento de Panturrilha", "Pullover", "Remada para Trapézio", ""
        ).forEach { assertNull(it, resolveOrNull(it)) }
        assertNull(resolveOrNull("Remada Alta", "Trapézio", "Barra"))
        assertNull(resolveOrNull("Supino Reto", "Peito", "Máquina"))
    }
}
