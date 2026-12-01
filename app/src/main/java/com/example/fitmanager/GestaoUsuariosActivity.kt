package com.example.fitmanager

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doOnTextChanged
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

// Um aluno da coleção "usuarios" do Firestore
data class Usuario(
    val uid: String,
    val nome: String,
    val email: String,
    val ativo: Boolean
) {
    // "Matheus Lima" -> "ML"
    val iniciais: String
        get() = nome.trim().split(" ")
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
}

class GestaoUsuariosActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private var ouvinte: ListenerRegistration? = null

    private var usuarios = listOf<Usuario>()

    private lateinit var edtBusca: EditText
    private lateinit var listaUsuarios: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_gestao_usuarios)
        ajustarBarras()

        edtBusca = findViewById(R.id.edtBusca)
        listaUsuarios = findViewById(R.id.listaUsuarios)

        // A seta leva de volta para o painel, limpando as telas que estiverem por cima dele
        findViewById<View>(R.id.btnVoltar).setOnClickListener {
            val intent = Intent(this, AdminHomeActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            startActivity(intent)
        }

        edtBusca.doOnTextChanged { _, _, _, _ -> montarLista() }

        BarraNavegacaoAdmin.configurar(this, ItemNavAdmin.USUARIOS)
    }

    override fun onStart() {
        super.onStart()
        lerUsuarios()
    }

    override fun onStop() {
        super.onStop()
        ouvinte?.remove()
    }

    // le so os alunos da colecao "usuarios" e atualiza a lista quando algo mudar
    private fun lerUsuarios() {
        ouvinte = db.collection("usuarios").whereEqualTo("tipo", "aluno")
            .addSnapshotListener { resultado, erro ->
                if (erro != null) {
                    Log.e("FIREBASE", "Erro ao ler os usuários", erro)
                    Popups.avisarErro(this, erro)
                    return@addSnapshotListener
                }
                if (resultado == null) return@addSnapshotListener

                usuarios = resultado.documents.map { doc ->
                    Usuario(
                        uid = doc.id,
                        nome = doc.getString("nome").orEmpty(),
                        email = doc.getString("email").orEmpty(),
                        ativo = doc.getBoolean("ativo") ?: true
                    )
                }.sortedBy { it.nome.lowercase() }

                montarLista()
            }
    }

    // Monta um card por usuário, aplicando o filtro da busca (nome ou e-mail)
    private fun montarLista() {
        listaUsuarios.removeAllViews()
        val filtro = edtBusca.text.toString().trim()

        val filtrados = usuarios.filter {
            filtro.isEmpty() ||
                it.nome.contains(filtro, ignoreCase = true) ||
                it.email.contains(filtro, ignoreCase = true)
        }

        if (filtrados.isEmpty()) {
            val vazio = TextView(this)
            vazio.text = "Nenhum usuário encontrado."
            vazio.setTextColor(ContextCompat.getColor(this, R.color.fm_muted))
            vazio.textSize = 14f
            vazio.setPadding(0, (24 * resources.displayMetrics.density).toInt(), 0, 0)
            listaUsuarios.addView(vazio)
            return
        }

        for (usuario in filtrados) {
            val card = layoutInflater.inflate(R.layout.item_usuario, listaUsuarios, false)

            card.findViewById<TextView>(R.id.txtAvatarUsuario).text = usuario.iniciais
            card.findViewById<TextView>(R.id.txtNomeUsuario).text = usuario.nome
            card.findViewById<TextView>(R.id.txtMatriculaUsuario).text =
                if (usuario.ativo) usuario.email
                else "${usuario.email} · Desativado"

            // Usuário desativado fica mais apagado
            card.alpha = if (usuario.ativo) 1f else 0.55f

            card.findViewById<View>(R.id.btnMenuUsuario).setOnClickListener {
                mostrarPopupAcoes(usuario)
            }
            listaUsuarios.addView(card)
        }
    }

    // Popup com as ações possíveis para o usuário escolhido
    private fun mostrarPopupAcoes(usuario: Usuario) {
        val dialog = Dialogos.criar(this, R.layout.dialog_acoes_usuario)

        dialog.findViewById<TextView>(R.id.txtNomeDialogo).text = usuario.nome
        dialog.findViewById<View>(R.id.btnFechar).setOnClickListener { dialog.dismiss() }

        val btnDesativar = dialog.findViewById<MaterialButton>(R.id.btnDesativarUsuario)
        btnDesativar.text = if (usuario.ativo) "Desativar Usuário" else "Reativar Usuário"

        dialog.findViewById<View>(R.id.btnMontarTreino).setOnClickListener {
            dialog.dismiss()
            val intent = Intent(this, MontarTreinoActivity::class.java)
            intent.putExtra(MontarTreinoActivity.EXTRA_UID_ALUNO, usuario.uid)
            intent.putExtra(MontarTreinoActivity.EXTRA_NOME_ALUNO, usuario.nome)
            intent.putExtra(MontarTreinoActivity.EXTRA_EMAIL, usuario.email)
            startActivity(intent)
        }

        btnDesativar.setOnClickListener {
            dialog.dismiss()
            if (usuario.ativo) {
                confirmarDesativacao(usuario)
            } else {
                mudarAtivo(usuario, true)
            }
        }

        dialog.findViewById<View>(R.id.btnExcluirConta).setOnClickListener {
            dialog.dismiss()
            confirmarExclusao(usuario)
        }

        dialog.show()
    }

    private fun confirmarDesativacao(usuario: Usuario) {
        Dialogos.confirmar(
            activity = this,
            titulo = "Desativar Usuário?",
            mensagem = "O usuário perderá o acesso ao aplicativo até ser reativado.",
            textoEsquerda = "Cancelar",
            estiloEsquerda = EstiloBotao.CONTORNO,
            textoDireita = "Confirmar",
            estiloDireita = EstiloBotao.PERIGO
        ) {
            mudarAtivo(usuario, false)
        }
    }

    // grava o campo "ativo"; a lista atualiza sozinha pelo ouvinte
    private fun mudarAtivo(usuario: Usuario, ativo: Boolean) {
        db.collection("usuarios").document(usuario.uid).update("ativo", ativo)
            .addOnSuccessListener {
                val texto = if (ativo) "Usuário reativado." else "Usuário desativado."
                Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e -> Popups.avisarErro(this, e) }
    }

    private fun confirmarExclusao(usuario: Usuario) {
        Dialogos.confirmar(
            activity = this,
            titulo = "Excluir Conta?",
            mensagem = "Esta ação é permanente e não poderá ser desfeita.",
            textoEsquerda = "Cancelar",
            estiloEsquerda = EstiloBotao.CONTORNO,
            textoDireita = "Excluir",
            estiloDireita = EstiloBotao.PERIGO
        ) {
            excluir(usuario)
        }
    }

    // apaga so o documento no Firestore. A conta no Auth so pode ser apagada por um
    // servidor, mas sem o documento o login ja bloqueia o acesso
    private fun excluir(usuario: Usuario) {
        db.collection("usuarios").document(usuario.uid).delete()
            .addOnSuccessListener {
                Toast.makeText(this, "Conta excluída.", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e -> Popups.avisarErro(this, e) }
    }

    private fun ajustarBarras() {
        val header = findViewById<View>(R.id.headerGestao)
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
