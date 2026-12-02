package com.bergforce.investforce.simulador

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Casos de docs/SIMULADOR.md e casos extras. Os valores esperados foram gerados
 * rodando a função simulate() do HTML de referência (tolerância de R$ 0,01).
 */
class SimuladorCalculoTest {

    private val tol = 0.01
    private val inicio = AnoMes(2026, 1)
    private val padrao = Etapa(inicial = 10_000.0, mensal = 1_000.0, taxa = 10.0, anos = 20)

    private fun simular(p: ParametrosSimulacao) = SimuladorCalculo.simular(p)

    @Test
    fun s1Padrao() {
        val r = simular(ParametrosSimulacao(etapas = listOf(padrao), inicio = inicio))
        assertEquals(241, r.linhas.size)
        assertEquals(785_534.23, r.ultima.saldo, tol)
        assertEquals(250_000.00, r.ultima.investido, tol)
        assertEquals(23_540.54, r.linhas[12].saldo, tol)
        val k = SimuladorCalculo.kpis(r)
        assertEquals(6_263.96, k.rendimentoMensal, tol)
        assertEquals(785_534.23 - 250_000.0, k.jurosGanhos, tol)
        assertNull(k.ganhoRealAnual)
        assertEquals(AnoMes(2046, 1), r.ultima.data)
        assertEquals(listOf(0), r.iniciosEtapas)
    }

    @Test
    fun s2AporteNoInicioDoMes() {
        val r = simular(ParametrosSimulacao(etapas = listOf(padrao), inicio = inicio, momento = MomentoAporte.INICIO))
        assertEquals(791_261.73, r.ultima.saldo, tol)
        assertEquals(250_000.00, r.ultima.investido, tol)
        assertEquals(23_640.54, r.linhas[12].saldo, tol)
        assertEquals(6_309.63, SimuladorCalculo.kpis(r).rendimentoMensal, tol)
    }

    @Test
    fun s3InflacaoEReajuste() {
        val etapa = padrao.copy(inflacao = 4.0)
        val nominal = simular(ParametrosSimulacao(etapas = listOf(etapa), inicio = inicio, reajustar = true))
        assertEquals(1_015_418.32, nominal.ultima.saldo, tol)
        assertEquals(367_336.94, nominal.ultima.investido, tol)
        assertEquals(23_540.54, nominal.linhas[12].saldo, tol)
        assertEquals(1_040.0, nominal.linhas[13].mensal, tol)
        assertEquals(8_097.09, SimuladorCalculo.kpis(nominal).rendimentoMensal, tol)

        val real = simular(ParametrosSimulacao(etapas = listOf(etapa), inicio = inicio, reajustar = true, descontarInflacao = true))
        val k = SimuladorCalculo.kpis(real)
        assertEquals(463_423.67, k.saldoFinal, tol)
        assertEquals(3_695.41, k.rendimentoMensal, tol)
        assertEquals((1.10 / 1.04 - 1) * 100, k.ganhoRealAnual!!, 1e-9)
    }

    @Test
    fun s4EtapasAnualEAvulso() {
        val p = ParametrosSimulacao(
            etapas = listOf(
                Etapa(inicial = 10_000.0, mensal = 1_000.0, anual = 5_000.0, mesAnual = 12, taxa = 10.0, anos = 10),
                Etapa(inicial = 20_000.0, mensal = 2_000.0, taxa = 8.0, anos = 5),
            ),
            avulsos = listOf(AporteAvulso(AnoMes(2030, 6), 50_000.0)),
            inicio = inicio,
        )
        val r = simular(p)
        assertEquals(181, r.linhas.size)
        assertEquals(750_155.12, r.ultima.saldo, tol)
        assertEquals(370_000.00, r.ultima.investido, tol)
        assertEquals(28_580.41, r.linhas[12].saldo, tol)
        assertEquals(4_826.52, SimuladorCalculo.kpis(r).rendimentoMensal, tol)
        assertEquals(listOf(0, 120), r.iniciosEtapas)
        assertEquals(50_000.0, r.linhas[53].avulso, tol)
        // Metas: saldo de 300 mil no mês 99; rendimento de 2 mil no mês 86
        val metasSaldo = SimuladorCalculo.metasAtingidas(r, listOf(300_000.0, null, 10_000_000.0), ModoGrafico.SALDO)
        assertEquals(2, metasSaldo.size)
        assertEquals(0, metasSaldo[0].indice)
        assertEquals(99, metasSaldo[0].linha!!.m)
        assertEquals(2, metasSaldo[1].indice)
        assertNull(metasSaldo[1].linha)
        assertEquals(86, SimuladorCalculo.metasAtingidas(r, listOf(2_000.0), ModoGrafico.RENDA)[0].linha!!.m)
    }

