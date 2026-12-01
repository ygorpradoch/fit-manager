package com.example.fitmanager

import android.content.ContentValues
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MeuContratoActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private var temContrato = false

    private val camposDoContrato = listOf(
        "Aluno" to R.id.txtAluno,
        "Matrícula" to R.id.txtMatricula,
        "Início do contrato" to R.id.txtInicio,
        "Vigência" to R.id.txtVigencia,
        "Valor mensal" to R.id.txtValor,
        "Status" to R.id.txtStatus
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_meu_contrato)
        BarrasDoSistema.ajustar(this, findViewById<View>(R.id.headerContrato), null)

        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }
        findViewById<View>(R.id.btnBaixarPdf).setOnClickListener { baixarPdf() }

        carregarContrato()
    }

    private fun carregarContrato() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            finish()
            return
        }

        db.collection("usuarios").document(uid).get()
            .addOnSuccessListener { doc ->
                temContrato = doc.contains("contrato")

                escrever(R.id.txtPlano, doc.getString("contrato.plano") ?: "Sem plano contratado")
                escrever(R.id.txtAluno, doc.getString("nome") ?: "-")
                escrever(R.id.txtMatricula, doc.getString("matricula") ?: "-")
                escrever(R.id.txtInicio, doc.getString("contrato.inicio") ?: "-")
                escrever(R.id.txtVigencia, doc.getString("contrato.vigencia") ?: "-")

                val valor = doc.getDouble("contrato.valorMensal")
                escrever(R.id.txtValor, if (valor != null) formatarMoeda(valor) else "-")

                val status = doc.getString("contrato.status") ?: "-"
                escrever(R.id.txtStatus, status)
                val cor = if (status == "Ativo") R.color.fm_green else R.color.fm_red
                findViewById<TextView>(R.id.txtStatus).setTextColor(getColor(cor))
            }
            .addOnFailureListener { erro -> Popups.avisarErro(this, erro) }
    }

    private fun baixarPdf() {
        if (!temContrato) {
            Toast.makeText(this, "Você não possui um contrato ativo", Toast.LENGTH_SHORT).show()
        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            Toast.makeText(this, "Disponível a partir do Android 10", Toast.LENGTH_SHORT).show()
        } else {
            salvarPdfEmDownloads(montarPdf())
        }
    }

    private fun montarPdf(): PdfDocument {
        val pdf = PdfDocument()
        val pagina = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val folha = pagina.canvas

        val estiloTitulo = Paint()
        estiloTitulo.textSize = 22f
        estiloTitulo.isFakeBoldText = true
        val estiloTexto = Paint()
        estiloTexto.textSize = 14f

        folha.drawText("FitManager - Contrato", 40f, 60f, estiloTitulo)
        folha.drawText(textoDe(R.id.txtPlano), 40f, 110f, estiloTitulo)

        var y = 160f
        for ((rotulo, id) in camposDoContrato) {
            folha.drawText(rotulo, 40f, y, estiloTexto)
            folha.drawText(textoDe(id), 240f, y, estiloTexto)
            y += 30f
        }

        pdf.finishPage(pagina)
        return pdf
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun salvarPdfEmDownloads(pdf: PdfDocument) {
        val dados = ContentValues()
        dados.put(MediaStore.Downloads.DISPLAY_NAME, "contrato_fitmanager_${System.currentTimeMillis()}.pdf")
        dados.put(MediaStore.Downloads.MIME_TYPE, "application/pdf")

        try {
            val endereco = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, dados)
            if (endereco != null) {
                contentResolver.openOutputStream(endereco)?.use { pdf.writeTo(it) }
                Toast.makeText(this, "PDF salvo na pasta Downloads", Toast.LENGTH_LONG).show()
            }
        } catch (erro: Exception) {
            Toast.makeText(this, "Não foi possível gerar o PDF", Toast.LENGTH_SHORT).show()
        }
        pdf.close()
    }

    private fun escrever(id: Int, texto: String) {
        findViewById<TextView>(id).text = texto
    }

    private fun textoDe(id: Int): String {
        return findViewById<TextView>(id).text.toString()
    }
}