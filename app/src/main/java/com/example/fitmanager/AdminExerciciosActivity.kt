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
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.ListenerRegistration

class AdminExerciciosActivity : AppCompatActivity() {

    private var exercicios = listOf<ExercicioAdmin>()
    private var ouvinte: ListenerRegistration? = null
    private var carregou = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_admin_exercicios)
        ajustarBarras()

        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }

        findViewById<View>(R.id.btnAdicionar).setOnClickListener {
            startActivity(Intent(this, AdminExercicioFormActivity::class.java))
        }

        // Filtra a lista enquanto o usuário digita
        findViewById<EditText>(R.id.edtBuscar).doAfterTextChanged { renderizarLista() }

        BarraNavegacaoAdmin.configurar(this, ItemNavAdmin.EXERCICIOS)
    }

    // O ouvinte do Firestore liga quando a tela aparece e desliga quando ela sai
    override fun onStart() {
        super.onStart()
        observarExercicios()
    }

    override fun onStop() {
        super.onStop()
        ouvinte?.remove()
    }

    // Lê a coleção "exercicios" e atualiza a lista sempre que algo mudar no banco
    private fun observarExercicios() {
        ouvinte = ExerciciosRepositorio.observar(
            aoMudar = { lista ->
                exercicios = lista
                carregou = true
                renderizarLista()
            },
            aoErro = { erro ->
                Log.e("FIREBASE", "Erro ao ler os exercícios", erro)
                Popups.avisarErro(this, erro)
            }
        )
    }

    // Monta um card por exercício, respeitando o texto da busca
    private fun renderizarLista() {
        if (!carregou) return

        val container = findViewById<LinearLayout>(R.id.listaExercicios)
        val filtro = findViewById<EditText>(R.id.edtBuscar).text.toString().trim()
        container.removeAllViews()

        val lista = exercicios.filter { it.nome.contains(filtro, ignoreCase = true) }

        if (lista.isEmpty()) {
            val vazio = TextView(this)
            vazio.text = if (filtro.isEmpty()) {
                "Nenhum exercício cadastrado. Toque em + Adicionar."
            } else {
                "Nenhum exercício encontrado."
            }
            vazio.setTextColor(ContextCompat.getColor(this, R.color.fm_muted))
            vazio.setPadding(0, (24 * resources.displayMetrics.density).toInt(), 0, 0)
            container.addView(vazio)
            return
        }

        for (exercicio in lista) {
            val card = layoutInflater.inflate(R.layout.item_admin_exercicio, container, false)
            card.findViewById<TextView>(R.id.txtNomeExercicio).text = exercicio.nome
            card.findViewById<TextView>(R.id.txtCategoria).text = exercicio.categorias.firstOrNull() ?: ""
            card.findViewById<View>(R.id.btnMaisExercicio).setOnClickListener { mostrarMenu(exercicio) }
            container.addView(card)
        }
    }

    // usa o mesmo popup de menu das aulas, so troca os textos dos botoes
    private fun mostrarMenu(exercicio: ExercicioAdmin) {
        val dialog = Dialogos.criar(this, R.layout.dialog_admin_aula_menu)

        dialog.findViewById<TextView>(R.id.txtTituloMenu).text = exercicio.nome
        dialog.findViewById<MaterialButton>(R.id.btnEditar).text = "Editar Exercício"
        dialog.findViewById<MaterialButton>(R.id.btnExcluir).text = "Excluir Exercício"
        dialog.findViewById<View>(R.id.btnFechar).setOnClickListener { dialog.dismiss() }

        dialog.findViewById<View>(R.id.btnVerDetalhes).setOnClickListener {
            dialog.dismiss()
            val intent = Intent(this, AdminExercicioDetalheActivity::class.java)
            intent.putExtra(AdminExercicioDetalheActivity.EXTRA_EXERCICIO_ID, exercicio.id)
            startActivity(intent)
        }

        dialog.findViewById<View>(R.id.btnEditar).setOnClickListener {
            dialog.dismiss()
            val intent = Intent(this, AdminExercicioFormActivity::class.java)
            intent.putExtra(AdminExercicioFormActivity.EXTRA_EXERCICIO_ID, exercicio.id)
            startActivity(intent)
        }

        dialog.findViewById<View>(R.id.btnExcluir).setOnClickListener {
            dialog.dismiss()
            Dialogos.confirmar(
                this,
                titulo = "Excluir Exercício?",
                mensagem = "Essa ação remove o exercício de todos os treinos que o utilizam.",
                textoEsquerda = "Cancelar",
                estiloEsquerda = EstiloBotao.CONTORNO,
                textoDireita = "Confirmar",
                estiloDireita = EstiloBotao.PERIGO
            ) {
                excluirExercicio(exercicio)
            }
        }

        dialog.show()
    }

    // Apaga o exercício do catálogo e dos treinos; a lista se atualiza sozinha pelo ouvinte
    private fun excluirExercicio(exercicio: ExercicioAdmin) {
        ExerciciosRepositorio.excluir(
            exercicio,
            aoErro = { erro ->
                Log.e("FIREBASE", "Erro ao excluir o exercício", erro)
                Popups.avisarErro(this, erro)
            },
            aoTerminar = { treinosAtualizados ->
                if (!treinosAtualizados) {
                    Toast.makeText(
                        this,
                        "Exercício excluído, mas não foi possível removê-lo dos treinos dos alunos",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }

    private fun ajustarBarras() {
        val header = findViewById<View>(R.id.headerExercicios)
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
