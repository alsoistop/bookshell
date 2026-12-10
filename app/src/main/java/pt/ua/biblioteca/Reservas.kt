package pt.ua.biblioteca

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.gson.Gson
import retrofit2.HttpException
import retrofit2.Response
import java.text.NumberFormat
import java.util.Currency

// Reservas e multas: lista de reservas, ações de reservar/cancelar e formatação de euros.


/** Liga a lista de reservas às linhas do RecyclerView (layout item_reserva.xml). */
class ReservaAdapter(
    private val aoClicar: (Reserva) -> Unit,
    private val aoCancelar: (Reserva) -> Unit
) : RecyclerView.Adapter<ReservaAdapter.ReservaViewHolder>() {

    private var reservas = listOf<Reserva>()

    fun submit(novas: List<Reserva>) {
        reservas = novas
        notifyDataSetChanged()
    }

    class ReservaViewHolder(vista: View) : RecyclerView.ViewHolder(vista) {
        val faixa: View = vista.findViewById(R.id.faixa)
        val titulo: TextView = vista.findViewById(R.id.titulo)
        val posicao: TextView = vista.findViewById(R.id.posicao)
        val autor: TextView = vista.findViewById(R.id.autor)
        val data: TextView = vista.findViewById(R.id.data)
        val estado: TextView = vista.findViewById(R.id.estadoFila)
        val cancelar: MaterialButton = vista.findViewById(R.id.cancelar)
    }

    override fun onCreateViewHolder(pai: ViewGroup, tipo: Int) = ReservaViewHolder(
        LayoutInflater.from(pai.context).inflate(R.layout.item_reserva, pai, false)
    )

    override fun getItemCount() = reservas.size

    override fun onBindViewHolder(h: ReservaViewHolder, posicao: Int) {
        val r = reservas[posicao]
        val ctx = h.itemView.context

        h.titulo.text = r.titulo
        h.autor.text = r.autor ?: "-"
        h.posicao.text = ctx.getString(R.string.lugar_fila, r.posicao)
        h.data.text = ctx.getString(R.string.reservado_em, formatarData(r.dataReserva))

        // "pronto" = já há um exemplar guardado para este utilizador
        if (r.pronto) {
            h.posicao.setBackgroundResource(R.drawable.tag_amarelo)
            h.faixa.setBackgroundResource(R.color.amarelo)
            h.estado.setText(R.string.reserva_pronta)
        } else {
            h.posicao.setBackgroundResource(R.drawable.tag_cinzento)
            h.faixa.setBackgroundResource(R.color.linha)
            h.estado.setText(R.string.reserva_espera)
        }

        h.itemView.setOnClickListener { aoClicar(r) }
        h.cancelar.setOnClickListener { aoCancelar(r) }
    }
}


/** Pergunta se o utilizador quer mesmo cancelar e, se sim, executa [cancelar]. */
fun Context.confirmarCancelarReserva(titulo: String, cancelar: () -> Unit) {
    MaterialAlertDialogBuilder(this)
        .setTitle(R.string.cancelar_reserva_titulo)
        .setMessage(getString(R.string.cancelar_reserva_texto, titulo))
        .setNegativeButton(R.string.nao, null)
        .setPositiveButton(R.string.cancelar_reserva) { _, _ -> cancelar() }
        .show()
}

/**
 * Lê a resposta de reservar/cancelar e devolve a mensagem a mostrar.
 * Os erros vêm com um "codigo" que traduzimos com strings.xml (assim a mensagem
 * aparece no idioma do telemóvel, e não sempre em português).
 */
fun Context.mensagemReserva(resposta: Response<RespostaReserva>, sucesso: Int): String {
    if (resposta.isSuccessful) return getString(sucesso)
    if (resposta.code() == 401) throw HttpException(resposta)       // sessão expirada: quem chamou trata

    val erro = try {
        Gson().fromJson(resposta.errorBody()?.string(), RespostaReserva::class.java)
    } catch (e: Exception) {
        null
    }
    val texto = when (erro?.codigo) {
        "ja_reservado" -> R.string.reserva_erro_ja_reservado
        "ja_emprestado" -> R.string.reserva_erro_ja_emprestado
        "ha_exemplares" -> R.string.reserva_erro_ha_exemplares
        "limite_reservas" -> R.string.reserva_erro_limite
        "tem_multas" -> R.string.reserva_erro_multas
        else -> R.string.erro_rede
    }
    return getString(texto)
}

/** Formata um valor em euros no formato do idioma do telemóvel (ex.: "2,00 €" ou "€2.00"). */
fun euros(valor: Double): String =
    NumberFormat.getCurrencyInstance().apply { currency = Currency.getInstance("EUR") }.format(valor)
