package pt.ua.biblioteca

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import retrofit2.HttpException

/** Separadores que aceitam a pesquisa do menu (Livros e Autores). */
interface Pesquisavel {
    fun pesquisar(texto: String)
}

/**
 * Base comum dos separadores com lista (Livros, Autores, Empréstimos).
 * Trata do "puxar para atualizar", dos filtros, do estado vazio e dos erros de rede,
 * para que cada separador só tenha de dizer o que carrega e como o mostra.
 */
abstract class ListaFragment<T> : Fragment(R.layout.fragment_lista) {

    private lateinit var refresh: SwipeRefreshLayout
    private lateinit var lista: RecyclerView
    private lateinit var vazio: View

    /** Texto atual da pesquisa ("" = sem filtro). */
    var termo = ""
        protected set

    /** Todos os itens recebidos do servidor (antes do filtro local). */
    private var itens: List<T> = emptyList()
    private var filtro = 0

    /** Pedido ao servidor em curso (para o cancelar se chegar uma pesquisa mais recente). */
    private var carregamento: Job? = null

    // --- O que cada separador define ----------------------------------------

    protected abstract val adapter: RecyclerView.Adapter<*>
    @get:StringRes protected abstract val textoVazio: Int
    @get:DrawableRes protected abstract val iconeVazio: Int

    /** Pede os itens ao servidor. */
    protected abstract suspend fun carregar(api: Api, termo: String): List<T>

    /** Entrega ao adapter os itens a mostrar. */
    protected abstract fun mostrar(itens: List<T>)

    /** Filtros opcionais (ex.: Todos / Disponíveis). O primeiro é o selecionado por omissão. */
    protected open val filtros: List<Int> = emptyList()

    /** Aplica o filtro número [indice] (posição em [filtros]). */
    protected open fun filtrar(itens: List<T>, indice: Int): List<T> = itens

    // --- Ciclo de vida ------------------------------------------------------

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        refresh = view.findViewById(R.id.refresh)
        lista = view.findViewById(R.id.lista)
        vazio = view.findViewById(R.id.vazio)

        lista.layoutManager = LinearLayoutManager(requireContext())
        lista.adapter = adapter

        refresh.setColorSchemeResources(R.color.preto)
        refresh.setProgressBackgroundColorSchemeResource(R.color.amarelo)
        refresh.setOnRefreshListener { recarregar() }

        // "Ver todos": limpa a pesquisa e volta à lista completa
        view.findViewById<View>(R.id.limparPesquisa).setOnClickListener {
            (activity as? MainActivity)?.limparPesquisa()
        }

        criarFiltros(view)
        recarregar()
    }

    private fun criarFiltros(view: View) {
        if (filtros.isEmpty()) return
        view.findViewById<View>(R.id.filtrosScroll).visibility = View.VISIBLE
        val grupo = view.findViewById<ChipGroup>(R.id.filtros)
        filtros.forEachIndexed { i, texto ->
            val chip = LayoutInflater.from(requireContext()).inflate(R.layout.chip_filtro, grupo, false) as Chip
            chip.id = View.generateViewId()
            chip.setText(texto)
            chip.tag = i
            grupo.addView(chip)
            if (i == filtro) chip.isChecked = true
        }
        grupo.setOnCheckedStateChangeListener { g, ids ->
            filtro = ids.firstOrNull()?.let { g.findViewById<Chip>(it).tag as Int } ?: 0
            atualizarLista()
        }
    }

    // --- Dados --------------------------------------------------------------

    /** Volta a pedir os dados ao servidor. */
    fun recarregar() {
        // Cancela o pedido anterior: assim uma resposta antiga (de letras já apagadas)
        // nunca substitui o resultado da pesquisa mais recente
        carregamento?.cancel()
        refresh.isRefreshing = true
        carregamento = viewLifecycleOwner.lifecycleScope.launch {
            try {
                itens = carregar(ApiClient.get(Session(requireContext())), termo)
                atualizarLista()
            } catch (e: CancellationException) {
                throw e                                   // o ecrã foi fechado: não é um erro
            } catch (e: HttpException) {
                // 401 = token inválido ou expirado: volta ao login
                if (e.code() == 401) (activity as? MainActivity)?.terminarSessao(avisarServidor = false)
                else mostrarErro()
            } catch (e: Exception) {
                mostrarErro()
            } finally {
                // Só o pedido mais recente (não cancelado) esconde o indicador de carregamento
                if (isActive) refresh.isRefreshing = false
            }
        }
    }

    private fun atualizarLista() {
        // Barra "Resultados para ..." só quando há pesquisa
        view?.let { v ->
            v.findViewById<View>(R.id.barraPesquisa).visibility = if (termo.isEmpty()) View.GONE else View.VISIBLE
            v.findViewById<TextView>(R.id.textoPesquisa).text = getString(R.string.resultados_para, termo)
        }
        val visiveis = filtrar(itens, filtro)
        mostrar(visiveis)
        mostrarVazio(visiveis.isEmpty(), textoVazio, iconeVazio)
    }

    private fun mostrarErro() {
        itens = emptyList()
        mostrar(itens)
        mostrarVazio(true, R.string.erro_rede, R.drawable.ic_aviso)
    }

    private fun mostrarVazio(sim: Boolean, @StringRes texto: Int, @DrawableRes icone: Int) {
        vazio.visibility = if (sim) View.VISIBLE else View.GONE
        vazio.findViewById<TextView>(R.id.vazioTexto).setText(texto)
        vazio.findViewById<ImageView>(R.id.vazioIcone).setImageResource(icone)
    }

    fun voltarAoTopo() {
        if (::lista.isInitialized) lista.smoothScrollToPosition(0)
    }
}
