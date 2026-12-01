package com.example.fitmanager

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

// Aparelhos da academia no Firestore: aparelhos/{id}
// Campos: nome, tipo ("Cardio" ou "Musculação"), status ("Operacional" ou "Manutenção")
object AparelhosRepositorio {

    // APENAS PARA DEMONSTRAÇÃO: cria os aparelhos abaixo na primeira vez que a lista está vazia.
    // Troque para false quando os aparelhos reais estiverem cadastrados.
    private const val CRIAR_EXEMPLOS = true
    private const val MARCADOR_EXEMPLOS = "exemplosAparelhos"

    fun colecao(): CollectionReference = FirebaseFirestore.getInstance().collection("aparelhos")

    // Lista todos os aparelhos e avisa sempre que algo mudar no banco
    fun observar(
        aoMudar: (List<Aparelho>) -> Unit,
        aoErro: (Exception) -> Unit
    ): ListenerRegistration {
        return colecao().addSnapshotListener { resultado, erro ->
            if (erro != null) {
                aoErro(erro)
                return@addSnapshotListener
            }
            if (resultado == null) return@addSnapshotListener

            if (CRIAR_EXEMPLOS && resultado.isEmpty && !resultado.metadata.isFromCache) {
                ExemplosIniciais.criarUmaVez(MARCADOR_EXEMPLOS, colecao(), EXEMPLOS)
            }

            aoMudar(
                resultado.documents
                    .map { Aparelho.de(it) }
                    .sortedBy { it.nome.lowercase(LOCALE_BR) }
            )
        }
    }

    private fun exemplo(nome: String, tipo: String, status: String): Map<String, Any> =
        mapOf("nome" to nome, "tipo" to tipo, "status" to status)

    private val EXEMPLOS: Map<String, Map<String, Any>> = mapOf(
        "exemplo_esteira" to exemplo("Esteira", "Cardio", "Operacional"),
        "exemplo_leg_press" to exemplo("Leg Press", "Musculação", "Operacional"),
        "exemplo_cadeira_extensora" to exemplo("Cadeira Extensora", "Musculação", "Manutenção"),
        "exemplo_bicicleta" to exemplo("Bicicleta", "Cardio", "Operacional")
    )
}
