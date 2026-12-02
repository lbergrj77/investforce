package com.bergforce.investforce.simulador

import com.bergforce.investforce.util.Formatos
import java.net.URLDecoder
import java.net.URLEncoder

/*
 * Exportar e importar os parâmetros do Simulador (docs/PARAMETROS.md):
 * - link do site, igual ao toQuery()/fromQuery() do HTML de referência;
 * - arquivo .investforce.json (ver ArquivoParametros.kt).
 * Os dois carregam os mesmos "textos como digitados" (TextosSimulador).
 * Kotlin puro, com testes de ida e volta.
 */

/** Os parâmetros como textos, no formato do link e do arquivo. */
data class TextosSimulador(
    val inicio: String,
    val idade: String = "",
    /** "fim" ou "inicio". */
    val aporte: String = "fim",
    val real: Boolean = false,
    val reajuste: Boolean = false,
    val etapas: List<TextosEtapa>,
    val avulsos: List<Pair<String, String>> = emptyList(),
    val metasSaldo: List<String> = List(4) { "" },
    val metasRenda: List<String> = List(4) { "" },
    /** "saldo" ou "renda". */
    val grafico: String = "saldo",
    /** "anual" ou "mensal". */
    val tabela: String = "anual",
)

data class TextosEtapa(
    val inicial: String = "",
    val mensal: String = "",
    val anual: String = "",
    val mesAnual: String = "12",
    val taxa: String = "",
    val inflacao: String = "",
    val anos: String = "",
)

/** O que foi carregado de um link ou arquivo, com avisos sobre campos ignorados. */
data class ImportacaoSimulador(
    val formulario: SimuladorFormulario,
    val modoGrafico: ModoGrafico,
    val tabelaAnual: Boolean,
    val avisos: List<String> = emptyList(),
)

object ParametrosSimulador {

    const val URL_SITE = "https://bergforce.com/files/pt/falando-sobre-investimentos/simulador-de-investimentos.html"

    /** Letras de cada campo da etapa no link: e1i, e1m, e1y, e1n, e1t, e1f, e1a. */
    private val CAMPOS_ETAPA = listOf("i", "m", "y", "n", "t", "f", "a")

    // ------------------------------------------------------------ formulário ↔ textos

    private fun dinheiro(c: Long?): String = if (c == null || c == 0L) "" else Formatos.textoDeCentavos(c)

    fun paraTextos(f: SimuladorFormulario, modo: ModoGrafico, tabelaAnual: Boolean) = TextosSimulador(
        inicio = f.inicio.iso(),
        idade = f.idade.trim(),
        aporte = if (f.momento == MomentoAporte.INICIO) "inicio" else "fim",
        // Como no site, as opções de inflação só ficam marcadas se houver inflação
        real = f.descontarInflacao && f.temInflacao,
        reajuste = f.reajustar && f.temInflacao,
        etapas = f.etapas.map { e ->
            TextosEtapa(
                inicial = dinheiro(e.inicialCentavos),
                mensal = dinheiro(e.mensalCentavos),
                anual = dinheiro(e.anualCentavos),
                mesAnual = e.mesAnual.toString(),
                taxa = e.taxa.trim(),
                inflacao = e.inflacao.trim(),
                anos = e.anos.trim(),
            )
        },
        avulsos = f.avulsos.mapNotNull { a -> a.valorCentavos?.takeIf { it > 0 }?.let { a.mes.iso() to dinheiro(it) } },
        metasSaldo = f.metasSaldo.map(::dinheiro),
        metasRenda = f.metasRenda.map(::dinheiro),
        grafico = if (modo == ModoGrafico.RENDA) "renda" else "saldo",
        tabela = if (tabelaAnual) "anual" else "mensal",
    )

