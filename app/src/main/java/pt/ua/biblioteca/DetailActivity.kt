package pt.ua.biblioteca

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException
import retrofit2.Response

/** Detalhe de um livro. Recebe o "id" por Intent e pede os dados à API. */
class DetailActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail)
        configurarBarra(this)
        findViewById<View>(R.id.scroll).espacoBarraNavegacao()

        carregarDetalhe(intent.getIntExtra("id", 0))
    }

    /** Id do livro aberto (usado para voltar a carregar depois de reservar ou cancelar). */
    private val livroId get() = intent.getIntExtra("id", 0)

    private fun carregarDetalhe(id: Int) {
        lifecycleScope.launch {
            try {
                val livro = ApiClient.get(Session(this@DetailActivity)).livro(id)
                mostrarLivro(livro)
            } catch (e: HttpException) {
                if (e.code() == 401) irParaLogin() else falhou()
            } catch (e: Exception) {
                falhou()
            }
        }
    }

    /** Sem dados não há nada para mostrar: avisa e volta ao ecrã anterior. */
    private fun falhou() {
        mostrarMensagem(R.string.erro_rede)
        finish()
    }

    /** Preenche os campos do ecrã com os dados do livro. */
    private fun mostrarLivro(livro: Livro) {

        findViewById<TextView>(R.id.d_capa).text = livro.titulo.take(1).uppercase()
        findViewById<TextView>(R.id.d_titulo).text = livro.titulo
        findViewById<TextView>(R.id.d_autor_link).text = livro.autor ?: "-"
        findViewById<TextView>(R.id.d_estado).etiquetaDisponibilidade(livro.disponiveis)

        findViewById<TextView>(R.id.d_disp).text =
            if (livro.disponiveis > 0) resources.getQuantityString(R.plurals.exemplares, livro.disponiveis, livro.disponiveis)
            else getString(R.string.indisp_fmt, formatarData(livro.proxima))

        findViewById<TextView>(R.id.d_autor).text = livro.autor ?: "-"
        findViewById<TextView>(R.id.d_categoria).text = livro.categoria ?: "-"
        findViewById<TextView>(R.id.d_ano).text = livro.ano?.toString() ?: "-"
        findViewById<TextView>(R.id.d_isbn).text = livro.isbn ?: "-"
        findViewById<TextView>(R.id.d_desc).text =
            livro.descricao?.takeIf { it.isNotBlank() } ?: getString(R.string.sem_descricao)

        // Ligação ao autor (nome no cabeçalho e botão "Ver autor")
        val botaoAutor = findViewById<View>(R.id.d_ver_autor)
        val linkAutor = findViewById<View>(R.id.d_autor_link)
        val autorId = livro.autorId
        if (autorId != null) {
            val abrir = View.OnClickListener {
                startActivity(Intent(this, AutorActivity::class.java).putExtra("id", autorId))
            }
            botaoAutor.setOnClickListener(abrir)
            linkAutor.setOnClickListener(abrir)
        } else {
            botaoAutor.visibility = View.GONE
        }

        mostrarReserva(livro)

        findViewById<View>(R.id.progresso).visibility = View.GONE
        findViewById<View>(R.id.scroll).visibility = View.VISIBLE
    }

    /**
     * Zona de reserva:
     *  - já reservei este livro   -> lugar na fila e botão "Cancelar reserva"
     *  - não há exemplares livres -> pessoas na fila e botão "Reservar"
     *  - há exemplares livres     -> não aparece (basta ir à biblioteca)
     */
    private fun mostrarReserva(livro: Livro) {
        val caixa = findViewById<View>(R.id.d_reserva_caixa)
        val fila = findViewById<TextView>(R.id.d_fila)
        val botao = findViewById<MaterialButton>(R.id.d_reservar)
        val minhaReserva = livro.minhaReserva
        val semExemplares = livro.disponiveis <= livro.reservas

        when {
            minhaReserva != null -> {
                caixa.visibility = View.VISIBLE
                fila.setText(R.string.ja_reservou)
                botao.setText(R.string.cancelar_reserva)
                botao.setOnClickListener {
                    confirmarCancelarReserva(livro.titulo) {
                        acaoReserva(R.string.reserva_cancelada) { it.cancelarReserva(minhaReserva) }
                    }
                }
            }
            semExemplares -> {
                caixa.visibility = View.VISIBLE
                fila.text = resources.getQuantityString(R.plurals.pessoas_fila, livro.reservas, livro.reservas)
                botao.setText(R.string.reservar)
                botao.setOnClickListener {
                    acaoReserva(R.string.reserva_feita) { it.reservar(livro.id) }
                }
            }
            else -> caixa.visibility = View.GONE
        }
    }

    /** Envia o pedido de reservar/cancelar, mostra o resultado e volta a carregar o livro. */
    private fun acaoReserva(sucesso: Int, pedido: suspend (Api) -> Response<RespostaReserva>) {
        val botao = findViewById<MaterialButton>(R.id.d_reservar)
        botao.isEnabled = false
        lifecycleScope.launch {
            try {
                val resposta = pedido(ApiClient.get(Session(this@DetailActivity)))
                mostrarMensagem(mensagemReserva(resposta, sucesso))
                carregarDetalhe(livroId)
            } catch (e: CancellationException) {
                throw e                                   // o ecrã foi fechado: não é um erro
            } catch (e: HttpException) {
                if (e.code() == 401) irParaLogin() else mostrarMensagem(R.string.erro_rede)
            } catch (e: Exception) {
                mostrarMensagem(R.string.erro_rede)
            } finally {
                botao.isEnabled = true
            }
        }
    }
}

/**
 * Barra de topo dos ecrãs de detalhe: seta de voltar, sem logo.
 * Partilhada por DetailActivity e AutorActivity.
 */
fun configurarBarra(activity: AppCompatActivity) {
    val toolbar = activity.findViewById<MaterialToolbar>(R.id.toolbar)
    activity.setSupportActionBar(toolbar)
    activity.findViewById<View>(R.id.toolbarLogo).visibility = View.GONE
    activity.findViewById<View>(R.id.barra).espacoBarraEstado()
    toolbar.setNavigationIcon(R.drawable.ic_voltar)
    toolbar.setNavigationContentDescription(R.string.voltar)
    toolbar.setNavigationOnClickListener { activity.finish() }
    activity.title = ""
}
