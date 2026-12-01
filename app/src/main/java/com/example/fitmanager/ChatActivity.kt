package com.example.fitmanager

import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class ChatActivity : AppCompatActivity() {

    companion object {
        private const val URL_GROQ = "https://api.groq.com/openai/v1/chat/completions"
        private const val MODELO = "openai/gpt-oss-20b"

        // RF12.2: so fala de treino, aula e do app, e nunca da diagnostico ou receita
        private const val PROMPT_SISTEMA =
            "Você é o Gym Bot, assistente do FitManager, o app da academia da Unifor. " +
            "Responda sempre em português, de forma curta (no máximo 4 frases) e amigável. " +
            "Ajude com dúvidas sobre treinos, exercícios, aulas coletivas e uso do aplicativo. " +
            "No app: a aba Treinos mostra os treinos do aluno, a aba Aulas permite se inscrever " +
            "e cancelar inscrições, e em Perfil > Configurações dá para ver o contrato e trocar a senha. " +
            "Nunca dê diagnósticos médicos, não receite remédios ou suplementos e não monte dietas. " +
            "Se perguntarem sobre dor, lesão ou saúde, recomende procurar um médico ou o instrutor. " +
            "Se a pergunta não tiver relação com academia ou com o app, diga educadamente que só ajuda com esses assuntos."
    }

    // guarda a conversa para mandar junto em cada pergunta
    private val historico = mutableListOf<JSONObject>()
    private var esperandoResposta = false

    private lateinit var scrollChat: ScrollView
    private lateinit var layoutMensagens: LinearLayout
    private lateinit var edtMensagem: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_chat)
        ajustarBarraDeStatus()

        scrollChat = findViewById(R.id.scrollChat)
        layoutMensagens = findViewById(R.id.layoutMensagens)
        edtMensagem = findViewById(R.id.edtMensagem)

        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }
        findViewById<View>(R.id.btnEnviar).setOnClickListener { enviarMensagem() }

        edtMensagem.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                enviarMensagem()
                true
            } else {
                false
            }
        }

        adicionarMensagem("Olá, você está falando com o Gym Bot! Como posso te ajudar hoje?", false)
    }


    private fun enviarMensagem() {
        val texto = edtMensagem.text.toString().trim()
        if (texto.isEmpty() || esperandoResposta) return

        adicionarMensagem(texto, true)
        edtMensagem.text.clear()
        historico.add(mensagem("user", texto))

        esperandoResposta = true
        val balaoDigitando = adicionarMensagem("Digitando...", false)

        // internet nao pode rodar na thread da tela, senao o Android trava o app
        Thread {
            val resposta = perguntarParaIa()
            runOnUiThread {
                esperandoResposta = false
                balaoDigitando.text = resposta
                historico.add(mensagem("assistant", resposta))
                scrollChat.post { scrollChat.fullScroll(View.FOCUS_DOWN) }
            }
        }.start()
    }

    // chama a API do Groq (mesmo formato da API da OpenAI) e devolve o texto da resposta
    private fun perguntarParaIa(): String {
        if (BuildConfig.GROQ_API_KEY.isEmpty()) {
            return "O chat está sem a chave da IA. Coloque GROQ_API_KEY no local.properties."
        }

        try {
            // manda o prompt do sistema + as ultimas mensagens, para a IA lembrar da conversa
            val mensagens = JSONArray()
            mensagens.put(mensagem("system", PROMPT_SISTEMA))
            for (m in historico.takeLast(10)) mensagens.put(m)

            val corpo = JSONObject()
            corpo.put("model", MODELO)
            corpo.put("messages", mensagens)
            corpo.put("max_completion_tokens", 400)
            corpo.put("reasoning_effort", "low")
            corpo.put("include_reasoning", false)

            val conexao = URL(URL_GROQ).openConnection() as HttpURLConnection
            conexao.requestMethod = "POST"
            conexao.connectTimeout = 10000
            conexao.readTimeout = 20000
            conexao.doOutput = true
            conexao.setRequestProperty("Content-Type", "application/json")
            conexao.setRequestProperty("Authorization", "Bearer ${BuildConfig.GROQ_API_KEY}")

            conexao.outputStream.use { it.write(corpo.toString().toByteArray(Charsets.UTF_8)) }

            if (conexao.responseCode != 200) {
                val erro = conexao.errorStream?.bufferedReader()?.readText()
                Log.e("GROQ", "Erro ${conexao.responseCode}: $erro")
                return "Não consegui responder agora. Tente de novo em instantes."
            }

            val texto = conexao.inputStream.bufferedReader().readText()
            return JSONObject(texto)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()
        } catch (e: Exception) {
            Log.e("GROQ", "Erro ao chamar a IA", e)
            return "Sem conexão com a internet. Verifique e tente de novo."
        }
    }

    private fun mensagem(papel: String, texto: String): JSONObject {
        val m = JSONObject()
        m.put("role", papel)
        m.put("content", texto)
        return m
    }

    private fun adicionarMensagem(texto: String, doUsuario: Boolean): TextView {
        val layout = if (doUsuario) R.layout.item_mensagem_usuario else R.layout.item_mensagem_bot
        val balao = layoutInflater.inflate(layout, layoutMensagens, false) as TextView
        balao.text = texto
        layoutMensagens.addView(balao)

        scrollChat.post { scrollChat.fullScroll(View.FOCUS_DOWN) }
        return balao
    }

    private fun ajustarBarraDeStatus() {
        val header = findViewById<View>(R.id.headerChat)
        val paddingTopOriginal = header.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val teclado = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, 0, bars.right, maxOf(bars.bottom, teclado.bottom))
            header.updatePadding(top = paddingTopOriginal + bars.top)
            insets
        }
    }
}