    /**
     * Converte os textos de volta para o formulário. Campo inválido vira o padrão
     * e gera um aviso; nunca lança exceção.
     */
    fun deTextos(t: TextosSimulador, inicioPadrao: AnoMes): ImportacaoSimulador {
        val avisos = mutableListOf<String>()

        fun centavos(texto: String, nome: String): Long? {
            val v = Formatos.lerNumero(texto) ?: return null
            if (v.isNaN()) {
                avisos += "$nome ignorado (\"$texto\")."
                return null
            }
            return Formatos.centavosDeValor(kotlin.math.abs(v)).takeIf { it > 0 }
        }

        val inicio = AnoMes.deIso(t.inicio) ?: run {
            if (t.inicio.isNotBlank()) avisos += "Início ignorado (\"${t.inicio}\")."
            inicioPadrao
        }
        var etapasTexto = t.etapas
        if (etapasTexto.size > SimuladorFormulario.MAX_ETAPAS) {
            avisos += "Só as ${SimuladorFormulario.MAX_ETAPAS} primeiras etapas foram carregadas."
            etapasTexto = etapasTexto.take(SimuladorFormulario.MAX_ETAPAS)
        }
        val etapas = etapasTexto.mapIndexed { k, e ->
            val n = if (etapasTexto.size > 1) " da etapa ${k + 1}" else ""
            EtapaFormulario(
                inicialCentavos = centavos(e.inicial, "Aporte inicial$n"),
                mensalCentavos = centavos(e.mensal, "Aporte mensal$n"),
                anualCentavos = centavos(e.anual, "Aporte anual$n"),
                mesAnual = e.mesAnual.trim().toIntOrNull()?.coerceIn(1, 12) ?: 12,
                taxa = e.taxa,
                inflacao = e.inflacao,
                anos = e.anos,
            )
        }.ifEmpty {
            avisos += "Nenhuma etapa encontrada: usando o padrão."
            listOf(EtapaFormulario())
        }
        val avulsos = t.avulsos.mapIndexedNotNull { k, (mes, valor) ->
            val am = AnoMes.deIso(mes)
            if (am == null) {
                avisos += "Aporte avulso ${k + 1} ignorado (mês \"$mes\")."
                null
            } else {
                AvulsoFormulario(am, centavos(valor, "Aporte avulso ${k + 1}"))
            }
        }
        fun metas(lista: List<String>, nome: String) =
            (lista + List(4) { "" }).take(4).mapIndexed { i, v -> centavos(v, "$nome ${i + 1}") }

        val f = SimuladorFormulario(
            etapas = etapas,
            avulsos = avulsos,
            idade = t.idade,
            inicio = inicio,
            momento = if (t.aporte == "inicio") MomentoAporte.INICIO else MomentoAporte.FIM,
            descontarInflacao = t.real,
            reajustar = t.reajuste,
            metasSaldo = metas(t.metasSaldo, "Meta de saldo"),
            metasRenda = metas(t.metasRenda, "Meta de rendimento"),
        )
        return ImportacaoSimulador(
            formulario = f,
            modoGrafico = if (t.grafico == "renda") ModoGrafico.RENDA else ModoGrafico.SALDO,
            tabelaAnual = t.tabela != "mensal",
            avisos = avisos,
        )
    }

    // ------------------------------------------------------------ link do site

