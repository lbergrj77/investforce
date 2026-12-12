package com.bergforce.investforce.acoesbaratas

import com.bergforce.investforce.mercado.Detalhes
import com.bergforce.investforce.mercado.LinhaResultado
import com.bergforce.investforce.mercado.Setores
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AcoesBaratasCalculoTest {

    // ---------------------------------------------------------------- universo e fila

    @Test
    fun universoAplicaBaseEUmaClassePorEmpresa() {
        val linhas = listOf(
            linha("AAAA3", evEbit = 4.0, roic = 10.0, liquidez = 5e6),
            linha("AAAA4", evEbit = 4.2, roic = 10.0, liquidez = 9e6), // mais líquida da AAAA
            linha("BBBB3", evEbit = -1.0, roic = 10.0), // EV/EBIT negativo
            linha("CCCC3", evEbit = 5.0, roic = 0.0), // ROIC zero
            linha("DDDD3", evEbit = 5.0, roic = 8.0, pl = -2.0), // P/L negativo
            linha("EEEE11", evEbit = 6.0, roic = 9.0),
        )
        assertEquals(listOf("AAAA4", "EEEE11"), AcoesBaratasCalculo.universo(linhas).map { it.ticker })
    }

    @Test
    fun filaPeloEvEbit() {
        val u = listOf(
            linha("AAAA3", evEbit = 4.0, roic = 50.0),
            linha("BBBB3", evEbit = 2.0, roic = 5.0),
            linha("CCCC3", evEbit = 3.0, roic = 20.0),
        )
        val f = AcoesBaratasCalculo.fila(u)
        assertEquals(listOf("BBBB3", "CCCC3", "AAAA3"), f.map { it.linha.ticker })
        assertEquals(1, f[0].posicaoEvEbit)
        assertEquals(3, f[0].posicaoRoic)
    }

    @Test
    fun empateNoEvEbitFicaComMaiorRoic() {
        val u = listOf(
            linha("AAAA3", evEbit = 3.0, roic = 10.0),
            linha("BBBB3", evEbit = 3.0, roic = 25.0),
        )
        assertEquals(listOf("BBBB3", "AAAA3"), AcoesBaratasCalculo.fila(u).map { it.linha.ticker })
    }

    // ---------------------------------------------------------------- filtros

    @Test
    fun filtrosDaTabela() {
        assertNull(AcoesBaratasCalculo.filtroTabela(linha("AAAA3")))
        assertNull(AcoesBaratasCalculo.filtroTabela(linha("AAAA3", liquidez = 1_000_000.0, cotacao = 1.0)))
        assertEquals("liquidez abaixo de R$ 1 milhão por dia", AcoesBaratasCalculo.filtroTabela(linha("AAAA3", liquidez = 999_999.0)))
        assertEquals("cotação abaixo de R$ 1,00", AcoesBaratasCalculo.filtroTabela(linha("AAAA3", cotacao = 0.99)))
        assertEquals("margem EBIT não positiva", AcoesBaratasCalculo.filtroTabela(linha("AAAA3", margemEbit = 0.0)))
    }

    @Test
    fun filtrosDosDetalhes() {
        assertNull(AcoesBaratasCalculo.filtroDetalhes(detalhes()))
        assertEquals("lucro não positivo no trimestre ou em 12 meses", AcoesBaratasCalculo.filtroDetalhes(detalhes(lucro3m = -1.0)))
        assertEquals("lucro não positivo no trimestre ou em 12 meses", AcoesBaratasCalculo.filtroDetalhes(detalhes(lucro12m = 0.0)))
        assertEquals("patrimônio líquido não positivo", AcoesBaratasCalculo.filtroDetalhes(detalhes(pl = -10.0)))
    }

    @Test
    fun dividaLiquidaSobreEbitda() {
        // EBITDA = EV ÷ (EV/EBITDA) = 1.000 ÷ 5 = 200
        assertNull(AcoesBaratasCalculo.filtroDetalhes(detalhes(dividaLiquida = 600.0))) // 3,0: passa
        assertEquals("dívida líquida/EBITDA acima de 3", AcoesBaratasCalculo.filtroDetalhes(detalhes(dividaLiquida = 620.0))) // 3,1
        assertNull(AcoesBaratasCalculo.filtroDetalhes(detalhes(dividaLiquida = -300.0))) // caixa líquido passa
        assertEquals("dívida líquida/EBITDA acima de 3", AcoesBaratasCalculo.filtroDetalhes(detalhes(dividaLiquida = null)))
    }

    @Test
    fun ebitRecorrente() {
        // trimestre × 4 = 2× o de 12 meses: ainda passa; acima disso, reprova
        assertNull(AcoesBaratasCalculo.filtroDetalhes(detalhes(ebit3m = 50.0, ebit12m = 100.0)))
        assertEquals(
            "EBIT do trimestre fora do padrão (não recorrente)",
            AcoesBaratasCalculo.filtroDetalhes(detalhes(ebit3m = 51.0, ebit12m = 100.0)),
        )
        assertTrue(AcoesBaratasCalculo.naoRecorrente(60.0, 100.0))
        assertFalse(AcoesBaratasCalculo.naoRecorrente(25.0, 100.0))
    }

    @Test
    fun setoresExcluidos() {
        fun motivo(setor: String, sub: String) = AcoesBaratasCalculo.filtroDetalhes(detalhes(setor = setor, subsetor = sub))
        assertEquals("setor excluído (setor financeiro)", motivo("Intermediários Financeiros", "Bancos"))
        assertEquals("setor excluído (setor financeiro)", motivo("Previdência e Seguros", "Seguradoras"))
        assertEquals("setor excluído (setor financeiro)", motivo("Serviços Financeiros Diversos", "Serviços Financeiros Diversos"))
        assertEquals("setor excluído (varejo)", motivo("Comércio", "Tecidos, Vestuário e Calçados"))
        assertEquals("setor excluído (varejo)", motivo("Comércio e Distribuição", "Alimentos"))
        assertEquals("setor excluído (construção civil)", motivo("Construção Civil", "Incorporações"))
        assertEquals("setor excluído (construção civil)", motivo("Construção e Engenharia", "Incorporações"))
        // Fabricantes e materiais de construção não são excluídos
        assertNull(motivo("Construção Civil", "Materiais de Construção"))
        assertNull(motivo("Tecidos, Vestuário e Calçados", "Calçados")) // ALPA, VULC
        assertNull(motivo("Material de Transporte", "Material Rodoviário")) // LEVE
        assertNull(motivo("Comércio e Distribuição", "Combustíveis"))
        // O radar mantém bancos e seguradoras
        assertNull(Setores.excluidaRadar("Intermediários Financeiros", "Bancos"))
        assertEquals("varejo", Setores.excluidaRadar("Comércio", "Eletrodomésticos"))
    }

    // ---------------------------------------------------------------- nota

    @Test
    fun notaPorPercentil() {
        val a = candidata("AAAA3", ordem = 0, evEbit = 3.0, roic = 30.0, divida = -0.5, caixa = true, ebit3m = 25.0, liquidez = 1e8, dy = 10.0)
        val b = candidata("BBBB3", ordem = 1, evEbit = 5.0, roic = 20.0, divida = 1.0, ebit3m = 30.0, liquidez = 1e7, dy = 5.0)
        val c = candidata("CCCC3", ordem = 2, evEbit = 4.0, roic = 10.0, divida = 2.0, ebit3m = 20.0, liquidez = 1e6, dy = null)
        val p = AcoesBaratasCalculo.pontuar(listOf(c, b, a))
        // A é a melhor em tudo: 100
        assertEquals(listOf("AAAA3", "BBBB3", "CCCC3"), p.map { it.candidata.ticker })
        assertEquals(listOf(1, 2, 3), p.map { it.posicao })
        assertEquals(100.0, p[0].notas.final, 1e-9)
        // B: EV/EBIT 0, DY 50, qualidade 50, ROIC 50, EBIT estável 0 (empata com C), liquidez 50 → 7,5 + 10 + 5 + 5 = 27,5
        val nb = p[1].notas
        assertEquals(0.0, nb.evEbit, 1e-9)
        assertEquals(50.0, nb.dy, 1e-9)
        assertEquals(50.0, nb.qualidade, 1e-9)
        assertEquals(50.0, nb.roic, 1e-9)
        assertEquals(0.0, nb.estabilidade, 1e-9)
        assertEquals(50.0, nb.liquidez, 1e-9)
        assertEquals(27.5, nb.final, 1e-9)
        // C: só o EV/EBIT (50) conta; sem histórico de proventos o DY vale zero: 50 × 35% = 17,5
        assertEquals(0.0, p[2].notas.dy, 1e-9)
        assertEquals(17.5, p[2].notas.final, 1e-9)
    }

    @Test
    fun qualidadeFinanceiraUsaLiquidezCorrente() {
        // Mesma dívida; a liquidez corrente desempata a qualidade
        val a = candidata("AAAA3", ordem = 0, divida = 1.0, liquidezCorrente = 2.0)
        val b = candidata("BBBB3", ordem = 1, divida = 1.0, liquidezCorrente = 1.1)
        val p = AcoesBaratasCalculo.pontuar(listOf(a, b)).associateBy { it.candidata.ticker }
        assertEquals(50.0, p.getValue("AAAA3").notas.qualidade, 1e-9) // (0 + 100) ÷ 2
        assertEquals(0.0, p.getValue("BBBB3").notas.qualidade, 1e-9)
    }

    @Test
    fun caixaLiquidoTemNotaCheiaNaDivida() {
        val l = listOf(
            candidata("AAAA3", ordem = 0, divida = -2.0, caixa = true),
            candidata("BBBB3", ordem = 1, divida = -0.1, caixa = true),
            candidata("CCCC3", ordem = 2, divida = 0.5),
        )
        val p = AcoesBaratasCalculo.pontuar(l).associateBy { it.candidata.ticker }
        assertEquals(100.0, p.getValue("AAAA3").notas.qualidade, 1e-9)
        assertEquals(100.0, p.getValue("BBBB3").notas.qualidade, 1e-9)
        assertEquals(0.0, p.getValue("CCCC3").notas.qualidade, 1e-9)
    }

    @Test
    fun pesosSomamCemEReservaDepoisDaTrigesima() {
        assertEquals(
            1.0,
            AcoesBaratasCalculo.PESO_EV_EBIT + AcoesBaratasCalculo.PESO_DY + AcoesBaratasCalculo.PESO_ROIC + AcoesBaratasCalculo.PESO_QUALIDADE +
                AcoesBaratasCalculo.PESO_ESTABILIDADE + AcoesBaratasCalculo.PESO_LIQUIDEZ,
            1e-12,
        )
        assertEquals(3.33, AcoesBaratasCalculo.PESO_POR_ACAO, 0.01)
        val muitas = (0 until 40).map { i -> candidata("A%03d3".format(i).replace("A0", "AZ"), ordem = i, evEbit = 2.0 + i, roic = 50.0 - i) }
        val p = AcoesBaratasCalculo.pontuar(muitas)
        assertEquals(30, p.count { !it.reserva })
        assertEquals(10, p.count { it.reserva })
        assertTrue(p.first().notas.final >= p.last().notas.final)
    }

    // ---------------------------------------------------------------- carteira

    private fun pontuadas(n: Int, setor: (Int) -> String = { "Setor $it" }) =
        (1..n).map { i -> Pontuada(candidata("T%03d3".format(i), ordem = i, setor = setor(i)), NOTAS, posicao = i) }

    @Test
    fun faixaDeTolerancia() {
        val p = pontuadas(50)
        // Anterior: T040 (posição 40) fica; T046 (posição 46) sai
        val r = AcoesBaratasCalculo.montarCarteira(p, listOf("T0403", "T0463", "T0013"))
        val carteira = r.filter { it.naCarteira }.map { it.candidata.ticker }
        assertEquals(30, carteira.size)
        assertTrue("T0403" in carteira)
        assertFalse("T0463" in carteira)
        // A 30ª pela nota cede a vaga para a mantida
        assertFalse("T0303" in carteira)
        val t030 = r.first { it.candidata.ticker == "T0303" }
        assertTrue(t030.reserva)
        assertTrue(t030.observacao.contains("faixa de tolerância"))
        assertTrue(r.first { it.candidata.ticker == "T0403" }.observacao.startsWith("Mantida"))
        assertEquals(10, r.count { it.reserva })
    }

    @Test
    fun limiteDeCincoPorSetor() {
        // As 8 primeiras são do mesmo setor
        val p = pontuadas(40) { i -> if (i <= 8) "Petróleo" else "Setor $i" }
        val r = AcoesBaratasCalculo.montarCarteira(p, null)
        val carteira = r.filter { it.naCarteira }
        assertEquals(30, carteira.size)
        assertEquals(5, carteira.count { it.candidata.setor == "Petróleo" })
        val t006 = r.first { it.candidata.ticker == "T0063" }
        assertTrue(t006.reserva)
        assertTrue(t006.observacao.contains("limite de 5"))
    }

    @Test
    fun exclusoesAntesDosFiltros() {
        assertEquals("em recuperação judicial", AcoesBaratasCalculo.exclusaoPrevia(detalhes().copy(empresa = "OI S.A. - EM RECUPERAÇÃO JUDICIAL")))
        assertTrue(AcoesBaratasCalculo.emRecuperacaoJudicial("Americanas S.A. Em Recuperação Judicial"))
        assertFalse(AcoesBaratasCalculo.emRecuperacaoJudicial("CIA ENERGETICA DE MINAS GERAIS - CEMIG"))
        assertEquals("setor excluído (varejo)", AcoesBaratasCalculo.exclusaoPrevia(detalhes(setor = "Comércio", subsetor = "Eletrodomésticos")))
        assertEquals("lucro não positivo no trimestre ou em 12 meses", AcoesBaratasCalculo.exclusaoPrevia(detalhes(lucro3m = -5.0)))
        assertNull(AcoesBaratasCalculo.exclusaoPrevia(detalhes()))
    }

    // ---------------------------------------------------------------- alertas

    @Test
    fun quedaPropria() {
        val c = candidata("AAAA3", ordem = 0, variacao = -40.0, ebit3m = 20.0)
        val a = AcoesBaratasCalculo.alerta(c, medianaPares = -10.0, descricaoPares = "5 empresas", ebitMesmoTrimestreAnoAnterior = 30.0)
        assertEquals(TipoAlerta.QUEDA_PROPRIA, a.tipo)
        assertTrue(a.motivo.startsWith("Caiu -40% em 12 meses"))
    }

    @Test
    fun quedaDeMercadoQuandoOsParesTambemCairam() {
        val c = candidata("AAAA3", ordem = 0, variacao = -30.0, ebit3m = 20.0)
        // -30 não está 20 p.p. abaixo de -15
        val a = AcoesBaratasCalculo.alerta(c, -15.0, "5 empresas", 30.0)
        assertEquals(TipoAlerta.QUEDA_MERCADO, a.tipo)
        assertTrue(a.motivo.contains("acompanha os pares"))
    }

    @Test
    fun quedaDeMercadoQuandoOEbitNaoPiorou() {
        val c = candidata("AAAA3", ordem = 0, variacao = -45.0, ebit3m = 40.0)
        val a = AcoesBaratasCalculo.alerta(c, -5.0, "5 empresas", 30.0)
        assertEquals(TipoAlerta.QUEDA_MERCADO, a.tipo)
        assertTrue(a.motivo.contains("o EBIT não piorou"))
    }

    @Test
    fun semAlertaAbaixoDe25PorCento() {
        assertEquals(TipoAlerta.NENHUM, AcoesBaratasCalculo.alerta(candidata("AAAA3", 0, variacao = -24.9), -50.0, "", 999.0).tipo)
        assertEquals(TipoAlerta.NENHUM, AcoesBaratasCalculo.alerta(candidata("AAAA3", 0, variacao = null), -50.0, "", 999.0).tipo)
        // Exatamente -25% já alerta
        assertEquals(TipoAlerta.QUEDA_MERCADO, AcoesBaratasCalculo.alerta(candidata("AAAA3", 0, variacao = -25.0), -20.0, "", 1.0).tipo)
    }

    @Test
    fun semOAnoAnteriorUsaAMediaDoAno() {
        // trimestre 20 × 4 = 80 < 100 nos 12 meses: EBIT piorou pela aproximação
        val c = candidata("AAAA3", ordem = 0, variacao = -40.0, ebit3m = 20.0)
        val a = AcoesBaratasCalculo.alerta(c, -10.0, "5 empresas", null)
        assertEquals(TipoAlerta.QUEDA_PROPRIA, a.tipo)
        assertTrue(a.motivo.contains("aproximação"))
    }

    @Test
    fun entradasESaidas() {
        val (entraram, sairam) = AcoesBaratasCalculo.comparar(listOf("A", "B", "C"), listOf("B", "C", "D"))
        assertEquals(listOf("D"), entraram)
        assertEquals(listOf("A"), sairam)
        val (e2, s2) = AcoesBaratasCalculo.comparar(null, listOf("B"))
        assertTrue(e2.isEmpty() && s2.isEmpty())
    }

    // ---------------------------------------------------------------- ajudantes

    companion object {
        fun linha(
            ticker: String,
            cotacao: Double = 10.0,
            pl: Double = 6.0,
            evEbit: Double = 5.0,
            roic: Double = 15.0,
            margemEbit: Double = 12.0,
            liquidez: Double = 5_000_000.0,
            roe: Double = 15.0,
            dy: Double = 6.0,
            liquidezCorrente: Double? = null,
            crescimentoReceita: Double? = null,
        ) = LinhaResultado(
            ticker = ticker,
            cotacao = cotacao,
            pl = pl,
            pvp = 1.2,
            dividendYield = dy,
            evEbit = evEbit,
            evEbitda = 4.0,
            margemEbit = margemEbit,
            roic = roic,
            roe = roe,
            liquidez = liquidez,
            patrimonioLiquido = 1e9,
            liquidezCorrente = liquidezCorrente,
            crescimentoReceita5a = crescimentoReceita,
        )

        fun detalhes(
            ticker: String = "AAAA3",
            setor: String = "Máquinas e Equipamentos",
            subsetor: String = "Motores, Compressores e Outros",
            lucro3m: Double? = 10.0,
            lucro12m: Double? = 40.0,
            pl: Double? = 500.0,
            dividaLiquida: Double? = 100.0,
            ebit3m: Double? = 25.0,
            ebit12m: Double? = 100.0,
            variacao: Double? = -5.0,
            setorId: Int? = 1,
            data: LocalDate? = LocalDate.of(2026, 9, 30),
            lpa: Double? = 1.0,
            vpa: Double? = 10.0,
            pvp: Double? = 1.0,
        ) = Detalhes(
            ticker = ticker,
            empresa = "Empresa $ticker",
            setor = setor,
            subsetor = subsetor,
            setorId = setorId,
            cotacao = 10.0,
            valorDaFirma = 1000.0,
            evEbitda = 5.0,
            evEbit = 10.0,
            lpa = lpa,
            vpa = vpa,
            pvp = pvp,
            roe = 15.0,
            roic = 15.0,
            margemEbit = 12.0,
            dividaLiquida = dividaLiquida,
            patrimonioLiquido = pl,
            ebit12m = ebit12m,
            ebit3m = ebit3m,
            lucro12m = lucro12m,
            lucro3m = lucro3m,
            variacao12m = variacao,
            dataBalanco = data,
        )

        fun candidata(
            ticker: String,
            ordem: Int,
            evEbit: Double = 5.0,
            roic: Double = 15.0,
            divida: Double = 1.0,
            caixa: Boolean = false,
            ebit3m: Double = 25.0,
            ebit12m: Double = 100.0,
            liquidez: Double = 5e6,
            variacao: Double? = -5.0,
            setor: String = "Setor $ticker",
            liquidezCorrente: Double? = null,
            dy: Double? = null,
        ) = Candidata(
            ticker = ticker,
            empresa = "Empresa $ticker",
            setor = setor,
            subsetor = "Subsetor",
            setorId = 1,
            ordemNaFila = ordem,
            cotacao = 10.0,
            evEbit = evEbit,
            roic = roic,
            liquidez = liquidez,
            dividaEbitda = divida,
            caixaLiquido = caixa,
            ebit3m = ebit3m,
            ebit12m = ebit12m,
            variacao12m = variacao,
            dataBalanco = LocalDate.of(2026, 9, 30),
            liquidezCorrente = liquidezCorrente,
            dyRecorrente = dy,
        )

        val NOTAS = Notas(50.0, 50.0, 50.0, 50.0, 50.0)
    }
}
