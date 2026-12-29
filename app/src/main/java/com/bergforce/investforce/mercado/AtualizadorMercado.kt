package com.bergforce.investforce.mercado

import com.bergforce.investforce.acoesbaratas.AcoesBaratasCalculo
import com.bergforce.investforce.acoesbaratas.Alerta
import com.bergforce.investforce.acoesbaratas.Candidata
import com.bergforce.investforce.acoesbaratas.Pontuada
import com.bergforce.investforce.radar.AvaliadaRadar
import com.bergforce.investforce.radar.RadarPontuada
import com.bergforce.investforce.radar.RadarCalculo
import kotlinx.coroutines.CancellationException
import java.time.LocalDate

/** De onde vêm os dados. No app é o Fundamentus; nos testes, uma fonte falsa. */
interface FonteMercado {
    /** Tabela da bolsa toda, ou só de um setor. */
    suspend fun resultado(setorId: Int? = null): List<LinhaResultado>
    suspend fun detalhes(ticker: String): Detalhes?
    suspend fun proventos(ticker: String): List<Provento>
    /** Desdobramentos, bonificações e grupamentos da empresa. */
    suspend fun eventos(ticker: String): List<EventoAcionario> = emptyList()
}

/** Ação da carteira (ou da reserva) com alerta, marca de novidade e F-Score (informativo). */
data class AcaoFinal(
    val pontuada: Pontuada,
    val alerta: Alerta,
    val nova: Boolean,
    val fScore: ResultadoFScore? = null,
    /** EBIT do mesmo trimestre do ano anterior (histórico do aparelho), para o pente fino. */
    val ebitAnoAnterior: Double? = null,
)

/** EBIT de um trimestre, guardado para comparar com o mesmo trimestre do ano seguinte. */
data class EbitTrimestre(val ticker: String, val dataBalanco: LocalDate, val ebit: Double)

/** Empresa com liquidez que o Radar reprovou, com o motivo do primeiro filtro em que caiu. */
data class ForaDoRadar(val ticker: String, val empresa: String, val motivo: String)

data class ResultadoAtualizacao(
    val acoes: List<AcaoFinal>,
    val entraram: List<String>,
    val sairam: List<String>,
    /** Radar já com a nota, da maior para a menor. */
    val radar: List<RadarPontuada>,
    val ebits: List<EbitTrimestre>,
    val requisicoes: Int,
    /** Fundamentos de cada balanço visto, para o F-Score do ano que vem. */
    val fundamentos: List<Fundamentos> = emptyList(),
    /** Por que cada empresa com liquidez ficou fora do Radar. */
    val fora: List<ForaDoRadar> = emptyList(),
) {
    val carteira: List<AcaoFinal> get() = acoes.filter { !it.pontuada.reserva }
    val alertas: Int get() = carteira.count { it.alerta.tipo == com.bergforce.investforce.acoesbaratas.TipoAlerta.QUEDA_PROPRIA }
}

/**
 * Faz a atualização completa das duas ferramentas: busca, filtra, calcula a nota e os alertas.
 * Não depende do Android: recebe a fonte de dados e o histórico de EBIT guardado.
 */
