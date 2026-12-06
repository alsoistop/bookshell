package pt.ua.biblioteca

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

/** Liga a lista de autores às linhas do RecyclerView (layout item_autor.xml). */
class AutorAdapter(
    private val aoClicar: (Autor) -> Unit
) : RecyclerView.Adapter<AutorAdapter.AutorViewHolder>() {

    private var autores = listOf<Autor>()

    fun submit(novos: List<Autor>) {
        autores = novos
        notifyDataSetChanged()
    }

    class AutorViewHolder(vista: View) : RecyclerView.ViewHolder(vista) {
        val iniciais: TextView = vista.findViewById(R.id.iniciais)
        val nome: TextView = vista.findViewById(R.id.nome)
        val sub: TextView = vista.findViewById(R.id.sub)
    }

    override fun onCreateViewHolder(pai: ViewGroup, tipo: Int) = AutorViewHolder(
        LayoutInflater.from(pai.context).inflate(R.layout.item_autor, pai, false)
    )

    override fun getItemCount() = autores.size

    override fun onBindViewHolder(holder: AutorViewHolder, posicao: Int) {
        val autor = autores[posicao]
        val res = holder.itemView.resources
        holder.iniciais.text = iniciais(autor.nome)
        holder.nome.text = autor.nome
        // Ex.: "Portugal · 3 livros"
        holder.sub.text = listOfNotNull(
            autor.nacionalidade?.takeIf { it.isNotBlank() },
            res.getQuantityString(R.plurals.n_livros, autor.livros, autor.livros)
        ).joinToString(" · ")
        holder.itemView.setOnClickListener { aoClicar(autor) }
    }
}
