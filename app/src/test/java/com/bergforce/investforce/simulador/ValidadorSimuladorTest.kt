package com.bergforce.investforce.simulador

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidadorSimuladorTest {

    private val inicio = AnoMes(2026, 1)

    @Test
    fun formularioPadraoDaOCasoS1() {
        val v = ValidadorSimulador.validar(SimuladorFormulario(inicio = inicio))
        assertTrue(v.erros.isEmpty())
        val r = SimuladorCalculo.simular(v.parametros!!)
        assertEquals(785_534.23, r.ultima.saldo, 0.01)
    }

    @Test
    fun aceitaVirgulaEPonto() {
        val f = SimuladorFormulario(inicio = inicio, etapas = listOf(EtapaFormulario(taxa = "10,5", inflacao = "4.5", anos = "2")))
        val p = ValidadorSimulador.validar(f).parametros!!
        assertEquals(10.5, p.etapas[0].taxa, 0.0)
        assertEquals(4.5, p.etapas[0].inflacao!!, 0.0)
    }

    @Test
    fun errosComoNoSite() {
        val f = SimuladorFormulario(
            inicio = inicio,
            idade = "130",
            etapas = listOf(EtapaFormulario(taxa = "", anos = "abc")),
        )
        val v = ValidadorSimulador.validar(f)
        assertNull(v.parametros)
        assertEquals(
            listOf("Informe a rentabilidade anual.", "A duração inválido(a).", "A idade atual inválido(a)."),
            v.erros,
        )
    }

    @Test
    fun limiteDe80Anos() {
        val f = SimuladorFormulario(inicio = inicio, etapas = listOf(EtapaFormulario(anos = "50"), EtapaFormulario(anos = "31")))
        assertEquals(listOf("O período total das etapas passa de 80 anos."), ValidadorSimulador.validar(f).erros)
    }

    @Test
    fun inflacaoHabilitaOpcoes() {
        assertFalse(SimuladorFormulario(inicio = inicio).temInflacao)
        assertFalse(SimuladorFormulario(inicio = inicio, etapas = listOf(EtapaFormulario(inflacao = "0"))).temInflacao)
        assertTrue(SimuladorFormulario(inicio = inicio, etapas = listOf(EtapaFormulario(inflacao = "4"))).temInflacao)
    }

    @Test
    fun idadeEMetas() {
        val f = SimuladorFormulario(inicio = inicio, idade = "35,9", metasSaldo = listOf(25_000_000L, null, 0L, null))
        val p = ValidadorSimulador.validar(f).parametros!!
        assertEquals(35, p.idade)
        assertEquals(listOf(250_000.0, null, null, null), ValidadorSimulador.metas(f, ModoGrafico.SALDO))
    }

    @Test
    fun avisoDeAvulso() {
        val p = ValidadorSimulador.validar(SimuladorFormulario(inicio = inicio, etapas = listOf(EtapaFormulario(anos = "1")))).parametros!!
        assertNull(ValidadorSimulador.avisoAvulsoForaDoPeriodo(p, AnoMes(2027, 1)))
        assertNotNull(ValidadorSimulador.avisoAvulsoForaDoPeriodo(p, AnoMes(2027, 2)))
        assertEquals(
            "Fora do período simulado (jan/2026 a jan/2027): não será considerado.",
            ValidadorSimulador.avisoAvulsoForaDoPeriodo(p, AnoMes(2025, 12)),
        )
    }
}

class EtapasTest {
    private val f = SimuladorFormulario(
        inicio = AnoMes(2026, 1),
        etapas = listOf(EtapaFormulario(taxa = "12", inflacao = "4", mesAnual = 6, anos = "10")),
    )

    @Test
    fun adicionarHerdaTaxaEInflacao() {
        val g = f.inserirEtapa(atual = 0, posicao = 1, clonar = false)
        assertEquals(2, g.etapas.size)
        val nova = g.etapas[1]
        assertEquals("12", nova.taxa)
        assertEquals("4", nova.inflacao)
        assertEquals(6, nova.mesAnual)
        assertEquals("5", nova.anos)
        assertNull(nova.mensalCentavos)
        assertNull(nova.inicialCentavos)
    }

    @Test
    fun clonarCopiaTudoNaPosicaoEscolhida() {
        val g = f.inserirEtapa(0, 1, clonar = false).inserirEtapa(atual = 0, posicao = 0, clonar = true)
        assertEquals(3, g.etapas.size)
        assertEquals(g.etapas[0], g.etapas[1])
        assertEquals("5", g.etapas[2].anos)
    }

    @Test
    fun limitesDeEtapas() {
        var g = f
        repeat(10) { g = g.inserirEtapa(0, g.etapas.size, clonar = true) }
        assertEquals(SimuladorFormulario.MAX_ETAPAS, g.etapas.size)
        assertEquals(1, f.removerEtapa(0).etapas.size)
        assertEquals(1, f.inserirEtapa(0, 1, false).removerEtapa(0).etapas.size)
    }

    @Test
    fun resumos() {
        val p = ValidadorSimulador.validar(
            f.copy(idade = "35").inserirEtapa(0, 1, false).let { it.copy(etapas = it.etapas.mapIndexed { i, e -> if (i == 1) e.copy(anos = "20") else e }) },
        ).parametros!!
        assertEquals("Do ano 10 ao ano 30 da simulação · dos 45 aos 65 anos de idade", ResumoEtapas.daEtapa(p, 1))
        assertEquals("Período total: 30 anos em 2 etapas · você terá 65 anos no fim", ResumoEtapas.total(p))
    }
}
