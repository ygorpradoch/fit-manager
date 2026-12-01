package com.example.fitmanager

import android.app.Dialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date

class PerfilActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private var uid = ""
    private lateinit var objetivos: ObjetivosDoAluno

    // Dados atuais do aluno (usados para preencher o popup "Editar Perfil")
    private var nomeAtual = ""
    private var pesoAtual: Double? = null
    private var alturaAtual: Double? = null
    private var fotoBase64: String? = null
    private var imagemDoPopup: ImageView? = null


    private val escolherFoto =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) salvarFoto(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_perfil)
        BarrasDoSistema.ajustar(
            this, findViewById<View>(R.id.headerPerfil), findViewById<View>(R.id.bottomNav)
        )


        uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        if (uid.isEmpty()) {
            finish()
            return
        }
        objetivos = ObjetivosDoAluno(this, uid)

        findViewById<View>(R.id.btnConfiguracoes).setOnClickListener {
            startActivity(Intent(this, ConfiguracoesActivity::class.java))
        }
        findViewById<View>(R.id.btnAdicionarObjetivo).setOnClickListener {
            objetivos.abrirPopupAdicionar()
        }
        findViewById<View>(R.id.btnEditarPerfil).setOnClickListener {
            abrirPopupEditarPerfil()
        }

        BarraNavegacao.configurar(this, ItemNav.PERFIL)
    }


    override fun onStart() {
        super.onStart()
        if (uid.isEmpty()) return
        carregarPerfil()
        objetivos.carregar()
    }

    private fun carregarPerfil() {
        db.collection("usuarios").document(uid).get()
            .addOnSuccessListener { doc ->
                nomeAtual = doc.getString("nome") ?: ""
                pesoAtual = doc.getDouble("peso")
                alturaAtual = doc.getDouble("altura")
                fotoBase64 = doc.getString("fotoBase64")


                if (!doc.contains("contrato")) criarContratoDeExemplo()

                mostrarPerfil()
            }
            .addOnFailureListener { erro -> Popups.avisarErro(this, erro) }
    }


    private fun mostrarPerfil() {
        val peso = pesoAtual
        val altura = alturaAtual

        escrever(R.id.txtNomeAluno, if (nomeAtual.isEmpty()) "Aluno" else nomeAtual)
        escrever(R.id.txtPeso, if (peso != null) "${formatarNumero(peso)} kg" else "-")
        escrever(R.id.txtAltura, if (altura != null) "${formatarNumero(altura)} m" else "-")


        if (peso != null && altura != null && altura > 0) {
            escrever(R.id.txtImc, String.format(LOCALE_BR, "%.1f", peso / (altura * altura)))
        } else {
            escrever(R.id.txtImc, "-")
        }

        FotoPerfil.mostrar(findViewById<ImageView>(R.id.imgAvatar), fotoBase64)
    }


    private fun criarContratoDeExemplo() {
        val hoje = SimpleDateFormat("dd/MM/yyyy", LOCALE_BR).format(Date())
        val contrato = hashMapOf(
            "plano" to "Plano Mensal Unifor Gym",
            "inicio" to hoje,
            "vigencia" to "12 meses",
            "valorMensal" to 89.9,
            "status" to "Ativo"
        )
        val dados = mapOf("matricula" to "2026" + (1000..9999).random(), "contrato" to contrato)

        db.collection("usuarios").document(uid).update(dados)
    }

    private fun abrirPopupEditarPerfil() {
        val popup = Popups.criar(this, R.layout.dialog_editar_perfil)
        val campoNome = popup.findViewById<EditText>(R.id.edtNome)
        val campoPeso = popup.findViewById<EditText>(R.id.edtPeso)
        val campoAltura = popup.findViewById<EditText>(R.id.edtAltura)


        val peso = pesoAtual
        val altura = alturaAtual
        campoNome.setText(nomeAtual)
        campoPeso.setText(if (peso != null) formatarNumero(peso) else "")
        campoAltura.setText(if (altura != null) formatarNumero(altura) else "")

        imagemDoPopup = popup.findViewById<ImageView>(R.id.imgFotoDialog)
        FotoPerfil.mostrar(imagemDoPopup, fotoBase64)
        popup.setOnDismissListener { imagemDoPopup = null }

        popup.findViewById<View>(R.id.btnFechar).setOnClickListener { popup.dismiss() }

        popup.findViewById<View>(R.id.btnAlterarFoto).setOnClickListener {
            escolherFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }

        popup.findViewById<View>(R.id.btnSalvar).setOnClickListener {
            val nome = campoNome.text.toString().trim()
            val novoPeso = campoPeso.text.toString().replace(',', '.').toDoubleOrNull()
            val novaAltura = campoAltura.text.toString().replace(',', '.').toDoubleOrNull()

            if (nome.isEmpty()) {
                campoNome.error = "Preencha este campo"
            } else if (novoPeso == null || novoPeso <= 0) {
                campoPeso.error = "Digite um peso válido"
            } else if (novaAltura == null || novaAltura < 0.5 || novaAltura > 2.5) {
                campoAltura.error = "Digite a altura em metros, ex.: 1,65"
            } else {
                salvarPerfil(nome, novoPeso, novaAltura, popup)
            }
        }
        popup.show()
    }


    private fun salvarPerfil(nome: String, peso: Double, altura: Double, popup: Dialog) {
        val dados = mapOf("nome" to nome, "peso" to peso, "altura" to altura)

        db.collection("usuarios").document(uid).update(dados)
            .addOnSuccessListener {
                popup.dismiss()
                carregarPerfil()
            }
            .addOnFailureListener { erro -> Popups.avisarErro(this, erro) }
    }


    private fun salvarFoto(uri: Uri) {
        val texto = FotoPerfil.converterParaTexto(this, uri)
        if (texto == null) {
            Toast.makeText(this, "Não foi possível ler a imagem", Toast.LENGTH_SHORT).show()
            return
        }

        db.collection("usuarios").document(uid).update("fotoBase64", texto)
            .addOnSuccessListener {
                fotoBase64 = texto
                FotoPerfil.mostrar(findViewById<ImageView>(R.id.imgAvatar), texto)
                FotoPerfil.mostrar(imagemDoPopup, texto)
            }
            .addOnFailureListener { erro -> Popups.avisarErro(this, erro) }
    }

    private fun escrever(id: Int, texto: String) {
        findViewById<TextView>(id).text = texto
    }
}