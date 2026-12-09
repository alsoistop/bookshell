package pt.ua.biblioteca

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException

// Os cinco separadores do ecrã principal (MainActivity).


/** Separador "Livros": lista de livros, pesquisa e filtro Todos / Disponíveis. */
class LivrosFragment : ListaFragment<Livro>(), Pesquisavel {

    override val adapter = LivroAdapter { livro ->
        startActivity(Intent(requireContext(), DetailActivity::class.java).putExtra("id", livro.id))
    }
    override val textoVazio = R.string.sem_livros
    override val iconeVazio = R.drawable.ic_livro
    override val filtros = listOf(R.string.filtro_todos, R.string.filtro_disponiveis)

    override suspend fun carregar(api: Api, termo: String) = api.livros(termo)
    override fun mostrar(itens: List<Livro>) = adapter.submit(itens)
    override fun filtrar(itens: List<Livro>, indice: Int) =
        if (indice == 1) itens.filter { it.disponiveis > 0 } else itens

    override fun pesquisar(texto: String) {
        termo = texto
        recarregar()
    }
}


/** Separador "Autores": lista de autores com pesquisa pelo nome. */
class AutoresFragment : ListaFragment<Autor>(), Pesquisavel {

    override val adapter = AutorAdapter { autor ->
        startActivity(Intent(requireContext(), AutorActivity::class.java).putExtra("id", autor.id))
    }
    override val textoVazio = R.string.sem_autores
    override val iconeVazio = R.drawable.ic_autores

    override suspend fun carregar(api: Api, termo: String) = api.autores(termo)
    override fun mostrar(itens: List<Autor>) = adapter.submit(itens)

    override fun pesquisar(texto: String) {
        termo = texto
        recarregar()
    }
}


/** Separador "Empréstimos": os empréstimos do utilizador, com filtro por estado. */
class EmprestimosFragment : ListaFragment<Emprestimo>() {

    override val adapter = EmprestimoAdapter { e ->
        startActivity(Intent(requireContext(), DetailActivity::class.java).putExtra("id", e.livroId))
    }
    override val textoVazio = R.string.sem_emprestimos
    override val iconeVazio = R.drawable.ic_emprestimos
    override val filtros = listOf(
        R.string.filtro_todos, R.string.filtro_ativos, R.string.filtro_atrasados, R.string.filtro_devolvidos
    )

    override suspend fun carregar(api: Api, termo: String) = api.emprestimos()
    override fun mostrar(itens: List<Emprestimo>) = adapter.submit(itens)
    override fun filtrar(itens: List<Emprestimo>, indice: Int) = when (indice) {
        1 -> itens.filter { it.estado == "ativo" }
        2 -> itens.filter { it.estado == "atrasado" }
        3 -> itens.filter { it.estado == "devolvido" }
        else -> itens
    }
}


/** Separador "Reservas": as reservas ativas do utilizador, com o lugar na fila e o botão Cancelar. */
class ReservasFragment : ListaFragment<Reserva>() {

    override val adapter = ReservaAdapter(
        aoClicar = { r ->
            startActivity(Intent(requireContext(), DetailActivity::class.java).putExtra("id", r.livroId))
        },
        aoCancelar = { r -> requireContext().confirmarCancelarReserva(r.titulo) { cancelar(r) } }
    )
    override val textoVazio = R.string.sem_reservas
    override val iconeVazio = R.drawable.ic_reserva

    override suspend fun carregar(api: Api, termo: String) = api.reservas()
    override fun mostrar(itens: List<Reserva>) = adapter.submit(itens)

    /** Ao voltar do detalhe de um livro (onde pode ter reservado ou cancelado), atualiza a lista. */
    private var primeiraVez = true

    override fun onResume() {
        super.onResume()
        if (primeiraVez) primeiraVez = false else recarregar()
    }

    /** Pede ao servidor para cancelar e volta a carregar a lista. */
    private fun cancelar(r: Reserva) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val resposta = ApiClient.get(Session(requireContext())).cancelarReserva(r.id)
                requireContext().mostrarMensagem(requireContext().mensagemReserva(resposta, R.string.reserva_cancelada))
                recarregar()
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                if (e.code() == 401) (activity as? MainActivity)?.terminarSessao(avisarServidor = false)
                else requireContext().mostrarMensagem(R.string.erro_rede)
            } catch (e: Exception) {
                requireContext().mostrarMensagem(R.string.erro_rede)
            }
        }
    }
}


/** Separador "Perfil": dados do utilizador, resumo dos empréstimos e terminar sessão. */
class PerfilFragment : Fragment(R.layout.fragment_perfil) {

    private lateinit var refresh: SwipeRefreshLayout

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        refresh = view.findViewById(R.id.refresh)
        refresh.setColorSchemeResources(R.color.preto)
        refresh.setProgressBackgroundColorSchemeResource(R.color.amarelo)
        refresh.setOnRefreshListener { carregar(view) }

        view.findViewById<MaterialButton>(R.id.p_sair).setOnClickListener {
            (activity as? MainActivity)?.confirmarSaida()
        }

        // Enquanto o servidor não responde, mostra já o nome guardado no login
        mostrarNome(view, Session(requireContext()).nome)
        carregar(view)
    }

    private fun mostrarNome(view: View, nome: String?) {
        view.findViewById<TextView>(R.id.p_iniciais).text = iniciais(nome)
        view.findViewById<TextView>(R.id.p_ola).text = getString(R.string.ola_fmt, nome?.substringBefore(' ') ?: "")
    }

    /**
     * Aviso vermelho quando há multas por pagar ou livros atrasados
     * (nesses casos o utilizador não pode levar nem reservar livros).
     */
    private fun mostrarAviso(view: View, p: Perfil) {
        val aviso = view.findViewById<View>(R.id.p_aviso)
        val texto = view.findViewById<TextView>(R.id.p_aviso_texto)
        when {
            p.divida > 0 -> texto.text = getString(R.string.aviso_multa, euros(p.divida))
            p.atrasados > 0 -> texto.setText(R.string.aviso_atraso)
        }
        aviso.visibility = if (p.divida > 0 || p.atrasados > 0) View.VISIBLE else View.GONE
    }

    private fun carregar(view: View) {
        refresh.isRefreshing = true
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val p = ApiClient.get(Session(requireContext())).perfil()
                mostrarNome(view, p.nome)
                view.findViewById<TextView>(R.id.p_email_topo).text = p.email ?: ""
                view.findViewById<TextView>(R.id.p_email).text = p.email ?: "-"
                view.findViewById<TextView>(R.id.p_telefone).text = p.telefone?.takeIf { it.isNotBlank() } ?: "-"
                view.findViewById<TextView>(R.id.p_ativos).text = p.ativos.toString()
                view.findViewById<TextView>(R.id.p_atrasados).text = p.atrasados.toString()
                view.findViewById<TextView>(R.id.p_total).text = p.total.toString()
                mostrarAviso(view, p)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                if (e.code() == 401) (activity as? MainActivity)?.terminarSessao(avisarServidor = false)
                else requireContext().mostrarMensagem(R.string.erro_rede)
            } catch (e: Exception) {
                requireContext().mostrarMensagem(R.string.erro_rede)
            } finally {
                refresh.isRefreshing = false
            }
        }
    }
}
