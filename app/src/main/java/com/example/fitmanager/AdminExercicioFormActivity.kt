package com.example.fitmanager

import android.os.Bundle
import android.util.Log
import android.util.Patterns
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.firebase.firestore.FieldValue

// Serve para Adicionar Exercício (id vazio) e para Editar Exercício (id recebido)
class AdminExercicioFormActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_EXERCICIO_ID = "exercicioId"
    }

    private lateinit var checkboxes: List<CheckBox>
    private var exercicioId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_admin_exercicio_form)
        ajustarBarras()

        checkboxes = listOf(
            findViewById(R.id.chkPeito),
            findViewById(R.id.chkCostas),
            findViewById(R.id.chkPernas),
            findViewById(R.id.chkBracos),
            findViewById(R.id.chkCore),
            findViewById(R.id.chkCardio),
            findViewById(R.id.chkCorpoInteiro),
            findViewById(R.id.chkFuncional)
        )

        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }
        findViewById<View>(R.id.btnCancelar).setOnClickListener { finish() }
        findViewById<View>(R.id.btnSalvar).setOnClickListener { salvar() }

        exercicioId = intent.getStringExtra(EXTRA_EXERCICIO_ID)
        val id = exercicioId
        if (id != null) carregarParaEdicao(id)
    }

    // Edição: busca o exercício, muda o título e preenche os campos (RF17.2.1)
    private fun carregarParaEdicao(id: String) {
        findViewById<TextView>(R.id.txtTituloForm).text = "Editar Exercício"
        val btnSalvar = findViewById<View>(R.id.btnSalvar)
        btnSalvar.isEnabled = false

        ExerciciosRepositorio.colecao().document(id).get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    Toast.makeText(this, "Exercício não encontrado", Toast.LENGTH_SHORT).show()
                    finish()
                    return@addOnSuccessListener
                }
                preencher(ExercicioAdmin.de(doc))
                btnSalvar.isEnabled = true
            }
            .addOnFailureListener { e ->
                Log.e("FIREBASE", "Erro ao carregar o exercício", e)
                Popups.avisarErro(this, e)
                finish()
            }
    }

    private fun preencher(exercicio: ExercicioAdmin) {
        findViewById<EditText>(R.id.edtNomeExercicio).setText(exercicio.nome)
        findViewById<EditText>(R.id.edtInstrucoes).setText(exercicio.instrucoes)
        findViewById<EditText>(R.id.edtVideo).setText(exercicio.video)

        for (checkbox in checkboxes) {
            checkbox.isChecked = exercicio.categorias.contains(checkbox.text.toString())
        }

        selecionar(R.id.spnAparelho, R.array.aparelhos_exercicio, exercicio.aparelho)
        selecionar(R.id.spnDificuldade, R.array.dificuldades, exercicio.dificuldade)
    }

    private fun selecionar(idSpinner: Int, idArray: Int, valor: String) {
        val opcoes = resources.getStringArray(idArray)
        findViewById<Spinner>(idSpinner).setSelection(opcoes.indexOf(valor).coerceAtLeast(0))
    }

    // Valida o formulário e grava no Firestore (cria ou atualiza)
    private fun salvar() {
        val edtNome = findViewById<EditText>(R.id.edtNomeExercicio)
        val edtVideo = findViewById<EditText>(R.id.edtVideo)

        val nome = edtNome.text.toString().trim().replace(Regex("\\s+"), " ")
        if (nome.isEmpty()) {
            edtNome.error = "Preencha este campo"
            return
        }

        val categorias = checkboxes.filter { it.isChecked }.map { it.text.toString() }
        if (categorias.isEmpty()) {
            Toast.makeText(this, "Escolha pelo menos uma categoria", Toast.LENGTH_SHORT).show()
            return
        }

        // O link é opcional; se vier sem "https://" a gente completa
        val video = normalizarLink(edtVideo.text.toString())
        if (video.isNotEmpty() && !Patterns.WEB_URL.matcher(video).matches()) {
            edtVideo.error = "Digite um link válido"
            return
        }

        val dados = ExerciciosRepositorio.dados(
            nome = nome,
            categorias = categorias,
            aparelho = findViewById<Spinner>(R.id.spnAparelho).selectedItem.toString(),
            dificuldade = findViewById<Spinner>(R.id.spnDificuldade).selectedItem.toString(),
            instrucoes = findViewById<EditText>(R.id.edtInstrucoes).text.toString().trim(),
            video = video
        )

        findViewById<View>(R.id.btnSalvar).isEnabled = false

        // O treino do aluno acha o vídeo pelo nome, então dois exercícios não podem ter o mesmo nome
        ExerciciosRepositorio.colecao().whereEqualTo("nomeBusca", chaveDoNome(nome)).get()
            .addOnSuccessListener { achados ->
                val duplicado = achados.documents.any { it.id != exercicioId }
                if (duplicado) {
                    findViewById<View>(R.id.btnSalvar).isEnabled = true
                    edtNome.error = "Já existe um exercício com este nome"
                    return@addOnSuccessListener
                }
                gravar(dados)
            }
            .addOnFailureListener { e -> aoFalhar(e) }
    }

    private fun gravar(dados: HashMap<String, Any>) {
        val id = exercicioId

        if (id == null) {
            dados["criadoEm"] = FieldValue.serverTimestamp()
            ExerciciosRepositorio.colecao().add(dados)
                .addOnSuccessListener { aoSalvar() }
                .addOnFailureListener { e -> aoFalhar(e) }
        } else {
            ExerciciosRepositorio.colecao().document(id).update(dados)
                .addOnSuccessListener { aoSalvar() }
                .addOnFailureListener { e -> aoFalhar(e) }
        }
    }

    private fun aoSalvar() {
        Toast.makeText(this, "Exercício salvo", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun aoFalhar(e: Exception) {
        findViewById<View>(R.id.btnSalvar).isEnabled = true
        Log.e("FIREBASE", "Erro ao salvar o exercício", e)
        Popups.avisarErro(this, e)
    }

    private fun ajustarBarras() {
        val header = findViewById<View>(R.id.headerForm)
        val topOriginal = header.paddingTop

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            v.setPadding(bars.left, 0, bars.right, bars.bottom)
            header.updatePadding(top = topOriginal + bars.top)
            insets
        }
    }
}
