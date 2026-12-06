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
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch
import retrofit2.HttpException

/** Detalhe de um autor: biografia e livros desse autor. Recebe o "id" por Intent. */
class AutorActivity : AppCompatActivity() {

    private val adapter = LivroAdapter(mostrarAutor = false) { livro ->
        startActivity(Intent(this, DetailActivity::class.java).putExtra("id", livro.id))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_autor)
        configurarBarra(this)
        findViewById<View>(R.id.scroll).espacoBarraNavegacao()

        findViewById<RecyclerView>(R.id.a_livros).apply {
            layoutManager = LinearLayoutManager(this@AutorActivity)
            adapter = this@AutorActivity.adapter
        }

        carregar(intent.getIntExtra("id", 0))
    }

    private fun carregar(id: Int) {
        lifecycleScope.launch {
            try {
                mostrar(ApiClient.get(Session(this@AutorActivity)).autor(id))
            } catch (e: HttpException) {
                if (e.code() == 401) irParaLogin() else falhou()
            } catch (e: Exception) {
                falhou()
            }
        }
    }

    private fun falhou() {
        mostrarMensagem(R.string.erro_rede)
        finish()
    }

    private fun mostrar(autor: AutorDetalhe) {
        findViewById<TextView>(R.id.a_iniciais).text = iniciais(autor.nome)
        findViewById<TextView>(R.id.a_nome).text = autor.nome
        findViewById<TextView>(R.id.a_sub).text = listOfNotNull(
            autor.nacionalidade?.takeIf { it.isNotBlank() },
            resources.getQuantityString(R.plurals.n_livros, autor.livros.size, autor.livros.size)
        ).joinToString(" · ")
        findViewById<TextView>(R.id.a_bio).text =
            autor.biografia?.takeIf { it.isNotBlank() } ?: getString(R.string.sem_biografia)
        adapter.submit(autor.livros)

        findViewById<View>(R.id.progresso).visibility = View.GONE
        findViewById<View>(R.id.scroll).visibility = View.VISIBLE
    }
}
