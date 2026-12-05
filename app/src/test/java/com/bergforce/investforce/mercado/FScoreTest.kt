package com.bergforce.investforce.mercado

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FScoreTest {

    private fun f(
        lucro: Double = 100.0,
        ebitAtivo: Double = 10.0,
        divida: Double = 0.5,
        lc: Double = 1.5,
        acoes: Double = 1_000.0,
        margem: Double = 30.0,
        giro: Double = 0.8,
        ano: Int = 2026,
    ) = Fundamentos("AAAA3", LocalDate.of(ano, 9, 30), lucro, ebitAtivo, divida, lc, acoes, margem, giro)

    @Test
    fun semHistoricoSoAvaliaDoisCriterios() {
        val r = FScore.calcular(f(), null)
        assertEquals(2, r.pontos)
        assertEquals(2, r.avaliados)
        assertFalse(r.completo)
    }

    @Test
    fun tudoMelhorandoDaOito() {
        val antes = f(ebitAtivo = 8.0, divida = 0.7, lc = 1.2, acoes = 1_000.0, margem = 28.0, giro = 0.7, ano = 2025)
        val r = FScore.calcular(f(), antes)
        assertEquals(8, r.pontos)
        assertTrue(r.completo)
    }

    @Test
    fun tudoPiorandoComPrejuizo() {
        val antes = f(ebitAtivo = 12.0, divida = 0.3, lc = 2.0, acoes = 900.0, margem = 35.0, giro = 1.0, ano = 2025)
        val r = FScore.calcular(f(lucro = -10.0, ebitAtivo = -1.0), antes)
        assertEquals(0, r.pontos)
        assertEquals(8, r.avaliados)
    }

    @Test
    fun leituraDosNovosCampos() {
        val d = LeitorFundamentus.lerDetalhes("ABCD3", LeitorFundamentusTest.DETALHES)!!
        assertEquals("ABCD3", with(FScore) { d.fundamentos() }!!.ticker)
    }
}
