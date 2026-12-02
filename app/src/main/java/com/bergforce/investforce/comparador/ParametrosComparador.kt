package com.bergforce.investforce.comparador

import com.bergforce.investforce.util.Formatos
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.URLDecoder
import java.net.URLEncoder

/** O que foi carregado de um link ou arquivo do Comparador. */
data class ImportacaoComparador(
    val formulario: ComparadorFormulario,
    val avisos: List<String> = emptyList(),
    /** True quando veio de um link do site: mantém os indicadores do link e não busca os do BC. */
    val doLink: Boolean = false,
)

sealed interface LeituraComparador {
    data class Ok(val importacao: ImportacaoComparador) : LeituraComparador
    data class OutraFerramenta(val ferramenta: String) : LeituraComparador
    data class Erro(val mensagem: String) : LeituraComparador
}

/**
 * Exportar e importar os parâmetros do Comparador (docs/PARAMETROS.md):
 * link do site (#s=JSON, igual ao saveHash()/loadHash() do HTML) e arquivo .investforce.json.
 */
object ParametrosComparador {

    const val URL_SITE = "https://bergforce.com/files/pt/falando-sobre-investimentos/comparador-de-investimentos.html"

    private val json = Json { prettyPrint = true }

    private fun dinheiro(c: Long?): String = if (c == null || c == 0L) "" else Formatos.textoDeCentavos(c)

    private fun centavos(texto: String, nome: String, avisos: MutableList<String>): Long? {
        val v = Formatos.lerNumero(texto) ?: return null
        if (v.isNaN()) {
            avisos += "$nome ignorado (\"$texto\")."
            return null
        }
        return Formatos.centavosDeValor(kotlin.math.abs(v)).takeIf { it > 0 }
    }

    // ------------------------------------------------------------ link do site

    /** {"u":"anos","f":[inicial,mensal,prazo,selic,cdi,ipca,tr],"v":[[nome,tipo,idx,taxa,custo,slot],...]} */
    fun paraLink(f: ComparadorFormulario): String {
        val s = buildJsonObject {
            put("u", if (f.emAnos) "anos" else "meses")
            putJsonArray("f") {
                listOf(dinheiro(f.inicialCentavos), dinheiro(f.mensalCentavos), f.prazo, f.indicadores.selic, f.indicadores.cdi, f.indicadores.ipca, f.indicadores.tr)
                    .forEach { add(JsonPrimitive(it)) }
            }
            putJsonArray("v") {
                f.investimentos.forEach { i ->
                    add(buildJsonArray {
                        add(JsonPrimitive(i.nome)); add(JsonPrimitive(i.tipo.codigo)); add(JsonPrimitive(i.indexador.codigo))
                        add(JsonPrimitive(i.taxa)); add(JsonPrimitive(i.custo)); add(JsonPrimitive(i.cor))
                    })
                }
            }
        }
        // encodeURIComponent: espaço vira %20 (o URLEncoder usaria +)
        val codificado = URLEncoder.encode(Json.encodeToString(JsonElement.serializer(), s), "UTF-8")
            .replace("+", "%20").replace("%21", "!").replace("%27", "'").replace("%28", "(").replace("%29", ")").replace("%7E", "~")
        return "$URL_SITE#s=$codificado"
    }

    fun ehLinkDoComparador(texto: String) = texto.contains("comparador-de-investimentos.html")

