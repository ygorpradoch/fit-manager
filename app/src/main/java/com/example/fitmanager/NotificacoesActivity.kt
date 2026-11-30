package com.example.fitmanager

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.WriteBatch
import java.util.Date

class NotificacoesActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private var uid = ""

    private var notificacoes = listOf<DocumentSnapshot>() // as notificações lidas do banco
    private var mostrandoNaoLidas = false                 // false = aba "Todas"
    private var exemplosCriados = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_notificacoes)
        BarrasDoSistema.ajustar(
            this, findViewById<View>(R.id.headerNotificacoes), findViewById<View>(R.id.bottomNav)
        )

        uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        if (uid.isEmpty()) {
            finish()
            return
        }

        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }
        findViewById<View>(R.id.tabTodas).setOnClickListener { trocarAba(false) }
        findViewById<View>(R.id.tabNaoLidas).setOnClickListener { trocarAba(true) }

        BarraNavegacao.configurar(this, ItemNav.NOTIFICACOES)
        trocarAba(false)
    }

    override fun onStart() {
        super.onStart()
        if (uid.isEmpty()) return
        carregarNotificacoes()
    }

    private fun colecao(): CollectionReference {
        return db.collection("usuarios").document(uid).collection("notificacoes")
    }

    private fun carregarNotificacoes() {
        colecao().orderBy("criadoEm", Query.Direction.DESCENDING).get()
            .addOnSuccessListener { resultado ->
                if (resultado.isEmpty && !exemplosCriados) {
                    criarNotificacoesDeExemplo()
                } else {
                    notificacoes = resultado.documents
                    mostrarLista()
                }
            }
            .addOnFailureListener { erro -> Popups.avisarErro(this, erro) }
    }

    private fun trocarAba(naoLidas: Boolean) {
        mostrandoNaoLidas = naoLidas
        estilizarAba(findViewById<TextView>(R.id.tabTodas), !naoLidas)
        estilizarAba(findViewById<TextView>(R.id.tabNaoLidas), naoLidas)
        mostrarLista()
    }

    private fun estilizarAba(aba: TextView, ativa: Boolean) {
        aba.setBackgroundResource(if (ativa) R.drawable.bg_tab_ativa else R.drawable.bg_tab_inativa)
        aba.setTextColor(getColor(if (ativa) android.R.color.white else R.color.fm_muted))
    }

    private fun mostrarLista() {
        val lista = findViewById<LinearLayout>(R.id.listaNotificacoes)
        lista.removeAllViews()

        for (doc in notificacoes) {
            val lida = doc.getBoolean("lida") ?: false
            if (mostrandoNaoLidas && lida) continue // na aba "Não lidas", pula as já lidas
            lista.addView(criarCartao(doc, lida))
        }

        if (lista.childCount == 0) {
            val aviso = TextView(this)
            aviso.text = if (mostrandoNaoLidas) "Você não tem notificações não lidas." else "Você ainda não tem notificações."
            aviso.setTextColor(getColor(R.color.fm_muted))
            lista.addView(aviso)
        }
    }

    private fun criarCartao(doc: DocumentSnapshot, lida: Boolean): MaterialCardView {
        val lista = findViewById<LinearLayout>(R.id.listaNotificacoes)
        val cartao = layoutInflater.inflate(R.layout.item_notificacao, lista, false) as MaterialCardView

        cartao.findViewById<TextView>(R.id.txtTitulo).text = doc.getString("titulo")
        cartao.findViewById<TextView>(R.id.txtDescricao).text = doc.getString("descricao")
        cartao.findViewById<TextView>(R.id.txtTempo).text = formatarTempoDecorrido(doc.getDate("criadoEm"))

        val corTitulo = getColor(if (lida) R.color.fm_text_lida else R.color.fm_text)
        val corTexto = getColor(if (lida) R.color.fm_text_lida else R.color.fm_muted)
        val corPonto = getColor(if (lida) R.color.fm_text_lida else R.color.fm_blue)
        cartao.setCardBackgroundColor(getColor(if (lida) R.color.fm_card_lida else android.R.color.white))
        cartao.findViewById<TextView>(R.id.txtTitulo).setTextColor(corTitulo)
        cartao.findViewById<TextView>(R.id.txtDescricao).setTextColor(corTexto)
        cartao.findViewById<TextView>(R.id.txtTempo).setTextColor(corTexto)
        cartao.findViewById<View>(R.id.pontoStatus).backgroundTintList = ColorStateList.valueOf(corPonto)


        cartao.setOnClickListener {
            if (!lida) marcarComoLida(doc)
        }
        return cartao
    }

    private fun marcarComoLida(doc: DocumentSnapshot) {
        doc.reference.update("lida", true)
            .addOnSuccessListener { carregarNotificacoes() }
            .addOnFailureListener { erro -> Popups.avisarErro(this, erro) }
    }

    private fun criarNotificacoesDeExemplo() {
        exemplosCriados = true

        val lote = db.batch() // junta várias gravações e envia todas de uma vez
        adicionarExemplo(lote, "Treino de perna hoje", "Faça seu exercício diário", 2, false)
        adicionarExemplo(lote, "Treino de peito hoje", "Faça seu exercício diário", 24, true)
        adicionarExemplo(lote, "Treino de costas hoje", "Faça seu exercício diário", 48, true)
        adicionarExemplo(lote, "Conheça o crossfit", "Faça uma aula experimental", 50, false)
        adicionarExemplo(lote, "Verifique sua conta", "Verificação de conta", 72, true)

        lote.commit().addOnSuccessListener { carregarNotificacoes() }
    }

    private fun adicionarExemplo(lote: WriteBatch, titulo: String, descricao: String, horasAtras: Long, lida: Boolean) {
        val criadoEm = Timestamp(Date(System.currentTimeMillis() - horasAtras * 3_600_000))
        val notificacao = mapOf(
            "titulo" to titulo,
            "descricao" to descricao,
            "criadoEm" to criadoEm,
            "lida" to lida
        )
        lote.set(colecao().document(), notificacao)
    }
}