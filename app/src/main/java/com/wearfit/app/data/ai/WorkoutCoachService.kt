package com.wearfit.app.data.ai

import androidx.compose.runtime.Immutable
import com.wearfit.app.data.catalog.ExerciseCatalogFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

@Immutable
data class CoachSuggestedExercise(
    val name: String,
    val muscleGroup: String,
    val sets: Int = 3,
    val reps: String = "8-12",
    val restSeconds: Int = 90
)

@Immutable
data class CoachSuggestedPlan(
    val planName: String,
    val description: String = "",
    val exercises: List<CoachSuggestedExercise>
)

@Immutable
data class CoachResponse(
    val reply: String,
    val plan: CoachSuggestedPlan? = null,
    val usedRemoteAi: Boolean = false
)

object WorkoutCoachParser {

    fun parseAiJson(rawContent: String): CoachResponse? {
        val cleaned = extractJsonObject(rawContent) ?: return null
        return try {
            val root = JSONObject(cleaned)
            val reply = root.optString("reply", "").trim().ifEmpty { "Treino pronto." }
            val exercisesArr = root.optJSONArray("exercises")
            val exercises = buildList {
                if (exercisesArr != null) {
                    for (i in 0 until exercisesArr.length()) {
                        val item = exercisesArr.optJSONObject(i) ?: continue
                        val name = item.optString("name", "").trim()
                        if (name.isEmpty()) continue
                        add(
                            CoachSuggestedExercise(
                                name = name,
                                muscleGroup = item.optString("muscleGroup", "").trim(),
                                sets = item.optInt("sets", 3).coerceIn(1, 15),
                                reps = item.optString("reps", "8-12").trim().ifEmpty { "8-12" },
                                restSeconds = item.optInt("restSeconds", 90).coerceIn(15, 600)
                            )
                        )
                    }
                }
            }
            val planName = root.optString("planName", "").trim()
            val plan = if (exercises.isNotEmpty() && planName.isNotEmpty()) {
                CoachSuggestedPlan(
                    planName = planName,
                    description = root.optString("description", "").trim(),
                    exercises = exercises
                )
            } else null

            CoachResponse(reply = reply, plan = plan, usedRemoteAi = true)
        } catch (_: Exception) {
            null
        }
    }

    internal fun extractJsonObject(raw: String): String? {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return trimmed.substring(start, end + 1)
    }

