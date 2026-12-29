package com.bergforce.investforce.mercado

import com.bergforce.investforce.acoesbaratas.AcoesBaratasCalculoTest.Companion.detalhes
import com.bergforce.investforce.acoesbaratas.AcoesBaratasCalculoTest.Companion.linha
import com.bergforce.investforce.acoesbaratas.TipoAlerta
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** A atualização completa, com uma fonte de dados falsa no lugar do Fundamentus. */
class AtualizadorMercadoTest {

    private val hoje = LocalDate.of(2026, 12, 2)

    private class FonteFalsa(
        val tabela: List<LinhaResultado>,
        val porSetor: Map<Int, List<LinhaResultado>>,
        val det: Map<String, Detalhes>,
        val prov: Map<String, List<Provento>>,
        val eventosB3: (String) -> List<EventoAcionario> = { emptyList() },
    ) : FonteMercado {
        val pedidosDetalhes = mutableListOf<String>()
        override suspend fun resultado(setorId: Int?) = if (setorId == null) tabela else porSetor[setorId].orEmpty()
        override suspend fun detalhes(ticker: String): Detalhes? = det[ticker].also { pedidosDetalhes += ticker }
        override suspend fun proventos(ticker: String) = prov[ticker].orEmpty()
        override suspend fun eventos(ticker: String) = eventosB3(ticker)
    }

    private val dezAnos = (2017..2026).map { Provento(LocalDate.of(it, 5, 10), 1.0, "DIVIDENDO", null) }

    private fun fonte(eventosB3: (String) -> List<EventoAcionario> = { emptyList() }) = FonteFalsa(
        tabela = listOf(
            linha("AAAA3", evEbit = 3.0, roic = 25.0, liquidez = 2e7, roe = 20.0),
            linha("BBBB4", evEbit = 2.0, roic = 30.0), // banco: excluído
            linha("CCCC3", evEbit = 4.0, roic = 20.0),
            linha("DDDD3", evEbit = 1.0, roic = 40.0, liquidez = 10_000.0), // sem liquidez
        ),
        porSetor = mapOf(1 to listOf(linha("PPPP3", liquidez = 3e6), linha("QQQQ3", liquidez = 2e6), linha("AAAA3"))),
        det = mapOf(
            "AAAA3" to detalhes("AAAA3", variacao = -40.0, ebit3m = 20.0),
            "BBBB4" to detalhes("BBBB4", setor = "Intermediários Financeiros", subsetor = "Bancos"),
            "CCCC3" to detalhes("CCCC3", setorId = 2),
            "PPPP3" to detalhes("PPPP3", variacao = -5.0),
            "QQQQ3" to detalhes("QQQQ3", variacao = 0.0),
        ),
        prov = mapOf("AAAA3" to dezAnos),
        eventosB3 = eventosB3,
    )

    @Test
    fun atualizacaoCompleta() = runBlocking {
        val f = fonte()
        val r = AtualizadorMercado(f).executar(
            hoje = hoje,
            carteiraAnterior = listOf("CCCC3", "ZZZZ3"),
            ebitAnoAnterior = { t, d -> if (t == "AAAA3" && d == LocalDate.of(2025, 9, 30)) 30.0 else null },
        )
        assertEquals(listOf("AAAA3", "CCCC3"), r.acoes.map { it.pontuada.candidata.ticker })
        // DDDD3 caiu no filtro de liquidez sem precisar buscar os detalhes
        assertTrue("DDDD3" !in f.pedidosDetalhes)
        assertEquals(listOf("AAAA3"), r.entraram)
        assertEquals(listOf("ZZZZ3"), r.sairam)
        assertTrue(r.acoes[0].nova)
        // Caiu 40% contra mediana de -2,5% dos pares e o EBIT do trimestre caiu de 30 para 20
        assertEquals(TipoAlerta.QUEDA_PROPRIA, r.acoes[0].alerta.tipo)
        assertTrue(r.acoes[0].alerta.motivo.contains("2 empresas"))
        assertEquals(1, r.alertas)
        assertEquals(TipoAlerta.NENHUM, r.acoes[1].alerta.tipo)
        // Radar: só AAAA3 tem liquidez ≥ R$ 10 mi e proventos
        assertEquals(listOf("AAAA3"), r.radar.map { it.avaliada.ticker })
        // EBIT dos trimestres guardado para o ano que vem
        assertTrue(r.ebits.any { it.ticker == "AAAA3" && it.ebit == 20.0 && it.dataBalanco == LocalDate.of(2026, 9, 30) })
    }

    @Test
    fun primeiraAtualizacaoNaoMarcaNovidades() = runBlocking {
        val r = AtualizadorMercado(fonte()).executar(hoje, null, ebitAnoAnterior = { _, _ -> null })
        assertTrue(r.entraram.isEmpty())
        assertTrue(r.acoes.none { it.nova })
    }

    @Test
    fun desdobramentoAjustaRadarEAcoesBaratas() = runBlocking {
        val f = fonte { listOf(EventoAcionario(LocalDate.of(2026, 11, 1), 2.0)) }
        val r = AtualizadorMercado(f).executar(hoje, null, ebitAnoAnterior = { _, _ -> null })
        assertEquals(5.0, r.radar.single().avaliada.dyRecorrente, 1e-9) // 0,50 ÷ 10
        assertEquals(5.0, r.acoes.first { it.pontuada.candidata.ticker == "AAAA3" }.pontuada.candidata.dyRecorrente!!, 1e-9)
        assertTrue(r.radar.single().avaliada.eventosConferidos)
    }

    @Test
    fun guardaPorQueFicouDeFora() = runBlocking {
        val f = FonteFalsa(
            tabela = listOf(
                linha("RUIM3", liquidez = 2e7, roe = 5.0),
                linha("TIMS3", liquidez = 2e7, roe = -0.8, crescimentoReceita = -46.88),
                linha("NOVA3", liquidez = 2e7),
                linha("POUC3", liquidez = 1e6),
            ),
            porSetor = emptyMap(),
            det = mapOf(
                "TIMS3" to detalhes("TIMS3").copy(receita12m = 1.1e9, receita3m = 7.0e9),
                "NOVA3" to detalhes("NOVA3"),
            ),
            prov = mapOf("NOVA3" to dezAnos.takeLast(3)),
        )
        val fora = AtualizadorMercado(f).executar(hoje, null, ebitAnoAnterior = { _, _ -> null }).fora.associate { it.ticker to it.motivo }
        assertEquals(setOf("NOVA3", "RUIM3", "TIMS3"), fora.keys) // POUC3 não tem liquidez: nem entra na lista
        assertEquals("ROE abaixo de 12%", fora["RUIM3"])
        assertTrue(fora["TIMS3"]!!.startsWith("dados inconsistentes"))
        assertEquals("pagou proventos em só 3 dos últimos 10 anos", fora["NOVA3"])
    }

    @Test
    fun b3ForaDoArNaoDerrubaAAtualizacao() = runBlocking {
        val r = AtualizadorMercado(fonte { throw java.io.IOException("fora do ar") }).executar(hoje, null, ebitAnoAnterior = { _, _ -> null })
        assertEquals(false, r.radar.single().avaliada.eventosConferidos)
        assertEquals(10.0, r.radar.single().avaliada.dyRecorrente, 1e-9)
    }
}
