package com.wearfit.app

import com.wearfit.app.data.catalog.ExerciseCatalogFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseNormalizationTest {
    @Test fun searchIgnoresCaseAccentsAndRepeatedWhitespace() {
        assertEquals(
            "flexao de bracos",
            ExerciseCatalogFormatter.normalizeForSearch("  FLEXÃO   de\tBraços  ")
        )
    }

    @Test fun muscleLabelsRestoreAccentsAndHandleUnknownNames() {
        assertEquals("Bíceps", ExerciseCatalogFormatter.formatMuscleLabel("BICEPS"))
        assertEquals("Lombar", ExerciseCatalogFormatter.formatMuscleLabel("inferior-das-costas"))
        assertEquals("Novo grupo", ExerciseCatalogFormatter.formatMuscleLabel("novo-grupo"))
        assertEquals("", ExerciseCatalogFormatter.formatMuscleLabel(" "))
    }

    @Test fun equipmentLabelsIncludeBodyweightAndFreeExerciseFallback() {
        assertEquals("Máquina", ExerciseCatalogFormatter.formatEquipmentLabel("MAQUINA"))
        assertEquals("Peso corporal", ExerciseCatalogFormatter.formatEquipmentLabel("peso-do-corpo"))
        assertEquals("Barra fixa", ExerciseCatalogFormatter.formatEquipmentLabel("barra-fixa"))
        assertEquals("Livre / Outro", ExerciseCatalogFormatter.formatEquipmentLabel(""))
    }
}
