package com.example.fitmanager

import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.net.URLEncoder

// Catálogo de exercícios no Firestore: exercicios/{id}
//
// Campos de cada exercício:
//   nome, categorias (Array), aparelho, dificuldade, instrucoes, video (link do YouTube, pode ser vazio)
//   nomeBusca  nome em minúsculas e sem espaços sobrando: é por ele que o treino do aluno acha o vídeo
object ExerciciosRepositorio {

    // APENAS PARA DEMONSTRAÇÃO: cria os exercícios abaixo na primeira vez que a lista está vazia.
    // Troque para false quando o catálogo real estiver cadastrado.
    private const val CRIAR_EXEMPLOS = true
    private const val MARCADOR_EXEMPLOS = "exemplosExercicios"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    fun colecao(): CollectionReference = db.collection("exercicios")

    // Monta o mapa que vai para o Firestore (usado ao criar e ao editar)
    fun dados(
        nome: String,
        categorias: List<String>,
        aparelho: String,
        dificuldade: String,
        instrucoes: String,
        video: String
    ): HashMap<String, Any> = hashMapOf(
        "nome" to nome,
        "nomeBusca" to chaveDoNome(nome),
        "categorias" to categorias,
        "aparelho" to aparelho,
        "dificuldade" to dificuldade,
        "instrucoes" to instrucoes,
        "video" to video
    )

