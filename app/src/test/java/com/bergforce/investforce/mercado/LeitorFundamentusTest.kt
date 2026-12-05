package com.bergforce.investforce.mercado

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Leitura das páginas do Fundamentus, com trechos no mesmo formato do site. */
class LeitorFundamentusTest {

    @Test
    fun numerosNoFormatoDoSite() {
        assertEquals(12.34, LeitorFundamentus.numero("12,34"))
        assertEquals(-5.6, LeitorFundamentus.numero("-5,6%"))
        assertEquals(1234567.0, LeitorFundamentus.numero("1.234.567"))
        assertEquals(1234567.89, LeitorFundamentus.numero("1.234.567,89"))
        assertEquals(0.0, LeitorFundamentus.numero("0,00%"))
        assertNull(LeitorFundamentus.numero("-"))
        assertNull(LeitorFundamentus.numero(""))
        assertNull(LeitorFundamentus.numero(null))
    }

    @Test
    fun chaveDosRotulos() {
        assertEquals("divliquida", LeitorFundamentus.chave("Dív. Líquida"))
        assertEquals("evebitda", LeitorFundamentus.chave("EV / EBITDA"))
        assertEquals("ultbalancoprocessado", LeitorFundamentus.chave("Últ balanço processado"))
        assertEquals("12meses", LeitorFundamentus.chave("12 meses"))
    }

    @Test
    fun tabelaDaBolsaToda() {
        val linhas = LeitorFundamentus.lerResultado(RESULTADO)
        assertEquals(2, linhas.size)
        val a = linhas[0]
        assertEquals("ABCD3", a.ticker)
        assertEquals(10.5, a.cotacao)
        assertEquals(5.2, a.pl)
        assertEquals(4.1, a.evEbit)
        assertEquals(18.3, a.roic)
        assertEquals(20.1, a.roe)
        assertEquals(15.0, a.margemEbit)
        assertEquals(2_500_000.0, a.liquidez)
        assertEquals(1_000_000_000.0, a.patrimonioLiquido)
        assertEquals(7.5, a.dividendYield)
        assertEquals("ABCD", a.empresaRaiz)
        assertEquals(1.5, a.liquidezCorrente)
        assertEquals(8.0, a.crescimentoReceita5a)
        assertNull(linhas[1].evEbit)
    }

    @Test
    fun paginaDeDetalhes() {
        val d = LeitorFundamentus.lerDetalhes("ABCD3", DETALHES)!!
        assertEquals("ABCD S.A.", d.empresa)
        assertEquals("Máquinas e Equipamentos", d.setor)
        assertEquals("Motores, Compressores e Outros", d.subsetor)
        assertEquals(29, d.setorId)
        assertEquals(10.5, d.cotacao)
        assertEquals(-18.4, d.variacao12m)
        assertEquals(0.84, d.lpa)
        assertEquals(6.1, d.vpa)
        assertEquals(1.72, d.pvp)
        assertEquals(5.0, d.evEbitda)
        assertEquals(2_000_000_000.0, d.valorDaFirma)
        assertEquals(400_000_000.0, d.ebitda!!, 1e-6)
        assertEquals(300_000_000.0, d.dividaLiquida)
        assertEquals(1_000_000_000.0, d.patrimonioLiquido)
        // 1ª ocorrência = 12 meses; 2ª = 3 meses
        assertEquals(350_000_000.0, d.ebit12m)
        assertEquals(90_000_000.0, d.ebit3m)
        assertEquals(200_000_000.0, d.lucro12m)
        assertEquals(55_000_000.0, d.lucro3m)
        assertEquals(LocalDate.of(2026, 9, 30), d.dataBalanco)
    }

    @Test
    fun proventos() {
        val p = LeitorFundamentus.lerProventos(PROVENTOS)
        assertEquals(3, p.size)
        assertEquals(LocalDate.of(2026, 12, 20), p[0].dataCom)
        assertEquals(0.5, p[0].valorPorAcao, 1e-12)
        assertEquals("JRS CAP PROPRIO", p[0].tipo)
        assertNull(p[0].dataPagamento)
        // "Por quantas ações" = 100: o valor é dividido
        assertEquals(0.012, p[2].valorPorAcao, 1e-12)
        assertEquals(LocalDate.of(2025, 9, 15), p[2].dataPagamento)
    }

