package com.example.fitmanager

import java.time.DayOfWeek
import java.time.LocalDate

// Um exercício dentro de um treino (fica dentro do documento do treino, no Firestore)
data class ExercicioTreino(
    val nome: String,
    val series: Int,
    val repeticoes: Int,
    val carga: String,
    val descanso: String,
    val equipamentos: List<String>
) {
    // Texto curto mostrado nas listas, por exemplo "40kg · 12x"
    val resumoCarga: String
        get() = if (carga.isBlank()) "${repeticoes}x" else "$carga · ${repeticoes}x"
}

// Um treino do aluno: usuarios/{uid}/treinos/{id}
data class Treino(
    val id: String,
    val nome: String,
    val tipo: String,
    val dias: List<String>,
    val ordem: Int,
    val exercicios: List<ExercicioTreino>
)

// Regras para descobrir o treino de hoje e os próximos treinos da semana
object DiasTreino {

    // Abreviação usada no banco: seg, ter, qua, qui, sex, sab, dom
    fun abreviacao(dia: DayOfWeek): String = when (dia) {
        DayOfWeek.MONDAY -> "seg"
        DayOfWeek.TUESDAY -> "ter"
        DayOfWeek.WEDNESDAY -> "qua"
        DayOfWeek.THURSDAY -> "qui"
        DayOfWeek.FRIDAY -> "sex"
        DayOfWeek.SATURDAY -> "sab"
        DayOfWeek.SUNDAY -> "dom"
    }

    // Primeiro treino (pela ordem) marcado para o dia da semana da data informada
    private fun treinoNaData(treinos: List<Treino>, data: LocalDate): Treino? {
        val dia = abreviacao(data.dayOfWeek)
        return treinos.firstOrNull { treino -> treino.dias.any { it.trim().lowercase() == dia } }
    }

    // Treino de hoje (ou null se hoje é dia de descanso)
    fun treinoDoDia(treinos: List<Treino>, hoje: LocalDate): Treino? = treinoNaData(treinos, hoje)

    // Próximos treinos diferentes do de hoje, nos próximos 7 dias (no máximo "limite")
    fun proximos(treinos: List<Treino>, hoje: LocalDate, limite: Int = 2): List<Treino> {
        val doDia = treinoDoDia(treinos, hoje)
        val resultado = mutableListOf<Treino>()

        for (dias in 1..7) {
            val treino = treinoNaData(treinos, hoje.plusDays(dias.toLong())) ?: continue
            if (treino.id == doDia?.id) continue
            if (resultado.any { it.id == treino.id }) continue
            resultado.add(treino)
            if (resultado.size == limite) break
        }
        return resultado
    }
}