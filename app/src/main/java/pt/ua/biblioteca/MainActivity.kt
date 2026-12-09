package pt.ua.biblioteca

import android.graphics.Color
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

/**
 * Ecrã principal, com quatro separadores na barra inferior:
 * Livros, Autores, Empréstimos, Reservas e Perfil (cada um é um Fragment).
 * O menu da barra de topo tem a pesquisa e o "terminar sessão".
 */
class MainActivity : AppCompatActivity() {

    private lateinit var session: Session
    private lateinit var toolbar: MaterialToolbar
    private lateinit var nav: BottomNavigationView
    private var itemPesquisa: MenuItem? = null

    // --- Ciclo de vida ------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        session = Session(this)
        setContentView(R.layout.activity_main)

        toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)
        findViewById<View>(R.id.barra).espacoBarraEstado()

        nav = findViewById(R.id.nav)
        nav.setOnItemSelectedListener { item -> abrirSeparador(item.itemId); true }
        // Tocar de novo no separador atual volta ao topo da lista
        nav.setOnItemReselectedListener { (fragmentAtual() as? ListaFragment<*>)?.voltarAoTopo() }

        // Botão "voltar" do telemóvel: se houver uma pesquisa ativa, limpa-a em vez de sair da aplicação
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val atual = fragmentAtual() as? ListaFragment<*>
                if (itemPesquisa?.isActionViewExpanded == true || (atual != null && atual.termo.isNotEmpty())) {
                    limparPesquisa()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })

        if (savedInstanceState == null) {
            abrirSeparador(R.id.nav_livros)              // abre o primeiro separador (já vem selecionado)
        } else {
            atualizarTitulo(nav.selectedItemId)          // o Fragment é restaurado automaticamente
        }
    }

    // --- Separadores --------------------------------------------------------

    private fun abrirSeparador(id: Int) {
        val fragment: Fragment = when (id) {
            R.id.nav_autores -> AutoresFragment()
            R.id.nav_emprestimos -> EmprestimosFragment()
            R.id.nav_reservas -> ReservasFragment()
            R.id.nav_perfil -> PerfilFragment()
            else -> LivrosFragment()
        }
        itemPesquisa?.collapseActionView()
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
            .replace(R.id.conteudo, fragment)
            .commit()
        atualizarTitulo(id)
        invalidateOptionsMenu()
    }

    private fun atualizarTitulo(id: Int) {
        toolbar.title = getString(
            when (id) {
                R.id.nav_autores -> R.string.nav_autores
                R.id.nav_emprestimos -> R.string.nav_emprestimos
                R.id.nav_reservas -> R.string.nav_reservas
                R.id.nav_perfil -> R.string.nav_perfil
                else -> R.string.nav_livros
            }
        )
    }

    private fun fragmentAtual() = supportFragmentManager.findFragmentById(R.id.conteudo)

    // --- Menu ---------------------------------------------------------------

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        itemPesquisa = menu.findItem(R.id.action_search)

        // Pesquisa: ao submeter o texto, o separador atual recarrega a lista filtrada
        val pesquisa = itemPesquisa!!.actionView as SearchView
        pesquisa.maxWidth = Int.MAX_VALUE
        pesquisa.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(texto: String?): Boolean {
                (fragmentAtual() as? Pesquisavel)?.pesquisar(texto.orEmpty().trim())
                pesquisa.clearFocus()
                return true
            }
            // Ao apagar o texto todo (ou tocar no X), volta a mostrar todos os livros
            override fun onQueryTextChange(texto: String?): Boolean {
                val atual = fragmentAtual() as? ListaFragment<*>
                if (texto.isNullOrBlank() && atual != null && atual.termo.isNotEmpty()) {
                    (atual as? Pesquisavel)?.pesquisar("")
                }
                return true
            }
        })
        // Ao fechar a pesquisa, volta a mostrar tudo
        itemPesquisa!!.setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
            override fun onMenuItemActionExpand(item: MenuItem) = true
            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                val atual = fragmentAtual() as? ListaFragment<*>
                if (atual != null && atual.termo.isNotEmpty()) (atual as? Pesquisavel)?.pesquisar("")
                return true
            }
        })
        return true
    }

    /** A pesquisa só aparece nos separadores Livros e Autores. */
    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        val pesquisavel = nav.selectedItemId == R.id.nav_livros || nav.selectedItemId == R.id.nav_autores
        menu.findItem(R.id.action_search)?.apply {
            isVisible = pesquisavel
            (actionView as? SearchView)?.queryHint = getString(
                if (nav.selectedItemId == R.id.nav_autores) R.string.pesquisar_autores else R.string.pesquisar_livros
            )
        }
        return super.onPrepareOptionsMenu(menu)
    }

    /** Fecha a pesquisa e mostra de novo a lista completa (botão "Ver todos"). */
    fun limparPesquisa() {
        val item = itemPesquisa
        if (item != null && item.isActionViewExpanded) {
            item.collapseActionView()          // o listener de "collapse" já recarrega tudo
        } else {
            (fragmentAtual() as? Pesquisavel)?.pesquisar("")
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean =
        if (item.itemId == R.id.action_logout) {
            confirmarSaida()
            true
        } else {
            super.onOptionsItemSelected(item)
        }

    // --- Logout -------------------------------------------------------------

    /** Pergunta antes de terminar a sessão. */
    fun confirmarSaida() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.sair_confirmar_titulo)
            .setMessage(R.string.sair_confirmar_texto)
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.sair) { _, _ -> terminarSessao(avisarServidor = true) }
            .show()
    }

    /**
     * Termina a sessão: invalida o token no servidor (se avisarServidor), apaga a sessão local
     * e volta ao login, limpando o histórico de ecrãs.
     * Com avisarServidor = false é usado quando o servidor responde 401 (token inválido ou expirado).
     */
    fun terminarSessao(avisarServidor: Boolean) {
        lifecycleScope.launch {
            if (avisarServidor) {
                try { ApiClient.get(session).logout() } catch (_: Exception) { /* mesmo sem rede, sai */ }
            }
            irParaLogin()
        }
    }
}
