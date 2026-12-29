package com.bergforce.investforce.mercado

import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Uma linha da tabela da bolsa toda (resultado.php). Percentuais em %, ex.: ROIC 12,3% → 12.3. */
data class LinhaResultado(
    val ticker: String,
    val cotacao: Double?,
    val pl: Double?,
    val pvp: Double?,
    val dividendYield: Double?,
    val evEbit: Double?,
    val evEbitda: Double?,
    val margemEbit: Double?,
    val roic: Double?,
    val roe: Double?,
    /** Volume médio diário negociado nos últimos 2 meses, em R$. */
    val liquidez: Double?,
    val patrimonioLiquido: Double?,
    /** Liquidez corrente (ativo circulante ÷ passivo circulante). */
    val liquidezCorrente: Double? = null,
    /** Crescimento da receita em 5 anos, em %. */
    val crescimentoReceita5a: Double? = null,
) {
    /** Empresa = 4 primeiras letras do ticker (PETR3 e PETR4 são a mesma empresa). */
    val empresaRaiz: String get() = ticker.take(4)

    /**
     * ROE em %. A tabela traz 0,00% para alguns bancos (BBDC4, ABCB4, BRSR6...) que têm lucro:
     * nesse caso vale P/VP ÷ P/L, que é a mesma conta (lucro ÷ patrimônio).
     */
    val roeEfetivo: Double?
        get() = if (roe != null && roe != 0.0) roe
        else if (pl != null && pvp != null && pl != 0.0 && pvp > 0) pvp / pl * 100
        else roe
}

/** Dados da página de detalhes de um papel (detalhes.php). */
data class Detalhes(
    val ticker: String,
    val empresa: String,
    val setor: String,
    val subsetor: String,
    /** Código do setor no Fundamentus, para buscar os pares (resultado.php?setor=N). */
    val setorId: Int?,
    val cotacao: Double?,
    val valorDaFirma: Double?,
    val evEbitda: Double?,
    val evEbit: Double?,
    val lpa: Double?,
    val vpa: Double?,
    val pvp: Double?,
    val roe: Double?,
    val roic: Double?,
    val margemEbit: Double?,
    val dividaLiquida: Double?,
    val patrimonioLiquido: Double?,
    val ebit12m: Double?,
    val ebit3m: Double?,
    val lucro12m: Double?,
    val lucro3m: Double?,
    /** Variação da cotação em 12 meses, em %. */
    val variacao12m: Double?,
    /** Data do último balanço processado. */
    val dataBalanco: LocalDate?,
    val liquidezCorrente: Double? = null,
    /** EBIT ÷ ativo, em % (aproxima o retorno sobre ativos). */
    val ebitAtivo: Double? = null,
    val giroAtivos: Double? = null,
    val margemBruta: Double? = null,
    /** Dívida (líquida, ou bruta nas páginas antigas) ÷ patrimônio. */
    val dividaPatrimonio: Double? = null,
    val numeroAcoes: Double? = null,
    val receita12m: Double? = null,
    val receita3m: Double? = null,
) {
    /** A receita de 12 meses inclui a do trimestre: se for menor, o balanço está errado no Fundamentus (ex.: TIMS3). */
    val inconsistente: Boolean
        get() = receita12m != null && receita3m != null && receita3m > 0 && receita12m < receita3m

    /** EBITDA de 12 meses, derivado de EV ÷ (EV/EBITDA). O Fundamentus não mostra o EBITDA direto. */
    val ebitda: Double?
        get() {
            val ev = valorDaFirma ?: return null
            val m = evEbitda ?: return null
            return if (m != 0.0) ev / m else null
        }
}

/** Um provento em dinheiro (dividendo ou JCP), por ação. */
data class Provento(
    val dataCom: LocalDate,
    val valorPorAcao: Double,
    val tipo: String,
    val dataPagamento: LocalDate?,
) {
    /** Juros sobre capital próprio (no Fundamentus: "JRS CAP PROPRIO"). */
    val ehJcp: Boolean
        get() = LeitorFundamentus.chave(tipo).let { it.startsWith("jrs") || it.startsWith("juros") || it.startsWith("jcp") }

    /** Valor que cai na conta da pessoa física: o JCP já com o imposto retido na fonte. */
    val valorLiquido: Double get() = if (ehJcp) valorPorAcao * (1 - IR_JCP) else valorPorAcao

    companion object {
        /**
         * IR na fonte sobre JCP: 17,5% desde 1º/1/2026 (Lei Complementar 224/2025; antes, 15%).
         * Vale para o histórico todo, porque a conta estima o que um provento igual renderia hoje.
         */
        const val IR_JCP = 0.175
    }
}

