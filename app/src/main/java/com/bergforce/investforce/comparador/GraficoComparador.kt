package com.bergforce.investforce.comparador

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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bergforce.investforce.ui.theme.Cores
import com.bergforce.investforce.ui.theme.JetBrainsMono
import com.bergforce.investforce.util.Formatos
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

private val CorInvestido = Color(0xFF5E5E5E)

private fun passo(amplitude: Double): Double {
    if (amplitude <= 0) return 1.0
    val bruto = amplitude / 5
    val p = 10.0.pow(floor(log10(bruto)))
    val n = bruto / p
    return (if (n <= 1) 1.0 else if (n <= 2) 2.0 else if (n <= 5) 5.0 else 10.0) * p
}

/** Cor fixa do investimento (índice na paleta do Comparador). */
fun corDoInvestimento(cor: Int): Color = Cores.SeriesComparador[cor.coerceIn(0, Cores.SeriesComparador.lastIndex)]

/**
 * "Valor líquido ao longo do tempo": uma linha por investimento e o total investido
 * tracejado em cinza. Toque ou arraste para ver um mês.
 */
@Composable
fun GraficoComparador(
    resultados: List<ResultadoInvestimento>,
    meses: Int,
    mesSelecionado: Int?,
    aoSelecionarMes: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val medidor = rememberTextMeasurer()
    val estilo = remember { TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, color = Cores.TextoApagado) }
    val esqDp = 56.dp
    val dirDp = 8.dp

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp)
            .semantics {
                contentDescription = "Gráfico do valor líquido ao longo de ${ComparadorCalculo.prazoTexto(meses)}. " +
                    resultados.joinToString("; ") { "${it.investimento.nome}: ${Formatos.moeda(it.liquido)} no fim" }
            }
            .pointerInput(resultados) {
                detectTapGestures { p ->
                    val e = esqDp.toPx(); val d = dirDp.toPx()
                    aoSelecionarMes((((p.x - e) / (size.width - e - d)) * meses).roundToInt().coerceIn(0, meses))
                }
            }
            .pointerInput(resultados) {
                detectDragGestures { ch, _ ->
                    val e = esqDp.toPx(); val d = dirDp.toPx()
                    aoSelecionarMes((((ch.position.x - e) / (size.width - e - d)) * meses).roundToInt().coerceIn(0, meses))
                }
            },
    ) {
        if (resultados.isEmpty() || meses <= 0) return@Canvas
        val esq = esqDp.toPx()
        val dir = dirDp.toPx()
        val topo = 8.dp.toPx()
        val base = size.height - 22.dp.toPx()
        val largura = size.width - esq - dir
        val investido = resultados.first().investidoPorMes

        val todos = resultados.flatMap { it.liquidoPorMes } + investido
        val minV = todos.min()
        val maxV = todos.max().let { if (it <= minV) minV + 1 else it }
        val st = passo(maxV - minV)
        val yMin = floor(minV / st) * st
        val yMax = ceil(maxV / st) * st
        fun x(m: Int) = esq + largura * m / meses
        fun y(v: Double) = (base - (base - topo) * ((v - yMin) / (yMax - yMin))).toFloat()

        var marca = yMin
        while (marca <= yMax + st / 2) {
            val py = y(marca)
            drawLine(Color(0xFF1F1F1F), Offset(esq, py), Offset(esq + largura, py), 1f)
            val t = medidor.measure(Formatos.compactoComparador(marca), estilo)
            drawText(t, topLeft = Offset(esq - t.size.width - 6.dp.toPx(), py - t.size.height / 2))
            marca += st
        }
        // Eixo X: a cada 3, 12, 24 ou 60 meses; "Nm" até 2 anos, depois "Na"
        val passoX = when {
            meses <= 24 -> 3
            meses <= 120 -> 12
            meses <= 360 -> 24
            else -> 60
        }
        var m = 0
        while (m <= meses) {
            val rot = if (m == 0) "0" else if (meses <= 24) "${m}m" else "${m / 12}a"
            val t = medidor.measure(rot, estilo)
            drawText(t, topLeft = Offset((x(m) - t.size.width / 2).coerceAtMost(size.width - t.size.width), base + 5.dp.toPx()))
            m += passoX
        }

        // Total investido tracejado
        val tracejado = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
        val pInv = Path().apply { investido.forEachIndexed { i, v -> if (i == 0) moveTo(x(i), y(v)) else lineTo(x(i), y(v)) } }
        drawPath(pInv, CorInvestido, style = Stroke(1.5.dp.toPx(), pathEffect = tracejado))

        resultados.forEach { r ->
            val p = Path().apply { r.liquidoPorMes.forEachIndexed { i, v -> if (i == 0) moveTo(x(i), y(v)) else lineTo(x(i), y(v)) } }
            drawPath(p, corDoInvestimento(r.investimento.cor), style = Stroke(2.dp.toPx()))
        }

        if (mesSelecionado != null && mesSelecionado in 0..meses) {
            val px = x(mesSelecionado)
            drawLine(Cores.Texto.copy(alpha = 0.5f), Offset(px, topo), Offset(px, base), 1.dp.toPx())
            resultados.forEach { r ->
                drawCircle(corDoInvestimento(r.investimento.cor), 4.dp.toPx(), Offset(px, y(r.liquidoPorMes[mesSelecionado])))
            }
        }
        drawLine(Cores.Borda, Offset(esq, base), Offset(esq + largura, base), 1f)
    }
}