    /** Lê um link do site, como o loadHash() do HTML. Devolve null se o link não tiver parâmetros válidos. */
    fun deLink(link: String, atual: ComparadorFormulario): ImportacaoComparador? {
        val m = Regex("#s=(.+)$").find(link.trim()) ?: return null
        return runCatching {
            // decodeURIComponent não troca + por espaço; protegemos o + antes do URLDecoder
            val texto = URLDecoder.decode(m.groupValues[1].replace("+", "%2B"), "UTF-8")
            val o = Json.parseToJsonElement(texto) as JsonObject
            val avisos = mutableListOf<String>()
            var f = atual
            when ((o["u"] as? JsonPrimitive)?.contentOrNull) {
                "anos" -> f = f.copy(emAnos = true)
                "meses" -> f = f.copy(emAnos = false)
            }
            (o["f"] as? JsonArray)?.let { arr ->
                fun campo(k: Int): String? = (arr.getOrNull(k) as? JsonPrimitive)?.takeIf { it.isString }?.content
                campo(0)?.let { f = f.copy(inicialCentavos = centavos(it, "Valor inicial", avisos)) }
                campo(1)?.let { f = f.copy(mensalCentavos = centavos(it, "Aporte mensal", avisos)) }
                campo(2)?.let { f = f.copy(prazo = it) }
                var ind = f.indicadores
                campo(3)?.let { ind = ind.copy(selic = it) }
                campo(4)?.let { ind = ind.copy(cdi = it) }
                campo(5)?.let { ind = ind.copy(ipca = it) }
                campo(6)?.let { ind = ind.copy(tr = it) }
                f = f.copy(indicadores = ind)
            }
            (o["v"] as? JsonArray)?.takeIf { it.isNotEmpty() }?.let { arr ->
                val lista = arr.mapNotNull { e ->
                    val a = e as? JsonArray ?: return@mapNotNull null
                    fun s(k: Int) = (a.getOrNull(k) as? JsonPrimitive)?.contentOrNull ?: ""
                    LinhaInvestimento(s(0), s(1), s(2), s(3), s(4), (a.getOrNull(5) as? JsonPrimitive)?.intOrNull)
                }
                f = f.copy(investimentos = montarInvestimentos(lista, avisos))
            }
            ImportacaoComparador(f, avisos, doLink = true)
        }.getOrNull()
    }

    /** Um investimento como texto (do link ou do arquivo). */
    private data class LinhaInvestimento(val nome: String, val tipo: String, val idx: String, val taxa: String, val custo: String, val cor: Int?)

    /**
     * Mesmas regras do loadHash(): até 6, tipo e indexador válidos (indexador inválido vira o
     * primeiro do tipo), cores sem repetição (a inválida ou repetida vira a primeira livre).
     */
    private fun montarInvestimentos(lista: List<LinhaInvestimento>, avisos: MutableList<String>): List<InvestimentoFormulario> {
        if (lista.size > ComparadorCalculo.MAX_INVESTIMENTOS) avisos += "Só os ${ComparadorCalculo.MAX_INVESTIMENTOS} primeiros investimentos foram carregados."
        val usadas = mutableSetOf<Int>()
        val saida = lista.take(ComparadorCalculo.MAX_INVESTIMENTOS).mapNotNull { l ->
            val tipo = TipoInvestimento.doCodigo(l.tipo)
            val idx = Indexador.doCodigo(l.idx)
            if (tipo == null || idx == null) {
                avisos += "Investimento \"${l.nome}\" ignorado (tipo ou indexador desconhecido)."
                return@mapNotNull null
            }
            var cor = l.cor?.takeIf { it in 0 until ComparadorCalculo.MAX_INVESTIMENTOS && it !in usadas } ?: -1
            if (cor < 0) {
                cor = 0
                while (cor in usadas) cor++
            }
            usadas += cor
            InvestimentoFormulario(
                nome = l.nome.take(40),
                tipo = tipo,
                indexador = if (idx in tipo.indexadores) idx else tipo.indexadores.first(),
                taxa = l.taxa,
                custo = l.custo,
                cor = cor,
            )
        }
        return saida.ifEmpty {
            avisos += "Nenhum investimento válido: usando o exemplo."
            ComparadorFormulario.EXEMPLO
        }
    }

    // ------------------------------------------------------------ arquivo .investforce.json

