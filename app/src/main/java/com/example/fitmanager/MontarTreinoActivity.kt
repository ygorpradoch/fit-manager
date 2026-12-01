package com.example.fitmanager

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.text.bold
import androidx.core.text.buildSpannedString
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class MontarTreinoActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_UID_ALUNO = "uid_aluno"
        const val EXTRA_NOME_ALUNO = "nome_aluno"
        const val EXTRA_EMAIL = "email_aluno"
    }

    private val db = FirebaseFirestore.getInstance()
    private var uidAluno = ""

    private val tipos = listOf("Musculação", "Funcional", "Cardio")
    private val dias = listOf(
        "Segunda e Quinta", "Terça e Sexta", "Segunda, Quarta e Sexta",
        "Terça e Quinta", "Sábado", "Todos os dias"
    )

    private lateinit var edtNomeTreino: EditText
    private lateinit var spTipo: Spinner
    private lateinit var spDias: Spinner
    private lateinit var containerExercicios: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_montar_treino)
        ajustarBarras()

        // sem o uid do aluno nao tem onde salvar o treino
        uidAluno = intent.getStringExtra(EXTRA_UID_ALUNO).orEmpty()
        if (uidAluno.isEmpty()) {
            finish()
            return
        }

        val nomeAluno = intent.getStringExtra(EXTRA_NOME_ALUNO).orEmpty()
        val email = intent.getStringExtra(EXTRA_EMAIL).orEmpty()

        findViewById<TextView>(R.id.txtAluno).text = buildSpannedString {
            append("Aluno: ")
            bold { append(nomeAluno) }
            append(" · $email")
        }

        edtNomeTreino = findViewById(R.id.edtNomeTreino)
        spTipo = findViewById(R.id.spTipo)
        spDias = findViewById(R.id.spDias)
        containerExercicios = findViewById(R.id.containerExerciciosForm)

        configurarSpinner(spTipo, tipos)
        configurarSpinner(spDias, dias)

        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }
        findViewById<View>(R.id.btnCancelarTreino).setOnClickListener { finish() }
        findViewById<View>(R.id.btnAdicionarExercicio).setOnClickListener { adicionarExercicio() }
        findViewById<View>(R.id.btnSalvarTreino).setOnClickListener { salvar() }

        adicionarExercicio()
    }

    private fun configurarSpinner(spinner: Spinner, itens: List<String>) {
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, itens)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
    }

    private fun adicionarExercicio() {
        val item = layoutInflater.inflate(R.layout.item_exercicio_form, containerExercicios, false)
        containerExercicios.addView(item)

        // O primeiro exercício não pode ser removido
        if (containerExercicios.childCount > 1) {
            val remover = item.findViewById<TextView>(R.id.txtRemoverExercicio)
            remover.visibility = View.VISIBLE
            remover.setOnClickListener {
                containerExercicios.removeView(item)
                renumerarExercicios()
            }
        }
        renumerarExercicios()
    }

    private fun renumerarExercicios() {
        for (i in 0 until containerExercicios.childCount) {
            containerExercicios.getChildAt(i)
                .findViewById<TextView>(R.id.txtTituloExercicioForm).text = "Exercício ${i + 1}"
        }
    }

    private fun salvar() {
        var valido = true

        if (edtNomeTreino.text.toString().trim().isEmpty()) {
            edtNomeTreino.error = "Informe o nome do treino"
            valido = false
        }

        for (i in 0 until containerExercicios.childCount) {
            val nome = containerExercicios.getChildAt(i).findViewById<EditText>(R.id.edtNomeExercicio)
            if (nome.text.toString().trim().isEmpty()) {
                nome.error = "Informe o nome do exercício"
                valido = false
            }
        }

        if (!valido) return

        // cada exercicio vira um mapa dentro da lista "exercicios" do treino
        val exercicios = mutableListOf<Map<String, Any>>()
        for (i in 0 until containerExercicios.childCount) {
            val item = containerExercicios.getChildAt(i)
            exercicios.add(
                mapOf(
                    "nome" to texto(item, R.id.edtNomeExercicio),
                    "series" to (texto(item, R.id.edtSeries).toIntOrNull() ?: 0),
                    "repeticoes" to (texto(item, R.id.edtRepeticoes).toIntOrNull() ?: 0),
                    "carga" to texto(item, R.id.edtCarga),
                    "descanso" to texto(item, R.id.edtDescanso),
                    "equipamentos" to listOf<String>()
                )
            )
        }

        val treino = hashMapOf(
            "nome" to edtNomeTreino.text.toString().trim(),
            "tipo" to spTipo.selectedItem.toString(),
            "dias" to converterDias(spDias.selectedItem.toString()),
            "ordem" to 100, // treinos montados pelo admin aparecem depois dos de exemplo
            "exercicios" to exercicios,
            "criadoEm" to FieldValue.serverTimestamp()
        )

        val btnSalvar = findViewById<View>(R.id.btnSalvarTreino)
        btnSalvar.isEnabled = false

        // mesmo lugar que o TreinosRepositorio le: usuarios/{uid}/treinos
        db.collection("usuarios").document(uidAluno).collection("treinos").add(treino)
            .addOnSuccessListener {
                AlertDialog.Builder(this)
                    .setMessage("Treino salvo com sucesso!")
                    .setCancelable(false)
                    .setPositiveButton("OK") { _, _ -> finish() }
                    .show()
            }
            .addOnFailureListener { e ->
                btnSalvar.isEnabled = true
                Log.e("FIREBASE", "Erro ao salvar o treino", e)
                Popups.avisarErro(this, e)
            }
    }

    private fun texto(item: View, id: Int): String =
        item.findViewById<EditText>(id).text.toString().trim()

    // "Segunda e Quinta" -> ["seg", "qui"], que eh o formato que a Home do aluno usa
    private fun converterDias(texto: String): List<String> {
        if (texto == "Todos os dias") return listOf("seg", "ter", "qua", "qui", "sex", "sab", "dom")

        val dias = mutableListOf<String>()
        if (texto.contains("Segunda")) dias.add("seg")
        if (texto.contains("Terça")) dias.add("ter")
        if (texto.contains("Quarta")) dias.add("qua")
        if (texto.contains("Quinta")) dias.add("qui")
        if (texto.contains("Sexta")) dias.add("sex")
        if (texto.contains("Sábado")) dias.add("sab")
        return dias
    }

    // Cabeçalho ocupa a barra de status; o rodapé acompanha o teclado
    private fun ajustarBarras() {
        val header = findViewById<View>(R.id.headerMontarTreino)
        val topOriginal = header.paddingTop

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val teclado = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, 0, bars.right, maxOf(bars.bottom, teclado.bottom))
            header.updatePadding(top = topOriginal + bars.top)
            insets
        }
    }
}
