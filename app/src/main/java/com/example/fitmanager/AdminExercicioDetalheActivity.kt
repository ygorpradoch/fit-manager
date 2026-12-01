package com.example.fitmanager

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.firebase.firestore.ListenerRegistration

class AdminExercicioDetalheActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_EXERCICIO_ID = "exercicioId"
    }

    private var exercicioId = ""
    private var video = ""
    private var ouvinte: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_admin_exercicio_detalhe)
        ajustarBarras()

        exercicioId = intent.getStringExtra(EXTRA_EXERCICIO_ID).orEmpty()
        if (exercicioId.isEmpty()) {
            finish()
            return
        }

        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }
        findViewById<View>(R.id.btnVideo).setOnClickListener { abrirVideo() }

        BarraNavegacaoAdmin.configurar(this, ItemNavAdmin.EXERCICIOS)
    }

    override fun onStart() {
        super.onStart()
        if (exercicioId.isEmpty()) return
        observarExercicio()
    }

    override fun onStop() {
        super.onStop()
        ouvinte?.remove()
    }

    // Lê o documento exercicios/{id} e atualiza a tela sempre que ele mudar
    private fun observarExercicio() {
        ouvinte = ExerciciosRepositorio.observarPorId(
            exercicioId,
            aoMudar = { exercicio ->
                if (exercicio == null) {
                    // O exercício foi excluído enquanto a tela estava aberta
                    finish()
                } else {
                    preencher(exercicio)
                }
            },
            aoErro = { erro ->
                Log.e("FIREBASE", "Erro ao ler o exercício", erro)
                Popups.avisarErro(this, erro)
            }
        )
    }

    private fun preencher(exercicio: ExercicioAdmin) {
        video = exercicio.video

        findViewById<TextView>(R.id.txtTituloDetalhe).text = exercicio.nome
        findViewById<TextView>(R.id.txtInstrucoes).text = exercicio.instrucoes
        findViewById<TextView>(R.id.txtEquipamentos).text = "• ${exercicio.aparelho}"
        findViewById<TextView>(R.id.txtCategorias).text = exercicio.categorias.joinToString(", ")

        val txtDificuldade = findViewById<TextView>(R.id.txtDificuldade)
        txtDificuldade.text = exercicio.dificuldade

        // iniciante fica verde, o resto fica amarelo
        if (exercicio.dificuldade == "Iniciante") {
            txtDificuldade.setBackgroundResource(R.drawable.bg_badge_ativo)
            txtDificuldade.setTextColor(ContextCompat.getColor(this, R.color.fm_green))
        } else {
            txtDificuldade.setBackgroundResource(R.drawable.bg_badge_manutencao)
            txtDificuldade.setTextColor(ContextCompat.getColor(this, R.color.fm_yellow))
        }
    }

    private fun abrirVideo() {
        if (video.isBlank()) {
            Toast.makeText(this, "Esse exercício não tem vídeo cadastrado", Toast.LENGTH_SHORT).show()
            return
        }
        abrirLink(this, video)
    }

    private fun ajustarBarras() {
        val header = findViewById<View>(R.id.headerDetalhe)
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
