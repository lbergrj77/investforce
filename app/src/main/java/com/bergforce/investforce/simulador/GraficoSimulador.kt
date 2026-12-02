package com.bergforce.investforce.simulador

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bergforce.investforce.ui.theme.Cores
import com.bergforce.investforce.ui.theme.JetBrainsMono
import com.bergforce.investforce.util.Formatos
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Cinza das divisões de etapa, como no site. */
private val CorDivisaoEtapa = Color(0xFF4A4A4A)
private val CorRotuloMeta = Color(0xFFBDBDBD)

/** Escala "bonita" para o eixo Y: passo de 1, 2 ou 5 × 10^n. */
internal fun passoBonito(amplitude: Double, marcas: Int = 5): Double {
    if (amplitude <= 0) return 1.0
    val bruto = amplitude / marcas
    val potencia = 10.0.pow(floor(log10(bruto)))
    val n = bruto / potencia
    val fator = when {
        n <= 1 -> 1.0
        n <= 2 -> 2.0
        n <= 5 -> 5.0
        else -> 10.0
    }
    return fator * potencia
}

/**
 * Gráfico do Simulador desenhado em Canvas.
 * Modo saldo: área "Saldo" (laranja) e área "Total investido" (azul).
 * Modo rendimento: área com os juros de cada mês.
 * Mostra as divisões de etapa, as metas (linha tracejada + marcador onde foram atingidas)
 * e uma linha vertical no mês tocado.
 */
@Composable
fun GraficoSimulador(
    resultado: ResultadoSimulacao,
    modo: ModoGrafico,
    metas: List<MetaAtingida>,
    mesSelecionado: Int?,
    aoSelecionarMes: (Int) -> Unit,
    resumoAcessivel: String,
    modifier: Modifier = Modifier,
) {
    val medidor = rememberTextMeasurer()
    val estiloEixo = remember { TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, color = Cores.TextoApagado) }
    val estiloMeta = remember { TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, color = CorRotuloMeta) }
    val estiloMarcador = remember { TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, color = Cores.Texto) }
    val total = resultado.linhas.size - 1

    // Converte a posição do toque no mês mais próximo. Usa as mesmas margens do desenho.
    fun mesNaPosicao(x: Float, largura: Float, margemEsq: Float, margemDir: Float): Int {
        val util = largura - margemEsq - margemDir
        if (util <= 0 || total <= 0) return 0
        return (((x - margemEsq) / util) * total).roundToInt().coerceIn(0, total)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(260.dp)
            .semantics { contentDescription = resumoAcessivel }
            .pointerInput(resultado, modo) {
                val esq = 58.dp.toPx()
                val dir = 8.dp.toPx()
                detectTapGestures { p -> aoSelecionarMes(mesNaPosicao(p.x, size.width.toFloat(), esq, dir)) }
            }
            .pointerInput(resultado, modo) {
                val esq = 58.dp.toPx()
                val dir = 8.dp.toPx()
                detectDragGestures { mudanca, _ -> aoSelecionarMes(mesNaPosicao(mudanca.position.x, size.width.toFloat(), esq, dir)) }
            },
    ) {
        desenharGrafico(resultado, modo, metas, mesSelecionado, medidor, estiloEixo, estiloMeta, estiloMarcador)
    }
}

