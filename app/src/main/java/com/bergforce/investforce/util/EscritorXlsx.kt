package com.bergforce.investforce.util

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Escritor mínimo de planilhas Excel (.xlsx / SpreadsheetML) com ZipOutputStream + XML.
 * Feito à mão para não trazer o Apache POI, que é grande demais para o app.
 * Suporta texto, números, formato de moeda "R$", negrito, largura de colunas e
 * primeira linha congelada. Kotlin puro, com testes.
 */
object EscritorXlsx {

    sealed interface Celula {
        data class Texto(val valor: String, val negrito: Boolean = false) : Celula
        data class Numero(val valor: Double, val moeda: Boolean = false) : Celula
    }

    data class Aba(
        val nome: String,
        val linhas: List<List<Celula?>>,
        /** Largura de cada coluna, em caracteres (como o "wch" do site). */
        val larguras: List<Int> = emptyList(),
        val congelarPrimeiraLinha: Boolean = false,
    )

    /** Estilos: 0 = padrão, 1 = moeda, 2 = negrito. */
    private const val ESTILO_MOEDA = 1
    private const val ESTILO_NEGRITO = 2

    fun gerar(abas: List<Aba>): ByteArray {
        require(abas.isNotEmpty())
        val saida = ByteArrayOutputStream()
        ZipOutputStream(saida).use { zip ->
            fun arquivo(caminho: String, conteudo: String) {
                zip.putNextEntry(ZipEntry(caminho))
                zip.write(conteudo.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            arquivo("[Content_Types].xml", tiposDeConteudo(abas.size))
            arquivo("_rels/.rels", RELS)
            arquivo("xl/workbook.xml", pastaDeTrabalho(abas))
            arquivo("xl/_rels/workbook.xml.rels", relsPasta(abas.size))
            arquivo("xl/styles.xml", ESTILOS)
            abas.forEachIndexed { i, aba -> arquivo("xl/worksheets/sheet${i + 1}.xml", planilha(aba)) }
        }
        return saida.toByteArray()
    }

    /** Letra da coluna: 0 → A, 25 → Z, 26 → AA. */
    fun letraColuna(indice: Int): String {
        var n = indice + 1
        val sb = StringBuilder()
        while (n > 0) {
            val r = (n - 1) % 26
            sb.append('A' + r)
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    /** Escapa texto para XML e remove caracteres de controle inválidos. */
    fun escapar(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) {
            when (c) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\t', '\n', '\r' -> sb.append(c)
                else -> if (c.code >= 0x20) sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun planilha(aba: Aba): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        if (aba.congelarPrimeiraLinha) {
            sb.append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        }
        if (aba.larguras.isNotEmpty()) {
            sb.append("<cols>")
            aba.larguras.forEachIndexed { i, w ->
                sb.append("""<col min="${i + 1}" max="${i + 1}" width="${w + 1}" customWidth="1"/>""")
            }
            sb.append("</cols>")
        }
        sb.append("<sheetData>")
        aba.linhas.forEachIndexed { r, linha ->
            sb.append("""<row r="${r + 1}">""")
            linha.forEachIndexed { c, celula ->
                if (celula == null) return@forEachIndexed
                val ref = letraColuna(c) + (r + 1)
                when (celula) {
                    is Celula.Texto -> {
                        val estilo = if (celula.negrito) """ s="$ESTILO_NEGRITO"""" else ""
                        sb.append("""<c r="$ref" t="inlineStr"$estilo><is><t xml:space="preserve">${escapar(celula.valor)}</t></is></c>""")
                    }
                    is Celula.Numero -> {
                        val estilo = if (celula.moeda) """ s="$ESTILO_MOEDA"""" else ""
                        val v = if (celula.valor.isFinite()) celula.valor.toString() else "0"
                        sb.append("""<c r="$ref"$estilo><v>$v</v></c>""")
                    }
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun tiposDeConteudo(n: Int): String {
        val abas = (1..n).joinToString("") {
            """<Override PartName="/xl/worksheets/sheet$it.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
            """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
            """<Default Extension="xml" ContentType="application/xml"/>""" +
            """<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""" +
            """<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""" +
            abas + "</Types>"
    }

    private const val RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
        """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
        """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
        "</Relationships>"

    private fun pastaDeTrabalho(abas: List<Aba>): String {
        val folhas = abas.mapIndexed { i, a ->
            // Nomes de aba: até 31 caracteres e sem : \ / ? * [ ]
            val nome = a.nome.replace(Regex("[:\\\\/?*\\[\\]]"), " ").take(31)
            """<sheet name="${escapar(nome)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>"""
        }.joinToString("")
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""" +
            "<sheets>$folhas</sheets></workbook>"
    }

    private fun relsPasta(n: Int): String {
        val abas = (1..n).joinToString("") {
            """<Relationship Id="rId$it" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$it.xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            abas +
            """<Relationship Id="rId${n + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""" +
            "</Relationships>"
    }

    /** Formato de moeda igual ao do site: "R$" #,##0.00 */
    private const val ESTILOS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
        """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
        """<numFmts count="1"><numFmt numFmtId="164" formatCode="&quot;R$&quot; #,##0.00"/></numFmts>""" +
        """<fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts>""" +
        """<fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>""" +
        """<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""" +
        """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
        """<cellXfs count="3">""" +
        """<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>""" +
        """<xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""" +
        """<xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>""" +
        """</cellXfs>""" +
        """<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>""" +
        "</styleSheet>"
}
