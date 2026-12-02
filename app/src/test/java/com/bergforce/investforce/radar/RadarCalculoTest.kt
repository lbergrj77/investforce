package com.bergforce.investforce.radar

import com.bergforce.investforce.acoesbaratas.AcoesBaratasCalculoTest.Companion.detalhes
import com.bergforce.investforce.acoesbaratas.AcoesBaratasCalculoTest.Companion.linha
import com.bergforce.investforce.mercado.Provento
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RadarCalculoTest {

    private val hoje = LocalDate.of(2026, 12, 2)

    /** Um provento por ano, com data-com em 10 de maio. */
    private fun anuais(valores: Map<Int, Double>) =
        valores.map { (ano, v) -> Provento(LocalDate.of(ano, 5, 10), v, "DIVIDENDO", LocalDate.of(ano, 6, 1)) }

    private val dezAnos = anuais((2017..2026).associateWith { 1.0 })

    @Test
    fun historicoRegular() {
        val h = RadarCalculo.historico(dezAnos, hoje)
        assertEquals(10, h.porAno.size)
        assertEquals(10, h.anosComProventos)
        assertEquals(1.0, h.medianaCincoAnos, 1e-12)
        assertEquals(0.0, h.maiorCorte, 1e-12)
        assertNull(RadarCalculo.filtroHistorico(h))
    }

    @Test
    fun medianaDosCincoAnosIgnoraOsMaisAntigos() {
        val p = anuais(mapOf(2017 to 9.0, 2018 to 9.0, 2019 to 9.0, 2020 to 9.0, 2021 to 9.0) + (2022..2026).associateWith { 1.5 + (it - 2021) * 0.5 })
        // 2022..2026 = 2; 2,5; 3; 3,5; 4 → mediana 3
        assertEquals(3.0, RadarCalculo.historico(p, hoje).medianaCincoAnos, 1e-12)
    }

    @Test
    fun corteDeMaisDe30PorCentoReprova() {
        val p = anuais((2017..2023).associateWith { 1.0 } + mapOf(2024 to 0.6, 2025 to 0.6, 2026 to 0.6))
        val h = RadarCalculo.historico(p, hoje)
        assertEquals(0.4, h.maiorCorte, 1e-9)
        assertEquals("cortou 40% de um ano para o outro", RadarCalculo.filtroHistorico(h))
        // Corte de exatamente 30% ainda passa
        val p2 = anuais((2017..2023).associateWith { 1.0 } + mapOf(2024 to 0.7, 2025 to 0.7, 2026 to 0.7))
        assertNull(RadarCalculo.filtroHistorico(RadarCalculo.historico(p2, hoje)))
    }

    @Test
    fun precisaDe8Em10Anos() {
        val oito = anuais((2019..2026).associateWith { 1.0 })
        assertNull(RadarCalculo.filtroHistorico(RadarCalculo.historico(oito, hoje)))
        val sete = anuais((2020..2026).associateWith { 1.0 })
        assertEquals("pagou proventos em só 7 dos últimos 10 anos", RadarCalculo.filtroHistorico(RadarCalculo.historico(sete, hoje)))
    }

    @Test
    fun extraordinarioFicaDeFora() {
        val p = dezAnos + Provento(LocalDate.of(2025, 8, 1), 3.0, "DIVIDENDO", null)
        val h = RadarCalculo.historico(p, hoje)
        assertEquals(1, h.extraordinarios)
        assertEquals(1.0, h.porAno[1], 1e-12)
        assertEquals(1.0, h.medianaCincoAnos, 1e-12)
        assertEquals(0.0, h.maiorCorte, 1e-12)
    }

    @Test
    fun jcpEDividendoSomamNoAno() {
        val p = dezAnos + anuais((2017..2026).associateWith { 0.5 }).map { it.copy(dataCom = it.dataCom.plusMonths(3), tipo = "JRS CAP PROPRIO") }
        assertEquals(1.5, RadarCalculo.historico(p, hoje).medianaCincoAnos, 1e-12)
    }

    @Test
    fun precosJustos() {
        assertEquals(1.0 / 0.06, RadarCalculo.precoBazin(1.0), 1e-12)
        assertEquals(15.0, RadarCalculo.precoGraham(lpa = 1.0, vpa = 10.0, pvp = 1.0)!!, 1e-12)
        assertEquals(15.0, RadarCalculo.precoGraham(lpa = 1.0, vpa = 10.0, pvp = 3.0)!!, 1e-12)
        assertNull(RadarCalculo.precoGraham(lpa = 1.0, vpa = 10.0, pvp = 3.01))
        assertNull(RadarCalculo.precoGraham(lpa = -1.0, vpa = 10.0, pvp = 1.0))
    }

    @Test
    fun filtrosDaTabelaEDosDetalhes() {
        assertNull(RadarCalculo.filtroTabela(linha("AAAA3", liquidez = 10_000_000.0, roe = 12.0)))
        assertEquals("liquidez abaixo de R$ 10 milhões por dia", RadarCalculo.filtroTabela(linha("AAAA3", liquidez = 9_999_999.0)))
        assertEquals("ROE abaixo de 12%", RadarCalculo.filtroTabela(linha("AAAA3", liquidez = 2e7, roe = 11.9)))
        // EBITDA = 200: dívida 400 → 2,0 passa; 420 → 2,1 reprova
        assertNull(RadarCalculo.filtroDetalhes(detalhes(dividaLiquida = 400.0)))
        assertEquals("dívida líquida/EBITDA acima de 2", RadarCalculo.filtroDetalhes(detalhes(dividaLiquida = 420.0)))
        assertNull(RadarCalculo.filtroDetalhes(detalhes(dividaLiquida = -50.0)))
        // Bancos não têm dívida líquida/EBITDA: o filtro não se aplica
        assertNull(RadarCalculo.filtroDetalhes(detalhes(setor = "Intermediários Financeiros", subsetor = "Bancos", dividaLiquida = null)))
        assertEquals("dívida líquida/EBITDA acima de 2", RadarCalculo.filtroDetalhes(detalhes(dividaLiquida = null)))
        assertEquals("setor excluído (construção civil)", RadarCalculo.filtroDetalhes(detalhes(setor = "Construção Civil", subsetor = "Incorporações")))
    }

    @Test
    fun avaliacaoCompleta() {
        val futuro = Provento(LocalDate.of(2026, 12, 20), 0.25, "JRS CAP PROPRIO", LocalDate.of(2027, 1, 15))
        val a = RadarCalculo.avaliar(linha("AAAA3", cotacao = 10.0), detalhes(variacao = -5.0), dezAnos + futuro, hoje)
        assertNotNull(a)
        a!!
        assertEquals(10.0, a.dyRecorrente, 1e-9) // 1,00 ÷ 10,00
        assertEquals(66.6667, a.margemBazin, 1e-3) // 16,67 ÷ 10 − 1
        assertEquals(50.0, a.margemGraham!!, 1e-9) // 15 ÷ 10 − 1
        assertEquals(LocalDate.of(2026, 12, 20), a.proximaDataCom)
        assertEquals(0.25, a.proximoValor!!, 1e-12)
        // O provento futuro não entra no histórico
        assertEquals(1.0, a.historico.porAno[0], 1e-12)
    }

    @Test
    fun categorias() {
        val base = RadarCalculo.avaliar(linha("AAAA3", cotacao = 10.0), detalhes(), dezAnos, hoje)!!
        assertEquals(Categoria.DIVIDENDOS, RadarCalculo.categoria(base, 6.0))
        assertEquals(Categoria.DIVIDENDOS_RECUPERACAO, RadarCalculo.categoria(base.copy(variacao12m = -20.0), 6.0))
        assertNull(RadarCalculo.categoria(base, 10.01)) // DY 10% abaixo do piso, sem queda
        assertEquals(Categoria.RECUPERACAO, RadarCalculo.categoria(base.copy(variacao12m = -35.0), 12.0))
    }
}