private fun DrawScope.desenharGrafico(
    r: ResultadoSimulacao,
    modo: ModoGrafico,
    metas: List<MetaAtingida>,
    mesSelecionado: Int?,
    medidor: TextMeasurer,
    estiloEixo: TextStyle,
    estiloMeta: TextStyle,
    estiloMarcador: TextStyle,
) {
    val real = r.parametros.real
    val linhas = r.linhas
    val total = linhas.size - 1
    if (total <= 0) return

    val esq = 58.dp.toPx()
    val dir = 8.dp.toPx()
    val topo = 22.dp.toPx()
    val base = size.height - 22.dp.toPx()
    val largura = size.width - esq - dir
    val altura = base - topo

    // Séries
    val principal = linhas.map { SimuladorCalculo.valorSerie(it, modo, real) }
    val investido = if (modo == ModoGrafico.SALDO) linhas.map { SimuladorCalculo.exibido(it.investido, it, real) } else null
    // No modo rendimento o mês 0 não tem juros: a série começa no mês 1
    val inicioSerie = if (modo == ModoGrafico.RENDA) 1 else 0

    var maxSerie = principal.drop(inicioSerie).maxOrNull() ?: 0.0
    investido?.let { maxSerie = max(maxSerie, it.max()) }
    val minSerie = min(0.0, principal.drop(inicioSerie).minOrNull() ?: 0.0)
    // Metas até 1,6× o máximo esticam o eixo; acima disso aparecem como "acima do gráfico"
    val metasNoEixo = metas.filter { it.valor <= maxSerie * 1.6 }
    val maxEixoBruto = max(maxSerie, metasNoEixo.maxOfOrNull { it.valor } ?: 0.0).let { if (it <= 0) 1.0 else it }
    val passo = passoBonito(maxEixoBruto - minSerie)
    val yMax = ceil(maxEixoBruto / passo) * passo
    val yMin = floor(minSerie / passo) * passo

    fun x(m: Int) = esq + largura * m / total
    fun y(v: Double) = (base - altura * ((v - yMin) / (yMax - yMin))).toFloat()

    // Grade horizontal e rótulos do eixo Y
    var marca = yMin
    while (marca <= yMax + passo / 2) {
        val py = y(marca)
        drawLine(Cores.Linha, Offset(esq, py), Offset(esq + largura, py), strokeWidth = 1f)
        val t = medidor.measure(Formatos.compacto(marca), estiloEixo)
        drawText(t, topLeft = Offset(esq - t.size.width - 6.dp.toPx(), py - t.size.height / 2))
        marca += passo
    }

    // Eixo X: marcas a cada 12/24/60/120 meses; rótulo = idade, se houver, ou anos
    val passoX = SimuladorCalculo.passoEixoX(total)
    var mx = 0
    while (mx <= total) {
        val idade = SimuladorCalculo.idadeNoMes(r.parametros, mx)
        val rotulo = idade?.toString() ?: "${mx / 12}a"
        val t = medidor.measure(rotulo, estiloEixo)
        val px = (x(mx) - t.size.width / 2).coerceIn(esq - 4.dp.toPx(), size.width - t.size.width.toFloat())
        drawText(t, topLeft = Offset(px, base + 5.dp.toPx()))
        mx += passoX
    }

    // Áreas e linhas
    fun area(valores: List<Double>, cor: Color, alfa: Float) {
        val linha = Path()
        for (m in inicioSerie..total) {
            val px = x(m)
            val py = y(valores[m])
            if (m == inicioSerie) linha.moveTo(px, py) else linha.lineTo(px, py)
        }
        val preenchida = Path().apply {
            addPath(linha)
            lineTo(x(total), y(0.0.coerceIn(yMin, yMax)))
            lineTo(x(inicioSerie), y(0.0.coerceIn(yMin, yMax)))
            close()
        }
        drawPath(preenchida, cor.copy(alpha = alfa))
        drawPath(linha, cor, style = Stroke(width = 2.dp.toPx()))
    }
    area(principal, Cores.SerieSaldo, 0.22f)
    investido?.let { area(it, Cores.SerieInvestido, 0.18f) }

    // Divisões entre etapas
    val inicios = r.iniciosEtapas
    if (inicios.size > 1) {
        inicios.forEachIndexed { k, m ->
            val px = x(m)
            if (k > 0) drawLine(CorDivisaoEtapa, Offset(px, topo), Offset(px, base), strokeWidth = 1.dp.toPx())
            val proximo = if (k + 1 < inicios.size) x(inicios[k + 1]) else esq + largura
            val larguraTrecho = (proximo - px) / density
            val rotulo = when {
                larguraTrecho >= 62 -> "Etapa ${k + 1}"
                larguraTrecho >= 24 -> "E${k + 1}"
                else -> ""
            }
            if (rotulo.isNotEmpty()) drawText(medidor.measure(rotulo, estiloEixo), topLeft = Offset(px + 4.dp.toPx(), topo - 18.dp.toPx()))
        }
    }

    // Metas acima do gráfico
    val acima = metas.filter { y(it.valor) < topo - 1 }
    if (acima.isNotEmpty()) {
        val texto = "↑ acima: " + acima.joinToString(", ") { "Meta ${it.indice + 1} · ${Formatos.compacto(it.valor)}" }
        val t = medidor.measure(texto, estiloEixo)
        drawText(t, topLeft = Offset(size.width - dir - t.size.width, if (inicios.size > 1) topo - 4.dp.toPx() else topo - 18.dp.toPx()))
    }

    // Metas: linha tracejada, rótulo e marcador onde foram atingidas
    val tracejado = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
    metas.forEach { meta ->
        val py = y(meta.valor)
        if (py < topo - 1 || py > base + 1) return@forEach
        drawLine(Cores.Pessego.copy(alpha = 0.55f), Offset(esq, py), Offset(esq + largura, py), strokeWidth = 1.5.dp.toPx(), pathEffect = tracejado)
        val rotulo = medidor.measure("Meta ${meta.indice + 1} · ${Formatos.compacto(meta.valor)}", estiloMeta)
        drawText(rotulo, topLeft = Offset(esq + 6.dp.toPx(), py - rotulo.size.height - 3.dp.toPx()))
        val linha = meta.linha ?: return@forEach
        val px = x(linha.m)
        drawLine(Cores.Pessego.copy(alpha = 0.35f), Offset(px, py), Offset(px, base), strokeWidth = 1.5.dp.toPx(), pathEffect = tracejado)
        drawCircle(Cores.Pessego, radius = 5.5.dp.toPx(), center = Offset(px, py))
        drawCircle(Cores.Superficie, radius = 5.5.dp.toPx(), center = Offset(px, py), style = Stroke(2.dp.toPx()))
        val idade = SimuladorCalculo.idadeNoMes(r.parametros, linha.m)
        val texto = SimuladorCalculo.duracaoCurta(linha.m) + (idade?.let { " · $it anos" } ?: "")
        val t = medidor.measure(texto, estiloMarcador)
        val tx = min(px + 8.dp.toPx(), esq + largura - t.size.width - 2.dp.toPx())
        drawText(t, topLeft = Offset(tx, py + 6.dp.toPx()))
    }

    // Mês tocado
    if (mesSelecionado != null && mesSelecionado in 0..total) {
        val px = x(mesSelecionado)
        drawLine(Cores.Texto.copy(alpha = 0.5f), Offset(px, topo), Offset(px, base), strokeWidth = 1.dp.toPx())
        if (mesSelecionado >= inicioSerie) {
            drawCircle(Cores.SerieSaldo, radius = 4.dp.toPx(), center = Offset(px, y(principal[mesSelecionado])))
        }
        investido?.let { drawCircle(Cores.SerieInvestido, radius = 4.dp.toPx(), center = Offset(px, y(it[mesSelecionado]))) }
    }

    // Eixo base
    drawLine(Cores.Borda, Offset(esq, base), Offset(esq + largura, base), strokeWidth = 1f)
    if (abs(yMin) > 0) drawLine(Cores.Borda, Offset(esq, y(0.0)), Offset(esq + largura, y(0.0)), strokeWidth = 1f)
}
