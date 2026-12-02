package com.bergforce.investforce.simulador

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParametrosSimuladorTest {

    private val inicioPadrao = AnoMes(2030, 1)

    private val completo = COMPLETO

    companion object {
    /** Um formulário com tudo preenchido: 2 etapas, avulsos, metas e opções. */
    val COMPLETO = SimuladorFormulario(
        etapas = listOf(
            EtapaFormulario(1_000_000L, 100_000L, 500_000L, 6, "10,5", "4", "10"),
            EtapaFormulario(2_000_000L, null, null, 12, "8", "", "5"),
        ),
        avulsos = listOf(AvulsoFormulario(AnoMes(2030, 5), 5_000_000L), AvulsoFormulario(AnoMes(2032, 12), 1_000_000L)),
        idade = "35",
        inicio = AnoMes(2026, 3),
        momento = MomentoAporte.INICIO,
        descontarInflacao = true,
        reajustar = true,
        metasSaldo = listOf(25_000_000L, null, 100_000_000L, null),
        metasRenda = listOf(300_000L, null, null, null),
    )
    }

    @Test
    fun linkIgualAoDoSite() {
        val t = ParametrosSimulador.paraTextos(completo, ModoGrafico.RENDA, tabelaAnual = false)
        val link = ParametrosSimulador.paraLink(t)
        // Mesma ordem e codificação do toQuery() + URLSearchParams do site
        assertEquals(
            ParametrosSimulador.URL_SITE + "?inicio=2026-03&idade=35" +
                "&e1i=10.000%2C00&e1m=1.000%2C00&e1y=5.000%2C00&e1n=6&e1t=10%2C5&e1f=4&e1a=10" +
                "&e2i=20.000%2C00&e2n=12&e2t=8&e2a=5" +
                "&aporte=inicio&real=1&reajuste=1" +
                "&meta1=250.000%2C00&meta3=1.000.000%2C00&renda1=3.000%2C00" +
                "&av=2030-05_50.000%2C00%3B2032-12_10.000%2C00&grafico=renda&tabela=mensal",
            link,
        )
    }

    @Test
    fun linkIdaEVolta() {
        val t = ParametrosSimulador.paraTextos(completo, ModoGrafico.RENDA, tabelaAnual = false)
        val volta = ParametrosSimulador.deLink(ParametrosSimulador.paraLink(t))!!
        val imp = ParametrosSimulador.deTextos(volta, inicioPadrao)
        assertEquals(completo, imp.formulario)
        assertEquals(ModoGrafico.RENDA, imp.modoGrafico)
        assertEquals(false, imp.tabelaAnual)
        assertTrue(imp.avisos.isEmpty())
    }

    @Test
    fun linkAntigoDoSite() {
        val t = ParametrosSimulador.deLink(ParametrosSimulador.URL_SITE + "?inicial=5.000%2C00&taxa=12&anos=3&inflacao=4")!!
        assertEquals(1, t.etapas.size)
        assertEquals(TextosEtapa("5.000,00", "1.000,00", "", "12", "12", "4", "3"), t.etapas[0])
        assertNull(ParametrosSimulador.deLink(ParametrosSimulador.URL_SITE))
        assertTrue(ParametrosSimulador.ehLinkDoSimulador("https://bergforce.com/files/pt/falando-sobre-investimentos/simulador-de-investimentos.html?x=1"))
    }

    @Test
    fun camposInvalidosViramAvisos() {
        val t = TextosSimulador(
            inicio = "março",
            etapas = listOf(TextosEtapa(inicial = "abc", mesAnual = "99", taxa = "10", anos = "20")),
            avulsos = listOf("2030-13" to "1.000,00"),
        )
        val imp = ParametrosSimulador.deTextos(t, inicioPadrao)
        assertEquals(inicioPadrao, imp.formulario.inicio)
        assertNull(imp.formulario.etapas[0].inicialCentavos)
        assertEquals(12, imp.formulario.etapas[0].mesAnual.coerceAtMost(12))
        assertTrue(imp.formulario.avulsos.isEmpty())
        assertEquals(3, imp.avisos.size)
    }
}
