package pt.ua.biblioteca

import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Mostra uma mensagem curta ao utilizador (Toast) a partir de um texto de strings.xml. */
fun Context.mostrarMensagem(@StringRes texto: Int) {
    Toast.makeText(this, texto, Toast.LENGTH_LONG).show()
}

/** Mostra uma mensagem curta com um texto já pronto (ex.: vindo de mensagemReserva). */
fun Context.mostrarMensagem(texto: String) {
    Toast.makeText(this, texto, Toast.LENGTH_LONG).show()
}

/** Apaga a sessão local e volta ao login, limpando o histórico de ecrãs. */
fun Context.irParaLogin() {
    Session(this).clear()
    startActivity(
        Intent(this, LoginActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    )
}

/** Converte "2026-12-10" na data no formato do idioma do telemóvel (ex.: "10/12/2026" ou "Dec 10, 2026"). */
fun formatarData(texto: String?): String {
    if (texto.isNullOrBlank()) return "-"
    return try {
        LocalDate.parse(texto.take(10)).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    } catch (e: Exception) {
        texto
    }
}

/** Iniciais de um nome, para os "avatares" (ex.: "José Saramago" -> "JS"). */
fun iniciais(nome: String?): String =
    nome.orEmpty().trim().split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .let { partes -> listOfNotNull(partes.firstOrNull(), partes.drop(1).lastOrNull()) }
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }

/** Pinta uma etiqueta de estado (fundo e cor do texto). */
fun TextView.etiqueta(@StringRes texto: Int, fundo: Int, corTexto: Int) {
    setText(texto)
    setBackgroundResource(fundo)
    setTextColor(context.getColor(corTexto))
}

/** Etiqueta "Disponível" (amarela) ou "Indisponível" (preta) de um livro. */
fun TextView.etiquetaDisponibilidade(disponiveis: Int) =
    if (disponiveis > 0) etiqueta(R.string.disponivel, R.drawable.tag_amarelo, R.color.preto)
    else etiqueta(R.string.indisponivel, R.drawable.tag_preto, R.color.white)

/**
 * Ecrã de ponta a ponta (Android 15+): a barra de topo estende-se por baixo da barra de estado
 * e o conteúdo ganha espaço em baixo para não ficar tapado pela barra de navegação do sistema.
 */
fun View.espacoBarraEstado() {
    val topoOriginal = paddingTop
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        v.updatePadding(top = topoOriginal + insets.getInsets(WindowInsetsCompat.Type.systemBars()).top)
        insets
    }
}

fun View.espacoBarraNavegacao() {
    val baixoOriginal = paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        v.updatePadding(bottom = baixoOriginal + insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
        insets
    }
}
