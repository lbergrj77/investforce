package com.bergforce.investforce.util

import com.bergforce.investforce.simulador.TextosEtapa
import com.bergforce.investforce.simulador.TextosSimulador
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/*
 * Arquivo .investforce.json (docs/PARAMETROS.md). Usa a API de árvore do
 * kotlinx.serialization, então não precisa do plugin do compilador.
 * Os valores são textos como digitados, iguais aos do link do site.
 */

/** Resultado da leitura de um arquivo de parâmetros. */
sealed interface LeituraArquivo {
    data class Simulador(val textos: TextosSimulador, val nome: String?, val avisos: List<String>) : LeituraArquivo
    /** O arquivo é de outra ferramenta (ex.: "comparador"). */
    data class OutraFerramenta(val ferramenta: String) : LeituraArquivo
    data class Erro(val mensagem: String) : LeituraArquivo
}

object ArquivoParametros {

    const val FORMATO = 1
    const val EXTENSAO = ".investforce.json"

    private val json = Json { prettyPrint = true }

    /** Nome sugerido: simulacao-2026-12-01.investforce.json */
    fun nomeArquivo(prefixo: String, dataIso: String) = "$prefixo-$dataIso$EXTENSAO"

    fun gerarSimulador(t: TextosSimulador, criadoEm: String, nome: String? = null): String {
        val raiz = buildJsonObject {
            put("app", "InvestForce")
            put("formato", FORMATO)
            put("ferramenta", "simulador")
            put("criadoEm", criadoEm)
            if (!nome.isNullOrBlank()) put("nome", nome)
            putJsonObject("parametros") {
                put("inicio", t.inicio)
                put("idade", t.idade)
                put("aporte", t.aporte)
                put("real", t.real)
                put("reajuste", t.reajuste)
                putJsonArray("etapas") {
                    t.etapas.forEach { e ->
                        add(buildJsonObject {
                            put("inicial", e.inicial)
                            put("mensal", e.mensal)
                            put("anual", e.anual)
                            put("mesAnual", e.mesAnual)
                            put("taxa", e.taxa)
                            put("inflacao", e.inflacao)
                            put("anos", e.anos)
                        })
                    }
                }
                putJsonArray("avulsos") {
                    t.avulsos.forEach { (mes, valor) -> add(buildJsonObject { put("mes", mes); put("valor", valor) }) }
                }
                putJsonObject("metas") {
                    put("saldo", buildJsonArray { t.metasSaldo.forEach { add(JsonPrimitive(it)) } })
                    put("renda", buildJsonArray { t.metasRenda.forEach { add(JsonPrimitive(it)) } })
                }
                put("grafico", t.grafico)
                put("tabela", t.tabela)
            }
        }
        return json.encodeToString(JsonElement.serializer(), raiz)
    }

    /** Lê um arquivo. Nunca lança exceção: problemas viram [LeituraArquivo.Erro] ou avisos. */
    fun ler(conteudo: String): LeituraArquivo {
        val raiz = try {
            Json.parseToJsonElement(conteudo) as? JsonObject
        } catch (e: Exception) {
            null
        } ?: return LeituraArquivo.Erro("Este arquivo não é um arquivo de parâmetros do InvestForce.")

        if (raiz.texto("app") != "InvestForce") {
            return LeituraArquivo.Erro("Este arquivo não é um arquivo de parâmetros do InvestForce.")
        }
        val avisos = mutableListOf<String>()
        val formato = (raiz["formato"] as? JsonPrimitive)?.intOrNull ?: FORMATO
        if (formato > FORMATO) avisos += "Arquivo de uma versão mais nova do app: alguns campos podem ter sido ignorados."

        val ferramenta = raiz.texto("ferramenta") ?: ""
        if (ferramenta != "simulador") {
            return if (ferramenta.isNotBlank()) LeituraArquivo.OutraFerramenta(ferramenta)
            else LeituraArquivo.Erro("O arquivo não diz de qual ferramenta são os parâmetros.")
        }
        val p = raiz["parametros"] as? JsonObject
            ?: return LeituraArquivo.Erro("O arquivo não tem parâmetros.")

        val etapas = (p["etapas"] as? JsonArray)?.mapNotNull { it as? JsonObject }?.map { e ->
            TextosEtapa(
                inicial = e.texto("inicial") ?: "",
                mensal = e.texto("mensal") ?: "",
                anual = e.texto("anual") ?: "",
                mesAnual = e.texto("mesAnual") ?: "12",
                taxa = e.texto("taxa") ?: "",
                inflacao = e.texto("inflacao") ?: "",
                anos = e.texto("anos") ?: "",
            )
        } ?: emptyList()
        val avulsos = (p["avulsos"] as? JsonArray)?.mapNotNull { it as? JsonObject }?.map { a ->
            (a.texto("mes") ?: "") to (a.texto("valor") ?: "")
        } ?: emptyList()
        val metas = p["metas"] as? JsonObject
        fun listaMetas(chave: String) =
            (metas?.get(chave) as? JsonArray)?.map { (it as? JsonPrimitive)?.contentOrNull ?: "" } ?: List(4) { "" }

        val textos = TextosSimulador(
            inicio = p.texto("inicio") ?: "",
            idade = p.texto("idade") ?: "",
            aporte = if (p.texto("aporte") == "inicio") "inicio" else "fim",
            real = p.booleano("real"),
            reajuste = p.booleano("reajuste"),
            etapas = etapas,
            avulsos = avulsos,
            metasSaldo = listaMetas("saldo"),
            metasRenda = listaMetas("renda"),
            grafico = if (p.texto("grafico") == "renda") "renda" else "saldo",
            tabela = if (p.texto("tabela") == "mensal") "mensal" else "anual",
        )
        return LeituraArquivo.Simulador(textos, raiz.texto("nome"), avisos)
    }

    /** Lê um campo como texto; aceita números também (ex.: "anos": 20). */
    private fun JsonObject.texto(chave: String): String? = (this[chave] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.booleano(chave: String): Boolean {
        val v = this[chave] as? JsonPrimitive ?: return false
        return v.booleanOrNull ?: (v.contentOrNull == "1" || v.contentOrNull == "true")
    }
}
