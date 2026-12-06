package pt.ua.biblioteca

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch
import retrofit2.HttpException

/** Ecrã inicial: pede email e password e autentica no servidor. */
class LoginActivity : AppCompatActivity() {

    private lateinit var session: Session

    private lateinit var emailLayout: TextInputLayout
    private lateinit var passwordLayout: TextInputLayout
    private lateinit var email: TextInputEditText
    private lateinit var password: TextInputEditText
    private lateinit var botao: MaterialButton
    private lateinit var progresso: CircularProgressIndicator

    override fun onCreate(savedInstanceState: Bundle?) {
        // Barra de estado com ícones escuros (o topo deste ecrã é amarelo)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        session = Session(this)

        // Se já existe sessão guardada, salta o login e vai direto para a lista
        if (session.token != null) {
            abrirLista()
            return
        }

        setContentView(R.layout.activity_login)
        findViewById<View>(R.id.cabecalho).espacoBarraEstado()
        findViewById<View>(R.id.raiz).espacoBarraNavegacao()

        emailLayout = findViewById(R.id.emailLayout)
        passwordLayout = findViewById(R.id.passwordLayout)
        email = findViewById(R.id.email)
        password = findViewById(R.id.password)
        botao = findViewById(R.id.btnLogin)
        progresso = findViewById(R.id.progresso)

        // Limpa o erro de um campo assim que o utilizador volta a escrever
        email.doAfterTextChanged { emailLayout.error = null }
        password.doAfterTextChanged { passwordLayout.error = null }

        // "Concluído" no teclado também faz login
        password.setOnEditorActionListener { _, acao, _ ->
            if (acao == EditorInfo.IME_ACTION_DONE) { tentarLogin(); true } else false
        }
        botao.setOnClickListener { tentarLogin() }
    }

    /** Valida os campos e envia as credenciais ao servidor. */
    private fun tentarLogin() {
        val textoEmail = email.text.toString().trim()
        val textoPassword = password.text.toString()

        // Validação local, com a mensagem por baixo do campo
        var valido = true
        if (textoEmail.isEmpty()) {
            emailLayout.error = getString(R.string.campo_obrigatorio); valido = false
        } else if (!Patterns.EMAIL_ADDRESS.matcher(textoEmail).matches()) {
            emailLayout.error = getString(R.string.email_invalido); valido = false
        }
        if (textoPassword.isEmpty()) {
            passwordLayout.error = getString(R.string.campo_obrigatorio); valido = false
        }
        if (!valido) return

        // O pedido de rede corre numa corrotina para não bloquear o ecrã
        aCarregar(true)
        lifecycleScope.launch {
            try {
                val resposta = ApiClient.get(session).login(textoEmail, textoPassword)
                session.token = resposta.token
                session.nome = resposta.nome
                abrirLista()
            } catch (e: HttpException) {
                passwordLayout.error = getString(R.string.login_invalido)   // o servidor respondeu 401
                aCarregar(false)
            } catch (e: Exception) {
                mostrarMensagem(R.string.erro_rede)                           // sem ligação, timeout, etc.
                aCarregar(false)
            }
        }
    }

    /** Enquanto espera pelo servidor: esconde o texto do botão, mostra o indicador e bloqueia os campos. */
    private fun aCarregar(sim: Boolean) {
        botao.isEnabled = !sim
        botao.text = if (sim) "" else getString(R.string.entrar)
        progresso.visibility = if (sim) View.VISIBLE else View.GONE
        email.isEnabled = !sim
        password.isEnabled = !sim
    }

    /** Abre a lista de livros e fecha o login (para o botão "voltar" não regressar aqui). */
    private fun abrirLista() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