class AtualizadorMercado(
    private val fonte: FonteMercado,
    private val progresso: suspend (String) -> Unit = {},
) {
    private val cacheDetalhes = mutableMapOf<String, Detalhes?>()
    private val cacheProventos = mutableMapOf<String, List<Provento>>()
    private var requisicoes = 0

    /** Tickers em que a B3 não respondeu: os proventos podem estar sem o ajuste de desdobramento. */
    private val semEventos = mutableSetOf<String>()
    private var falhasSeguidasB3 = 0

    /** Proventos já ajustados pelos desdobramentos, bonificações e grupamentos. */
    private suspend fun proventos(ticker: String): List<Provento> =
        cacheProventos[ticker] ?: run {
            requisicoes++
            val brutos = fonte.proventos(ticker)
            EventosAcionarios.ajustar(brutos, eventos(ticker, brutos)).also { cacheProventos[ticker] = it }
        }

    /** A B3 fora do ar não derruba a atualização: depois de 3 falhas seguidas, para de tentar. */
    private suspend fun eventos(ticker: String, proventos: List<Provento>): List<EventoAcionario> {
        if (proventos.isEmpty()) return emptyList()
        var daB3 = emptyList<EventoAcionario>()
        if (falhasSeguidasB3 < MAX_FALHAS_B3) {
            requisicoes++
            try {
                daB3 = fonte.eventos(ticker)
                falhasSeguidasB3 = 0
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                falhasSeguidasB3++
                semEventos += ticker
            }
        } else {
            semEventos += ticker
        }
        return EventosAcionarios.completar(ticker, daB3)
    }

    private suspend fun detalhes(ticker: String): Detalhes? =
        if (cacheDetalhes.containsKey(ticker)) cacheDetalhes[ticker]
        else {
            requisicoes++
            fonte.detalhes(ticker).also { cacheDetalhes[ticker] = it }
        }

    suspend fun executar(
        hoje: LocalDate,
        carteiraAnterior: List<String>?,
        ebitAnoAnterior: (ticker: String, data: LocalDate) -> Double?,
        fundamentosAnoAnterior: (ticker: String, data: LocalDate) -> Fundamentos? = { _, _ -> null },
    ): ResultadoAtualizacao {
        progresso("Buscando a tabela da bolsa…")
        requisicoes++
        val tabela = fonte.resultado()
        if (tabela.isEmpty()) throw IllegalStateException("A tabela do Fundamentus veio vazia.")

        // ---------------- Ferramenta 1: ações baratas
        val fila = AcoesBaratasCalculo.fila(AcoesBaratasCalculo.universo(tabela))
        val aprovadas = mutableListOf<Candidata>()
        for ((ordem, f) in fila.withIndex()) {
            if (aprovadas.size >= AcoesBaratasCalculo.TAMANHO_APROVADAS) break
            if (AcoesBaratasCalculo.filtroTabela(f.linha) != null) continue
            progresso("Ações baratas: analisando ${f.linha.ticker} (${aprovadas.size}/${AcoesBaratasCalculo.TAMANHO_APROVADAS} aprovadas)")
            val d = detalhes(f.linha.ticker) ?: continue
            if (AcoesBaratasCalculo.filtroDetalhes(d) != null) continue
            aprovadas += AcoesBaratasCalculo.candidata(f, ordem, d)
        }
        // DY recorrente das aprovadas: mesmo histórico de proventos do Radar (5 anos, sem extraordinários)
        val comDy = aprovadas.mapIndexed { i, c ->
            progresso("Ações baratas: dividendos de ${c.ticker} (${i + 1}/${aprovadas.size})")
            val h = runCatching { RadarCalculo.historico(proventos(c.ticker), hoje) }.getOrNull()
            c.copy(dyRecorrente = h?.let { if (c.cotacao > 0) it.recorrenteLiquido / c.cotacao * 100 else null })
        }
        val pontuadas = AcoesBaratasCalculo.montarCarteira(AcoesBaratasCalculo.pontuar(comDy), carteiraAnterior)

        // ---------------- Ferramenta 2: radar de dividendos
        val fora = mutableListOf<ForaDoRadar>()
        val universoRadar = Indicadores.umaClassePorEmpresa(tabela)
            .filter { (it.liquidez ?: 0.0) >= RadarCalculo.LIQUIDEZ_MINIMA }
            .filter { l ->
                val motivo = RadarCalculo.filtroTabela(l) ?: return@filter true
                val d = if (RadarCalculo.suspeitaDeErro(l)) detalhes(l.ticker) else cacheDetalhes[l.ticker]
                fora += ForaDoRadar(l.ticker, d?.empresa.orEmpty(), if (d?.inconsistente == true) RadarCalculo.DADOS_INCONSISTENTES else motivo)
                false
            }
        val radar = mutableListOf<AvaliadaRadar>()
        for ((i, l) in universoRadar.withIndex()) {
            progresso("Radar de dividendos: analisando ${l.ticker} (${i + 1}/${universoRadar.size})")
            val d = detalhes(l.ticker)
            if (d == null) {
                fora += ForaDoRadar(l.ticker, "", "o Fundamentus não devolveu os dados da empresa")
                continue
            }
            val motivo = RadarCalculo.filtroDetalhes(d, l)
            if (motivo != null) {
                fora += ForaDoRadar(l.ticker, d.empresa, motivo)
                continue
            }
            val p = proventos(l.ticker)
            val avaliada = RadarCalculo.avaliar(l, d, p, hoje)
            if (avaliada != null) {
                radar += avaliada.copy(eventosConferidos = l.ticker !in semEventos)
            } else {
                val m = RadarCalculo.filtroHistorico(RadarCalculo.historico(p, hoje)) ?: "sem cotação"
                fora += ForaDoRadar(l.ticker, d.empresa, m)
            }
        }

        // ---------------- Alertas de queda (precisam dos pares do setor)
        progresso("Conferindo as quedas de preço…")
        val amostraBolsa = Indicadores.mediana(cacheDetalhes.values.mapNotNull { it?.variacao12m })
        val medianaPorSetor = mutableMapOf<Int, Pair<Double?, String>>()
        val acoes = pontuadas.map { p ->
            val c = p.candidata
            val caiu = (c.variacao12m ?: 0.0) <= AcoesBaratasCalculo.QUEDA_ALERTA
            val anoAnterior = c.dataBalanco?.let { ebitAnoAnterior(c.ticker, it.minusYears(1)) }
            val alerta = if (!caiu) Alerta.NENHUM else {
                val (mediana, descricao) = c.setorId?.let { id -> medianaPorSetor.getOrPut(id) { medianaDosPares(id, c) } }
                    ?.takeIf { it.first != null }
                    ?: (amostraBolsa to "amostra da bolsa, setor sem pares suficientes")
                AcoesBaratasCalculo.alerta(c, mediana, descricao, anoAnterior)
            }
            Triple(p, alerta, anoAnterior)
        }

        val carteiraAtual = acoes.filter { !it.first.reserva }.map { it.first.candidata.ticker }
        val (entraram, sairam) = AcoesBaratasCalculo.comparar(carteiraAnterior, carteiraAtual)
        val finais = acoes.map { (p, a, anoAnterior) ->
            val f = cacheDetalhes[p.candidata.ticker]?.let { with(FScore) { it.fundamentos() } }
            val fs = f?.let { FScore.calcular(it, fundamentosAnoAnterior(it.ticker, it.dataBalanco.minusYears(1))) }
            AcaoFinal(p, a, nova = p.candidata.ticker in entraram, fScore = fs, ebitAnoAnterior = anoAnterior)
        }
        val fundamentos = cacheDetalhes.values.filterNotNull().mapNotNull { with(FScore) { it.fundamentos() } }

        val ebits = cacheDetalhes.values.filterNotNull().mapNotNull { d ->
            val data = d.dataBalanco ?: return@mapNotNull null
            val e = d.ebit3m ?: return@mapNotNull null
            EbitTrimestre(d.ticker, data, e)
        }
        return ResultadoAtualizacao(finais, entraram, sairam, RadarCalculo.pontuar(radar), ebits, requisicoes, fundamentos, fora.sortedBy { it.ticker })
    }

    /** Mediana da variação em 12 meses das empresas mais líquidas do mesmo setor (até 8). */
    private suspend fun medianaDosPares(setorId: Int, c: Candidata): Pair<Double?, String> {
        requisicoes++
        val doSetor = runCatching { fonte.resultado(setorId) }.getOrDefault(emptyList())
        val pares = Indicadores.umaClassePorEmpresa(doSetor)
            .filter { it.empresaRaiz != c.ticker.take(4) && (it.liquidez ?: 0.0) > 0 }
            .sortedByDescending { it.liquidez }
            .take(MAX_PARES)
        val variacoes = pares.mapNotNull { detalhes(it.ticker)?.variacao12m }
        if (variacoes.size < 2) return null to ""
        return Indicadores.mediana(variacoes) to "${variacoes.size} empresas de ${c.setor.ifBlank { "mesmo setor" }}"
    }

    companion object {
        const val MAX_PARES = 8
        const val MAX_FALHAS_B3 = 3
    }
}
