package com.bergforce.investforce.simulador

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.bergforce.investforce.util.Formatos
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * PDF A4 do Simulador, como o exportPDF() do site:
 * faixa escura no topo, tabela de parâmetros, legenda e gráfico sobre fundo #141414,
 * página "Resumo anual", páginas "Mês a mês" com cabeçalho repetido e rodapé com
 * aviso e numeração em todas as páginas.
 */
object PdfSimulador {

    private const val W = 595f   // A4 em pontos
    private const val H = 842f
    private const val M = 40f

    private val COR_FUNDO = 0xFF0B0B0B.toInt()
    private val COR_LARANJA = 0xFFEE7430.toInt()
    private val COR_CINZA = 0xFF8C8C8C.toInt()
    private val COR_TEXTO = 0xFF1E1E1E.toInt()
    private val COR_RODAPE = 0xFF969696.toInt()
    private val COR_CAB_FUNDO = 0xFF1A1A1A.toInt()
    private val COR_PESSEGO = 0xFFEBC3A3.toInt()
    private val COR_ZEBRA = 0xFFF6F6F6.toInt()

    private fun pincel(tamanho: Float, cor: Int, negrito: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = tamanho
        color = cor
        typeface = if (negrito) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    /** Quebra o texto em linhas que caibam na largura. */
    private fun quebrar(texto: String, p: Paint, largura: Float): List<String> {
        val linhas = mutableListOf<String>()
        texto.split('\n').forEach { paragrafo ->
            var atual = ""
            paragrafo.split(' ').forEach { palavra ->
                val teste = if (atual.isEmpty()) palavra else "$atual $palavra"
                if (p.measureText(teste) <= largura || atual.isEmpty()) atual = teste
                else {
                    linhas += atual
                    atual = palavra
                }
            }
            linhas += atual
        }
        return linhas
    }

    /** Uma tabela a desenhar: títulos, linhas de texto e quais colunas alinham à esquerda. */
    private class Tabela(val titulos: List<String>, val linhas: List<List<String>>, val textoAEsquerda: Int)

    fun gerar(r: ResultadoSimulacao, metas: List<MetaAtingida>, modo: ModoGrafico): ByteArray {
        val doc = PdfDocument()
        val paginas = mutableListOf<(Canvas) -> Unit>()

        // --- Página 1: parâmetros e gráfico
        val parametros = ExportacaoSimulador.parametros(r, metas, modo)
        paginas += { c -> primeiraPagina(c, r, metas, modo, parametros) }

        // --- Resumo anual
        val anual = tabelaAnual(r)
        paginarTabela("Resumo anual", anual).forEach { paginas += it }

        // --- Mês a mês
        val pl = ExportacaoSimulador.planilha(r)
        val mensal = Tabela(
            pl.cabecalho,
            pl.linhas.map { linha -> linha.mapIndexed { k, v -> if (k < pl.colunasTexto || v !is Double) v.toString() else Formatos.moeda(v) } },
            pl.colunasTexto,
        )
        paginarTabela("Mês a mês", mensal).forEach { paginas += it }

        val total = paginas.size
        paginas.forEachIndexed { i, desenhar ->
            val pagina = doc.startPage(PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), i + 1).create())
            desenhar(pagina.canvas)
            rodape(pagina.canvas, i + 1, total)
            doc.finishPage(pagina)
        }
        val saida = ByteArrayOutputStream()
        doc.writeTo(saida)
        doc.close()
        return saida.toByteArray()
    }

    private fun rodape(c: Canvas, n: Int, total: Int) {
        val p = pincel(7f, COR_RODAPE)
        c.drawText("Simulação educativa, não é recomendação de investimento. Não considera IR, IOF ou taxas.", M, H - 20, p)
        val t = "$n/$total"
        c.drawText(t, W - M - p.measureText(t), H - 20, p)
    }

    private fun primeiraPagina(
        c: Canvas,
        r: ResultadoSimulacao,
        metas: List<MetaAtingida>,
        modo: ModoGrafico,
        parametros: List<Pair<String, String>>,
    ) {
        // Faixa escura com título
        c.drawRect(0f, 0f, W, 64f, Paint().apply { color = COR_FUNDO })
        c.drawText("Simulador de Investimentos", M, 38f, pincel(16f, COR_LARANJA, negrito = true))
        val data = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        val direita = "InvestForce · gerado em $data"
        val pd = pincel(9f, COR_CINZA)
        c.drawText(direita, W - M - pd.measureText(direita), 38f, pd)

        // Parâmetros: rótulo em negrito à esquerda, valor com quebra de linha
        val rotulo = pincel(9f, COR_TEXTO, negrito = true)
        val valor = pincel(9f, COR_TEXTO)
        var y = 90f
        parametros.forEach { (k, v) ->
            val linhasK = quebrar(k, rotulo, 144f)
            val linhasV = quebrar(v, valor, W - 2 * M - 156f)
            val n = max(linhasK.size, linhasV.size)
            linhasK.forEachIndexed { i, s -> c.drawText(s, M, y + i * 11f, rotulo) }
            linhasV.forEachIndexed { i, s -> c.drawText(s, M + 156f, y + i * 11f, valor) }
            y += n * 11f + 5f
        }

        // Legenda e gráfico
        y += 8f
        val legenda = (if (modo == ModoGrafico.RENDA) "Rendimento do mês (juros gerados no mês) · " else "Laranja: saldo · Azul: total investido · Tracejado: metas · ") +
            ExportacaoSimulador.textoBase(r.parametros)
        c.drawText(legenda, M, y, pincel(8f, 0xFF787878.toInt()))
        val larguraGrafico = W - 2 * M
        val alturaGrafico = min(larguraGrafico * 0.55f, H - 50f - (y + 8f))
        if (alturaGrafico > 120f) {
            desenharGrafico(c, RectF(M, y + 8f, M + larguraGrafico, y + 8f + alturaGrafico), r, metas, modo)
        }
    }

    /** Gráfico desenhado direto no PDF, nas cores do app, sobre fundo #141414. */
    private fun desenharGrafico(c: Canvas, area: RectF, r: ResultadoSimulacao, metas: List<MetaAtingida>, modo: ModoGrafico) {
        c.drawRect(area, Paint().apply { color = 0xFF141414.toInt() })
        val real = r.parametros.real
        val linhas = r.linhas
        val total = linhas.size - 1
        if (total <= 0) return
        val esq = area.left + 54f
        val dir = area.right - 10f
        val topo = area.top + 20f
        val base = area.bottom - 20f

        val principal = linhas.map { SimuladorCalculo.valorSerie(it, modo, real) }
        val investido = if (modo == ModoGrafico.SALDO) linhas.map { SimuladorCalculo.exibido(it.investido, it, real) } else null
        val inicio = if (modo == ModoGrafico.RENDA) 1 else 0
        var maxSerie = principal.drop(inicio).maxOrNull() ?: 0.0
        investido?.let { maxSerie = max(maxSerie, it.max()) }
        val minSerie = min(0.0, principal.drop(inicio).minOrNull() ?: 0.0)
        val noEixo = metas.filter { it.valor <= maxSerie * 1.6 }
        val maxBruto = max(maxSerie, noEixo.maxOfOrNull { it.valor } ?: 0.0).let { if (it <= 0) 1.0 else it }
        val passo = passoBonito(maxBruto - minSerie)
        val yMax = ceil(maxBruto / passo) * passo
        val yMin = floor(minSerie / passo) * passo
        fun x(m: Int) = esq + (dir - esq) * m / total
        fun y(v: Double) = (base - (base - topo) * ((v - yMin) / (yMax - yMin))).toFloat()

        val grade = Paint().apply { color = 0xFF232323.toInt(); strokeWidth = 0.6f }
        val eixo = pincel(7f, COR_CINZA)
        var marca = yMin
        while (marca <= yMax + passo / 2) {
            val py = y(marca)
            c.drawLine(esq, py, dir, py, grade)
            val t = Formatos.compacto(marca)
            c.drawText(t, esq - 5f - eixo.measureText(t), py + 2.5f, eixo)
            marca += passo
        }
        val passoX = SimuladorCalculo.passoEixoX(total)
        var mx = 0
        while (mx <= total) {
            val t = SimuladorCalculo.idadeNoMes(r.parametros, mx)?.toString() ?: "${mx / 12}a"
            c.drawText(t, (x(mx) - eixo.measureText(t) / 2).coerceAtMost(area.right - eixo.measureText(t)), base + 12f, eixo)
            mx += passoX
        }

        fun serie(valores: List<Double>, cor: Int, alfa: Int) {
            val linha = Path()
            for (m in inicio..total) {
                if (m == inicio) linha.moveTo(x(m), y(valores[m])) else linha.lineTo(x(m), y(valores[m]))
            }
            val zero = y(0.0.coerceIn(yMin, yMax))
            val preenchida = Path(linha).apply { lineTo(x(total), zero); lineTo(x(inicio), zero); close() }
            c.drawPath(preenchida, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cor; this.alpha = alfa; style = Paint.Style.FILL })
            c.drawPath(linha, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cor; style = Paint.Style.STROKE; strokeWidth = 1.4f })
        }
        serie(principal, 0xFFE0682A.toInt(), 56)
        investido?.let { serie(it, 0xFF3B88D6.toInt(), 46) }

        // Divisões de etapa
        if (r.iniciosEtapas.size > 1) {
            val divisao = Paint().apply { color = 0xFF4A4A4A.toInt(); strokeWidth = 0.8f }
            r.iniciosEtapas.forEachIndexed { k, m ->
                if (k > 0) c.drawLine(x(m), topo, x(m), base, divisao)
                val prox = if (k + 1 < r.iniciosEtapas.size) x(r.iniciosEtapas[k + 1]) else dir
                val rot = when {
                    prox - x(m) >= 46 -> "Etapa ${k + 1}"
                    prox - x(m) >= 18 -> "E${k + 1}"
                    else -> ""
                }
                if (rot.isNotEmpty()) c.drawText(rot, x(m) + 3f, topo - 6f, eixo)
            }
        }

        // Metas
        val tracejado = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COR_PESSEGO; alpha = 140; style = Paint.Style.STROKE; strokeWidth = 1f
            pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f)
        }
        val rotMeta = pincel(7f, 0xFFBDBDBD.toInt())
        val acima = metas.filter { y(it.valor) < topo - 1 }
        if (acima.isNotEmpty()) {
            val t = "↑ acima do gráfico: " + acima.joinToString(", ") { "Meta ${it.indice + 1} · ${Formatos.compacto(it.valor)}" }
            c.drawText(t, dir - eixo.measureText(t), area.top + 10f, eixo)
        }
        metas.forEach { m ->
            val py = y(m.valor)
            if (py < topo - 1 || py > base + 1) return@forEach
            c.drawPath(Path().apply { moveTo(esq, py); lineTo(dir, py) }, tracejado)
            c.drawText("Meta ${m.indice + 1} · ${Formatos.compacto(m.valor)}", esq + 4f, py - 3f, rotMeta)
            val l = m.linha ?: return@forEach
            val px = x(l.m)
            c.drawPath(Path().apply { moveTo(px, py); lineTo(px, base) }, tracejado)
            c.drawCircle(px, py, 3.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COR_PESSEGO })
            val idade = SimuladorCalculo.idadeNoMes(r.parametros, l.m)
            val t = SimuladorCalculo.duracaoCurta(l.m) + (idade?.let { " · $it anos" } ?: "")
            val branco = pincel(7f, 0xFFEDEDED.toInt())
            c.drawText(t, min(px + 5f, dir - branco.measureText(t)), py + 10f, branco)
        }
    }

    /** Resumo anual com as mesmas colunas da tabela do app. */
    private fun tabelaAnual(r: ResultadoSimulacao): Tabela {
        val p = r.parametros
        val titulos = buildList {
            add("Ano"); add("Data")
            if (p.idade != null) add("Idade")
            if (p.etapas.size > 1) add("Etapa")
            add("Aportes no ano")
            if (p.temInflacao) add("Aportes (valores de hoje)")
            add("Juros no ano"); add("Total investido"); add("Juros acumulados"); add("Saldo")
        }
        val linhas = SimuladorCalculo.tabelaAnual(r).map { l ->
            buildList {
                add(l.numero.toString()); add(l.data.rotulo())
                if (p.idade != null) add(l.idade.toString())
                if (p.etapas.size > 1) add(l.etapa.toString())
                add(Formatos.moeda(l.aporte))
                if (p.temInflacao) add(Formatos.moeda(l.aporteReal))
                add(Formatos.moeda(l.juros)); add(Formatos.moeda(l.investido))
                add(Formatos.moeda(l.jurosAcumulados)); add(Formatos.moeda(l.saldo))
            }
        }
        val textos = 2 + (if (p.idade != null) 1 else 0) + (if (p.etapas.size > 1) 1 else 0)
        return Tabela(titulos, linhas, textos)
    }

    /** Divide a tabela em páginas, repetindo o cabeçalho em cada uma. */
    private fun paginarTabela(titulo: String, t: Tabela): List<(Canvas) -> Unit> {
        val tamanho = 6.5f
        val fonte = pincel(tamanho, COR_TEXTO)
        val fonteCab = pincel(tamanho, COR_PESSEGO, negrito = true)
        val util = W - 2 * M
        // Colunas de texto estreitas; o resto divide o espaço igualmente
        val largTexto = t.titulos.take(t.textoAEsquerda).map { if (it == "Data") 42f else 28f }
        val largDinheiro = (util - largTexto.sum()) / (t.titulos.size - t.textoAEsquerda)
        val larguras = largTexto + List(t.titulos.size - t.textoAEsquerda) { largDinheiro }
        val linhasCab = t.titulos.mapIndexed { i, s -> quebrar(s, fonteCab, larguras[i] - 4f) }
        val alturaCab = linhasCab.maxOf { it.size } * 8f + 6f
        val alturaLinha = 10f
        val inicioTabela = M + 14f
        val porPagina = ((H - 40f - inicioTabela - alturaCab) / alturaLinha).toInt()

        return t.linhas.chunked(porPagina).mapIndexed { indicePagina, linhas ->
            { c: Canvas ->
                if (indicePagina == 0) c.drawText(titulo, M, M, pincel(11f, COR_TEXTO, negrito = true))
                var y = inicioTabela
                c.drawRect(M, y, M + util, y + alturaCab, Paint().apply { color = COR_CAB_FUNDO })
                var x = M
                linhasCab.forEachIndexed { i, ls ->
                    ls.forEachIndexed { j, s ->
                        val px = if (i < t.textoAEsquerda) x + 2f else x + larguras[i] - 2f - fonteCab.measureText(s)
                        c.drawText(s, px, y + 9f + j * 8f, fonteCab)
                    }
                    x += larguras[i]
                }
                y += alturaCab
                linhas.forEachIndexed { k, linha ->
                    if (k % 2 == 1) c.drawRect(M, y, M + util, y + alturaLinha, Paint().apply { color = COR_ZEBRA })
                    var cx = M
                    linha.forEachIndexed { i, s ->
                        val px = if (i < t.textoAEsquerda) cx + 2f else cx + larguras[i] - 2f - fonte.measureText(s)
                        c.drawText(s, px, y + 7.2f, fonte)
                        cx += larguras[i]
                    }
                    y += alturaLinha
                }
            }
        }
    }
}