/**
 * Leitura das páginas do Fundamentus (HTML). Kotlin puro, sem `android.*`, para rodar nos testes.
 * O site usa vírgula decimal ("12,34"), ponto no milhar ("1.234.567") e "-" para dado ausente.
 */
object LeitorFundamentus {

    private val DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    // ---------------------------------------------------------------- números e texto

    /** "12,34" → 12.34; "5,6%" → 5.6; "1.234.567" → 1234567.0; "-" ou vazio → null. */
    fun numero(texto: String?): Double? {
        var s = (texto ?: "").replace(" ", " ").trim().removeSuffix("%").trim()
        if (s.isEmpty() || s == "-" || s == "--") return null
        s = if (s.contains(',')) s.replace(".", "").replace(',', '.') else s.replace(".", "")
        return s.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun data(texto: String?): LocalDate? = runCatching { LocalDate.parse(texto!!.trim(), DATA) }.getOrNull()

    /** Rótulo sem acentos, em minúsculas e só com letras e números: "Dív. Líquida" → "divliquida". */
    fun chave(rotulo: String): String =
        Normalizer.normalize(rotulo, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace(Regex("[^a-z0-9]"), "")

    /** Tira as tags e decodifica as entidades HTML mais comuns. */
    fun textoDe(html: String): String {
        val semTags = html.replace(Regex("<[^>]*>"), " ")
        val decodificado = semTags
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace(Regex("&#(\\d+);")) { it.groupValues[1].toInt().toChar().toString() }
            .replace(Regex("&#x([0-9a-fA-F]+);")) { it.groupValues[1].toInt(16).toChar().toString() }
        return decodificado.replace(Regex("\\s+"), " ").trim()
    }

    private val LINHA = Regex("<tr[^>]*>(.*?)</tr>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val CELULA = Regex("<t([dh])([^>]*)>(.*?)</t[dh]>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

    private data class Celula(val cabecalho: Boolean, val atributos: String, val html: String) {
        val texto: String get() = textoDe(html)
    }

    private fun linhas(html: String): List<List<Celula>> =
        LINHA.findAll(html).map { l ->
            CELULA.findAll(l.groupValues[1]).map { c -> Celula(c.groupValues[1].equals("h", true), c.groupValues[2], c.groupValues[3]) }.toList()
        }.toList()

    // ---------------------------------------------------------------- resultado.php

    /**
     * Tabela da bolsa toda. As colunas são achadas pelo nome do cabeçalho, então uma mudança
     * na ordem das colunas não quebra a leitura.
     */
    fun lerResultado(html: String): List<LinhaResultado> {
        val todas = linhas(html)
        val cab = todas.firstOrNull { l -> l.isNotEmpty() && l.all { it.cabecalho } && l.any { chave(it.texto) == "papel" } }
            ?: return emptyList()
        val nomes = cab.map { chave(it.texto) }
        fun col(vararg alternativas: String): Int = nomes.indexOfFirst { it in alternativas }
        val iPapel = col("papel")
        val iCot = col("cotacao")
        val iPl = col("pl")
        val iPvp = col("pvp")
        val iDy = col("divyield")
        val iEvEbit = col("evebit")
        val iEvEbitda = col("evebitda")
        val iMrgEbit = col("mrgebit", "margebit")
        val iRoic = col("roic")
        val iRoe = col("roe")
        val iLiq = col("liq2meses")
        val iPl2 = col("patrimliq")
        val iLiqCorr = col("liqcorr")
        val iCresc = col("crescrec5a")
        return todas.asSequence()
            .filter { l -> l.size == nomes.size && l.none { it.cabecalho } }
            .mapNotNull { l ->
                fun v(i: Int) = if (i >= 0) numero(l[i].texto) else null
                val ticker = l.getOrNull(iPapel)?.texto?.uppercase()?.takeIf { TICKER.matches(it) } ?: return@mapNotNull null
                LinhaResultado(
                    ticker = ticker,
                    cotacao = v(iCot),
                    pl = v(iPl),
                    pvp = v(iPvp),
                    dividendYield = v(iDy),
                    evEbit = v(iEvEbit),
                    evEbitda = v(iEvEbitda),
                    margemEbit = v(iMrgEbit),
                    roic = v(iRoic),
                    roe = v(iRoe),
                    liquidez = v(iLiq),
                    patrimonioLiquido = v(iPl2),
                    liquidezCorrente = v(iLiqCorr),
                    // "0,00%" exato é dado ausente (BBSE3, CXSE3): o detalhe do papel mostra "-"
                    crescimentoReceita5a = v(iCresc)?.takeIf { it != 0.0 },
                )
            }
            .toList()
    }

    private val TICKER = Regex("^[A-Z0-9]{4}\\d{1,2}[A-Z]?$")

    // ---------------------------------------------------------------- detalhes.php

    /**
     * Lê os pares rótulo/valor das tabelas (células com classe "label" seguidas de "data").
     * Rótulos que aparecem duas vezes (EBIT, Lucro Líquido...) ficam na ordem da página:
     * a 1ª ocorrência é "Últimos 12 meses" e a 2ª é "Últimos 3 meses".
     */
    fun paresRotuloValor(html: String): List<Pair<String, Celula2>> {
        val saida = mutableListOf<Pair<String, Celula2>>()
        for (l in linhas(html)) {
            var i = 0
            while (i < l.size - 1) {
                val c = l[i]
                if (c.atributos.contains("label", ignoreCase = true) && l[i + 1].atributos.contains("data", ignoreCase = true)) {
                    // O rótulo fica no <span class="txt">; o "?" de ajuda fica em outro span
                    val rotulo = Regex("<span[^>]*class=\"txt\"[^>]*>(.*?)</span>", RegexOption.DOT_MATCHES_ALL).find(c.html)
                        ?.let { textoDe(it.groupValues[1]) } ?: c.texto.removePrefix("?").trim()
                    saida += chave(rotulo) to Celula2(l[i + 1].texto, l[i + 1].html)
                    i += 2
                } else {
                    i++
                }
            }
        }
        return saida
    }

    /** Valor de uma célula de dados: o texto e o HTML (para links como o do setor). */
    data class Celula2(val texto: String, val html: String)

    fun lerDetalhes(ticker: String, html: String): Detalhes? {
        val pares = paresRotuloValor(html)
        if (pares.isEmpty()) return null
        fun todos(k: String) = pares.filter { it.first == k }.map { it.second }
        fun um(k: String) = todos(k).firstOrNull()
        fun n(k: String) = numero(um(k)?.texto)
        fun nDe(k: String, ocorrencia: Int) = numero(todos(k).getOrNull(ocorrencia)?.texto)
        val setorCel = um("setor")
        val setorId = setorCel?.html?.let { Regex("setor=(\\d+)").find(it)?.groupValues?.get(1)?.toIntOrNull() }
        return Detalhes(
            ticker = ticker,
            empresa = um("empresa")?.texto.orEmpty(),
            setor = setorCel?.texto.orEmpty(),
            subsetor = um("subsetor")?.texto.orEmpty(),
            setorId = setorId,
            cotacao = n("cotacao"),
            valorDaFirma = n("valordafirma"),
            evEbitda = n("evebitda"),
            evEbit = n("evebit"),
            lpa = n("lpa"),
            vpa = n("vpa"),
            pvp = n("pvp"),
            roe = n("roe"),
            roic = n("roic"),
            margemEbit = n("margebit"),
            dividaLiquida = n("divliquida"),
            patrimonioLiquido = n("patrimliq"),
            ebit12m = nDe("ebit", 0),
            ebit3m = nDe("ebit", 1),
            lucro12m = nDe("lucroliquido", 0),
            lucro3m = nDe("lucroliquido", 1),
            variacao12m = n("12meses"),
            dataBalanco = data(um("ultbalancoprocessado")?.texto),
            liquidezCorrente = n("liquidezcorr"),
            ebitAtivo = n("ebitativo"),
            giroAtivos = n("giroativos"),
            margemBruta = n("margbruta"),
            dividaPatrimonio = n("divliqpatrim") ?: n("divbrpatrim"),
            numeroAcoes = n("nroacoes"),
            receita12m = nDe("receitaliquida", 0),
            receita3m = nDe("receitaliquida", 1),
        )
    }

    // ---------------------------------------------------------------- proventos.php

    /**
     * Tabela de proventos: Data (data-com) | Valor | Tipo | Data de pagamento | Por quantas ações.
     * O valor é dividido pela quantidade de ações a que ele se refere.
     */
    fun lerProventos(html: String): List<Provento> =
        linhas(html).mapNotNull { l ->
            if (l.size < 3 || l.any { it.cabecalho }) return@mapNotNull null
            val dataCom = data(l[0].texto) ?: return@mapNotNull null
            val valor = numero(l[1].texto) ?: return@mapNotNull null
            val porQuantas = l.getOrNull(4)?.let { numero(it.texto) }?.takeIf { it > 0 } ?: 1.0
            Provento(
                dataCom = dataCom,
                valorPorAcao = valor / porQuantas,
                tipo = l[2].texto,
                dataPagamento = l.getOrNull(3)?.let { data(it.texto) },
            )
        }
}