    @Test
    fun s5TudoJunto() {
        // Duas etapas com inflação diferente, taxa negativa, reajuste, valores de hoje,
        // aporte no início do mês, início em agosto e avulsos (um no mês 0 e dois no mesmo mês).
        val p = ParametrosSimulacao(
            etapas = listOf(
                Etapa(inicial = 5_000.0, mensal = 300.0, anual = 1_000.0, mesAnual = 6, taxa = 12.0, inflacao = 5.0, anos = 3),
                Etapa(inicial = 0.0, mensal = 800.0, taxa = -2.0, inflacao = 3.0, anos = 2),
            ),
            avulsos = listOf(
                AporteAvulso(AnoMes(2027, 8), 2_000.0),
                AporteAvulso(AnoMes(2028, 1), 700.0),
                AporteAvulso(AnoMes(2028, 1), 300.0),
            ),
            inicio = AnoMes(2027, 8),
            momento = MomentoAporte.INICIO,
            reajustar = true,
            descontarInflacao = true,
        )
        val r = simular(p)
        assertEquals(61, r.linhas.size)
        assertEquals(46_316.15, r.ultima.saldo, tol)
        assertEquals(41_989.50, r.ultima.investido, tol)
        assertEquals(1.2281243625, r.ultima.deflator, 1e-9)
        assertEquals(13_777.17, r.linhas[12].saldo, tol)
        assertEquals(14_225.88, r.linhas[13].saldo, tol)
        assertEquals(315.0, r.linhas[13].aporte, tol)
        assertEquals(2_000.0, r.linhas[0].avulso, tol)
        assertEquals(1_000.0, r.linhas[5].avulso, tol)
        assertEquals(AnoMes(2032, 8), r.ultima.data)
        val k = SimuladorCalculo.kpis(r)
        assertEquals(37_712.91, k.saldoFinal, tol)
        assertEquals(-63.44, k.rendimentoMensal, tol)

        val anual = SimuladorCalculo.tabelaAnual(r)
        assertEquals(6, anual.size)
        assertEquals(5_600.0, anual[1].aporte, tol)
        assertEquals(5_446.48, anual[1].aporteReal, tol)
    }

    @Test
    fun textosAuxiliares() {
        assertEquals("no início", SimuladorCalculo.duracao(0))
        assertEquals("1 mês", SimuladorCalculo.duracao(1))
        assertEquals("1 ano", SimuladorCalculo.duracao(12))
        assertEquals("12 anos e 2 meses", SimuladorCalculo.duracao(146))
        assertEquals("0m", SimuladorCalculo.duracaoCurta(0))
        assertEquals("12a 3m", SimuladorCalculo.duracaoCurta(147))
        assertEquals("5a", SimuladorCalculo.duracaoCurta(60))
        assertEquals("mar/2038", AnoMes(2026, 1).mais(146).rotulo())
        assertEquals(AnoMes(2025, 12), AnoMes(2026, 1).mais(-1))
        assertEquals(AnoMes(2030, 6), AnoMes.deIso("2030-06"))
        assertNull(AnoMes.deIso("2030-13"))
        assertEquals(12, SimuladorCalculo.passoEixoX(120))
        assertEquals(24, SimuladorCalculo.passoEixoX(240))
        assertEquals(60, SimuladorCalculo.passoEixoX(480))
        assertEquals(120, SimuladorCalculo.passoEixoX(960))
        assertEquals(156, SimuladorCalculo.mesDestacado(146, anual = true))
        assertEquals(146, SimuladorCalculo.mesDestacado(146, anual = false))
    }
}
