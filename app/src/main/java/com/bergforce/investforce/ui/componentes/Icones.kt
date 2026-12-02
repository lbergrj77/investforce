package com.bergforce.investforce.ui.componentes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bergforce.investforce.ui.theme.Cores

/*
 * Ícones desenhados com Canvas, para não depender da biblioteca de ícones do Material.
 * Todos usam uma grade de 24 × 24, como os SVGs do site.
 */

/** Seta "voltar" (chevron para a esquerda), igual à do site. */
@Composable
fun IconeVoltar(modifier: Modifier = Modifier, cor: Color = Cores.Laranja, tamanho: Dp = 24.dp) {
    Canvas(modifier.size(tamanho)) {
        val u = size.width / 24f
        val caminho = Path().apply {
            moveTo(15f * u, 6f * u)
            lineTo(9f * u, 12f * u)
            lineTo(15f * u, 18f * u)
        }
        drawPath(caminho, cor, style = Stroke(2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Seta "avançar" (chevron para a direita), usada nos cartões da tela inicial. */
@Composable
fun IconeAvancar(modifier: Modifier = Modifier, cor: Color = Cores.TextoApagado, tamanho: Dp = 20.dp) {
    Canvas(modifier.size(tamanho)) {
        val u = size.width / 24f
        val caminho = Path().apply {
            moveTo(9f * u, 6f * u)
            lineTo(15f * u, 12f * u)
            lineTo(9f * u, 18f * u)
        }
        drawPath(caminho, cor, style = Stroke(2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Ícone do Simulador: linha subindo com área por baixo. */
@Composable
fun IconeSimulador(modifier: Modifier = Modifier, cor: Color = Cores.Laranja, tamanho: Dp = 28.dp) {
    Canvas(modifier.size(tamanho)) {
        val u = size.width / 24f
        val pontos = listOf(3f to 18f, 8f to 13f, 12f to 15f, 16f to 9f, 21f to 5f)
        val linha = Path().apply {
            pontos.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * u, y * u) else lineTo(x * u, y * u) }
        }
        val area = Path().apply {
            addPath(linha)
            lineTo(21f * u, 21f * u)
            lineTo(3f * u, 21f * u)
            close()
        }
        drawPath(area, cor.copy(alpha = 0.18f))
        drawPath(linha, cor, style = Stroke(2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(cor, radius = 1.6f * u, center = Offset(21f * u, 5f * u))
    }
}

/** Ícone do Comparador: barras lado a lado de alturas diferentes. */
@Composable
fun IconeComparador(modifier: Modifier = Modifier, cor: Color = Cores.Laranja, tamanho: Dp = 28.dp) {
    Canvas(modifier.size(tamanho)) {
        val u = size.width / 24f
        val barras = listOf(
            Triple(5f, 13f, cor.copy(alpha = 0.45f)),
            Triple(10f, 8f, cor.copy(alpha = 0.7f)),
            Triple(15f, 4f, cor),
            Triple(20f, 10f, cor.copy(alpha = 0.55f)),
        )
        barras.forEach { (x, topo, c) ->
            drawLine(c, Offset(x * u, 21f * u), Offset(x * u, topo * u), strokeWidth = 3f * u, cap = StrokeCap.Round)
        }
    }
}

/** Três pontinhos verticais (menu "mais opções"). */
@Composable
fun IconeMais(modifier: Modifier = Modifier, cor: Color = Cores.Texto, tamanho: Dp = 24.dp) {
    Canvas(modifier.size(tamanho)) {
        val u = size.width / 24f
        listOf(5f, 12f, 19f).forEach { y -> drawCircle(cor, radius = 1.8f * u, center = Offset(12f * u, y * u)) }
    }
}
