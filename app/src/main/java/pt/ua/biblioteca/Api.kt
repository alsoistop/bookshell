package pt.ua.biblioteca

import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit


// Modelos: espelham o JSON devolvido pela API PHP (api/*.php)


/** Resposta de api/login.php. */
data class LoginResp(val token: String, val nome: String)

/** Um livro, tal como devolvido por api/livros.php (e na lista de livros de um autor). */
data class Livro(
    val id: Int,
    val titulo: String,
    @SerializedName("autor_id") val autorId: Int?,
    val autor: String?,
    val categoria: String?,
    val ano: Int?,
    val isbn: String?,
    val descricao: String?,
    val disponiveis: Int,      // exemplares livres neste momento
    val proxima: String?,      // data prevista da próxima devolução (se não houver livres)
    val reservas: Int,         // pessoas na fila de reservas (0 na lista de livros de um autor)
    @SerializedName("minha_reserva") val minhaReserva: Int?   // id da minha reserva deste livro, ou null
)

/** Um autor na lista de api/autores.php. */
data class Autor(
    val id: Int,
    val nome: String,
    val nacionalidade: String?,
    val livros: Int            // número de livros deste autor na biblioteca
)

/** Detalhe de um autor (api/autores.php?id=...), com os seus livros. */
data class AutorDetalhe(
    val id: Int,
    val nome: String,
    val nacionalidade: String?,
    val biografia: String?,
    val livros: List<Livro>
)

/** Um empréstimo do utilizador (api/alugueres.php). */
data class Emprestimo(
    val id: Int,
    @SerializedName("livro_id") val livroId: Int,
    val titulo: String,
    val autor: String?,
    @SerializedName("data_inicio") val dataInicio: String,
    @SerializedName("data_prevista") val dataPrevista: String,
    @SerializedName("data_devolucao") val dataDevolucao: String?,
    val estado: String,        // "ativo", "atrasado" ou "devolvido"
    val multa: Double,         // euros: guardada na devolução, ou a acumular se está atrasado
    @SerializedName("multa_paga") val multaPaga: Boolean
)

/** Uma reserva ativa do utilizador (api/reservas.php). */
data class Reserva(
    val id: Int,
    @SerializedName("livro_id") val livroId: Int,
    val titulo: String,
    val autor: String?,
    @SerializedName("data_reserva") val dataReserva: String,
    val posicao: Int,          // lugar na fila (1 = o próximo)
    val pronto: Boolean        // há um exemplar à espera deste utilizador
)

/** Resposta de api/reservas.php (POST): ok, ou o erro com um código que a app traduz. */
data class RespostaReserva(val ok: Boolean?, val erro: String?, val codigo: String?)

/** Dados do utilizador autenticado (api/perfil.php). */
data class Perfil(
    val nome: String,
    val email: String?,
    val telefone: String?,
    val ativos: Int,
    val atrasados: Int,
    val total: Int,
    val reservas: Int,         // reservas ativas
    val divida: Double         // multas por pagar (euros)
)


// Endpoints (Retrofit gera a implementação)

interface Api {

    /** Autentica o utilizador e devolve um token. Enviado como formulário (campos POST). */
    @FormUrlEncoded
    @POST("login.php")
    suspend fun login(
        @Field("email") email: String,
        @Field("password") password: String
    ): LoginResp

    /** Invalida o token atual no servidor. */
    @POST("logout.php")
    suspend fun logout(): Response<Unit>

    /** Lista de livros; o parâmetro q filtra por título ou autor. */
    @GET("livros.php")
    suspend fun livros(@Query("q") q: String = ""): List<Livro>

    /** Detalhe de um único livro. */
    @GET("livros.php")
    suspend fun livro(@Query("id") id: Int): Livro

    /** Lista de autores; o parâmetro q filtra pelo nome. */
    @GET("autores.php")
    suspend fun autores(@Query("q") q: String = ""): List<Autor>

    /** Detalhe de um autor, com os seus livros. */
    @GET("autores.php")
    suspend fun autor(@Query("id") id: Int): AutorDetalhe

    /** Empréstimos do utilizador autenticado. */
    @GET("alugueres.php")
    suspend fun emprestimos(): List<Emprestimo>

    /** Perfil do utilizador autenticado. */
    @GET("perfil.php")
    suspend fun perfil(): Perfil

    /** Reservas ativas do utilizador, com o lugar na fila. */
    @GET("reservas.php")
    suspend fun reservas(): List<Reserva>

    /** Reserva um livro. Response<...> porque o erro 409 traz um corpo JSON que queremos ler. */
    @FormUrlEncoded
    @POST("reservas.php")
    suspend fun reservar(
        @Field("livro_id") livroId: Int,
        @Field("op") op: String = "criar"
    ): Response<RespostaReserva>

    /** Cancela uma reserva do utilizador. */
    @FormUrlEncoded
    @POST("reservas.php")
    suspend fun cancelarReserva(
        @Field("id") id: Int,
        @Field("op") op: String = "cancelar"
    ): Response<RespostaReserva>
}

// Cliente HTTP

object ApiClient {

    /** Endereço da API no servidor. Tem de terminar com "/". */
    private const val BASE = "https://esan-tesp-ds-paw.web.ua.pt/tesp-ds-g21/Projeto/biblioteca/api/"

    /** Criado uma só vez e reutilizado (criar o Retrofit em cada pedido é desnecessário). */
    @Volatile private var api: Api? = null

    /**
     * Devolve o cliente da API. Cada pedido leva automaticamente o token da sessão no
     * cabeçalho X-Token (usamos este em vez de Authorization porque o IIS pode descartá-lo).
     */
    fun get(session: Session): Api {
        Token.session = session
        return api ?: synchronized(this) {
            api ?: criar().also { api = it }
        }
    }

    /** Guarda a sessão atual, lida pelo interceptor em cada pedido. */
    private object Token {
        @Volatile var session: Session? = null
    }

    private fun criar(): Api {
        val http = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val pedido = chain.request().newBuilder()
                Token.session?.token?.let { pedido.header("X-Token", it) }
                chain.proceed(pedido.build())
            }
            .build()

        return Retrofit.Builder()
            .baseUrl(BASE)
            .client(http)
            .addConverterFactory(GsonConverterFactory.create())   // JSON <-> classes Kotlin
            .build()
            .create(Api::class.java)
    }
}
