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
import kotlinx.coroutines.launch
import retrofit2.HttpException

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

        findViewById<View>(R.id.progresso).visibility = View.GONE
        findViewById<View>(R.id.scroll).visibility = View.VISIBLE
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