    private fun codificar(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun decodificar(s: String) = URLDecoder.decode(s, "UTF-8")

    /** Monta o link do site com os parâmetros, na mesma ordem do toQuery() do HTML. */
    fun paraLink(t: TextosSimulador): String {
        val q = mutableListOf<Pair<String, String>>()
        if (t.inicio.isNotBlank()) q += "inicio" to t.inicio
        if (t.idade.isNotBlank()) q += "idade" to t.idade
        t.etapas.forEachIndexed { n, e ->
            val valores = listOf(e.inicial, e.mensal, e.anual, e.mesAnual, e.taxa, e.inflacao, e.anos)
            valores.forEachIndexed { k, v -> if (v.isNotBlank()) q += "e${n + 1}${CAMPOS_ETAPA[k]}" to v.trim() }
        }
        q += "aporte" to t.aporte
        if (t.real) q += "real" to "1"
        if (t.reajuste) q += "reajuste" to "1"
        t.metasSaldo.forEachIndexed { i, v -> if (v.isNotBlank()) q += "meta${i + 1}" to v.trim() }
        t.metasRenda.forEachIndexed { i, v -> if (v.isNotBlank()) q += "renda${i + 1}" to v.trim() }
        val av = t.avulsos.filter { it.first.isNotBlank() && it.second.isNotBlank() }.joinToString(";") { "${it.first}_${it.second}" }
        if (av.isNotEmpty()) q += "av" to av
        if (t.grafico == "renda") q += "grafico" to "renda"
        if (t.tabela == "mensal") q += "tabela" to "mensal"
        return URL_SITE + "?" + q.joinToString("&") { (k, v) -> codificar(k) + "=" + codificar(v) }
    }

    /** True se o texto parece um link do Simulador do site. */
    fun ehLinkDoSimulador(texto: String): Boolean = texto.contains("simulador-de-investimentos.html")

    /**
     * Lê um link do site, como o fromQuery() do HTML. Devolve null se não houver parâmetros.
     * Também entende os links antigos (inicial/mensal/taxa/anos e inflacao única).
     */
    fun deLink(link: String): TextosSimulador? {
        val consulta = link.substringAfter('?', "").substringBefore('#')
        if (consulta.isBlank()) return null
        val q = LinkedHashMap<String, String>()
        consulta.split('&').filter { it.isNotEmpty() }.forEach { par ->
            val k = decodificar(par.substringBefore('='))
            val v = decodificar(par.substringAfter('=', ""))
            q.putIfAbsent(k, v) // URLSearchParams.get devolve o primeiro valor
        }
        if (q.isEmpty()) return null

        val nomes = listOf("inicial", "mensal", "anual", "mesAnual", "taxa", "inflacao", "anos")
        val etapas = mutableListOf<TextosEtapa>()
        for (n in 1..SimuladorFormulario.MAX_ETAPAS) {
            val chaves = CAMPOS_ETAPA.map { "e$n$it" }
            if (chaves.none { it in q }) break
            val v = chaves.map { q[it] ?: "" }
            etapas += TextosEtapa(v[0], v[1], v[2], v[3].ifEmpty { "12" }, v[4], v[5], v[6])
        }
        // Links antigos, antes das etapas
        if (etapas.isEmpty() && nomes.any { it in q }) {
            val padrao = TextosEtapa("10.000,00", "1.000,00", "", "12", "10", "", "20")
            etapas += TextosEtapa(
                inicial = q["inicial"] ?: padrao.inicial,
                mensal = q["mensal"] ?: padrao.mensal,
                anual = q["anual"] ?: padrao.anual,
                mesAnual = q["mesAnual"] ?: padrao.mesAnual,
                taxa = q["taxa"] ?: padrao.taxa,
                inflacao = q["inflacao"] ?: padrao.inflacao,
                anos = q["anos"] ?: padrao.anos,
            )
        }
        // Inflação única dos links antigos vale para as etapas sem inflação própria
        val inflacaoAntiga = q["inflacao"]
        val etapasFinais = if (inflacaoAntiga != null) etapas.map { if (it.inflacao.isEmpty()) it.copy(inflacao = inflacaoAntiga) else it } else etapas

        val avulsos = q["av"]?.takeIf { it.isNotEmpty() }?.split(';')?.map { s ->
            s.substringBefore('_') to s.substringAfter('_', "")
        } ?: emptyList()

        return TextosSimulador(
            inicio = q["inicio"] ?: "",
            idade = q["idade"] ?: "",
            aporte = if (q["aporte"] == "inicio") "inicio" else "fim",
            real = q["real"] == "1",
            reajuste = q["reajuste"] == "1",
            etapas = etapasFinais.ifEmpty { listOf(TextosEtapa("10.000,00", "1.000,00", "", "12", "10", "", "20")) },
            avulsos = avulsos,
            metasSaldo = (1..4).map { q["meta$it"] ?: "" },
            metasRenda = (1..4).map { q["renda$it"] ?: "" },
            grafico = if (q["grafico"] == "renda") "renda" else "saldo",
            tabela = if (q["tabela"] == "mensal") "mensal" else "anual",
        )
    }
}
