package com.bergforce.investforce.simulador

import com.bergforce.investforce.util.ArquivoParametros
import com.bergforce.investforce.util.LeituraArquivo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Arquivo .investforce.json (usa kotlinx.serialization; roda no CI). */
class ArquivoParametrosTest {

    private val inicioPadrao = AnoMes(2030, 1)
    private val completo = ParametrosSimuladorTest.COMPLETO

    @Test
    fun arquivoIdaEVolta() {
        val t = ParametrosSimulador.paraTextos(completo, ModoGrafico.SALDO, tabelaAnual = true)
        val json = ArquivoParametros.gerarSimulador(t, "2026-12-01T14:30:00-03:00", "Aposentadoria")
        val lido = ArquivoParametros.ler(json) as LeituraArquivo.Simulador
        assertEquals(t, lido.textos)
        assertEquals("Aposentadoria", lido.nome)
        assertEquals(completo, ParametrosSimulador.deTextos(lido.textos, inicioPadrao).formulario)
    }

    @Test
    fun arquivosInvalidos() {
        assertTrue(ArquivoParametros.ler("isto não é json") is LeituraArquivo.Erro)
        assertTrue(ArquivoParametros.ler("""{"app":"Outro"}""") is LeituraArquivo.Erro)
        assertEquals(
            LeituraArquivo.OutraFerramenta("comparador"),
            ArquivoParametros.ler("""{"app":"InvestForce","formato":1,"ferramenta":"comparador","parametros":{}}"""),
        )
        val novo = ArquivoParametros.ler("""{"app":"InvestForce","formato":9,"ferramenta":"simulador","parametros":{"etapas":[{"taxa":"10","anos":20}]}}""")
        novo as LeituraArquivo.Simulador
        assertEquals(1, novo.avisos.size)
        assertEquals("20", novo.textos.etapas[0].anos)
    }
}
