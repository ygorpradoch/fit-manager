package com.example.fitmanager

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration

class AdminAparelhosActivity : AppCompatActivity() {

    private var aparelhos = listOf<Aparelho>()
    private var ouvinte: ListenerRegistration? = null
    private var carregou = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_admin_aparelhos)
        ajustarBarras()

        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }
        findViewById<View>(R.id.btnAdicionar).setOnClickListener { mostrarPopupAdicionar() }
        findViewById<EditText>(R.id.edtBuscar).doAfterTextChanged { renderizarLista() }

        BarraNavegacaoAdmin.configurar(this, ItemNavAdmin.APARELHOS)
    }

    // O ouvinte do Firestore liga quando a tela aparece e desliga quando ela sai
    override fun onStart() {
        super.onStart()
        observarAparelhos()
    }

    override fun onStop() {
        super.onStop()
        ouvinte?.remove()
    }

    // Lê a coleção "aparelhos" e atualiza a lista sempre que algo mudar no banco
    private fun observarAparelhos() {
        ouvinte = AparelhosRepositorio.observar(
            aoMudar = { lista ->
                aparelhos = lista
                carregou = true
                renderizarLista()
            },
            aoErro = { erro ->
                Log.e("FIREBASE", "Erro ao ler os aparelhos", erro)
                Popups.avisarErro(this, erro)
            }
        )
    }

    // Monta um card por aparelho, respeitando o texto da busca (nome ou tipo)
    private fun renderizarLista() {
        if (!carregou) return

        val container = findViewById<LinearLayout>(R.id.listaAparelhos)
        val filtro = findViewById<EditText>(R.id.edtBuscar).text.toString().trim()
        container.removeAllViews()

        val filtrados = aparelhos.filter {
            it.nome.contains(filtro, ignoreCase = true) || it.tipo.contains(filtro, ignoreCase = true)
        }

        if (filtrados.isEmpty()) {
            val vazio = TextView(this)
            vazio.text = if (filtro.isEmpty()) {
                "Nenhum aparelho cadastrado. Toque em + Adicionar."
            } else {
                "Nenhum aparelho encontrado."
            }
            vazio.setTextColor(ContextCompat.getColor(this, R.color.fm_muted))
            vazio.setPadding(0, (24 * resources.displayMetrics.density).toInt(), 0, 0)
            container.addView(vazio)
            return
        }

        for (aparelho in filtrados) {
            val card = layoutInflater.inflate(R.layout.item_admin_aparelho, container, false)
            card.findViewById<TextView>(R.id.txtNomeAparelho).text = aparelho.nome
            card.findViewById<TextView>(R.id.txtTipoAparelho).text = aparelho.tipo

            val txtStatus = card.findViewById<TextView>(R.id.txtStatus)
            txtStatus.text = aparelho.status
            if (aparelho.status == "Manutenção") {
                txtStatus.setBackgroundResource(R.drawable.bg_badge_manutencao)
                txtStatus.setTextColor(ContextCompat.getColor(this, R.color.fm_yellow))
            }

            txtStatus.setOnClickListener { mostrarPopupStatus(aparelho) }
            container.addView(card)
        }
    }

    // Popup "Adicionar novo aparelho" (RF18.2): grava um documento novo em "aparelhos"
    private fun mostrarPopupAdicionar() {
        val dialog = Dialogos.criar(this, R.layout.dialog_adicionar_aparelho)

        dialog.findViewById<View>(R.id.btnFechar).setOnClickListener { dialog.dismiss() }

        val btnAdicionar = dialog.findViewById<View>(R.id.btnAdicionarAparelho)
        btnAdicionar.setOnClickListener {
            val edtNome = dialog.findViewById<EditText>(R.id.edtNomeAparelho)
            val nome = edtNome.text.toString().trim()
            if (nome.isEmpty()) {
                edtNome.error = "Preencha este campo"
                return@setOnClickListener
            }

            val dados = hashMapOf<String, Any>(
                "nome" to nome,
                "tipo" to dialog.findViewById<Spinner>(R.id.spnTipo).selectedItem.toString(),
                "status" to dialog.findViewById<Spinner>(R.id.spnStatus).selectedItem.toString(),
                "criadoEm" to FieldValue.serverTimestamp()
            )

            btnAdicionar.isEnabled = false
            AparelhosRepositorio.colecao().add(dados)
                .addOnSuccessListener { dialog.dismiss() }
                .addOnFailureListener { e ->
                    btnAdicionar.isEnabled = true
                    Log.e("FIREBASE", "Erro ao adicionar o aparelho", e)
                    Popups.avisarErro(this, e)
                }
        }

        dialog.show()
    }

    // Popup "Alterar status - [nome]" (RF18.3): atualiza só o campo status
    private fun mostrarPopupStatus(aparelho: Aparelho) {
        val dialog = Dialogos.criar(this, R.layout.dialog_status_aparelho)

        dialog.findViewById<TextView>(R.id.txtTituloStatus).text = "Alterar status - ${aparelho.nome}"
        dialog.findViewById<View>(R.id.btnFechar).setOnClickListener { dialog.dismiss() }

        val spnStatus = dialog.findViewById<Spinner>(R.id.spnStatus)
        val opcoes = resources.getStringArray(R.array.status_aparelho)
        spnStatus.setSelection(opcoes.indexOf(aparelho.status).coerceAtLeast(0))

        val btnSalvar = dialog.findViewById<View>(R.id.btnSalvarStatus)
        btnSalvar.setOnClickListener {
            btnSalvar.isEnabled = false
            AparelhosRepositorio.colecao().document(aparelho.id)
                .update("status", spnStatus.selectedItem.toString())
                .addOnSuccessListener { dialog.dismiss() }
                .addOnFailureListener { e ->
                    btnSalvar.isEnabled = true
                    Log.e("FIREBASE", "Erro ao alterar o status", e)
                    Popups.avisarErro(this, e)
                }
        }

        dialog.show()
    }

    private fun ajustarBarras() {
        val header = findViewById<View>(R.id.headerAparelhos)
        val bottomNav = findViewById<View>(R.id.bottomNavAdmin)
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
