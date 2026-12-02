package com.bergforce.investforce.comparador

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Valores esperados gerados rodando simular() do HTML de referência com as mesmas entradas
 * (casos de docs/COMPARADOR.md e o exemplo inicial do app).
 */
class ComparadorCalculoTest {

    private val tol = 0.01
    private val taxa = 1e-8
    private val base = ParametrosComparacao(10_000.0, 1_000.0, 60, 0.1375, 0.1365, 0.0496, 0.0205)

    private fun inv(tipo: TipoInvestimento, idx: Indexador, taxa: String, custo: String = "") =
        InvestimentoFormulario("x", tipo, idx, taxa, custo, 0)

    private fun confere(
        r: ResultadoInvestimento, aa: Double, saldo: Double, custos: Double, ir: Double, liq: Double, tirA: Double, pctCdi: Double,
    ) {
        assertEquals(aa, r.taxaBrutaAnual, taxa)
        assertEquals(saldo, r.saldoBruto, tol)
        assertEquals(custos, r.custos, tol)
        assertEquals(ir, r.ir, tol)
        assertEquals(liq, r.liquido, tol)
        assertEquals(tirA, r.taxaLiquidaAnual, 1e-7)
        assertEquals(pctCdi, r.percentualDoCdi!!, 1e-5)
    }

    @Test
    fun casosDaSpec() {
        confere(ComparadorCalculo.simular(inv(TipoInvestimento.CDB, Indexador.CDI, "100"), base),
            0.13650000000000695, 102547.4103902156, 0.0, 4984.647960695551, 97562.76242952005, 0.11851874415087615, 86.82691879185066)
        confere(ComparadorCalculo.simular(inv(TipoInvestimento.LCI, Indexador.CDI, "90"), base),
            0.12205401883001676, 98524.58515055302, 0.0, 0.0, 98524.58515055302, 0.12205401883001299, 89.41686361173112)
        confere(ComparadorCalculo.simular(inv(TipoInvestimento.TESOURO_SELIC, Indexador.SELIC, "0,05", "0,20"), base),
            0.13806874999999996, 102348.20173781322, 645.1430072751973, 4954.233307207296, 97393.96843060592, 0.11789497072377642, 86.36994192218052)
        confere(ComparadorCalculo.simular(inv(TipoInvestimento.TESOURO_IPCA, Indexador.IPCA, "7,50", "0,20"), base),
            0.12832, 99627.33087351153, 623.7691968926229, 4538.725480701105, 95088.60539281042, 0.10927287000996477, 80.0533846226848)
        confere(ComparadorCalculo.simular(inv(TipoInvestimento.POUPANCA, Indexador.POUPANCA, ""), base),
            0.08333292155348149, 88457.63887074188, 0.0, 0.0, 88457.63887074188, 0.08333292155348149, 61.049759379839905)
        confere(ComparadorCalculo.simular(inv(TipoInvestimento.DEBENTURE, Indexador.CDI_MAIS, "1,5", "0,5"), base),
            0.15354749999999995, 105802.4891272382, 1688.3417468982516, 5481.499170350855, 100320.98995688734, 0.1285715255746127, 94.19159382755508)
        val cdb = ComparadorCalculo.simular(inv(TipoInvestimento.CDB, Indexador.CDI, "100"), base)
        assertEquals(23708.775477182262, cdb.liquidoPorMes[12], tol)
        assertEquals(0.06566191325350235, cdb.ganhoReal, 1e-7)
        assertEquals(61, cdb.liquidoPorMes.size)
        assertEquals(70_000.0, cdb.investido, tol)
    }

    @Test
    fun exemploDoAppEmDoisAnos() {
        val p = base.copy(meses = 24)
        val r = ComparadorCalculo.comparar(ComparadorFormulario.EXEMPLO, p)
        // Ordem pelo valor líquido (valores do simular() do site com as mesmas entradas)
        assertEquals(
            listOf("CDB Prefixado 15%", "LCA Prefixado 12%", "CDB 100% do CDI", "LCA IPCA+ 5,6%", "LCA 80% do CDI", "CDB IPCA+ 7%"),
            r.map { it.investimento.nome },
        )
        assertEquals(39628.111647871934, r[0].liquido, tol)
        assertEquals(1125.8928005897967, r[0].ir, tol)
        assertEquals(39354.57556570878, r[1].liquido, tol)
        assertEquals(39100.52937831009, r[2].liquido, tol)
        assertEquals(38818.950509631875, r[3].liquido, tol)
        assertEquals(38792.01068670084, r[4].liquido, tol)
        assertEquals(38579.88962099051, r[5].liquido, tol)
    }