    fun matchCuratedPreset(prompt: String): CoachResponse? {
        val norm = ExerciseCatalogFormatter.normalizeForSearch(prompt)
        return when {
            norm.contains("virginia") -> CoachResponse(
                reply = "Treino estilo Virgínia — foco em glúteos e posteriores.",
                plan = CoachSuggestedPlan(
                    planName = "Treino Virgínia — Glúteos",
                    description = "Inferiores e glúteos",
                    exercises = listOf(
                        CoachSuggestedExercise("Elevação Pélvica com Barra", "Glúteos", 4, "10-12", 90),
                        CoachSuggestedExercise("Agachamento Sumô com Halter", "Quadríceps", 4, "10-12", 90),
                        CoachSuggestedExercise("Stiff com Barra", "Posteriores", 4, "10-12", 90),
                        CoachSuggestedExercise("Agachamento Búlgaro", "Glúteos", 3, "10-12", 75),
                        CoachSuggestedExercise("Cadeira Abdutora", "Abdutores", 4, "15", 60),
                        CoachSuggestedExercise("Extensão de Pernas", "Quadríceps", 3, "12-15", 60)
                    )
                )
            )

            norm.contains("cbum") || norm.contains("bumstead") -> CoachResponse(
                reply = "Treino clássico estilo CBum — dorsais e peito pesado.",
                plan = CoachSuggestedPlan(
                    planName = "Treino CBum — Upper Classic",
                    description = "Força e simetria",
                    exercises = listOf(
                        CoachSuggestedExercise("Supino Inclinado com Halteres", "Peito", 4, "8-10", 120),
                        CoachSuggestedExercise("Pulldown com Pegada Larga", "Dorsais", 4, "8-12", 90),
                        CoachSuggestedExercise("Remada Curvada com Barra", "Costas", 4, "8-10", 120),
                        CoachSuggestedExercise("Crucifixo com Halteres", "Peito", 3, "10-12", 75),
                        CoachSuggestedExercise("Elevação Lateral com Halteres", "Ombros", 4, "12-15", 60),
                        CoachSuggestedExercise("Rosca Direta com Barra", "Bíceps", 3, "10-12", 60)
                    )
                )
            )

            norm.contains("gracyanne") -> CoachResponse(
                reply = "Treino intenso de pernas estilo Gracyanne.",
                plan = CoachSuggestedPlan(
                    planName = "Treino Gracyanne — Pernas",
                    description = "Alto volume de inferiores",
                    exercises = listOf(
                        CoachSuggestedExercise("Agachamento Livre com Barra", "Quadríceps", 4, "8-10", 120),
                        CoachSuggestedExercise("Leg Press", "Quadríceps", 4, "12-15", 90),
                        CoachSuggestedExercise("Elevação Pélvica com Barra", "Glúteos", 4, "12", 90),
                        CoachSuggestedExercise("Mesa Flexora", "Posteriores", 4, "12", 75),
                        CoachSuggestedExercise("Extensão de Pernas", "Quadríceps", 4, "15", 60)
                    )
                )
            )

            norm.contains("rapido") || norm.contains("30 min") || norm.contains("35 min") -> CoachResponse(
                reply = "Full body direto ao ponto para 30–35 min.",
                plan = CoachSuggestedPlan(
                    planName = "Express 30 min",
                    description = "Compostos eficientes",
                    exercises = listOf(
                        CoachSuggestedExercise("Agachamento Livre com Barra", "Quadríceps", 3, "8-10", 90),
                        CoachSuggestedExercise("Supino Reto com Barra - Pegada Média", "Peito", 3, "8-10", 75),
                        CoachSuggestedExercise("Remada Sentada no Pulley", "Costas", 3, "10-12", 75),
                        CoachSuggestedExercise("Desenvolvimento de Ombros com Halteres", "Ombros", 3, "10-12", 60)
                    )
                )
            )

            norm.contains("gluteo") || norm.contains("posterior") -> CoachResponse(
                reply = "Ficha focada em glúteo e posterior pronta.",
                plan = CoachSuggestedPlan(
                    planName = "Glúteo & Posterior",
                    description = "Cadeia posterior",
                    exercises = listOf(
                        CoachSuggestedExercise("Elevação Pélvica com Barra", "Glúteos", 4, "8-12", 90),
                        CoachSuggestedExercise("Stiff com Barra", "Posteriores", 4, "8-10", 90),
                        CoachSuggestedExercise("Agachamento Búlgaro", "Glúteos", 3, "10-12", 75),
                        CoachSuggestedExercise("Mesa Flexora", "Posteriores", 3, "12", 60),
                        CoachSuggestedExercise("Cadeira Abdutora", "Abdutores", 3, "15", 60)
                    )
                )
            )

            norm.contains("peito") && norm.contains("triceps") -> CoachResponse(
                reply = "Treino de Peito & Tríceps montado.",
                plan = CoachSuggestedPlan(
                    planName = "Peito & Tríceps",
                    description = "Empurrar",
                    exercises = listOf(
                        CoachSuggestedExercise("Supino Reto com Barra - Pegada Média", "Peito", 4, "8-10", 90),
                        CoachSuggestedExercise("Supino Inclinado com Barra - Pegada Média", "Peito", 3, "10-12", 90),
                        CoachSuggestedExercise("Crucifixo com Halteres", "Peito", 3, "12", 60),
                        CoachSuggestedExercise("Tríceps Pulley com Corda", "Tríceps", 3, "10-12", 60),
                        CoachSuggestedExercise("Tríceps Francês na Polia Deitado", "Tríceps", 3, "10-12", 60)
                    )
                )
            )

            norm.contains("costas") && norm.contains("biceps") -> CoachResponse(
                reply = "Treino de Costas & Bíceps montado.",
                plan = CoachSuggestedPlan(
                    planName = "Costas & Bíceps",
                    description = "Puxar",
                    exercises = listOf(
                        CoachSuggestedExercise("Pulldown com Pegada Larga", "Dorsais", 4, "8-12", 90),
                        CoachSuggestedExercise("Remada Curvada com Barra", "Costas", 4, "8-10", 90),
                        CoachSuggestedExercise("Remada Sentada no Pulley", "Costas", 3, "10-12", 75),
                        CoachSuggestedExercise("Rosca Direta com Barra", "Bíceps", 3, "10-12", 60),
                        CoachSuggestedExercise("Rosca Martelo", "Bíceps", 3, "10-12", 60)
                    )
                )
            )

            else -> null
        }
    }

