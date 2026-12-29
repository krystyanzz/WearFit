package com.wearfit.app.data.ai

import androidx.compose.runtime.Immutable
import com.wearfit.app.data.catalog.ExerciseCatalogFormatter
import com.wearfit.app.data.local.WorkoutPlanWithExercises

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
    val dayLabel: String = "Dia 1",
    val planName: String,
    val description: String = "",
    val exercises: List<CoachSuggestedExercise>
)

@Immutable
data class SplitComparison(
    val userDaysCount: Int,
    val targetDaysCount: Int,
    val commonExercises: List<String>,
    val totalTargetExercises: Int
)

@Immutable
data class CoachWorkoutSplit(
    val splitName: String,
    val personaName: String? = null,
    val summary: String = "",
    val days: List<CoachSuggestedPlan>,
    val comparison: SplitComparison? = null
)

@Immutable
data class CoachTurn(
    val isUser: Boolean,
    val text: String
)

@Immutable
data class CoachResponse(
    val reply: String,
    val split: CoachWorkoutSplit? = null,
    val usedRemoteAi: Boolean = false,
    val needsWebSearch: Boolean = false,
    val profileUpdate: UserTrainingProfile? = null
)

@Immutable
data class UserTrainingProfile(
    val goal: String? = null,
    val daysPerWeek: Int? = null,
    val experienceLevel: String? = null,
    val equipmentFocus: String? = null,
    val limitations: String? = null
) {
    val isEmpty get() = daysPerWeek == null &&
        listOf(goal, experienceLevel, equipmentFocus, limitations).all { it.isNullOrBlank() }
    val hasCoreInfo get() = goal != null && daysPerWeek != null

    fun mergedWith(other: UserTrainingProfile) = UserTrainingProfile(
        other.goal?.takeIf { it.isNotBlank() } ?: goal,
        other.daysPerWeek ?: daysPerWeek,
        other.experienceLevel?.takeIf { it.isNotBlank() } ?: experienceLevel,
        other.equipmentFocus?.takeIf { it.isNotBlank() } ?: equipmentFocus,
        other.limitations?.takeIf { it.isNotBlank() } ?: limitations
    )

    fun toDisplayChips() = listOfNotNull(
        daysPerWeek?.let { "${it}d/sem" }, goal, experienceLevel,
        equipmentFocus?.replace("Máquinas e polias", "Máquinas"),
        limitations?.let { if (it == "Nenhuma") "Sem limitações" else "Cuidado: $it" }
    ).filter { it.isNotBlank() }

    fun toPromptContext(): String {
        val fields = mapOf("objetivo" to goal, "dias/semana" to daysPerWeek?.toString(),
            "nível" to experienceLevel, "equipamento" to equipmentFocus, "limitações" to limitations)
        val (missing, known) = fields.entries.partition { it.value.isNullOrBlank() }
        return "Perfil conhecido: " + known.joinToString { "${it.key}=${it.value}" }.ifEmpty { "nenhum" } +
            ". Falta saber: " + missing.joinToString { it.key }.ifEmpty { "nada" }
    }
}

object CoachSplitComparator {

    fun compare(
        userPlans: List<WorkoutPlanWithExercises>,
        targetSplit: CoachWorkoutSplit
    ): SplitComparison {
        val userExercises = userPlans.flatMap { it.exercises }
        val userNormKeys = userExercises.map { canonicalExerciseKey(it.name) }.toSet()

        val targetAll = targetSplit.days.flatMap { it.exercises }
        val seenCommon = LinkedHashSet<String>()
        val commonNames = mutableListOf<String>()

        for (ex in targetAll) {
            val key = canonicalExerciseKey(ex.name)
            if (key in userNormKeys && seenCommon.add(key)) {
                commonNames.add(ex.name)
            }
        }

        return SplitComparison(
            userDaysCount = userPlans.size,
            targetDaysCount = targetSplit.days.size,
            commonExercises = commonNames,
            totalTargetExercises = targetAll.map { canonicalExerciseKey(it.name) }.distinct().size
        )
    }

