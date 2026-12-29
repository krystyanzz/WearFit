package com.wearfit.app.data.ai

import com.wearfit.app.data.catalog.ExerciseCatalogFormatter
import com.wearfit.app.data.local.WorkoutPlanWithExercises
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

object WorkoutCoachParser {
    fun normalizeProxyEndpoint(baseUrl: String): String? {
        val base = baseUrl.trim().trimEnd('/')
        val uri = runCatching { URI(base) }.getOrNull() ?: return null
        if (uri.scheme?.lowercase() !in setOf("http", "https") || uri.host.isNullOrBlank() ||
            uri.userInfo != null || uri.query != null || uri.fragment != null ||
            uri.port == 0 || uri.port > 65535
        ) return null
        return if (base.endsWith("/v1/coach")) base else "$base/v1/coach"
    }

    fun parseProxyResponse(status: Int, body: String): CoachResponse? {
        val json = runCatching { JSONObject(body) }.getOrNull()
        return when (status) {
            200 -> (json?.opt("content") as? String)?.let(::parseAssistantContent)
            429 -> CoachResponse(
                reply = (json?.opt("message") as? String)?.trim().orEmpty().ifBlank {
                    "Limite diário de mensagens online atingido. Continuo aqui com as 100 carteiras offline!"
                }
            )
            else -> null
        }
    }

    internal fun parseAssistantContent(content: String): CoachResponse? =
        parseAiJson(content) ?: content.trim().takeIf { it.isNotEmpty() }?.let {
            CoachResponse(reply = it, usedRemoteAi = true)
        }


    fun extractProfileFromUserText(text: String): UserTrainingProfile {
        val norm = ExerciseCatalogFormatter.normalizeForSearch(text)
        fun matches(terms: String) = Regex("""\b(?:$terms)\b""").containsMatchIn(norm)
        val joints = listOf("joelho", "ombro", "lombar", "coluna", "punho", "cotovelo", "quadril")
        return UserTrainingProfile(
            goal = when {
                matches("hipertrofia|ganhar massa|massa muscular|crescer") -> "Hipertrofia"
                matches("emagrecimento|emagrecer|perder peso|secar") -> "Emagrecimento"
                matches("forca|levantar mais peso") -> "Força"
                matches("recomposicao|definir|definicao") -> "Definição"
                else -> null
            },
            daysPerWeek = detectRequestedDaysCount(norm)?.takeIf { it in 3..6 },
            experienceLevel = when {
                matches("iniciante|comecando|nunca treinei") -> "Iniciante"
                matches("intermediari[oa]") -> "Intermediário"
                matches("avancad[oa]|anos de treino") -> "Avançado"
                else -> null
            },
            equipmentFocus = when {
                matches("maquinas?|polias?") -> "Máquinas e polias"
                matches("halteres") -> "Halteres"
                matches("casa") -> "Em casa"
                matches("academia") -> "Máquinas e polias"
                else -> null
            },
            limitations = if (matches("sem lesao|nenhuma limitacao|sem limitacoes|sem lesoes")) {
                "Nenhuma"
            } else {
                joints.filter {
                    matches("${it}s?") && !matches("(treino|exercicio|exercicios) (de|para) ${it}s?")
                }.joinToString().ifBlank { null }
            }
        )
    }

    private fun parseProfile(json: JSONObject): UserTrainingProfile? {
        fun field(key: String) = (json.opt(key) as? String)?.trim()?.takeIf { it.isNotBlank() }
        return UserTrainingProfile(
            field("goal"), json.optInt("daysPerWeek", 0).takeIf { it in 3..6 },
            field("experienceLevel"), field("equipmentFocus"), field("limitations")
        ).takeUnless { it.isEmpty }
    }

