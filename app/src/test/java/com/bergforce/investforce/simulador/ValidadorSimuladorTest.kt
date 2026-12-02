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
