package com.bergforce.investforce.radar

import com.bergforce.investforce.acoesbaratas.AcoesBaratasCalculoTest.Companion.detalhes
import com.bergforce.investforce.acoesbaratas.AcoesBaratasCalculoTest.Companion.linha
import com.bergforce.investforce.mercado.Provento
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import com.bergforce.investforce.mercado.Setores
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
        assertEquals("cortou 40% em relação aos anos anteriores", RadarCalculo.filtroHistorico(h))
        // Corte de exatamente 30% ainda passa
        val p2 = anuais((2017..2023).associateWith { 1.0 } + mapOf(2024 to 0.7, 2025 to 0.7, 2026 to 0.7))
        assertNull(RadarCalculo.filtroHistorico(RadarCalculo.historico(p2, hoje)))
    }

    @Test
    fun precisaDe8Em10Anos() {
        val oito = anuais((2019..2026).associateWith { 1.0 })
        assertNull(RadarCalculo.filtroHistorico(RadarCalculo.historico(oito, hoje)))
        // 5 anos seguidos bastam (histórico curto); 7 com uma falha recente, não
        assertNull(RadarCalculo.filtroHistorico(RadarCalculo.historico(anuais((2022..2026).associateWith { 1.0 }), hoje)))
        val sete = anuais(((2018..2022) + (2025..2026)).associateWith { 1.0 })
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
        val h = RadarCalculo.historico(p, hoje)
        assertEquals(1.5, h.medianaCincoAnos, 1e-12)
        assertEquals(1.5, h.recorrenteBruto, 1e-12)
        // 1,00 de dividendo + 0,50 de JCP com 17,5% de IR
        assertEquals(1.4125, h.recorrenteLiquido, 1e-12)
        assertEquals(33.3333, h.percentualJcp, 1e-3)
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
        assertEquals(0.20625, a.proximoValor!!, 1e-12) // JCP líquido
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

    // ---------------------------------------------------------------- critérios novos

    @Test
    fun filtrosNovos() {
        // Receita em queda desconta pontos, mas não elimina
        assertNull(RadarCalculo.filtroTabela(linha("AAAA3", liquidez = 2e7, crescimentoReceita = -1.0)))
        assertNull(RadarCalculo.filtroTabela(linha("AAAA3", liquidez = 2e7, crescimentoReceita = 3.0)))
        assertEquals("lucro não positivo no trimestre ou em 12 meses", RadarCalculo.filtroDetalhes(detalhes(lucro3m = -1.0)))
        assertEquals("liquidez corrente até 1", RadarCalculo.filtroDetalhes(detalhes(), linha("AAAA3", liquidezCorrente = 0.9)))
        assertNull(RadarCalculo.filtroDetalhes(detalhes(), linha("AAAA3", liquidezCorrente = 1.2)))
        // Bancos não têm liquidez corrente: o filtro não se aplica
        assertNull(
            RadarCalculo.filtroDetalhes(
                detalhes(setor = "Intermediários Financeiros", subsetor = "Bancos", dividaLiquida = null),
                linha("BBAS3", liquidezCorrente = 0.0),
            )
        )
    }

    @Test
    fun crescimentoConstanciaEPayout() {
        // anos 1–2 = 1,331; anos 4–5 = 1,0 → (1,331)^(1/3) − 1 = 10% ao ano
        val porAno = listOf(1.331, 1.331, 1.2, 1.0, 1.0)
        assertEquals(10.0, RadarCalculo.crescimentoDividendo(porAno)!!, 1e-9)
        assertNull(RadarCalculo.crescimentoDividendo(listOf(1.0, 1.0, 1.0, 0.0, 0.0)))
        assertEquals(0.0, RadarCalculo.variacaoDividendo(listOf(2.0, 2.0, 2.0, 2.0, 2.0)), 1e-12)
        // média 2, desvio-padrão √0,8 ≈ 0,894 → 0,447
        assertEquals(0.4472, RadarCalculo.variacaoDividendo(listOf(1.0, 3.0, 1.0, 3.0, 2.0)), 1e-3)
        assertEquals(50.0, RadarCalculo.payout(1.0, 2.0)!!, 1e-12)
        assertNull(RadarCalculo.payout(1.0, -0.5))
    }

    @Test
    fun notaPorFaixasFixas() {
        assertEquals(0.0, RadarCalculo.notaDy(3.0), 1e-9)
        assertEquals(50.0, RadarCalculo.notaDy(6.5), 1e-9)
        assertEquals(100.0, RadarCalculo.notaDy(14.0), 1e-9)
        assertEquals(100.0, RadarCalculo.notaConstancia(0.0), 1e-9)
        assertEquals(0.0, RadarCalculo.notaConstancia(Double.POSITIVE_INFINITY), 1e-9)
        assertEquals(0.0, RadarCalculo.notaCrescimento(null), 1e-9)
        // Payout: cheio de 30% a 70%, cai dos dois lados
        assertEquals(50.0, RadarCalculo.notaPayout(15.0), 1e-9)
        assertEquals(100.0, RadarCalculo.notaPayout(30.0), 1e-9)
        assertEquals(100.0, RadarCalculo.notaPayout(70.0), 1e-9)
        assertEquals(50.0, RadarCalculo.notaPayout(90.0), 1e-9)
        assertEquals(0.0, RadarCalculo.notaPayout(130.0), 1e-9)
        assertEquals(0.0, RadarCalculo.notaPayout(null), 1e-9)
    }

    @Test
    fun notaDoRadar() {
        val base = RadarCalculo.avaliar(linha("AAAA3", cotacao = 10.0), detalhes(), dezAnos, hoje)!!
        val a = base.copy(ticker = "AAAA3", dyRecorrente = 12.0, variacaoDividendo = 0.0, crescimentoDividendo = 10.0, payout = 40.0, roe = 30.0, caixaLiquido = true)
        val b = base.copy(ticker = "BBBB3", dyRecorrente = 6.5, variacaoDividendo = 0.275, crescimentoDividendo = 2.5, payout = 90.0, roe = 17.5, dividaEbitda = 1.0, caixaLiquido = false)
        val p = RadarCalculo.pontuar(listOf(b, a))
        assertEquals(listOf("AAAA3", "BBBB3"), p.map { it.avaliada.ticker })
        assertEquals(100.0, p[0].notas.final, 1e-9)
        assertEquals(50.0, p[1].notas.final, 1e-9)
        // A nota não depende de quem mais está na lista
        assertEquals(50.0, RadarCalculo.pontuar(listOf(b)).single().notas.final, 1e-9)
        // Mesma dívida, teto maior em serviço público: 1 ÷ 3,5
        assertEquals(71.4286, RadarCalculo.notaDivida(b.copy(servicoPublico = true)), 1e-3)
        assertEquals(50.0, RadarCalculo.notaDivida(b.copy(dividaEbitda = null)), 1e-9)
        assertEquals(
            1.0,
            RadarCalculo.PESO_DY + RadarCalculo.PESO_CONSTANCIA + RadarCalculo.PESO_CRESCIMENTO +
                RadarCalculo.PESO_PAYOUT + RadarCalculo.PESO_ROE + RadarCalculo.PESO_DIVIDA,
            1e-12,
        )
    }

    @Test
    fun alertasDescontamPontos() {
        val base = RadarCalculo.avaliar(linha("AAAA3", cotacao = 10.0), detalhes(lpa = 2.0), dezAnos, hoje)!!
        fun nota(a: AvaliadaRadar) = RadarCalculo.pontuar(listOf(a)).single().notas.final
        assertEquals(nota(base) - 15.0, nota(base.copy(variacao12m = -30.0, lucroCaindo = true)), 1e-9)
        assertEquals(5.0, base.copy(payout = 95.0).desconto, 1e-9)
        // Falta de conferência na B3 avisa, mas não desconta
        val semB3 = base.copy(eventosConferidos = false)
        assertTrue(semB3.alertas.single().startsWith("Desdobramentos não conferidos"))
        assertEquals(nota(base), nota(semB3), 1e-9)
    }

    @Test
    fun pagadorAnualNaoDependeDoDiaDaConsulta() {
        val dias = mapOf(2017 to 27, 2018 to 26, 2019 to 27, 2020 to 28, 2021 to 27, 2022 to 28, 2023 to 27, 2024 to 30, 2025 to 26, 2026 to 28)
        val p = dias.map { (ano, dia) -> Provento(LocalDate.of(ano, 12, dia), 1.0, "DIVIDENDO", null) }
        var dia = LocalDate.of(2026, 12, 28)
        while (dia.isBefore(LocalDate.of(2027, 6, 30))) {
            val h = RadarCalculo.historico(p, dia)
            assertEquals("em $dia", 0.0, h.maiorCorte, 1e-12)
            assertEquals("em $dia", 1.0, h.recorrenteBruto, 1e-12)
            dia = dia.plusDays(1)
        }
    }

    @Test
    fun anoGenerosoNaoEhCorteEQuedaLentaEh() {
        val generoso = anuais((2017..2026).associateWith { if (it == 2024) 1.6 else 1.0 })
        assertNull(RadarCalculo.filtroHistorico(RadarCalculo.historico(generoso, hoje)))
        // −25% por ano: nenhum corte isolado passa de 30%, mas o último ano está 43% abaixo dos 3 anteriores
        val lenta = anuais((2017..2022).associateWith { 1.0 } + mapOf(2023 to 0.75, 2024 to 0.56, 2025 to 0.42, 2026 to 0.32))
        assertNotNull(RadarCalculo.filtroHistorico(RadarCalculo.historico(lenta, hoje)))
    }

    @Test
    fun recorrenteUsaOPresenteQuandoEhMenor() {
        val p = anuais((2017..2024).associateWith { 1.0 } + mapOf(2025 to 0.8, 2026 to 0.8))
        val h = RadarCalculo.historico(p, hoje)
        assertEquals(1.0, h.medianaCincoAnos, 1e-12)
        assertEquals(0.8, h.recorrenteBruto, 1e-12)
        // Na alta, fica a mediana: um salto recente não conta como recorrente
        val alta = anuais((2017..2024).associateWith { 1.0 } + mapOf(2025 to 1.5, 2026 to 1.5))
        assertEquals(1.0, RadarCalculo.historico(alta, hoje).recorrenteBruto, 1e-12)
    }

    @Test
    fun servicoPublicoAceitaMaisDivida() {
        fun energia(divida: Double) = detalhes(setor = "Energia Elétrica", subsetor = "Energia Elétrica", dividaLiquida = divida)
        // EBITDA = 200
        assertNull(RadarCalculo.filtroDetalhes(energia(700.0), linha("AAAA3", liquidezCorrente = 0.8)))
        assertEquals("dívida líquida/EBITDA acima de 3,5", RadarCalculo.filtroDetalhes(energia(720.0)))
        assertEquals("liquidez corrente até 0,7", RadarCalculo.filtroDetalhes(energia(100.0), linha("AAAA3", liquidezCorrente = 0.7)))
        assertFalse(Setores.ehServicoPublico("Intermediários Financeiros", "Bancos"))
    }

    @Test
    fun alertasDoRadar() {
        // LPA 2,00 e dividendo 1,00: payout de 50%
        val base = RadarCalculo.avaliar(linha("AAAA3", cotacao = 10.0), detalhes(lpa = 2.0), dezAnos, hoje)!!
        assertEquals(50.0, base.payout!!, 1e-9)
        assertTrue(base.alertas.isEmpty())
        assertTrue(base.copy(payout = 95.0).alertas.single().startsWith("Payout alto"))
        assertTrue(base.copy(variacao12m = -30.0, lucroCaindo = true).alertas.single().startsWith("Possível armadilha"))
        // Caiu, mas o lucro não está caindo: sem alerta de armadilha
        assertTrue(base.copy(variacao12m = -30.0, lucroCaindo = false).alertas.isEmpty())
        // Lucro do trimestre 5 × 4 = 20 < 40 em 12 meses
        val caindo = RadarCalculo.avaliar(linha("AAAA3", cotacao = 10.0), detalhes(lucro3m = 5.0, lucro12m = 40.0, lpa = 2.0), dezAnos, hoje)!!
        assertTrue(caindo.lucroCaindo)
    }

    @Test
    fun roeZeradoDosBancosECrescimento() {
        // BBDC4 na tabela: ROE 0,00%, P/L 6,26 e P/VP 0,85
        val banco = linha("BBDC4", pl = 6.26, liquidez = 2e7, roe = 0.0).copy(pvp = 0.85)
        assertEquals(13.58, banco.roeEfetivo!!, 0.01)
        assertNull(RadarCalculo.filtroTabela(banco))
        val base = RadarCalculo.avaliar(linha("AAAA3", cotacao = 10.0), detalhes(lpa = 2.0), dezAnos, hoje)!!
        assertEquals(5.0, base.copy(crescimentoReceita = -1.75).desconto, 1e-9)
        assertEquals(10.0, base.copy(crescimentoReceita = -16.0).desconto, 1e-9)
        assertEquals(0.0, base.copy(crescimentoReceita = null).desconto, 1e-9)
    }

    @Test
    fun corteAntigoNaoElimina() {
        // Cortou em 2023 e vem subindo desde então
        val p = anuais(mapOf(2017 to 1.0, 2018 to 1.0, 2019 to 1.0, 2020 to 2.8, 2021 to 2.8, 2022 to 2.2, 2023 to 1.7, 2024 to 1.6, 2025 to 1.9, 2026 to 2.2))
        assertNull(RadarCalculo.filtroHistorico(RadarCalculo.historico(p, hoje)))
    }

    @Test
    fun dividendoEmAlta() {
        val p = anuais((2017..2023).associateWith { 0.4 } + (2024..2026).associateWith { 0.8 }).map { it }
        val h = RadarCalculo.historico(p, hoje)
        assertEquals(0.8, h.atualLiquido, 1e-12)
        val base = RadarCalculo.avaliar(linha("AAAA3", cotacao = 10.0), detalhes(), dezAnos, hoje)!!
        assertEquals(Categoria.EM_ALTA, RadarCalculo.categoria(base.copy(dyRecorrente = 4.0, dyAtual = 8.0), 6.0))
        assertNull(RadarCalculo.categoria(base.copy(dyRecorrente = 4.0, dyAtual = 5.0), 6.0))
    }

    @Test
    fun setoresPerenes() {
        assertTrue(Setores.ehPerene("Energia Elétrica", "Energia Elétrica"))
        assertTrue(Setores.ehPerene("Utilidade Pública", "Água e Saneamento"))
        assertTrue(Setores.ehPerene("Intermediários Financeiros", "Bancos"))
        assertTrue(Setores.ehPerene("Telecomunicações", "Telefonia Fixa"))
        assertFalse(Setores.ehPerene("Mineração", "Minerais Metálicos"))
    }
}
