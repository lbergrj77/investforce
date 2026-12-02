package com.bergforce.investforce.simulador

import com.bergforce.investforce.util.EscritorXlsx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.zip.ZipInputStream

/**
 * O CSV e os parâmetros esperados foram gerados rodando exportCSV() e paramLines()
 * do HTML de referência com as mesmas entradas.
 */
class ExportacaoSimuladorTest {

    private val p = ParametrosSimulacao(
        etapas = listOf(
            Etapa(inicial = 10_000.0, mensal = 1_000.0, anual = 5_000.0, mesAnual = 12, taxa = 10.0, inflacao = 4.0, anos = 2),
            Etapa(inicial = 20_000.0, mensal = 2_000.0, taxa = 8.0, anos = 1),
        ),
        avulsos = listOf(AporteAvulso(AnoMes(2026, 6), 5_000.0)),
        idade = 35,
        inicio = AnoMes(2026, 1),
        momento = MomentoAporte.INICIO,
        descontarInflacao = true,
        reajustar = true,
    )
    private val r = SimuladorCalculo.simular(p)
    private val metas = SimuladorCalculo.metasAtingidas(r, listOf(30_000.0, null, 10_000_000.0, null), ModoGrafico.SALDO)

    @Test
    fun csvIgualAoDoSite() {
        val esperado = javaClass.getResource("/referencia/simulador-caso-exportacao.csv")!!.readBytes()
        val gerado = ExportacaoSimulador.csv(r)
        assertEquals(String(esperado, Charsets.UTF_8), String(gerado, Charsets.UTF_8))
    }

    @Test
    fun parametrosIguaisAosDoSite() {
        val n = ' '
        val esperado = listOf(
            "Etapa 1" to "2 anos, dos 35 aos 37 anos de idade · aporte inicial R\$${n}10.000,00 · aporte mensal R\$${n}1.000,00 · aporte anual R\$${n}5.000,00 em dez · 10% a.a. (0,8% a.m.) · inflação 4% a.a.",
            "Etapa 2" to "1 anos, dos 37 aos 38 anos de idade · aporte extra R\$${n}20.000,00 · aporte mensal R\$${n}2.000,00 · 8% a.a. (0,64% a.m.) · inflação não informada",
            "Reajuste dos aportes" to "mensal e anual começam no valor de cada etapa e são corrigidos pela inflação da etapa a cada 12 meses",
            "Aporte avulso 1" to "R\$${n}5.000,00 em jun/2026",
            "Idade atual" to "35 anos (no fim: 38 anos)",
            "Período total" to "3 anos, de jan/2026 a jan/2029",
            "Aporte feito no" to "início do mês",
            "Valores exibidos" to "Valores de hoje (descontada a inflação de cada etapa)",
            "Meta 1 de saldo (R\$${n}30.000,00)" to "atingida em dez/2026, 11 meses · aos 35 anos",
            "Meta 3 de saldo (R\$${n}10.000.000,00)" to "não atingida no período",
        )
        assertEquals(esperado, ExportacaoSimulador.parametros(r, metas, ModoGrafico.SALDO))
    }

    @Test
    fun xlsxTemAsDuasAbas() {
        val bytes = ExportacaoSimulador.xlsx(r, metas, ModoGrafico.SALDO)
        val arquivos = mutableMapOf<String, String>()
        ZipInputStream(bytes.inputStream()).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                arquivos[e.name] = zip.readBytes().toString(Charsets.UTF_8)
                e = zip.nextEntry
            }
        }
        assertTrue(arquivos.keys.containsAll(listOf("[Content_Types].xml", "xl/workbook.xml", "xl/styles.xml", "xl/worksheets/sheet1.xml", "xl/worksheets/sheet2.xml")))
        assertTrue(arquivos["xl/workbook.xml"]!!.contains("name=\"Parâmetros\""))
        assertTrue(arquivos["xl/workbook.xml"]!!.contains("name=\"Mês a mês\""))
        assertTrue(arquivos["xl/worksheets/sheet2.xml"]!!.contains("state=\"frozen\""))
        assertTrue(arquivos["xl/styles.xml"]!!.contains("formatCode=\"&quot;R$&quot; #,##0.00\""))
        // 37 linhas de dados + cabeçalho
        assertEquals(38, Regex("<row ").findAll(arquivos["xl/worksheets/sheet2.xml"]!!).count())
    }

    @Test
    fun escritorXlsx() {
        assertEquals("A", EscritorXlsx.letraColuna(0))
        assertEquals("Z", EscritorXlsx.letraColuna(25))
        assertEquals("AA", EscritorXlsx.letraColuna(26))
        assertEquals("AZ", EscritorXlsx.letraColuna(51))
        assertEquals("a &amp; b &lt;c&gt;", EscritorXlsx.escapar("a & b <c>\u0001"))
    }

    @Test
    fun nomeDoArquivo() {
        assertEquals("simulacao-investimentos-2026-12-01.csv", ExportacaoSimulador.nomeArquivo("2026-12-01", "csv"))
    }
}