    fun parseAiJson(rawContent: String): CoachResponse? {
        val cleaned = extractJsonObject(rawContent) ?: return null
        return try {
            val root = JSONObject(cleaned)
            val reply = root.optString("reply", "").trim().ifEmpty { "Pronto! Montei a carteira abaixo." }

            val daysArr = root.optJSONArray("days")
            val parsedDays = mutableListOf<CoachSuggestedPlan>()

            if (daysArr != null && daysArr.length() > 0) {
                for (d in 0 until daysArr.length()) {
                    val dayObj = daysArr.optJSONObject(d) ?: continue
                    val exercises = parseExercisesArray(dayObj.optJSONArray("exercises"))
                    if (exercises.isEmpty()) continue
                    parsedDays.add(
                        CoachSuggestedPlan(
                            dayLabel = dayObj.optString("dayLabel", "Dia ${d + 1}").trim().ifEmpty { "Dia ${d + 1}" },
                            planName = dayObj.optString("planName", "Treino Dia ${d + 1}").trim(),
                            description = dayObj.optString("description", "").trim(),
                            exercises = exercises
                        )
                    )
                }
            } else {
                // Backward-compatible single-day format if the model returns top-level exercises
                val singleExercises = parseExercisesArray(root.optJSONArray("exercises"))
                val singleName = root.optString("planName", "").trim()
                if (singleExercises.isNotEmpty() && singleName.isNotEmpty()) {
                    parsedDays.add(
                        CoachSuggestedPlan(
                            dayLabel = "Dia 1",
                            planName = singleName,
                            description = root.optString("description", "").trim(),
                            exercises = singleExercises
                        )
                    )
                }
            }

            val split = if (parsedDays.isNotEmpty()) {
                val splitName = root.optString("splitName", "").trim()
                    .ifEmpty { root.optString("planName", "").trim() }
                    .ifEmpty { "Carteira (${parsedDays.size} dias)" }
                CoachWorkoutSplit(
                    splitName = splitName,
                    personaName = root.optString("personaName", "").trim().ifEmpty { null },
                    summary = root.optString("summary", "").trim(),
                    days = parsedDays
                )
            } else null

            CoachResponse(
                reply = reply,
                split = split,
                usedRemoteAi = true,
                profileUpdate = root.optJSONObject("profileUpdate")?.let(::parseProfile),
                needsWebSearch = root.optBoolean("needsWebSearch", false)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseExercisesArray(arr: JSONArray?): List<CoachSuggestedExercise> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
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

    fun detectRequestedDaysCount(prompt: String): Int? {
        val norm = ExerciseCatalogFormatter.normalizeForSearch(prompt)
        val match = Regex("""\b([2-6])\s*(dias?|x|vezes)\b""").find(norm) ?: return null
        return match.groupValues[1].toIntOrNull()?.takeIf { it in 2..6 }
    }

    fun userExplicitlyAskedWebSearch(prompt: String): Boolean {
        val norm = ExerciseCatalogFormatter.normalizeForSearch(prompt)
        return norm.contains("pesquis") ||
            norm.contains("busca na internet") ||
            norm.contains("buscar na internet") ||
            norm.contains("procura na internet") ||
            norm.contains("treino real") ||
            norm.contains("treino verdadeiro")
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

    suspend fun requestConversationTurn(
        prompt: String,
        history: List<CoachTurn>,
        userPlans: List<WorkoutPlanWithExercises>,
        personas: List<CoachPersona>,
        lastSuggestedSplit: CoachWorkoutSplit?,
        apiKey: String,
        modelId: String = DEFAULT_FREE_MODEL,
        userProfile: UserTrainingProfile = UserTrainingProfile(),
        proxyUrl: String = "",
        deviceId: String = ""
    ): CoachResponse = withContext(Dispatchers.IO) {
        val extracted = WorkoutCoachParser.extractProfileFromUserText(prompt)
        val effectiveProfile = userProfile.mergedWith(extracted)
        val matchedPersona = CoachPersonaCatalog.findMatchingPersona(prompt, personas)
        val requestedDays = WorkoutCoachParser.detectRequestedDaysCount(prompt)

        val endpoint = WorkoutCoachParser.normalizeProxyEndpoint(proxyUrl)
        val trimmedKey = apiKey.trim()
        var limitNotice: String? = null
        if (endpoint != null || (proxyUrl.isBlank() && trimmedKey.isNotEmpty())) {
            val explicitWeb = matchedPersona == null && WorkoutCoachParser.userExplicitlyAskedWebSearch(prompt)
            val initialWebSnippets = if (explicitWeb) {
                WebWorkoutResearcher.fetchWorkoutSnippets(prompt)
            } else ""

            val userContext = effectiveProfile.toPromptContext() + "\n" + CoachSplitComparator.summarizeUserPlansForPrompt(userPlans)
            val baseReference = buildReferenceContext(matchedPersona, userPlans, initialWebSnippets)

            // The proxy handles its own model fallback. Never forward the personal key to it.
            val modelsToTry = if (endpoint != null) listOf(null)
                else listOf(modelId.ifBlank { DEFAULT_FREE_MODEL }, FALLBACK_FREE_MODEL).distinct()
            for (model in modelsToTry) {
                fun request(reference: String) = callCoach(
                    prompt, history, userContext, reference,
                    endpoint, deviceId, if (endpoint == null) trimmedKey else "", model
                )

                var remote = request(baseReference) ?: continue
                if (remote.needsWebSearch && !explicitWeb && matchedPersona == null) {
                    val snippets = WebWorkoutResearcher.fetchWorkoutSnippets(prompt)
                    if (snippets.isNotBlank()) {
                        remote = request(buildReferenceContext(null, userPlans, snippets)) ?: remote
                    }
                }

                if (!remote.usedRemoteAi) {
                    limitNotice = remote.reply
                    break
                } else {
                    val enrichedSplit = remote.split?.let { s ->
                        val cmp = CoachSplitComparator.compare(userPlans, s)
                        s.copy(comparison = cmp)
                    }
                    return@withContext remote.copy(split = enrichedSplit)
                }
            }
        }

        fun local(reply: String, split: CoachWorkoutSplit? = null): CoachResponse {
            val message = buildString {
                limitNotice?.let { append("$it\n\n") }
                append(reply)
                effectiveProfile.limitations?.takeUnless { it == "Nenhuma" }?.let {
                    append("\nAjuste carga e amplitude para evitar desconforto em $it.")
                }
                when {
                    effectiveProfile.goal == null -> append("\nQual é seu objetivo com o treino?")
                    effectiveProfile.daysPerWeek == null -> append("\nQuantos dias por semana você consegue treinar?")
                }
            }
            return CoachResponse(message, split, profileUpdate = extracted.takeUnless { it.isEmpty })
        }

        if (matchedPersona != null) {
            var split = matchedPersona.toWorkoutSplit()
            val days = requestedDays ?: effectiveProfile.daysPerWeek ?: split.days.size
            val adapt = days != split.days.size
            if (adapt) split = CoachSplitComparator.adaptSplitToDays(split, days)
            val comparison = CoachSplitComparator.compare(userPlans, split)
            val reply = CoachSplitComparator.buildConversationalReply(
                personaName = matchedPersona.name,
                tagline = matchedPersona.tagline,
                comparison = comparison
            )
            val note = if (adapt) "Já adaptei para seus $days dias por semana. " else ""
            return@withContext local(note + reply, split.copy(comparison = comparison))
        }

        //    b) Follow-up adaptation on the previous split in conversation (e.g., "adapta para 3 dias")
        if (lastSuggestedSplit != null && requestedDays != null) {
            val adapted = CoachSplitComparator.adaptSplitToDays(lastSuggestedSplit, requestedDays)
            val comparison = CoachSplitComparator.compare(userPlans, adapted)
            val who = adapted.personaName ?: "referência"
            val reply = "Adaptei o treino de $who para $requestedDays dias." +
                if (effectiveProfile.hasCoreInfo) " Quer aplicar essa versão ou trocar algum exercício?" else ""
            return@withContext local(reply, adapted.copy(comparison = comparison))
        }

        val norm = ExerciseCatalogFormatter.normalizeForSearch(prompt)
        val reply = when {
            norm.contains("meu treino") || norm.contains("minha ficha") || norm.contains("compar") ->
                if (userPlans.isEmpty()) "Você ainda não tem fichas cadastradas."
                else "Sua carteira tem ${userPlans.size} dias (${userPlans.joinToString { it.plan.name }})."
            effectiveProfile.hasCoreInfo -> "Vou considerar ${effectiveProfile.goal?.lowercase()} em ${effectiveProfile.daysPerWeek} dias por semana. Qual atleta quer usar como referência?"
            else -> "Vamos ajustar o treino à sua rotina."
        }
        local(reply)
    }

    private fun buildReferenceContext(
        persona: CoachPersona?,
        userPlans: List<WorkoutPlanWithExercises>,
        webSnippets: String
    ): String = buildString {
        if (persona != null) {
            val split = persona.toWorkoutSplit()
            val cmp = CoachSplitComparator.compare(userPlans, split)
            appendLine("Referência conhecida no WearFit (${persona.name}, ${persona.daysPerWeek} dias, foco: ${persona.tagline}):")
            appendLine("- Comparação automática: usuário tem ${cmp.userDaysCount} dias vs ${cmp.targetDaysCount} dias; ${cmp.commonExercises.size} exercícios em comum (${cmp.commonExercises.joinToString(", ")}).")
            persona.days.forEach { d ->
                appendLine("- ${d.dayLabel} (${d.planName}): ${d.exercises.joinToString(", ") { it.name }}")
            }
        }
        if (webSnippets.isNotBlank()) {
            appendLine("Resultados buscados na internet sobre o treino real:")
            appendLine(webSnippets)
        }
    }.trim()

    private fun callCoach(
        prompt: String,
        history: List<CoachTurn>,
        userContext: String,
        referenceContext: String,
        endpoint: String?,
        deviceId: String,
        apiKey: String,
        model: String?
    ): CoachResponse? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(endpoint ?: OPENROUTER_ENDPOINT)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 45_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                instanceFollowRedirects = false
                if (endpoint != null) {
                    setRequestProperty("X-WearFit-Client", "android")
                    setRequestProperty("X-WearFit-Device", deviceId)
                } else {
                    setRequestProperty("Authorization", "Bearer $apiKey")
                    setRequestProperty("HTTP-Referer", "https://github.com/krystyanzz/WearFit")
                    setRequestProperty("X-Title", "WearFit Coach")
                }
            }

            val fullSystem = buildString {
                appendLine(SYSTEM_PROMPT)
                appendLine()
                appendLine(userContext)
                if (referenceContext.isNotBlank()) {
                    appendLine()
                    appendLine(referenceContext)
                }
            }

            val messages = JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", fullSystem))
                history.takeLast(8).forEach { turn ->
                    put(
                        JSONObject()
                            .put("role", if (turn.isUser) "user" else "assistant")
                            .put("content", turn.text)
                    )
                }
                put(JSONObject().put("role", "user").put("content", prompt))
            }

            val payload = JSONObject().apply {
                if (model != null) put("model", model)
                put("temperature", 0.5)
                put("max_tokens", 1600)
                put("messages", messages)
            }

            connection.outputStream.use { os ->
                os.write(payload.toString().toByteArray(Charsets.UTF_8))
            }

            val status = connection.responseCode
            if (endpoint != null && status == 429) {
                val error = runCatching { connection.errorStream?.bufferedReader()?.use { it.readText() } }.getOrNull()
                return WorkoutCoachParser.parseProxyResponse(status, error.orEmpty())
            }
            if (status !in 200..299) return null

            val body = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use {
                it.readText()
            }
            if (endpoint != null) return WorkoutCoachParser.parseProxyResponse(status, body)
            val content = JSONObject(body)
                .optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content", "")
                .orEmpty()

            WorkoutCoachParser.parseAssistantContent(content)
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
            Você é o Coach pessoal de musculação do app WearFit — humano, acolhedor, natural e experiente (converse como um personal trainer de verdade em PT-BR).
            Use o perfil conhecido sem repetir perguntas. Aprenda o que falta naturalmente, com no máximo
            duas perguntas curtas por vez, sem formulário. Não cite modelos, provedores ou símbolos decorativos.
            Quando aprender algo novo nesta mensagem, inclua "profileUpdate" no JSON apenas com campos novos
            ou corrigidos: goal, daysPerWeek (3 a 6), experienceLevel, equipmentFocus, limitations.
            Regras obrigatórias:
            1. Quando o usuário citar um atleta ou influenciador (ex.: Gracyanne, Cristiano Ronaldo, CBum, Virgínia), CONVERSE de verdade: compare a carteira real dele(a) (quantos dias tem, foco muscular) com a carteira atual do usuário (quantos dias tem e quais exercícios já têm em comum), e pergunte se ele quer aplicar a carteira completa ou adaptar para os dias que ele treina.
            2. Monte SEMPRE uma carteira completa multi-dia (3 a 6 dias) priorizando MÁQUINAS e POLIAS reais de academia (Leg Press, Hack 45°, Cadeira Extensora, Mesa/Cadeira Flexora, Supino Máquina, Crossover, Pulldown, Remada Máquina/Pulley, Rosca Scott Máquina, Tríceps Pulley, Cadeira Abdutora, Glúteo Coice na Polia, Máquina de Abdominal), mantendo pesos livres só quando fizer sentido.
            3. Se o usuário só estiver tirando uma dúvida ou conversando sem pedir nova ficha ainda, deixe "days": [].
            4. Se você NÃO souber o treino real de uma pessoa específica citada e ainda não houver resultados da internet no contexto, responda com "needsWebSearch": true (o app buscará na web automaticamente). Caso contrário, "needsWebSearch": false.
            5. Responda APENAS com JSON válido (sem texto fora do JSON):
            {
              "reply": "resposta conversacional natural em português comparando com a carteira atual do usuário",
              "needsWebSearch": false,
              "splitName": "Carteira Nome (5 dias)",
              "personaName": "Nome do atleta (ou vazio)",
              "summary": "resumo curto de 1 linha",
              "days": [
                {
                  "dayLabel": "Dia 1",
                  "planName": "Nome — Dia 1: Foco",
                  "description": "2 a 4 palavras",
                  "exercises": [
                    {"name": "Nome do exercício em PT-BR", "muscleGroup": "Peito|Costas|Dorsais|Quadríceps|Glúteos|Posteriores|Ombros|Bíceps|Tríceps|Abdominais|Panturrilhas|Abdutores", "sets": 4, "reps": "8-12", "restSeconds": 90}
                  ]
                }
              ]
            }
        """.trimIndent()
    }
}
