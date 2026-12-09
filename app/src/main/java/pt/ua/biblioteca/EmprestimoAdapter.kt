package pt.ua.biblioteca

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Liga a lista de empréstimos às linhas do RecyclerView (layout item_emprestimo.xml). */
class EmprestimoAdapter(
    private val aoClicar: (Emprestimo) -> Unit
) : RecyclerView.Adapter<EmprestimoAdapter.EmprestimoViewHolder>() {

    private var emprestimos = listOf<Emprestimo>()

    fun submit(novos: List<Emprestimo>) {
        emprestimos = novos
        notifyDataSetChanged()
    }

    class EmprestimoViewHolder(vista: View) : RecyclerView.ViewHolder(vista) {
        val faixa: View = vista.findViewById(R.id.faixa)
        val titulo: TextView = vista.findViewById(R.id.titulo)
        val estado: TextView = vista.findViewById(R.id.estado)
        val autor: TextView = vista.findViewById(R.id.autor)
        val inicio: TextView = vista.findViewById(R.id.inicio)
        val prazo: TextView = vista.findViewById(R.id.prazo)
        val contagem: TextView = vista.findViewById(R.id.contagem)
        val multa: TextView = vista.findViewById(R.id.multa)
    }

    override fun onCreateViewHolder(pai: ViewGroup, tipo: Int) = EmprestimoViewHolder(
        LayoutInflater.from(pai.context).inflate(R.layout.item_emprestimo, pai, false)
    )

    override fun getItemCount() = emprestimos.size

    override fun onBindViewHolder(h: EmprestimoViewHolder, posicao: Int) {
        val e = emprestimos[posicao]
        val ctx = h.itemView.context
        val res = ctx.resources

        h.titulo.text = e.titulo
        h.autor.text = e.autor ?: "-"
        h.inicio.text = ctx.getString(R.string.emprestado_em, formatarData(e.dataInicio))

        when (e.estado) {
            "devolvido" -> {
                h.estado.etiqueta(R.string.estado_devolvido, R.drawable.tag_cinzento, R.color.preto)
                h.faixa.setBackgroundResource(R.color.linha)
                h.prazo.text = ctx.getString(R.string.devolvido_em, formatarData(e.dataDevolucao))
                h.contagem.visibility = View.GONE
            }
            else -> {
                val atrasado = e.estado == "atrasado"
                if (atrasado) h.estado.etiqueta(R.string.estado_atrasado, R.drawable.tag_vermelho, R.color.white)
                else h.estado.etiqueta(R.string.estado_ativo, R.drawable.tag_amarelo, R.color.preto)
                h.faixa.setBackgroundResource(if (atrasado) R.color.vermelho else R.color.amarelo)
                h.prazo.text = ctx.getString(R.string.devolver_ate, formatarData(e.dataPrevista))

                // Quantos dias faltam (ou de atraso)
                val dias = try {
                    ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(e.dataPrevista.take(10))).toInt()
                } catch (_: Exception) { null }
                h.contagem.visibility = if (dias == null) View.GONE else View.VISIBLE
                if (dias != null) {
                    h.contagem.text = when {
                        dias > 0 -> res.getQuantityString(R.plurals.faltam_dias, dias, dias)
                        dias == 0 -> ctx.getString(R.string.devolver_hoje)
                        else -> res.getQuantityString(R.plurals.dias_atraso, -dias, -dias)
                    }
                    h.contagem.setTextColor(ctx.getColor(if (dias < 0) R.color.vermelho else R.color.preto))
                }
            }
        }
        mostrarMulta(h.multa, e)
        h.itemView.setOnClickListener { aoClicar(e) }
    }

    /**
     * Linha da multa: só aparece quando há multa.
     * Devolvido -> "Multa: 2,00 € (por pagar)" ou "(paga)"; atrasado -> "Multa a acumular: 2,00 €".
     */
    private fun mostrarMulta(texto: TextView, e: Emprestimo) {
        val ctx = texto.context
        if (e.multa <= 0) {
            texto.visibility = View.GONE
            return
        }
        texto.visibility = View.VISIBLE
        texto.text = when {
            e.estado != "devolvido" -> ctx.getString(R.string.multa_acumular, euros(e.multa))
            e.multaPaga -> ctx.getString(R.string.multa_paga, euros(e.multa))
            else -> ctx.getString(R.string.multa_por_pagar, euros(e.multa))
        }
        texto.setTextColor(ctx.getColor(if (e.multaPaga) R.color.cinzento else R.color.vermelho))
    }
}