    fun buildConversationalReply(
        personaName: String,
        tagline: String,
        comparison: SplitComparison
    ): String {
        val daysText = "${comparison.targetDaysCount} dias"
        return buildString {
            append("Gostei! A rotina inspirada em $personaName tem uma carteira completa de $daysText ($tagline), priorizando máquinas e polias.")
            if (comparison.userDaysCount > 0) {
                append("\n\nComparando com o seu treino atual (${comparison.userDaysCount} ")
                append(if (comparison.userDaysCount == 1) "dia" else "dias")
                append("): ")
                when {
                    comparison.commonExercises.isEmpty() ->
                        append("é uma mudança completa — todos os exercícios desta carteira são novos para você.")
                    comparison.commonExercises.size == 1 ->
                        append("vocês têm 1 exercício em comum (${comparison.commonExercises.first()}).")
                    else -> {
                        val preview = comparison.commonExercises.take(3).joinToString(", ")
                        val extra = if (comparison.commonExercises.size > 3) " e mais ${comparison.commonExercises.size - 3}" else ""
                        append("vocês já têm ${comparison.commonExercises.size} exercícios em comum ($preview$extra).")
                    }
                }
                if (comparison.userDaysCount != comparison.targetDaysCount) {
                    append(" Se preferir, posso adaptar essa carteira para ${comparison.userDaysCount} dias.")
                }
            } else {
                append("\n\nComo você ainda não tem fichas cadastradas, montei a carteira completa abaixo — você pode aplicar todos os dias ou começar pelo Dia 1.")
            }
        }
    }

    fun adaptSplitToDays(split: CoachWorkoutSplit, targetDays: Int): CoachWorkoutSplit {
        val clamped = targetDays.coerceIn(2, 6)
        if (clamped == split.days.size) return split
        val days = if (clamped < split.days.size) {
            split.days.take(clamped).mapIndexed { idx, d ->
                d.copy(dayLabel = "Dia ${idx + 1}")
            }
        } else {
            val extended = split.days.toMutableList()
            var i = 0
            while (extended.size < clamped) {
                val base = split.days[i % split.days.size]
                val nextNum = extended.size + 1
                extended.add(
                    base.copy(
                        dayLabel = "Dia $nextNum",
                        planName = "${split.personaName ?: "Treino"} — Dia $nextNum (Extra)"
                    )
                )
                i++
            }
            extended
        }
        return split.copy(
            splitName = "${split.personaName ?: split.splitName} ($clamped dias)",
            days = days
        )
    }

    fun summarizeUserPlansForPrompt(userPlans: List<WorkoutPlanWithExercises>): String {
        if (userPlans.isEmpty()) return "O usuário ainda não tem nenhuma ficha cadastrada no app."
        return buildString {
            appendLine("Carteira atual do usuário (${userPlans.size} dias):")
            userPlans.forEachIndexed { idx, p ->
                val exNames = p.sortedExercises.joinToString(", ") { it.name }
                appendLine("- Dia ${idx + 1} (${p.plan.name}): $exNames")
            }
        }.trim()
    }

    internal fun canonicalExerciseKey(name: String): String {
        val n = ExerciseCatalogFormatter.normalizeForSearch(name)
        return when {
            n.contains("leg press") -> "leg press"
            n.contains("extensora") || n.contains("extensao de pernas") -> "cadeira extensora"
            n.contains("mesa flexora") || n.contains("flexora deitada") -> "mesa flexora"
            n.contains("cadeira flexora") || n.contains("flexora sentada") -> "cadeira flexora"
            n.contains("elevacao pelvica") || n.contains("hip thrust") -> "elevacao pelvica"
            n.contains("abdutora") -> "cadeira abdutora"
            n.contains("supino reto") -> "supino reto"
            n.contains("supino inclinado") -> "supino inclinado"
            n.contains("supino maquina") || n.contains("supino sentado") -> "supino maquina"
            n.contains("pulldown") || n.contains("puxada frontal") -> "pulldown"
            n.contains("remada curvada") -> "remada curvada"
            n.contains("remada sentada") || n.contains("remada baixa") -> "remada baixa"
            n.contains("rosca direta") -> "rosca direta"
            n.contains("rosca martelo") -> "rosca martelo"
            n.contains("rosca scott") -> "rosca scott"
            n.contains("triceps pulley") -> "triceps pulley"
            n.contains("triceps frances") -> "triceps frances"
            n.contains("elevacao lateral") -> "elevacao lateral"
            n.contains("desenvolvimento") -> "desenvolvimento"
            n.contains("agachamento hack") || n.contains("hack 45") -> "agachamento hack"
            n.contains("agachamento livre") -> "agachamento livre"
            n.contains("stiff") -> "stiff"
            n.contains("panturrilha") -> "panturrilha"
            n.contains("abdominal") -> "abdominal"
            else -> n
        }
    }
}
