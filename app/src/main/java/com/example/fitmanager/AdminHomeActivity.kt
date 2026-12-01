package com.example.fitmanager

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

class AdminHomeActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val ouvintes = mutableListOf<ListenerRegistration>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_admin_home)
        ajustarBarras()

        BarraNavegacaoAdmin.configurar(this, ItemNavAdmin.HOME)
        mostrarNome()

        findViewById<View>(R.id.btnSair).setOnClickListener { sair() }
    }

    // mesmo logout das Configuracoes do aluno: encerra a sessao e limpa as telas abertas
    private fun sair() {
        FirebaseAuth.getInstance().signOut()
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
    }

    // um ouvinte para cada colecao, assim os numeros mudam sozinhos
    override fun onStart() {
        super.onStart()

        ouvintes.add(db.collection("usuarios").addSnapshotListener { resultado, erro ->
            if (erro != null) return@addSnapshotListener avisar(erro)
            val docs = resultado?.documents ?: return@addSnapshotListener
            mostrarTotal(R.id.txtTotalUsuarios, R.id.txtVarUsuarios, docs)
        })

        ouvintes.add(db.collection("aparelhos").addSnapshotListener { resultado, erro ->
            if (erro != null) return@addSnapshotListener avisar(erro)
            val docs = resultado?.documents ?: return@addSnapshotListener
            mostrarTotal(R.id.txtTotalAparelhos, R.id.txtVarAparelhos, docs)
        })

        ouvintes.add(db.collection("aulas").addSnapshotListener { resultado, erro ->
            if (erro != null) return@addSnapshotListener avisar(erro)
            val docs = resultado?.documents ?: return@addSnapshotListener
            mostrarTotal(R.id.txtTotalAulas, R.id.txtVarAulas, docs)
            mostrarAulasDeHoje(docs)
            mostrarPopulares(docs)
        })
    }

    override fun onStop() {
        super.onStop()
        for (ouvinte in ouvintes) ouvinte.remove()
        ouvintes.clear()
    }

    private fun mostrarNome() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        db.collection("usuarios").document(uid).get()
            .addOnSuccessListener { doc ->
                val nome = doc.getString("nome").orEmpty().substringBefore(" ")
                findViewById<TextView>(R.id.txtSaudacaoAdmin).text = "Bem-vindo, $nome"
            }
    }

    // total de documentos + quanto cresceu este mes em relacao ao que ja tinha antes
    private fun mostrarTotal(idTotal: Int, idVariacao: Int, docs: List<DocumentSnapshot>) {
        findViewById<TextView>(idTotal).text = docs.size.toString()

        val inicioDoMes = LocalDate.now().withDayOfMonth(1)
        val novos = docs.count { doc ->
            val data = doc.getDate("criadoEm") ?: return@count false
            val dia = data.toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
            !dia.isBefore(inicioDoMes)
        }
        val antes = docs.size - novos

        // documentos sem "criadoEm" (cadastrados antes do campo existir) contam como antigos
        findViewById<TextView>(idVariacao).text = when {
            antes > 0 -> "+${novos * 100 / antes}% vs. mês passado"
            novos > 0 -> "Tudo novo este mês"
            else -> ""
        }
    }

    // RF13: aulas cadastradas para o dia da semana de hoje
    private fun mostrarAulasDeHoje(docs: List<DocumentSnapshot>) {
        val lista = findViewById<LinearLayout>(R.id.listaAulasDia)
        lista.removeAllViews()

        val hoje = nomeDoDia(LocalDate.now().dayOfWeek)
        val aulasHoje = docs.filter { it.getString("dia") == hoje }
            .sortedBy { it.getString("inicio").orEmpty() }

        if (aulasHoje.isEmpty()) {
            lista.addView(textoVazio("Nenhuma aula hoje."))
            return
        }

        for (doc in aulasHoje) {
            val linha = layoutInflater.inflate(R.layout.item_aula_hoje, lista, false)
            linha.findViewById<TextView>(R.id.txtNomeAulaHoje).text = doc.getString("nome")
            linha.findViewById<TextView>(R.id.txtHorarioAulaHoje).text =
                "${doc.getString("inicio")} - ${doc.getString("fim")}"
            lista.addView(linha)
        }
    }

    // RF13.2: as 5 aulas com mais alunos; a barra mostra quanto da turma esta ocupada
    private fun mostrarPopulares(docs: List<DocumentSnapshot>) {
        val lista = findViewById<LinearLayout>(R.id.listaPopulares)
        lista.removeAllViews()

        val populares = docs.sortedByDescending { it.getLong("matriculados") ?: 0 }.take(5)

        if (populares.isEmpty()) {
            lista.addView(textoVazio("Nenhuma aula cadastrada."))
            return
        }

        for (doc in populares) {
            val vagas = doc.getLong("vagas")?.toInt() ?: 0
            val matriculados = doc.getLong("matriculados")?.toInt() ?: 0

            val linha = layoutInflater.inflate(R.layout.item_aula_popular, lista, false)
            linha.findViewById<TextView>(R.id.txtNomePopular).text = doc.getString("nome")
            linha.findViewById<TextView>(R.id.txtAlunosPopular).text = "$matriculados/$vagas alunos"
            linha.findViewById<ProgressBar>(R.id.barraPopular).progress =
                if (vagas > 0) matriculados * 100 / vagas else 0
            lista.addView(linha)
        }
    }

    // mesmos nomes que o admin grava no campo "dia" das aulas
    private fun nomeDoDia(dia: DayOfWeek): String = when (dia) {
        DayOfWeek.MONDAY -> "Segunda"
        DayOfWeek.TUESDAY -> "Terça"
        DayOfWeek.WEDNESDAY -> "Quarta"
        DayOfWeek.THURSDAY -> "Quinta"
        DayOfWeek.FRIDAY -> "Sexta"
        DayOfWeek.SATURDAY -> "Sábado"
        DayOfWeek.SUNDAY -> "Domingo"
    }

    private fun textoVazio(texto: String): TextView {
        val vazio = TextView(this)
        vazio.text = texto
        vazio.setTextColor(ContextCompat.getColor(this, R.color.fm_muted))
        vazio.setPadding(0, (12 * resources.displayMetrics.density).toInt(), 0, 0)
        return vazio
    }

    private fun avisar(erro: Exception) {
        Log.e("FIREBASE", "Erro ao carregar o painel", erro)
        Popups.avisarErro(this, erro)
    }

    // Cabeçalho ocupa a barra de status e a barra inferior respeita a navegação do sistema
    private fun ajustarBarras() {
        val header = findViewById<View>(R.id.headerAdmin)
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
