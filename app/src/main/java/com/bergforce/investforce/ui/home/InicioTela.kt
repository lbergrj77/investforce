package com.bergforce.investforce.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bergforce.investforce.BuildConfig
import com.bergforce.investforce.ui.componentes.Logo
import com.bergforce.investforce.ui.theme.Cores
import com.bergforce.investforce.ui.theme.EstiloRotulo
import com.bergforce.investforce.ui.theme.Inter

/** Fundo das ilustrações dos cartões, um tom entre o fundo e a superfície. */
private val FundoIlustracao = Color(0xFF111111)

/**
 * Tela inicial no estilo "Vitrine": título grande e um cartão por ferramenta,
 * cada um com uma miniatura do gráfico e um botão de ação.
 */
@Composable
fun InicioTela(
    abrirSimulador: () -> Unit,
    abrirComparador: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Logo(tamanho = 16.sp)
            Text(
                "Planeje e compare\nseus investimentos.",
                fontFamily = Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                lineHeight = 32.sp,
                letterSpacing = (-0.8).sp,
                color = Cores.Texto,
            )
            Text(
                "As ferramentas do bergforce.com, agora no seu celular.",
                style = MaterialTheme.typography.bodyMedium,
                color = Cores.TextoApagado,
            )
        }

        CartaoVitrine(
            rotulo = "PLANEJAR",
            titulo = "Simulador de Investimentos",
            resumo = "Aportes, etapas, inflação e metas. Veja em que mês cada meta é atingida.",
            textoBotao = "Simular agora",
            botaoCheio = true,
            alturaIlustracao = 96,
            ilustracao = { desenharMiniaturaSimulador() },
            aoTocar = abrirSimulador,
        )

        CartaoVitrine(
            rotulo = "COMPARAR",
            titulo = "Comparador de Investimentos",
            resumo = "CDB, LCI/LCA, Tesouro e poupança lado a lado, já sem IR e custos.",
            textoBotao = "Comparar",
            botaoCheio = false,
            alturaIlustracao = 72,
            ilustracao = { desenharMiniaturaComparador() },
            aoTocar = abrirComparador,
        )

        Spacer(Modifier.height(8.dp))
        Text(
            "Conteúdo educativo, não é recomendação de investimento.\nbergforce.com · versão ${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.bodySmall,
            color = Cores.TextoMaisApagado,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CartaoVitrine(
    rotulo: String,
    titulo: String,
    resumo: String,
    textoBotao: String,
    botaoCheio: Boolean,
    alturaIlustracao: Int,
    ilustracao: DrawScope.() -> Unit,
    aoTocar: () -> Unit,
) {
    Card(
        onClick = aoTocar,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Cores.Superficie, contentColor = Cores.Texto),
        border = BorderStroke(1.dp, Cores.Linha),
        modifier = Modifier.fillMaxWidth(),
    ) {
        // Miniatura decorativa: o TalkBack lê só o texto do cartão.
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(alturaIlustracao.dp)
                .background(FundoIlustracao)
                .clearAndSetSemantics { },
            onDraw = ilustracao,
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 16.dp),
        ) {
            Text(rotulo, style = EstiloRotulo.copy(fontSize = 10.sp, color = Cores.Pessego))
            Text(titulo, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Cores.Texto)
            Text(resumo, style = MaterialTheme.typography.bodyMedium, color = Cores.TextoApagado)
            Spacer(Modifier.height(6.dp))
            val formato = RoundedCornerShape(50)
            val espaco = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
            if (botaoCheio) {
                Button(
                    onClick = aoTocar,
                    shape = formato,
                    contentPadding = espaco,
                    colors = ButtonDefaults.buttonColors(containerColor = Cores.Laranja, contentColor = Cores.Fundo),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(textoBotao, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
            } else {
                OutlinedButton(
                    onClick = aoTocar,
                    shape = formato,
                    contentPadding = espaco,
                    border = BorderStroke(1.dp, Cores.Borda),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Cores.Texto),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(textoBotao, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
            }
        }
    }
}

/** Saldo (curva laranja com área), total investido (reta azul) e uma meta tracejada com marcador. */
private fun DrawScope.desenharMiniaturaSimulador() {
    // Desenho feito numa grade de 350 × 110, esticada para o tamanho real.
    val sx = size.width / 350f
    val sy = size.height / 110f
    fun p(x: Float, y: Float) = Offset(x * sx, y * sy)

    val curva = Path().apply {
        moveTo(p(0f, 96f).x, p(0f, 96f).y)
        cubicTo(60f * sx, 92f * sy, 90f * sx, 84f * sy, 130f * sx, 72f * sy)
        cubicTo(170f * sx, 60f * sy, 200f * sx, 58f * sy, 240f * sx, 40f * sy)
        cubicTo(280f * sx, 24f * sy, 310f * sx, 18f * sy, 350f * sx, 10f * sy)
    }
    val area = Path().apply {
        addPath(curva)
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(area, Cores.Laranja.copy(alpha = 0.16f))
    drawLine(Cores.SerieInvestido, p(0f, 98f), p(350f, 62f), strokeWidth = 2.dp.toPx())
    drawPath(curva, Cores.SerieSaldo, style = Stroke(width = 3.dp.toPx()))
    drawLine(
        Cores.Pessego.copy(alpha = 0.55f),
        p(0f, 36f),
        p(350f, 36f),
        strokeWidth = 1.5.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())),
    )
    drawCircle(Cores.Pessego, radius = 5.dp.toPx(), center = p(262f, 36f))
}

/** Barras nas cores das séries do Comparador. */
private fun DrawScope.desenharMiniaturaComparador() {
    val sx = size.width / 350f
    val sy = size.height / 90f
    val alturas = listOf(68f, 54f, 60f, 42f, 34f)
    alturas.forEachIndexed { i, h ->
        val x = (40f + i * 60f) * sx
        drawRoundRect(
            color = Cores.SeriesComparador[i],
            topLeft = Offset(x, (90f - h) * sy),
            size = Size(34f * sx, h * sy),
            cornerRadius = CornerRadius(6.dp.toPx()),
        )
    }
}
