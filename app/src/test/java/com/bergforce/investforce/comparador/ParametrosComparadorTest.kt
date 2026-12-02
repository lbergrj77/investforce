package com.bergforce.investforce.comparador

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Link do site e arquivo do Comparador (usa kotlinx.serialization; roda no CI). */
class ParametrosComparadorTest {

    private val hashDoSite = "#s=%7B%22u%22%3A%22anos%22%2C%22f%22%3A%5B%2210.000%2C00%22%2C%221.000%2C00%22%2C%222%22%2C" +
        "%2213%2C75%22%2C%2213%2C65%22%2C%224%2C96%22%2C%222%2C05%22%5D%2C%22v%22%3A%5B%5B%22CDB%20100%25%20do%20CDI%22%2C" +
        "%22cdb%22%2C%22cdi%22%2C%22100%22%2C%22%22%2C0%5D%2C%5B%22LCA%20(banco)%2092%25%22%2C%22lci%22%2C%22cdi%22%2C%2292%22" +
        "%2C%22%22%2C2%5D%5D%7D"

    private val doisInvestimentos = ComparadorFormulario(
        investimentos = listOf(
            InvestimentoFormulario("CDB 100% do CDI", TipoInvestimento.CDB, Indexador.CDI, "100", "", 0),
            InvestimentoFormulario("LCA (banco) 92%", TipoInvestimento.LCI, Indexador.CDI, "92", "", 2),
        ),
    )

    @Test
    fun linkIgualAoDoSite() {
        // encodeURIComponent(JSON.stringify(...)) do site, gerado no navegador
        assertEquals(ParametrosComparador.URL_SITE + hashDoSite, ParametrosComparador.paraLink(doisInvestimentos))
    }

    @Test
    fun lerLinkDoSite() {
        val imp = ParametrosComparador.deLink(ParametrosComparador.URL_SITE + hashDoSite, ComparadorFormulario(prazo = "9"))!!
        assertTrue(imp.doLink)
        assertTrue(imp.avisos.isEmpty())
        assertEquals(doisInvestimentos, imp.formulario)
        assertNull(ParametrosComparador.deLink(ParametrosComparador.URL_SITE, ComparadorFormulario()))
        assertNull(ParametrosComparador.deLink(ParametrosComparador.URL_SITE + "#s=%7Bquebrado", ComparadorFormulario()))
    }

    @Test
    fun linkIdaEVoltaComTudo() {
        val f = ComparadorFormulario(
            inicialCentavos = null, mensalCentavos = 250_000L, prazo = "18", emAnos = false,
            indicadores = IndicadoresTexto("15", "14,9", "", "1,5"),
            investimentos = listOf(
                InvestimentoFormulario("Tesouro Selic", TipoInvestimento.TESOURO_SELIC, Indexador.SELIC, "0,05", "0,20", 3),
                InvestimentoFormulario("Poupança", TipoInvestimento.POUPANCA, Indexador.POUPANCA, "", "", 0),
            ),
        )
        assertEquals(f, ParametrosComparador.deLink(ParametrosComparador.paraLink(f), ComparadorFormulario())!!.formulario)
    }

    @Test
    fun regrasDeImportacao() {
        // Indexador que não serve vira o primeiro do tipo; cor repetida vira a primeira livre; tipo inválido é ignorado
        val hash = """{"v":[["A","tsel","cdi","1","",1],["B","cdb","cdi","100","",1],["C","xyz","cdi","1","",2]]}"""
        val link = ParametrosComparador.URL_SITE + "#s=" + java.net.URLEncoder.encode(hash, "UTF-8").replace("+", "%20")
        val imp = ParametrosComparador.deLink(link, ComparadorFormulario())!!
        val invs = imp.formulario.investimentos
        assertEquals(2, invs.size)
        assertEquals(Indexador.SELIC, invs[0].indexador)
        assertEquals(1, invs[0].cor)
        assertEquals(0, invs[1].cor)
        assertEquals(1, imp.avisos.size)
    }

    @Test
    fun arquivoIdaEVolta() {
        val f = doisInvestimentos.copy(prazo = "30", emAnos = false, taxaEquivalente = "85", mensalCentavos = null)
        val json = ParametrosComparador.gerarArquivo(f, "2026-12-01T14:30:00-03:00")
        val l = ParametrosComparador.lerArquivo(json) as LeituraComparador.Ok
        assertEquals(f, l.importacao.formulario)
        assertEquals(LeituraComparador.OutraFerramenta("simulador"), ParametrosComparador.lerArquivo("""{"app":"InvestForce","ferramenta":"simulador","parametros":{}}"""))
        assertTrue(ParametrosComparador.lerArquivo("xx") is LeituraComparador.Erro)
    }
}
