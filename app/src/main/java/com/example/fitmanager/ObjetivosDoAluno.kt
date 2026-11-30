package com.example.fitmanager

import android.app.Activity
import android.app.Dialog
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot


class ObjetivosDoAluno(private val tela: Activity, private val uid: String) {

    private val db = FirebaseFirestore.getInstance()

    private fun colecao() = db.collection("usuarios").document(uid).collection("objetivos")


    fun carregar() {
        colecao().orderBy("criadoEm").get()
            .addOnSuccessListener { resultado -> mostrar(resultado) }
            .addOnFailureListener { erro -> Popups.avisarErro(tela, erro) }
    }

    private fun mostrar(resultado: QuerySnapshot) {
        val lista = tela.findViewById<LinearLayout>(R.id.listaObjetivos)
        lista.removeAllViews()

        if (resultado.isEmpty) {
            val aviso = TextView(tela)
            aviso.text = "Nenhum objetivo ainda. Toque no + para adicionar."
            aviso.setTextColor(tela.getColor(R.color.fm_muted))
            lista.addView(aviso)
            return
        }

        for (doc in resultado) {
            val nome = doc.getString("nome") ?: ""
            val atual = doc.getDouble("atual") ?: 0.0
            val meta = doc.getDouble("meta") ?: 0.0
            val unidade = doc.getString("unidade") ?: ""

            val linha = tela.layoutInflater.inflate(R.layout.item_objetivo, lista, false)
            linha.findViewById<TextView>(R.id.txtObjetivo).text =
                "$nome: ${formatarNumero(atual)} / ${formatarNumero(meta)} $unidade"
            linha.findViewById<ProgressBar>(R.id.progressObjetivo).progress = calcularProgresso(atual, meta)
            lista.addView(linha)
        }
    }

    private fun calcularProgresso(atual: Double, meta: Double): Int {
        val maior = maxOf(atual, meta)
        if (maior == 0.0) return 0
        return (minOf(atual, meta) / maior * 100).toInt()
    }

    fun abrirPopupAdicionar() {
        val popup = Popups.criar(tela, R.layout.dialog_adicionar_objetivo)
        val campoNome = popup.findViewById<EditText>(R.id.edtNomeObjetivo)
        val campoAtual = popup.findViewById<EditText>(R.id.edtValorAtual)
        val campoMeta = popup.findViewById<EditText>(R.id.edtMeta)

        popup.findViewById<View>(R.id.btnFechar).setOnClickListener { popup.dismiss() }

        popup.findViewById<View>(R.id.btnConfirmarObjetivo).setOnClickListener {
            val nome = campoNome.text.toString().trim()
            val atual = extrairNumero(campoAtual.text.toString())
            val meta = extrairNumero(campoMeta.text.toString())

            if (nome.isEmpty()) {
                campoNome.error = "Preencha este campo"
            } else if (atual == null) {
                campoAtual.error = "Digite um valor, ex.: 40kg"
            } else if (meta == null) {
                campoMeta.error = "Digite um valor, ex.: 60kg"
            } else {
                val unidade = campoMeta.text.toString().filter { it.isLetter() }
                salvar(nome, atual, meta, unidade, popup)
            }
        }
        popup.show()
    }

    private fun salvar(nome: String, atual: Double, meta: Double, unidade: String, popup: Dialog) {
        val objetivo = hashMapOf(
            "nome" to nome,
            "atual" to atual,
            "meta" to meta,
            "unidade" to unidade,
            "criadoEm" to FieldValue.serverTimestamp()
        )

        colecao().add(objetivo)
            .addOnSuccessListener {
                popup.dismiss()
                carregar()
            }
            .addOnFailureListener { erro -> Popups.avisarErro(tela, erro) }
    }

    private fun extrairNumero(texto: String): Double? {
        val numeros = texto.filter { it.isDigit() || it == ',' || it == '.' }
        return numeros.replace(',', '.').toDoubleOrNull()
    }
}