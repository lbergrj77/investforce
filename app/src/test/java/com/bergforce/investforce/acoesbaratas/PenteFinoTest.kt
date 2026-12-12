package com.bergforce.investforce.acoesbaratas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PenteFinoTest {

    private fun dados(
        ticker: String = "AAAA3",
        posicao: Int = 1,
        reserva: Boolean = false,
        alerta: TipoAlerta = TipoAlerta.NENHUM,
        dy: Double? = 9.0,
        divida: Double = 0.5,
        caixa: Boolean = false,
        roic: Double = 20.0,
        lucro3m: Double? = 100.0,
        lucro12m: Double? = 380.0,
        ebit3m: Double = 150.0,
        ebit12m: Double = 560.0,
        ebitAnoAnterior: Double? = 140.0,
        variacao: Double? = 10.0,
        lc: Double? = 1.5,
    ) = DadosPenteFino(ticker, posicao, reserva, alerta, dy, divida, caixa, roic, lucro3m, lucro12m, ebit3m, ebit12m, ebitAnoAnterior, variacao, lc)

    @Test
    fun selecionaAs15PrimeirasSemQuedaPropriaNemReserva() {
        val lista = (1..30).map { dados("T${it}", posicao = it, alerta = if (it == 2 || it == 5) TipoAlerta.QUEDA_PROPRIA else TipoAlerta.NENHUM) } +
            dados("R1", posicao = 31, reserva = true)
        val s = PenteFino.selecionar(lista.shuffled())
        assertEquals(15, s.size)
        assertEquals((1..17).filter { it != 2 && it != 5 }.map { "T$it" }, s.map { it.ticker })
    }

    @Test
    fun empresaSolidaEhDestaque() {
        val a = PenteFino.avaliar(dados())
        assertEquals(ClassePenteFino.DESTAQUE, a.classe)
        assertTrue(a.pontosAtencao.isEmpty())
        assertEquals(5, a.pontosFortes.size)
    }

    @Test
    fun dividaAcimaDe2VaiParaAtencao() {
        val a = PenteFino.avaliar(dados(divida = 2.9))
        assertEquals(ClassePenteFino.ATENCAO, a.classe)
        assertTrue(a.pontosAtencao.any { it.startsWith("Dívida líquida de 2,9x") })
    }

    @Test
    fun caixaLiquidoNaoContaComoDivida() {
        val a = PenteFino.avaliar(dados(divida = -0.4, caixa = true))
        assertTrue(a.pontosFortes.any { it.startsWith("Caixa líquido") })
    }

    @Test
    fun umPontoDeAtencaoEhRessalva() {
        // Lucro do trimestre anualizado = 1,5x o de 12 meses: possível não recorrente
        val a = PenteFino.avaliar(dados(lucro3m = 150.0, lucro12m = 400.0))
        assertEquals(ClassePenteFino.RESSALVA, a.classe)
        assertTrue(a.pontosAtencao.single().contains("não recorrente"))
    }

    @Test
    fun doisPontosDeAtencaoEhAtencao() {
        val a = PenteFino.avaliar(dados(dy = 1.0, variacao = 90.0))
        assertEquals(ClassePenteFino.ATENCAO, a.classe)
        assertEquals(2, a.pontosAtencao.size)
    }

    @Test
    fun ebitEmQuedaContraOAnoAnterior() {
        val a = PenteFino.avaliar(dados(ebit3m = 120.0, ebitAnoAnterior = 150.0))
        assertTrue(a.pontosAtencao.any { it.startsWith("EBIT -20%") })
    }

    @Test
    fun semHistoricoComparaComMediaDe12Meses() {
        val fraco = PenteFino.avaliar(dados(ebit3m = 100.0, ebit12m = 560.0, ebitAnoAnterior = null))
        assertTrue(fraco.pontosAtencao.any { it.startsWith("EBIT do trimestre abaixo da média") })
        val ok = PenteFino.avaliar(dados(ebit3m = 140.0, ebit12m = 560.0, ebitAnoAnterior = null))
        assertTrue(ok.pontosAtencao.none { it.contains("EBIT") })
    }

    @Test
    fun quedaDeMercadoViraPontoDeAtencao() {
        val a = PenteFino.avaliar(dados(alerta = TipoAlerta.QUEDA_MERCADO, variacao = -30.0))
        assertTrue(a.pontosAtencao.any { it.contains("junto com o setor") })
    }

    @Test
    fun resultadoOrdenadoPorClasseEPosicao() {
        val r = PenteFino.executar(
            listOf(
                dados("RUIM3", posicao = 1, divida = 2.5),
                dados("BOA3", posicao = 3),
                dados("MEIO3", posicao = 2, dy = 5.0, roic = 10.0, lc = 0.8),
            )
        )
        assertEquals(listOf("BOA3", "MEIO3", "RUIM3"), r.map { it.dados.ticker })
    }

    @Test
    fun precoMenosDividendos() {
        assertEquals(13.8, PenteFino.precoMenosDividendos(15.0, 8.0)!!, 1e-9)
        assertEquals(null, PenteFino.precoMenosDividendos(15.0, null))
        assertEquals(null, PenteFino.precoMenosDividendos(15.0, 0.0))
        assertTrue(PenteFino.dyAlto(8.0))
        assertTrue(!PenteFino.dyAlto(7.9) && !PenteFino.dyAlto(null))
    }
}