    companion object {
        val RESULTADO = """
            <table id="resultado"><thead><tr>
            <th><a href="#">Papel</a></th><th>Cotação</th><th>P/L</th><th>P/VP</th><th>PSR</th><th>Div.Yield</th>
            <th>P/Ativo</th><th>P/Cap.Giro</th><th>P/EBIT</th><th>P/Ativ Circ.Liq</th><th>EV/EBIT</th><th>EV/EBITDA</th>
            <th>Mrg Ebit</th><th>Mrg. Líq.</th><th>Liq. Corr.</th><th>ROIC</th><th>ROE</th><th>Liq.2meses</th>
            <th>Patrim. Líq</th><th>Dív.Brut/ Patrim.</th><th>Cresc. Rec.5a</th>
            </tr></thead><tbody>
            <tr><td><span class="tips"><a href="detalhes.php?papel=ABCD3">ABCD3</a></span></td><td>10,50</td><td>5,20</td><td>1,72</td><td>0,80</td>
            <td>7,50%</td><td>0,50</td><td>3,00</td><td>4,00</td><td>-2,00</td><td>4,10</td><td>3,50</td><td>15,00%</td><td>10,00%</td>
            <td>1,50</td><td>18,30%</td><td>20,10%</td><td>2.500.000,00</td><td>1.000.000.000,00</td><td>0,40</td><td>8,00%</td></tr>
            <tr><td><span class="tips"><a href="detalhes.php?papel=WXYZ4">WXYZ4</a></span></td><td>3,00</td><td>-1,00</td><td>0,50</td><td>0,30</td>
            <td>0,00%</td><td>0,20</td><td>1,00</td><td>-</td><td>-1,00</td><td>-</td><td>-</td><td>-5,00%</td><td>-3,00%</td>
            <td>0,90</td><td>-2,00%</td><td>-4,00%</td><td>150.000,00</td><td>50.000.000,00</td><td>1,20</td><td>-3,00%</td></tr>
            </tbody></table>
        """.trimIndent()

        private fun par(rotulo: String, valor: String) =
            """<td class="label w2"><span class="help tips" title="ajuda">?</span><span class="txt">$rotulo</span></td><td class="data w3"><span class="txt">$valor</span></td>"""

        val DETALHES = """
            <table class="w728">
            <tr>${par("Papel", "ABCD3")}${par("Cotação", "10,50")}</tr>
            <tr>${par("Empresa", "ABCD S.A.")}${par("Min 52 sem", "8,00")}</tr>
            <tr>${par("Setor", "<a href=\"resultado.php?setor=29\">Máquinas e Equipamentos</a>")}${par("Max 52 sem", "14,00")}</tr>
            <tr>${par("Subsetor", "<a href=\"resultado.php?segmento=88\">Motores, Compressores e Outros</a>")}${par("Vol $ méd (2m)", "2.500.000")}</tr>
            </table>
            <table class="w728">
            <tr>${par("Valor de mercado", "1.700.000.000")}${par("Últ balanço processado", "30/09/2026")}</tr>
            <tr>${par("Valor da firma", "2.000.000.000")}${par("Nro. Ações", "161.904.762")}</tr>
            </table>
            <table class="w728">
            <tr><td class="nivel1" colspan="2"><span class="txt">Oscilações</span></td><td class="nivel1" colspan="4"><span class="txt">Indicadores fundamentalistas</span></td></tr>
            <tr>${par("Dia", "0,50%")}${par("P/L", "12,50")}${par("LPA", "0,84")}</tr>
            <tr>${par("Mês", "-2,10%")}${par("P/VP", "1,72")}${par("VPA", "6,10")}</tr>
            <tr>${par("12 meses", "-18,4%")}${par("EV / EBITDA", "5,00")}${par("Marg. EBIT", "15,0%")}</tr>
            <tr>${par("2025", "10,0%")}${par("EV / EBIT", "5,71")}${par("ROIC", "18,3%")}</tr>
            <tr>${par("2024", "-3,0%")}${par("Div. Yield", "7,5%")}${par("ROE", "20,1%")}</tr>
            </table>
            <table class="w728">
            <tr>${par("Ativo", "3.000.000.000")}${par("Dív. Bruta", "500.000.000")}</tr>
            <tr>${par("Disponibilidades", "200.000.000")}${par("Dív. Líquida", "300.000.000")}</tr>
            <tr>${par("Ativo Circulante", "1.200.000.000")}${par("Patrim. Líq", "1.000.000.000")}</tr>
            </table>
            <table class="w728">
            <tr><td class="nivel2" colspan="2"><span class="txt">Últimos 12 meses</span></td><td class="nivel2" colspan="2"><span class="txt">Últimos 3 meses</span></td></tr>
            <tr>${par("Receita Líquida", "2.333.000.000")}${par("Receita Líquida", "600.000.000")}</tr>
            <tr>${par("EBIT", "350.000.000")}${par("EBIT", "90.000.000")}</tr>
            <tr>${par("Lucro Líquido", "200.000.000")}${par("Lucro Líquido", "55.000.000")}</tr>
            </table>
        """.trimIndent()

        val PROVENTOS = """
            <table id="resultado"><thead><tr><th>Data</th><th>Valor</th><th>Tipo</th><th>Data de Pagamento</th><th>Por quantas ações</th></tr></thead>
            <tbody>
            <tr><td>20/12/2026</td><td>0,5000</td><td>JRS CAP PROPRIO</td><td>-</td><td>1</td></tr>
            <tr><td>10/04/2026</td><td>0,8000</td><td>DIVIDENDO</td><td>15/05/2026</td><td>1</td></tr>
            <tr><td>01/08/2025</td><td>1,2000</td><td>DIVIDENDO</td><td>15/09/2025</td><td>100</td></tr>
            </tbody></table>
        """.trimIndent()
    }
}
