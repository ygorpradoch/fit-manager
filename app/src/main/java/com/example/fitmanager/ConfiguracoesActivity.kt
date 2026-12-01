package com.example.fitmanager

import android.app.Dialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth

class ConfiguracoesActivity : AppCompatActivity() {

    private val auth = FirebaseAuth.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_configuracoes)
        BarrasDoSistema.ajustar(this, findViewById<View>(R.id.headerConfig), null)

        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }
        findViewById<View>(R.id.itemMeuContrato).setOnClickListener {
            startActivity(Intent(this, MeuContratoActivity::class.java))
        }
        findViewById<View>(R.id.itemAlterarSenha).setOnClickListener { abrirPopupAlterarSenha() }
        findViewById<View>(R.id.itemSair).setOnClickListener { sair() }
    }

    // Encerra a sessão no Firebase e volta para o Login, apagando as telas anteriores
    private fun sair() {
        auth.signOut()
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
    }


    private fun abrirPopupAlterarSenha() {
        val popup = Popups.criar(this, R.layout.dialog_alterar_senha)
        val campoAtual = popup.findViewById<EditText>(R.id.edtSenhaAtual)
        val campoNova = popup.findViewById<EditText>(R.id.edtNovaSenha)
        val campoConfirmar = popup.findViewById<EditText>(R.id.edtConfirmarSenha)

        popup.findViewById<View>(R.id.btnFechar).setOnClickListener { popup.dismiss() }

        popup.findViewById<View>(R.id.btnAlterarSenha).setOnClickListener {
            val senhaAtual = campoAtual.text.toString()
            val novaSenha = campoNova.text.toString()
            val confirmacao = campoConfirmar.text.toString()

            if (senhaAtual.isEmpty()) {
                campoAtual.error = "Preencha este campo"
            } else if (!senhaForte(novaSenha)) {
                campoNova.error = "Mínimo de 8 caracteres, um número e uma letra maiúscula"
            } else if (novaSenha != confirmacao) {
                campoConfirmar.error = "As senhas não coincidem"
            } else {
                trocarSenha(senhaAtual, novaSenha, popup, campoAtual)
            }
        }
        popup.show()
    }

    private fun trocarSenha(senhaAtual: String, novaSenha: String, popup: Dialog, campoAtual: EditText) {
        val usuario = auth.currentUser
        val email = usuario?.email
        if (usuario == null || email == null) {
            sair()
            return
        }

        val credencial = EmailAuthProvider.getCredential(email, senhaAtual)

        usuario.reauthenticate(credencial)
            .addOnSuccessListener {
                usuario.updatePassword(novaSenha)
                    .addOnSuccessListener {
                        popup.dismiss()
                        mostrarSenhaAlterada()
                    }
                    .addOnFailureListener { erro -> Popups.avisarErro(this, erro) }
            }
            .addOnFailureListener { campoAtual.error = "Senha atual incorreta" }
    }

    private fun mostrarSenhaAlterada() {
        AlertDialog.Builder(this)
            .setMessage("Senha alterada com sucesso!")
            .setPositiveButton("OK", null)
            .show()
    }

    private fun senhaForte(senha: String): Boolean {
        return senha.length >= 8 && senha.any { it.isDigit() } && senha.any { it.isUpperCase() }
    }
}