package com.bergforce.investforce.mercado

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

/** Leitura da resposta da B3 com os eventos em ações da empresa. Kotlin puro. */
object LeitorB3 {

    /**
     * Eventos da classe do [ticker]. O campo `factor` é o percentual de ações novas no desdobramento
     * e na bonificação ("100,00" = 1 vira 2) e o próprio multiplicador no grupamento ("0,025").
     */
    fun lerEventos(ticker: String, json: String): List<EventoAcionario> {
        var raiz: JsonElement = Json.parseToJsonElement(json)
        // Já aconteceu de o serviço devolver o JSON dentro de um texto
        if (raiz is JsonPrimitive && raiz.isString) raiz = Json.parseToJsonElement(raiz.content)
        val empresa = (if (raiz is JsonArray) raiz.firstOrNull() else raiz) as? JsonObject
            ?: throw IOException("A B3 não devolveu os dados de $ticker")
        val eventos = (empresa["stockDividends"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        fun JsonObject.texto(campo: String) = (this[campo] as? JsonPrimitive)?.contentOrNull.orEmpty()

        val classe = classe(ticker)
        val daClasse = eventos.filter { classe != null && it.texto("isinCode").contains(classe) }
        // Units e classes sem registro próprio: vale o evento das ações ordinárias
        val escolhidos = daClasse.ifEmpty { eventos.filter { it.texto("isinCode").contains("ACNOR") } }
        return escolhidos
            .distinctBy { Triple(it.texto("label"), it.texto("factor"), it.texto("lastDatePrior")) }
            .mapNotNull { e ->
                val data = LeitorFundamentus.data(e.texto("lastDatePrior")) ?: return@mapNotNull null
                val fator = LeitorFundamentus.numero(e.texto("factor")) ?: return@mapNotNull null
                val multiplicador = when (LeitorFundamentus.chave(e.texto("label"))) {
                    "desdobramento", "bonificacao" -> 1 + fator / 100
                    "grupamento" -> fator
                    else -> return@mapNotNull null
                }
                if (multiplicador > 0) EventoAcionario(data, multiplicador) else null
            }
    }

    /** Trecho do código ISIN de cada classe de ação. */
    private fun classe(ticker: String): String? = when (ticker.drop(4)) {
        "3" -> "ACNOR"
        "4" -> "ACNPR"
        "5" -> "ACNPA"
        "6" -> "ACNPB"
        "11" -> "CDAM"
        else -> null
    }
}

/** Busca na B3 os desdobramentos, bonificações e grupamentos, que o Fundamentus não informa junto dos proventos. */
class ClienteB3 {

    suspend fun eventos(ticker: String): List<EventoAcionario> = withContext(Dispatchers.IO) {
        val pedido = """{"issuingCompany":"${ticker.take(4)}","language":"pt-br"}"""
        val codigo = Base64.getEncoder().encodeToString(pedido.toByteArray())
        val c = URL("$BASE/$codigo").openConnection() as HttpURLConnection
        c.connectTimeout = TIMEOUT_MS
        c.readTimeout = TIMEOUT_MS
        c.setRequestProperty("User-Agent", ClienteFundamentus.USER_AGENT)
        c.setRequestProperty("Accept", "application/json")
        try {
            if (c.responseCode !in 200..299) throw IOException("A B3 respondeu ${c.responseCode} para $ticker")
            LeitorB3.lerEventos(ticker, c.inputStream.use { String(it.readBytes(), Charsets.UTF_8) })
        } finally {
            c.disconnect()
        }
    }

    private companion object {
        const val BASE = "https://sistemaswebb3-listados.b3.com.br/listedCompaniesProxy/CompanyCall/GetListedSupplementCompany"
        const val TIMEOUT_MS = 10_000
    }
}
