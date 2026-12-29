package com.wearfit.app

import com.wearfit.app.ui.components.MachineMovementMapper.resolveOrNull
import com.wearfit.app.ui.components.MachineMovementPattern
import com.wearfit.app.ui.components.MachineMovementPattern.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MachineMovementMapperTest {
    private fun checkNames(pattern: MachineMovementPattern, vararg names: String) {
        names.forEach { assertEquals(it, pattern, resolveOrNull(it)) }
    }

    @Test fun pulldown() = checkNames(LAT_PULLDOWN_MACHINE,
        "Puxada Frontal", "Pulldown com Pegada Larga", "Puxada na Polia")

    @Test fun pecDeck() = checkNames(PEC_DECK_MACHINE,
        "Voador", "Peck Deck", "Crucifixo na Máquina", "Pec Deck")

    @Test fun legPress() = checkNames(LEG_PRESS_45_MACHINE,
        "Leg Press", "Leg Press 45", "Leg Press 45°", "Leg Press Horizontal")

    @Test fun pushdown() = checkNames(CABLE_TRICEPS_PUSHDOWN,
        "Tríceps Pulley", "Tríceps Pulley com Corda", "Tríceps na Polia", "Tríceps Corda",
        "Tríceps Pulley Máquina", "Tríceps com Barra na Polia Alta")

    @Test fun chestPress() = checkNames(CHEST_PRESS_MACHINE,
        "Supino Máquina", "Supino na Máquina", "Supino Vertical Máquina", "Supino Sentado",
        "Supino Inclinado na Máquina de Alavanca")

    @Test fun row() = checkNames(SEATED_ROW_MACHINE,
        "Remada Máquina", "Remada Sentada na Máquina", "Remada Sentada no Pulley",
        "Remada Baixa", "Remada Articulada", "Remada Unilateral no Pulley Sentado")

    @Test fun hack() = checkNames(HACK_SQUAT_MACHINE,
        "Agachamento Hack", "Hack Machine", "Hack 45", "Agachamento Hack com Postura Fechada")

    @Test fun smith() = checkNames(SMITH_SQUAT, "Smith", "Agachamento no Smith")

    @Test fun extension() = checkNames(LEG_EXTENSION_MACHINE,
        "Cadeira Extensora", "Extensão de Pernas", "Extensora", "EXTENSAO   DE PERNAS Unilateral")

    @Test fun proneCurl() = checkNames(LYING_LEG_CURL_MACHINE,
        "Mesa Flexora", "Flexora Deitada", "Flexão de Pernas Deitado")

    @Test fun seatedCurl() = checkNames(SEATED_LEG_CURL_MACHINE,
        "Cadeira Flexora", "Flexora Sentada", "Flexão de Pernas Sentado")

    @Test fun kickback() = checkNames(CABLE_GLUTE_KICKBACK,
        "Coice na Polia", "Glúteo na Polia", "Glúteo Cabo", "Extensão de Quadril na Polia",
        "Coice com Cabo e uma Perna")

    @Test fun crossover() = checkNames(CABLE_CROSSOVER,
        "Crossover", "Cross Over", "Crucifixo na Polia", "Crucifixo na Polia (Iron Cross)")

    @Test fun shoulderPress() = checkNames(SHOULDER_PRESS_MACHINE,
        "Desenvolvimento Máquina", "Desenvolvimento na Máquina", "Desenvolvimento no Pulley",
        "Desenvolvimento Militar Máquina", "Desenvolvimento de Ombros na Máquina de Alavanca")

    @Test fun preacherCurl() = checkNames(PREACHER_CURL_MACHINE,
        "Rosca Scott", "Rosca na Máquina", "Rosca Máquina", "Rosca Direta Máquina")

    @Test fun crunch() = checkNames(AB_CRUNCH_MACHINE,
        "Máquina de Abdominal", "Abdominal na Máquina", "Abdominal Máquina", "Abdominal na Polia")

    @Test fun metadataDisambiguatesShortNames() {
        assertEquals(CABLE_GLUTE_KICKBACK, resolveOrNull("Coice", "Glúteos", "Polia / Cabo"))
        assertEquals(CHEST_PRESS_MACHINE, resolveOrNull("Supino", "peito", "maquina"))
        assertNull(resolveOrNull("Coice", "Tríceps", "cabo"))
        assertNull(resolveOrNull("Remada Baixa", "costas", "halteres"))
    }

    @Test fun otherMovementsFallThrough() {
        listOf("Supino Reto com Barra", "Rosca Direta com Barra", "Agachamento Livre com Barra",
            "Agachamento Hack com Barra", "Supino no Smith Machine", "Afundo Explosivo no Smith",
            "Rosca Scott com Halteres", "Crucifixo Inverso na Polia", "Crossover Deitado",
            "Remada Alta na Máquina de Alavanca", "Abdominal Infra na Polia",
            "Flexão de Pernas em Pé", "Barra Fixa", "Crucifixo com Halteres", "Voador Inverso",
            "Tríceps Francês na Polia", "Tríceps Testa na Polia", "Tríceps Coice na Polia", ""
        ).forEach { assertNull(it, resolveOrNull(it)) }
    }
}
