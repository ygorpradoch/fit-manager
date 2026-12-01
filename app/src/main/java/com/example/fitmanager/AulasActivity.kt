package com.example.fitmanager

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.button.MaterialButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

// aula como o aluno enxerga: vagas e inscrito ja calculados
data class Aula(
    val id: String,
    val nome: String,
    val dia: String,
    val horario: String,
    val instrutor: String,
    val vagas: Int,
    val inscrito: Boolean
) {
    // "08:00 - 09:00" -> "08:00"
    val horaInicio: String get() = horario.substringBefore(" - ")
}

class AulasActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val idsDias = listOf(
        R.id.chipSeg, R.id.chipTer, R.id.chipQua, R.id.chipQui,
        R.id.chipSex, R.id.chipSab, R.id.chipDom
    )

    // mesmos nomes que o admin grava no campo "dia"
    private val nomesDias = listOf(
        "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo"
    )

    private var aulas = listOf<Aula>()
    private var ouvinte: ListenerRegistration? = null
    private var carregou = false

    private var diaSelecionado = 3 // começa na quinta, como no protótipo

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_aulas)
        ajustarBarras()

        // A seta leva de volta para a Home, limpando as telas que estiverem por cima dela
        findViewById<View>(R.id.btnVoltar).setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            startActivity(intent)
        }

        idsDias.forEachIndexed { indice, id ->
            findViewById<TextView>(id).setOnClickListener { selecionarDia(indice) }
        }

        BarraNavegacao.configurar(this, ItemNav.AULAS)
        selecionarDia(diaSelecionado)
    }

    // liga a leitura quando a tela aparece e desliga quando sai
    override fun onStart() {
        super.onStart()
        lerAulas()
    }

    override fun onStop() {
        super.onStop()
        ouvinte?.remove()
    }

    // le a colecao "aulas" e atualiza a tela sempre que algo mudar no banco
    private fun lerAulas() {
        val uid = auth.currentUser?.uid.orEmpty()

        ouvinte = db.collection("aulas").addSnapshotListener { resultado, erro ->
            if (erro != null) {
                Log.e("FIREBASE", "Erro ao ler as aulas", erro)
                Toast.makeText(this, "Não foi possível carregar as aulas", Toast.LENGTH_LONG).show()
                return@addSnapshotListener
            }
            if (resultado == null) return@addSnapshotListener

            aulas = resultado.documents.map { criarAula(it, uid) }
            carregou = true
            montarLista()
        }
    }

    // transforma um documento do Firestore em uma Aula
    private fun criarAula(doc: DocumentSnapshot, uid: String): Aula {
        val vagas = doc.getLong("vagas")?.toInt() ?: 0
        val matriculados = doc.getLong("matriculados")?.toInt() ?: 0
        val alunos = doc.get("alunos") as? List<*>

        return Aula(
            id = doc.id,
            nome = doc.getString("nome").orEmpty(),
            dia = doc.getString("dia").orEmpty(),
            horario = "${doc.getString("inicio")} - ${doc.getString("fim")}",
            instrutor = doc.getString("instrutor").orEmpty(),
            vagas = vagas - matriculados,
            inscrito = alunos?.contains(uid) == true
        )
    }

    private fun selecionarDia(indice: Int) {
        diaSelecionado = indice
        idsDias.forEachIndexed { i, id ->
            estilizarChip(findViewById(id), i == indice)
        }
        montarLista()
    }

    private fun estilizarChip(chip: TextView, ativo: Boolean) {
        chip.setBackgroundResource(if (ativo) R.drawable.bg_tab_ativa else R.drawable.bg_tab_inativa)
        chip.setTextColor(
            ContextCompat.getColor(this, if (ativo) android.R.color.white else R.color.fm_muted)
        )
    }

    // Monta um card para cada aula do dia selecionado
    private fun montarLista() {
        if (!carregou) return

        val container = findViewById<LinearLayout>(R.id.listaAulas)
        container.removeAllViews()

        val aulasDoDia = aulas
            .filter { it.dia == nomesDias[diaSelecionado] }
            .sortedBy { it.horario }

        if (aulasDoDia.isEmpty()) {
            val vazio = TextView(this)
            vazio.text = "Nenhuma aula neste dia."
            vazio.setTextColor(ContextCompat.getColor(this, R.color.fm_muted))
            vazio.textSize = 14f
            vazio.setPadding(0, (24 * resources.displayMetrics.density).toInt(), 0, 0)
            container.addView(vazio)
            return
        }

        for (aula in aulasDoDia) {
            val card = layoutInflater.inflate(R.layout.item_aula, container, false)

            card.findViewById<TextView>(R.id.txtNomeAula).text = aula.nome
            card.findViewById<TextView>(R.id.txtHorario).text = aula.horario
            card.findViewById<TextView>(R.id.txtInstrutor).text = aula.instrutor
            card.findViewById<TextView>(R.id.txtVagas).text = aula.vagas.toString()

            val botao = card.findViewById<MaterialButton>(R.id.btnAcaoAula)
            when {
                aula.inscrito -> {
                    botao.text = "Cancelar Inscrição"
                    Dialogos.aplicarEstilo(botao, EstiloBotao.PERIGO)
                    botao.setOnClickListener { confirmarCancelamento(aula) }
                }
                aula.vagas <= 0 -> {
                    botao.text = "Indisponível"
                    Dialogos.aplicarEstilo(botao, EstiloBotao.DESABILITADO)
                }
                else -> {
                    botao.text = "Inscrever"
                    Dialogos.aplicarEstilo(botao, EstiloBotao.PRIMARIO)
                    botao.setOnClickListener { confirmarInscricao(aula) }
                }
            }

            container.addView(card)
        }
    }

    private fun confirmarInscricao(aula: Aula) {
        Dialogos.confirmar(
            activity = this,
            titulo = "Confirmar Inscrição?",
            mensagem = "Você está prestes a se inscrever na aula de ${aula.nome}, às ${aula.horaInicio}.",
            textoEsquerda = "Cancelar",
            estiloEsquerda = EstiloBotao.CONTORNO,
            textoDireita = "Confirmar",
            estiloDireita = EstiloBotao.PRIMARIO
        ) {
            inscrever(aula)
        }
    }

    // usa transacao para conferir a vaga no banco na hora de gravar,
    // assim dois alunos nao conseguem pegar a mesma ultima vaga
    private fun inscrever(aula: Aula) {
        val uid = auth.currentUser?.uid ?: return
        val ref = db.collection("aulas").document(aula.id)

        db.runTransaction { transacao ->
            val doc = transacao.get(ref)
            val vagas = doc.getLong("vagas") ?: 0
            val matriculados = doc.getLong("matriculados") ?: 0
            val alunos = doc.get("alunos") as? List<*> ?: emptyList<Any>()

            if (alunos.contains(uid)) {
                throw Exception("Você já está inscrito nesta aula")
            }
            if (matriculados >= vagas) {
                throw Exception("Não há mais vagas nesta aula")
            }

            transacao.update(
                ref,
                "alunos", FieldValue.arrayUnion(uid),
                "matriculados", matriculados + 1
            )
        }
            .addOnSuccessListener {
                Toast.makeText(this, "Inscrição confirmada!", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Log.e("FIREBASE", "Erro ao se inscrever", e)
                Toast.makeText(this, e.message ?: "Não foi possível se inscrever", Toast.LENGTH_SHORT).show()
            }
    }

    // mesma ideia: so diminui se o aluno ainda estiver na lista
    private fun cancelarInscricao(aula: Aula) {
        val uid = auth.currentUser?.uid ?: return
        val ref = db.collection("aulas").document(aula.id)

        db.runTransaction { transacao ->
            val doc = transacao.get(ref)
            val matriculados = doc.getLong("matriculados") ?: 0
            val alunos = doc.get("alunos") as? List<*> ?: emptyList<Any>()

            if (!alunos.contains(uid)) {
                throw Exception("Você não está inscrito nesta aula")
            }

            transacao.update(
                ref,
                "alunos", FieldValue.arrayRemove(uid),
                "matriculados", maxOf(matriculados - 1, 0)
            )
        }
            .addOnSuccessListener {
                Toast.makeText(this, "Reserva cancelada.", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Log.e("FIREBASE", "Erro ao cancelar a inscrição", e)
                Toast.makeText(this, e.message ?: "Não foi possível cancelar", Toast.LENGTH_SHORT).show()
            }
    }

    private fun confirmarCancelamento(aula: Aula) {
        Dialogos.confirmar(
            activity = this,
            titulo = "Cancelar Inscrição?",
            mensagem = "Você está prestes a cancelar sua vaga na aula de ${aula.nome}, às ${aula.horaInicio}.",
            textoEsquerda = "Sair",
            estiloEsquerda = EstiloBotao.PRIMARIO,
            textoDireita = "Cancelar Reserva",
            estiloDireita = EstiloBotao.PERIGO
        ) {
            cancelarInscricao(aula)
        }
    }

    private fun ajustarBarras() {
        val header = findViewById<View>(R.id.headerAulas)
        val bottomNav = findViewById<View>(R.id.bottomNav)
        val topOriginal = header.paddingTop
        val bottomOriginal = bottomNav.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, 0, bars.right, 0)
            header.updatePadding(top = topOriginal + bars.top)
            bottomNav.updatePadding(bottom = bottomOriginal + bars.bottom)
            insets
        }
    }
}