    fun gerarArquivo(f: ComparadorFormulario, criadoEm: String, nome: String? = null): String {
        val raiz = buildJsonObject {
            put("app", "InvestForce")
            put("formato", 1)
            put("ferramenta", "comparador")
            put("criadoEm", criadoEm)
            if (!nome.isNullOrBlank()) put("nome", nome)
            putJsonObject("parametros") {
                put("unidade", if (f.emAnos) "anos" else "meses")
                put("inicial", dinheiro(f.inicialCentavos))
                put("mensal", dinheiro(f.mensalCentavos))
                put("prazo", f.prazo)
                put("selic", f.indicadores.selic)
                put("cdi", f.indicadores.cdi)
                put("ipca", f.indicadores.ipca)
                put("tr", f.indicadores.tr)
                putJsonArray("investimentos") {
                    f.investimentos.forEach { i ->
                        add(buildJsonObject {
                            put("nome", i.nome); put("tipo", i.tipo.codigo); put("idx", i.indexador.codigo)
                            put("taxa", i.taxa); put("custo", i.custo); put("cor", i.cor)
                        })
                    }
                }
                put("taxaEquivalente", f.taxaEquivalente)
            }
        }
        return json.encodeToString(JsonElement.serializer(), raiz)
    }

    /** Lê um arquivo. Nunca lança exceção. */
    fun lerArquivo(conteudo: String): LeituraComparador {
        val raiz = runCatching { Json.parseToJsonElement(conteudo) as? JsonObject }.getOrNull()
            ?: return LeituraComparador.Erro("Este arquivo não é um arquivo de parâmetros do InvestForce.")
        fun JsonObject.texto(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull
        if (raiz.texto("app") != "InvestForce") return LeituraComparador.Erro("Este arquivo não é um arquivo de parâmetros do InvestForce.")
        val avisos = mutableListOf<String>()
        if (((raiz["formato"] as? JsonPrimitive)?.intOrNull ?: 1) > 1) avisos += "Arquivo de uma versão mais nova do app: alguns campos podem ter sido ignorados."
        val ferramenta = raiz.texto("ferramenta") ?: ""
        if (ferramenta != "comparador") {
            return if (ferramenta.isNotBlank()) LeituraComparador.OutraFerramenta(ferramenta)
            else LeituraComparador.Erro("O arquivo não diz de qual ferramenta são os parâmetros.")
        }
        val p = raiz["parametros"] as? JsonObject ?: return LeituraComparador.Erro("O arquivo não tem parâmetros.")
        val padrao = ComparadorFormulario()
        val lista = (p["investimentos"] as? JsonArray)?.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            LinhaInvestimento(o.texto("nome") ?: "", o.texto("tipo") ?: "", o.texto("idx") ?: "", o.texto("taxa") ?: "", o.texto("custo") ?: "", (o["cor"] as? JsonPrimitive)?.intOrNull)
        } ?: emptyList()
        val f = ComparadorFormulario(
            inicialCentavos = p.texto("inicial").let { if (it == null) padrao.inicialCentavos else centavos(it, "Valor inicial", avisos) },
            mensalCentavos = p.texto("mensal").let { if (it == null) padrao.mensalCentavos else centavos(it, "Aporte mensal", avisos) },
            prazo = p.texto("prazo") ?: padrao.prazo,
            emAnos = p.texto("unidade") != "meses",
            indicadores = IndicadoresTexto(
                selic = p.texto("selic") ?: padrao.indicadores.selic,
                cdi = p.texto("cdi") ?: padrao.indicadores.cdi,
                ipca = p.texto("ipca") ?: padrao.indicadores.ipca,
                tr = p.texto("tr") ?: padrao.indicadores.tr,
            ),
            investimentos = if (lista.isEmpty()) padrao.investimentos else montarInvestimentos(lista, avisos),
            taxaEquivalente = p.texto("taxaEquivalente") ?: padrao.taxaEquivalente,
        )
        return LeituraComparador.Ok(ImportacaoComparador(f, avisos))
    }
}
