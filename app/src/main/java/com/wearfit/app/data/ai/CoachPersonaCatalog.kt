package com.wearfit.app.data.ai

import android.content.Context
import androidx.compose.runtime.Immutable
import com.wearfit.app.data.catalog.ExerciseCatalogFormatter
import org.json.JSONArray

@Immutable
data class CoachPersona(
    val id: String,
    val name: String,
    val aliases: List<String>,
    val region: String,
    val tagline: String,
    val promptHint: String,
    val planName: String,
    val reply: String,
    val exercises: List<CoachSuggestedExercise>
)

class CoachPersonaCatalog(private val context: Context) {

    @Volatile
    private var cached: List<CoachPersona>? = null

    fun loadAll(assetName: String = "coach-personas.json"): List<CoachPersona> {
        cached?.let { return it }
        val text = context.assets.open(assetName).bufferedReader(Charsets.UTF_8).use { it.readText() }
        return parseJson(text).also { cached = it }
    }

    companion object {
        fun parseJson(jsonText: String): List<CoachPersona> {
            val array = JSONArray(jsonText)
            val result = ArrayList<CoachPersona>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val name = obj.optString("name", "").trim()
                if (id.isEmpty() || name.isEmpty()) continue

                val aliasesArr = obj.optJSONArray("aliases")
                val aliases = buildList {
                    if (aliasesArr != null) {
                        for (a in 0 until aliasesArr.length()) {
                            val v = aliasesArr.optString(a, "").trim()
                            if (v.isNotEmpty()) add(v)
                        }
                    }
                }

                val exArr = obj.optJSONArray("exercises")
                val exercises = buildList {
                    if (exArr != null) {
                        for (e in 0 until exArr.length()) {
                            val exObj = exArr.optJSONObject(e) ?: continue
                            val exName = exObj.optString("name", "").trim()
                            if (exName.isEmpty()) continue
                            add(
                                CoachSuggestedExercise(
                                    name = exName,
                                    muscleGroup = exObj.optString("muscleGroup", "").trim(),
                                    sets = exObj.optInt("sets", 3).coerceIn(1, 15),
                                    reps = exObj.optString("reps", "8-12").trim().ifEmpty { "8-12" },
                                    restSeconds = exObj.optInt("restSeconds", 90).coerceIn(15, 600)
                                )
                            )
                        }
                    }
                }

                result.add(
                    CoachPersona(
                        id = id,
                        name = name,
                        aliases = aliases,
                        region = obj.optString("region", "BR"),
                        tagline = obj.optString("tagline", ""),
                        promptHint = obj.optString("promptHint", "Quero treinar como $name"),
                        planName = obj.optString("planName", "Treino $name"),
                        reply = obj.optString("reply", "Treino inspirado em $name pronto."),
                        exercises = exercises
                    )
                )
            }
            return result
        }

        fun findMatchingPersona(prompt: String, personas: List<CoachPersona>): CoachPersona? {
            val normPrompt = ExerciseCatalogFormatter.normalizeForSearch(prompt)
            if (normPrompt.isBlank()) return null

            // Prefer exact full name or longest alias match so short aliases don't falsely match words
            val paddedPrompt = " $normPrompt "
            var bestMatch: Pair<CoachPersona, Int>? = null

            for (persona in personas) {
                val terms = buildList {
                    add(ExerciseCatalogFormatter.normalizeForSearch(persona.name))
                    persona.aliases.forEach { add(ExerciseCatalogFormatter.normalizeForSearch(it)) }
                }.filter { it.length >= 2 }

                for (term in terms) {
                    val matched = if (term.length <= 3) {
                        paddedPrompt.contains(" $term ")
                    } else {
                        normPrompt.contains(term)
                    }
                    if (matched) {
                        val score = term.length
                        if (bestMatch == null || score > bestMatch.second) {
                            bestMatch = persona to score
                        }
                    }
                }
            }
            return bestMatch?.first
        }

        fun pickDynamicSuggestions(
            personas: List<CoachPersona>,
            count: Int = 8,
            seed: Long = System.currentTimeMillis()
        ): List<CoachPersona> {
            if (personas.isEmpty()) return emptyList()
            val br = personas.filter { it.region == "BR" }
            val intl = personas.filter { it.region != "BR" }
            val rng = java.util.Random(seed)
            val mixed = buildList {
                val brShuffled = br.shuffled(rng)
                val intlShuffled = intl.shuffled(rng)
                val half = count / 2
                for (i in 0 until maxOf(half, count - half)) {
                    brShuffled.getOrNull(i)?.let(::add)
                    intlShuffled.getOrNull(i)?.let(::add)
                }
            }
            return mixed.distinctBy { it.id }.take(count)
        }
    }
}