    fun detectPrimaryMuscleFilter(prompt: String): String? {
        val norm = ExerciseCatalogFormatter.normalizeForSearch(prompt)
        return when {
            norm.contains("peito") -> "peito"
            norm.contains("costa") || norm.contains("dorsal") -> "dorsais"
            norm.contains("biceps") -> "biceps"
            norm.contains("triceps") -> "triceps"
            norm.contains("ombro") || norm.contains("deltoide") -> "ombros"
            norm.contains("perna") || norm.contains("quadriceps") -> "quadriceps"
            norm.contains("gluteo") -> "gluteos"
            norm.contains("posterior") || norm.contains("isquiotibiais") -> "isquiotibiais"
            norm.contains("panturrilha") -> "panturrilhas"
            norm.contains("abdom") -> "abdominais"
            else -> null
        }
    }
}

class WorkoutCoachService {

    suspend fun requestWorkout(
        prompt: String,
        apiKey: String,
        modelId: String = DEFAULT_FREE_MODEL,
        personas: List<CoachPersona> = emptyList()
    ): CoachResponse = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isNotEmpty()) {
            val modelsToTry = listOf(modelId.ifBlank { DEFAULT_FREE_MODEL }, FALLBACK_FREE_MODEL).distinct()
            for (model in modelsToTry) {
                val remote = callOpenRouter(prompt, trimmedKey, model)
                if (remote != null) return@withContext remote
            }
        }

        // Instant lookup across the 100 BR + International athlete/influencer library
        CoachPersonaCatalog.findMatchingPersona(prompt, personas)?.let { persona ->
            return@withContext CoachResponse(
                reply = persona.reply,
                plan = CoachSuggestedPlan(
                    planName = persona.planName,
                    description = persona.tagline,
                    exercises = persona.exercises
                ),
                usedRemoteAi = false
            )
        }

        // Curated general splits fallback
        WorkoutCoachParser.matchCuratedPreset(prompt)
            ?: CoachResponse(
                reply = "Me diga um nome (ex.: Ramon Dino, CBum, Vivi Winkler) ou um grupo muscular.",
                plan = null,
                usedRemoteAi = false
            )
    }

    private fun callOpenRouter(prompt: String, apiKey: String, model: String): CoachResponse? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(OPENROUTER_ENDPOINT)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 35_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("HTTP-Referer", "https://github.com/wearfit-app")
                setRequestProperty("X-Title", "WearFit Coach")
            }

            val payload = JSONObject().apply {
                put("model", model)
                put("temperature", 0.4)
                put("max_tokens", 700)
                put(
                    "messages",
                    JSONArray().apply {
                        put(
                            JSONObject().apply {
                                put("role", "system")
                                put("content", SYSTEM_PROMPT)
                            }
                        )
                        put(
                            JSONObject().apply {
                                put("role", "user")
                                put("content", prompt)
                            }
                        )
                    }
                )
            }

            connection.outputStream.use { os ->
                os.write(payload.toString().toByteArray(Charsets.UTF_8))
            }

            if (connection.responseCode !in 200..299) return null

            val body = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use {
                it.readText()
            }
            val content = JSONObject(body)
                .optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content", "")
                .orEmpty()

            WorkoutCoachParser.parseAiJson(content)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        const val OPENROUTER_ENDPOINT = "https://openrouter.ai/api/v1/chat/completions"
        const val DEFAULT_FREE_MODEL = "qwen/qwen-2.5-72b-instruct:free"
        const val FALLBACK_FREE_MODEL = "openrouter/free"

        private val SYSTEM_PROMPT = """
            Você é um treinador de musculação direto ao ponto no app WearFit.
            Responda APENAS com um objeto JSON válido (sem markdown extra), em português do Brasil:
            {
              "reply": "frase curta (máx. 14 palavras)",
              "planName": "nome curto da ficha",
              "description": "2 a 4 palavras",
              "exercises": [
                {"name": "Nome do exercício em PT-BR", "muscleGroup": "Peito|Costas|Dorsais|Quadríceps|Glúteos|Posteriores|Ombros|Bíceps|Tríceps|Abdominais|Panturrilhas", "sets": 4, "reps": "8-12", "restSeconds": 90}
              ]
            }
            Monte de 4 a 7 exercícios reais e coerentes com o pedido (ex.: treino de celebridade, atleta, objetivo ou tempo).
        """.trimIndent()
    }
}