    @Test
    fun casoExtraEPoupancaComSelicBaixa() {
        val e = ComparadorCalculo.simular(inv(TipoInvestimento.CDB, Indexador.CDI, "110"), base.copy(mensal = 0.0, meses = 6))
        assertEquals(10729.07833742595, e.saldoBruto, tol)
        assertEquals(145.81566748519, e.ir, tol)
        assertEquals(10583.26266994076, e.liquido, tol)
        val p = ComparadorCalculo.simular(inv(TipoInvestimento.POUPANCA, Indexador.POUPANCA, ""), base.copy(selic = 0.07, meses = 12))
        assertEquals(0.07041814936985324, p.taxaBrutaAnual, taxa)
        assertEquals(23086.723051747624, p.liquido, tol)
    }

    @Test
    fun aliquotas() {
        assertEquals(0.225, ComparadorCalculo.aliquota(5), 0.0)
        assertEquals(0.225, ComparadorCalculo.aliquota(0), 0.0)
        assertEquals(0.20, ComparadorCalculo.aliquota(6), 0.0)   // 182,6 dias
        assertEquals(0.20, ComparadorCalculo.aliquota(11), 0.0)
        assertEquals(0.175, ComparadorCalculo.aliquota(12), 0.0) // 365,25 dias
        assertEquals(0.175, ComparadorCalculo.aliquota(23), 0.0)
        assertEquals(0.15, ComparadorCalculo.aliquota(24), 0.0)
        assertEquals(100.0, ComparadorCalculo.taxaEquivalente(85.0, 0.15), 1e-9)
    }

    @Test
    fun trocaDeTipoEIndexador() {
        val cdb = InvestimentoFormulario("CDB 100% do CDI", TipoInvestimento.CDB, Indexador.CDI, "100", "", 0)
        val tesouro = cdb.comTipo(TipoInvestimento.TESOURO_SELIC)
        assertEquals(Indexador.SELIC, tesouro.indexador)
        assertEquals("0,00", tesouro.taxa)
        assertEquals("0,20", tesouro.custo)
        assertEquals("Tesouro Selic", tesouro.nome)
        val lci = cdb.copy(nome = "Meu CDB do banco X").comTipo(TipoInvestimento.LCI)
        assertEquals("Meu CDB do banco X", lci.nome)
        assertEquals(Indexador.CDI, lci.indexador)
        assertEquals("100", lci.taxa)
        assertEquals("13,00", cdb.comIndexador(Indexador.PRE).taxa)
    }

    @Test
    fun textos() {
        assertEquals("5 anos", ComparadorCalculo.prazoTexto(60))
        assertEquals("1 ano e 6 meses", ComparadorCalculo.prazoTexto(18))
        assertEquals("1 mês", ComparadorCalculo.prazoTexto(1))
        assertEquals("100% do CDI", ComparadorCalculo.taxaTexto(inv(TipoInvestimento.CDB, Indexador.CDI, "100")))
        assertEquals("IPCA + 7,50% a.a.", ComparadorCalculo.taxaTexto(inv(TipoInvestimento.CDB, Indexador.IPCA, "7,5")))
        assertEquals("13,00% a.a.", ComparadorCalculo.taxaTexto(inv(TipoInvestimento.CDB, Indexador.PRE, "13")))
        assertEquals("Regra da poupança", ComparadorCalculo.taxaTexto(inv(TipoInvestimento.POUPANCA, Indexador.POUPANCA, "")))
        assertEquals("24", ComparadorCalculo.converterPrazo("2", paraMeses = true))
        assertEquals("1,5", ComparadorCalculo.converterPrazo("18", paraMeses = false))
        assertEquals("2", ComparadorCalculo.converterPrazo("24", paraMeses = false))
    }

    @Test
    fun validacao() {
        val ok = ValidadorComparador.validar(ComparadorFormulario())
        assertTrue(ok.erros.isEmpty())
        assertEquals(24, ok.parametros!!.meses)
        val semAporte = ValidadorComparador.validar(ComparadorFormulario(inicialCentavos = null, mensalCentavos = null))
        assertEquals(listOf("Informe o valor inicial ou o aporte mensal."), semAporte.erros)
        val ruim = ValidadorComparador.validar(
            ComparadorFormulario(
                prazo = "60", indicadores = IndicadoresTexto(cdi = ""),
                investimentos = listOf(ComparadorFormulario.EXEMPLO[0].copy(taxa = "abc", custo = "30")),
            ),
        )
        assertEquals(
            listOf("Informe o CDI.", "Valor inválido para o prazo.", "Confira a taxa de \"CDB 100% do CDI\".", "Confira os custos de \"CDB 100% do CDI\"."),
            ruim.erros,
        )
    }
}