    // Lista todos os exercícios e avisa sempre que algo mudar no banco
    fun observar(
        aoMudar: (List<ExercicioAdmin>) -> Unit,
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
                    .map { ExercicioAdmin.de(it) }
                    .sortedBy { it.nome.lowercase(LOCALE_BR) }
            )
        }
    }

    // Lê um exercício pelo id (telas do admin)
    fun observarPorId(
        id: String,
        aoMudar: (ExercicioAdmin?) -> Unit,
        aoErro: (Exception) -> Unit
    ): ListenerRegistration {
        return colecao().document(id).addSnapshotListener { doc, erro ->
            if (erro != null) {
                aoErro(erro)
                return@addSnapshotListener
            }
            if (doc == null) return@addSnapshotListener

            // Se ainda não está no cache, espera o servidor antes de dizer que não existe
            if (!doc.exists() && doc.metadata.isFromCache) return@addSnapshotListener

            aoMudar(if (doc.exists()) ExercicioAdmin.de(doc) else null)
        }
    }

    // Procura o exercício pelo nome (tela do aluno usa para achar o link do vídeo)
    fun observarPorNome(
        nome: String,
        aoMudar: (ExercicioAdmin?) -> Unit,
        aoErro: (Exception) -> Unit
    ): ListenerRegistration {
        return colecao().whereEqualTo("nomeBusca", chaveDoNome(nome)).limit(1)
            .addSnapshotListener { resultado, erro ->
                if (erro != null) {
                    aoErro(erro)
                    return@addSnapshotListener
                }
                if (resultado == null) return@addSnapshotListener
                aoMudar(resultado.documents.firstOrNull()?.let { ExercicioAdmin.de(it) })
            }
    }

    // Exclui o exercício do catálogo e depois tira ele dos treinos de todos os alunos (RF17.4.1).
    // aoTerminar(true) = tudo certo; aoTerminar(false) = o exercício foi excluído, mas os treinos
    // não puderam ser atualizados.
    fun excluir(
        exercicio: ExercicioAdmin,
        aoErro: (Exception) -> Unit,
        aoTerminar: (Boolean) -> Unit
    ) {
        colecao().document(exercicio.id).delete()
            .addOnSuccessListener { removerDosTreinos(chaveDoNome(exercicio.nome), aoTerminar) }
            .addOnFailureListener { e -> aoErro(e) }
    }

    // Procura em usuarios/*/treinos os treinos que usam o exercício e remove ele da lista
    private fun removerDosTreinos(chave: String, aoTerminar: (Boolean) -> Unit) {
        db.collectionGroup("treinos").get()
            .addOnSuccessListener { resultado ->
                val alterados = mutableListOf<Pair<DocumentReference, List<Any?>>>()
                for (doc in resultado.documents) {
                    val lista = (doc.get("exercicios") as? List<*>).orEmpty()
                    val restantes = semExercicio(lista, chave)
                    if (restantes.size != lista.size) alterados.add(Pair(doc.reference, restantes))
                }

                if (alterados.isEmpty()) {
                    aoTerminar(true)
                    return@addOnSuccessListener
                }

                // O Firestore aceita até 500 gravações por lote
                val tarefas = alterados.chunked(400).map { grupo ->
                    val lote = db.batch()
                    grupo.forEach { (ref, restantes) -> lote.update(ref, "exercicios", restantes) }
                    lote.commit()
                }
                Tasks.whenAll(tarefas)
                    .addOnSuccessListener { aoTerminar(true) }
                    .addOnFailureListener { e ->
                        Log.e("FIREBASE", "Erro ao remover o exercício dos treinos", e)
                        aoTerminar(false)
                    }
            }
            .addOnFailureListener { e ->
                Log.e("FIREBASE", "Erro ao procurar o exercício nos treinos", e)
                aoTerminar(false)
            }
    }

    // ---------------------------------------------------------------------------------------
    // APENAS PARA DEMONSTRAÇÃO (ver CRIAR_EXEMPLOS). O link é uma busca no YouTube; troque pelo
    // vídeo real editando o exercício na tela de Exercícios do admin.
    // ---------------------------------------------------------------------------------------

    private fun exemplo(
        id: String,
        nome: String,
        categorias: List<String>,
        aparelho: String,
        dificuldade: String,
        instrucoes: String
    ): Pair<String, Map<String, Any>> {
        val busca = URLEncoder.encode(nome, "UTF-8")
        val video = "https://www.youtube.com/results?search_query=$busca"
        return id to dados(nome, categorias, aparelho, dificuldade, instrucoes, video)
    }

    private val EXEMPLOS: Map<String, Map<String, Any>> = listOf(
        exemplo(
            "exemplo_supino_reto", "Supino Reto", listOf("Peito", "Braços"), "Banco de Supino", "Intermediário",
            "Deite no banco com os pés apoiados no chão, segure a barra com as mãos um pouco mais afastadas que a largura dos ombros e desça controladamente até tocar o peito, empurrando de volta em seguida."
        ),
        exemplo(
            "exemplo_supino_inclinado", "Supino Inclinado", listOf("Peito"), "Banco de Supino", "Intermediário",
            "Em um banco inclinado, segure a barra na largura dos ombros, desça até a parte alta do peito e empurre de volta sem tirar as costas do banco."
        ),
        exemplo(
            "exemplo_voador", "Voador", listOf("Peito"), "Nenhum", "Iniciante",
            "Sentado na máquina, com as costas apoiadas, junte os braços à frente do peito de forma controlada e volte devagar."
        ),
        exemplo(
            "exemplo_puxada_frontal", "Puxada Frontal", listOf("Costas", "Braços"), "Barra", "Iniciante",
            "Sentado na polia alta, puxe a barra até a altura do queixo levando os cotovelos para baixo e volte devagar."
        ),
        exemplo(
            "exemplo_remada_alta", "Remada Alta", listOf("Costas"), "Nenhum", "Iniciante",
            "Sentado na máquina, com o peito apoiado, puxe as alças em direção ao tronco e volte controlando o movimento."
        ),
        exemplo(
            "exemplo_remada_baixa", "Remada Baixa", listOf("Costas"), "Nenhum", "Iniciante",
            "Sentado na polia baixa, com a coluna reta, puxe o triângulo até o abdômen e volte sem curvar as costas."
        ),
        exemplo(
            "exemplo_agachamento", "Agachamento", listOf("Pernas"), "Barra", "Iniciante",
            "Fique com os pés na largura dos ombros, desça o quadril como se fosse sentar mantendo as costas retas e volte a ficar em pé."
        ),
        exemplo(
            "exemplo_leg_press", "Leg Press", listOf("Pernas"), "Leg Press", "Iniciante",
            "Sentado na máquina, com os pés na plataforma na largura dos ombros, empurre até quase estender os joelhos e volte controlando."
        ),
        exemplo(
            "exemplo_cadeira_extensora", "Cadeira Extensora", listOf("Pernas"), "Nenhum", "Iniciante",
            "Sentado, com as costas apoiadas, estenda os joelhos até as pernas ficarem retas e volte devagar."
        ),
        exemplo(
            "exemplo_stiff", "Stiff", listOf("Pernas", "Costas"), "Barra", "Intermediário",
            "Em pé, com a barra à frente das coxas e os joelhos levemente flexionados, leve o quadril para trás descendo a barra rente às pernas e volte."
        ),
        exemplo(
            "exemplo_mesa_flexora", "Mesa Flexora", listOf("Pernas"), "Nenhum", "Iniciante",
            "Deitado de bruços na máquina, dobre os joelhos levando os calcanhares em direção ao glúteo e volte devagar."
        ),
        exemplo(
            "exemplo_levantamento_terra", "Levantamento Terra", listOf("Costas", "Pernas"), "Barra", "Avançado",
            "Com a barra no chão, segure com as mãos na largura dos ombros e levante mantendo a coluna reta até ficar em pé."
        ),
        exemplo(
            "exemplo_rosca_direta", "Rosca Direta", listOf("Braços"), "Halteres", "Iniciante",
            "Em pé, segure os halteres com as palmas para frente e dobre os cotovelos levando o peso até a altura dos ombros."
        )
    ).toMap()
}
