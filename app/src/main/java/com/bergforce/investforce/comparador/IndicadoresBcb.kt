package com.bergforce.investforce.comparador

import com.bergforce.investforce.util.Formatos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.pow

/** Um valor buscado: o número (% a.a.) e a data do dado (dd/mm/aaaa). */
data class Dado(val valor: Double, val data: String)

/** Resultado das 4 buscas. Cada uma pode falhar sozinha (null). */
data class IndicadoresBuscados(val selic: Dado?, val cdi: Dado?, val tr: Dado?, val ipca: Dado?)

/**
 * Busca Selic, CDI e TR no SGS do Banco Central e o IPCA esperado para 12 meses no
 * Boletim Focus. Usa HttpURLConnection + kotlinx.serialization, com 8 s no total.
 * O que falhar mantém o valor de referência.
 */
object IndicadoresBcb {

    private const val TIMEOUT_MS = 8_000L

    private fun urlSgs(codigo: Int) = "https://api.bcb.gov.br/dados/serie/bcdata.sgs.$codigo/dados/ultimos/1?formato=json"

    private const val URL_FOCUS = "https://olinda.bcb.gov.br/olinda/servico/Expectativas/versao/v1/odata/" +
        "ExpectativasMercadoInflacao12Meses?\$top=1&\$filter=Indicador%20eq%20'IPCA'%20and%20Suavizada%20eq%20'S'" +
        "%20and%20baseCalculo%20eq%200&\$orderby=Data%20desc&\$format=json&\$select=Data,Mediana"

    /** Data de referência dos valores padrão, como no site. */
    const val DATA_REFERENCIA = "08/11/2026"

    /** SGS: [{"data":"dd/mm/aaaa","valor":"13.65"}] */
    fun lerSgs(json: String): Dado? = runCatching {
        val o = (Json.parseToJsonElement(json) as JsonArray).first() as JsonObject
        val v = (o["valor"] as JsonPrimitive).contentOrNull!!.toDouble()
        val d = (o["data"] as JsonPrimitive).contentOrNull!!
        if (v.isFinite()) Dado(v, d) else null
    }.getOrNull()

    /** Focus: {"value":[{"Data":"aaaa-mm-dd","Mediana":4.5}]} → data em dd/mm/aaaa. */
    fun lerFocus(json: String): Dado? = runCatching {
        val o = ((Json.parseToJsonElement(json) as JsonObject)["value"] as JsonArray).first() as JsonObject
        val v = (o["Mediana"] as JsonPrimitive).doubleOrNull!!
        val d = (o["Data"] as JsonPrimitive).contentOrNull!!.split("-").reversed().joinToString("/")
        if (v.isFinite()) Dado(v, d) else null
    }.getOrNull()

    /** TR mensal → anual: ((1 + v/100)^12 − 1) × 100. */
    fun trAnual(mensal: Double): Double = ((1 + mensal / 100).pow(12) - 1) * 100

    private fun baixar(url: String): String? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = TIMEOUT_MS.toInt()
        c.readTimeout = TIMEOUT_MS.toInt()
        c.setRequestProperty("Accept", "application/json")
        try {
            if (c.responseCode !in 200..299) null else c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }.getOrNull()

    /** As 4 buscas em paralelo, com 8 s no total. */
    suspend fun buscar(): IndicadoresBuscados = withContext(Dispatchers.IO) {
        coroutineScope {
            val selic = async { withTimeoutOrNull(TIMEOUT_MS) { baixar(urlSgs(432))?.let(::lerSgs) } }
            val cdi = async { withTimeoutOrNull(TIMEOUT_MS) { baixar(urlSgs(4389))?.let(::lerSgs) } }
            val tr = async { withTimeoutOrNull(TIMEOUT_MS) { baixar(urlSgs(226))?.let(::lerSgs) } }
            val ipca = async { withTimeoutOrNull(TIMEOUT_MS) { baixar(URL_FOCUS)?.let(::lerFocus) } }
            IndicadoresBuscados(selic.await(), cdi.await(), tr.await()?.let { it.copy(valor = trAnual(it.valor)) }, ipca.await())
        }
    }

    /**
     * Texto de fonte, como o do site: "Selic, CDI e TR: Banco Central, dado de 28/11/2026 ·
     * IPCA: expectativa do Boletim Focus para 12 meses, de 27/11/2026."
     */
    fun textoFonte(b: IndicadoresBuscados): String {
        val partes = mutableListOf<String>()
        val bc = listOf("Selic" to b.selic, "CDI" to b.cdi, "TR" to b.tr).filter { it.second != null }.map { it.first }
        if (bc.isNotEmpty()) {
            val nomes = if (bc.size == 1) bc[0] else bc.dropLast(1).joinToString(", ") + " e " + bc.last()
            partes += "$nomes: Banco Central" + (b.cdi?.let { ", dado de ${it.data}" } ?: "")
        }
        b.ipca?.let { partes += "IPCA: expectativa do Boletim Focus para 12 meses, de ${it.data}" }
        val falhas = listOf("Selic" to b.selic, "CDI" to b.cdi, "TR" to b.tr, "IPCA" to b.ipca).filter { it.second == null }.map { it.first }
        return (partes.joinToString(" · ") + (if (partes.isNotEmpty()) "." else "") +
            (if (falhas.isNotEmpty()) " ${falhas.joinToString(", ")}: não foi possível buscar agora, usando valor de referência de $DATA_REFERENCIA." else "")).trim()
    }

    /** Valor para o campo, como o site: 2 casas, vírgula decimal ("13,65"). */
    fun textoCampo(v: Double): String = Formatos.numero2(v)
}
