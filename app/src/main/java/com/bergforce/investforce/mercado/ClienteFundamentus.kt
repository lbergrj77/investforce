package com.bergforce.investforce.mercado

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.Charset

/**
 * Busca as páginas do Fundamentus com HttpURLConnection, como um navegador comum:
 * User-Agent de navegador e um intervalo mínimo entre as requisições, para não sobrecarregar o site.
 */
class ClienteFundamentus(
    private val intervaloMs: Long = INTERVALO_PADRAO_MS,
    private val b3: ClienteB3 = ClienteB3(),
) : FonteMercado {

    private var ultima = 0L

    override suspend fun resultado(setorId: Int?): List<LinhaResultado> {
        val url = if (setorId == null) "$BASE/resultado.php" else "$BASE/resultado.php?setor=$setorId"
        return LeitorFundamentus.lerResultado(baixar(url))
    }

    // Falha de rede sobe como exceção (a atualização é refeita mais tarde);
    // página sem dados (papel inexistente) volta como null / lista vazia.
    override suspend fun detalhes(ticker: String): Detalhes? =
        LeitorFundamentus.lerDetalhes(ticker, baixar("$BASE/detalhes.php?papel=${codificar(ticker)}"))

    override suspend fun proventos(ticker: String): List<Provento> =
        LeitorFundamentus.lerProventos(baixar("$BASE/proventos.php?papel=${codificar(ticker)}&tipo=2"))

    override suspend fun eventos(ticker: String): List<EventoAcionario> {
        delay(intervaloMs)
        return b3.eventos(ticker)
    }

    private fun codificar(t: String) = URLEncoder.encode(t, "UTF-8")

    /** Baixa uma página respeitando o intervalo; tenta de novo uma vez se a rede falhar. */
    private suspend fun baixar(url: String): String {
        var erro: Exception? = null
        repeat(TENTATIVAS) { tentativa ->
            val espera = ultima + intervaloMs * (tentativa + 1) - System.currentTimeMillis()
            if (espera > 0) delay(espera)
            try {
                return withContext(Dispatchers.IO) { baixarAgora(url) }
            } catch (e: Exception) {
                erro = e
            } finally {
                ultima = System.currentTimeMillis()
            }
        }
        throw erro ?: IOException("Falha ao buscar $url")
    }

    private fun baixarAgora(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = TIMEOUT_MS
        c.readTimeout = TIMEOUT_MS
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", USER_AGENT)
        c.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        c.setRequestProperty("Accept-Language", "pt-BR,pt;q=0.9,en;q=0.8")
        try {
            val codigo = c.responseCode
            if (codigo !in 200..299) throw IOException("Fundamentus respondeu $codigo em $url")
            // O site responde em ISO-8859-1; se o cabeçalho disser outro, usamos o do cabeçalho
            val charset = c.contentType?.let { Regex("charset=([\\w-]+)", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1) }
                ?.let { runCatching { Charset.forName(it) }.getOrNull() }
                ?: Charsets.ISO_8859_1
            return c.inputStream.use { String(it.readBytes(), charset) }
        } finally {
            c.disconnect()
        }
    }

    companion object {
        const val BASE = "https://www.fundamentus.com.br"
        const val INTERVALO_PADRAO_MS = 800L
        private const val TIMEOUT_MS = 20_000
        private const val TENTATIVAS = 2
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
