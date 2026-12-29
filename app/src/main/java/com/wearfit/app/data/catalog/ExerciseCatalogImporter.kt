package com.wearfit.app.data.catalog

import android.content.Context
import com.wearfit.app.data.local.ExerciseCatalogEntity
import org.json.JSONArray
import java.text.Normalizer

object ExerciseCatalogFormatter {

    private val combiningMarksRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val whitespaceRegex = Regex("\\s+")

    private val muscleLabels = mapOf(
        "abdominais" to "Abdominais",
        "abdutores" to "Abdutores",
        "adutores" to "Adutores",
        "antebracos" to "Antebraços",
        "biceps" to "Bíceps",
        "dorsais" to "Dorsais",
        "gluteos" to "Glúteos",
        "inferior-das-costas" to "Lombar",
        "isquiotibiais" to "Posteriores",
        "meio-das-costas" to "Costas",
        "ombros" to "Ombros",
        "panturrilhas" to "Panturrilhas",
        "peito" to "Peito",
        "pescoco" to "Pescoço",
        "quadriceps" to "Quadríceps",
        "trapezio" to "Trapézio",
        "triceps" to "Tríceps"
    )

    private val equipmentLabels = mapOf(
        "barra" to "Barra",
        "barra-w" to "Barra W",
        "bola-de-exercicio" to "Bola Suíça",
        "bola-medicinal" to "Medicine Ball",
        "cabo" to "Polia / Cabo",
        "faixas" to "Elástico",
        "halteres" to "Halteres",
        "kettlebell" to "Kettlebell",
        "maquina" to "Máquina",
        "outros" to "Outros",
        "peso-do-corpo" to "Peso corporal",
        "rolo-de-espuma" to "Rolo de espuma"
    )

    fun normalizeForSearch(input: String): String {
        val decomposed = Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
        return combiningMarksRegex
            .replace(decomposed, "")
            .lowercase()
            .replace(whitespaceRegex, " ")
            .trim()
    }

    fun formatMuscleLabel(raw: String): String {
        if (raw.isBlank()) return ""
        return muscleLabels[raw.lowercase()]
            ?: raw.replace('-', ' ').replaceFirstChar { it.uppercase() }
    }

    fun formatEquipmentLabel(raw: String): String {
        if (raw.isBlank()) return "Livre / Outro"
        return equipmentLabels[raw.lowercase()]
            ?: raw.replace('-', ' ').replaceFirstChar { it.uppercase() }
    }
}

class ExerciseCatalogImporter(private val context: Context) {

    fun loadFromAssets(assetName: String = "exercises-ptbr.json"): List<ExerciseCatalogEntity> {
        val jsonText = context.assets.open(assetName).bufferedReader(Charsets.UTF_8).use { it.readText() }
        return parseCatalogJson(jsonText)
    }

    companion object {
        fun parseCatalogJson(jsonText: String): List<ExerciseCatalogEntity> {
            val array = JSONArray(jsonText)
            val result = ArrayList<ExerciseCatalogEntity>(array.length())

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val name = obj.optString("name", "").trim()
                if (id.isEmpty() || name.isEmpty()) continue

                val primaryList = obj.optJSONArray("primaryMuscles").toStringList()
                val secondaryList = obj.optJSONArray("secondaryMuscles").toStringList()
                val instructionsList = obj.optJSONArray("instructions").toStringList()

                val equipment = if (obj.isNull("equipment")) "" else obj.optString("equipment", "").trim()
                val category = if (obj.isNull("category")) "" else obj.optString("category", "").trim()
                val level = if (obj.isNull("level")) "" else obj.optString("level", "").trim()

                result.add(
                    ExerciseCatalogEntity(
                        id = id,
                        name = name,
                        normalizedName = ExerciseCatalogFormatter.normalizeForSearch(name),
                        primaryMuscle = primaryList.firstOrNull().orEmpty(),
                        secondaryMuscles = secondaryList.joinToString(","),
                        equipment = equipment,
                        category = category,
                        level = level,
                        instructions = instructionsList.joinToString("\n")
                    )
                )
            }
            return result
        }

        private fun JSONArray?.toStringList(): List<String> {
            if (this == null) return emptyList()
            val items = ArrayList<String>(length())
            for (i in 0 until length()) {
                val v = optString(i, "").trim()
                if (v.isNotEmpty() && v != "null") {
                    items.add(v)
                }
            }
            return items
        }
    }
}
