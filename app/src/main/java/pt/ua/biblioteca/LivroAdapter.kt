package pt.ua.biblioteca

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

/** Liga a lista de livros às linhas do RecyclerView (layout item_livro.xml). */
class LivroAdapter(
    private val mostrarAutor: Boolean = true,
    private val aoClicar: (Livro) -> Unit
) : RecyclerView.Adapter<LivroAdapter.LivroViewHolder>() {

    private var livros = listOf<Livro>()

    /** Substitui a lista e atualiza o ecrã. */
    fun submit(novos: List<Livro>) {
        livros = novos
        notifyDataSetChanged()
    }

    /** Guarda as referências aos elementos de uma linha (evita procurá-los sempre). */
    class LivroViewHolder(vista: View) : RecyclerView.ViewHolder(vista) {
        val capa: TextView = vista.findViewById(R.id.capa)
        val titulo: TextView = vista.findViewById(R.id.titulo)
        val autor: TextView = vista.findViewById(R.id.sub)
        val extra: TextView = vista.findViewById(R.id.extra)
        val disponibilidade: TextView = vista.findViewById(R.id.disp)
    }

    override fun onCreateViewHolder(pai: ViewGroup, tipo: Int): LivroViewHolder {
        val vista = LayoutInflater.from(pai.context).inflate(R.layout.item_livro, pai, false)
        return LivroViewHolder(vista)
    }

    override fun getItemCount() = livros.size

    override fun onBindViewHolder(holder: LivroViewHolder, posicao: Int) {
        val livro = livros[posicao]
        holder.capa.text = livro.titulo.take(1).uppercase()
        holder.titulo.text = livro.titulo
        holder.autor.text = livro.autor ?: "-"
        holder.autor.visibility = if (mostrarAutor) View.VISIBLE else View.GONE
        holder.extra.text = listOfNotNull(livro.categoria, livro.ano?.toString()).joinToString(" · ")
        holder.extra.visibility = if (holder.extra.text.isEmpty()) View.GONE else View.VISIBLE
        holder.disponibilidade.etiquetaDisponibilidade(livro.disponiveis)
        holder.itemView.setOnClickListener { aoClicar(livro) }
    }
}
