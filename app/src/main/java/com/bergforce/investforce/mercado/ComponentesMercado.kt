package com.bergforce.investforce.mercado

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bergforce.investforce.mercado.dados.AtualizacaoEntity
import com.bergforce.investforce.ui.theme.Cores
import com.bergforce.investforce.ui.theme.EstiloRotulo
import com.bergforce.investforce.ui.theme.Inter
import com.bergforce.investforce.ui.theme.JetBrainsMono
import com.bergforce.investforce.util.Formatos

/** Rodapé obrigatório das duas ferramentas de ações. */
const val TEXTO_INFORMATIVO = "Informativo; não é recomendação de investimento."

val CorAlerta = Color(0xFFE5A03A)
val CorPositivo = Color(0xFF199E70)
val CorNegativo = Color(0xFFD5604A)

/**
 * Data e hora da última atualização, botão "Atualizar agora" e o andamento da busca.
 * No Android 13 ou mais novo, o primeiro toque pede a permissão de notificação.
 */
@Composable
fun CabecalhoAtualizacao(
    ultima: AtualizacaoEntity?,
    ultimaTentativa: AtualizacaoEntity?,
    busca: EstadoBusca,
    aoAtualizar: () -> Unit,
) {
    val contexto = LocalContext.current
    val pedirPermissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { aoAtualizar() }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Cores.Superficie, contentColor = Cores.Texto),
        border = BorderStroke(1.dp, Cores.Linha),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ÚLTIMA ATUALIZAÇÃO", style = EstiloRotulo.copy(fontSize = 10.sp))
            Text(
                ultima?.let { MercadoViewModel.textoQuando(it) } ?: "Ainda não atualizado",
                fontFamily = Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Cores.Texto,
            )
            Text(
                "Atualiza sozinho nos dias úteis, por volta das 19h. Dados do Fundamentus.",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.TextoApagado,
            )
            val falha = ultimaTentativa?.takeIf { !it.sucesso && (ultima == null || it.quando > ultima.quando) }
            if (falha != null) {
                Text(falha.mensagem, style = MaterialTheme.typography.bodySmall, color = CorNegativo)
            }
            if (busca.rodando) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(color = Cores.Laranja, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Text(busca.etapa ?: "Atualizando…", style = MaterialTheme.typography.bodySmall, color = Cores.Texto)
                }
            }
            if (!busca.executando) {
                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notificacoes.podeNotificar(contexto)) {
                            pedirPermissao.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            aoAtualizar()
                        }
                    },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Cores.Laranja, contentColor = Cores.Fundo),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Atualizar agora", fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
            }
        }
    }
}

/** Cartão clicável de item da lista. */
@Composable
fun CartaoItem(aoTocar: () -> Unit, destaque: Boolean = false, conteudo: @Composable ColumnScope.() -> Unit) {
    Card(
        onClick = aoTocar,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Cores.Superficie, contentColor = Cores.Texto),
        border = BorderStroke(1.dp, if (destaque) CorAlerta.copy(alpha = 0.6f) else Cores.Linha),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = conteudo)
    }
}

/** Etiqueta em pílula. */
@Composable
fun Etiqueta(texto: String, cor: Color = Cores.TextoApagado) {
    Text(
        texto,
        fontFamily = JetBrainsMono,
        fontSize = 10.sp,
        color = cor,
        maxLines = 1,
        modifier = Modifier
            .border(1.dp, cor.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** Indicador pequeno: rótulo em caixa alta e valor. */
@Composable
fun Indicador(rotulo: String, valor: String, cor: Color = Cores.Texto) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(rotulo.uppercase(), style = EstiloRotulo.copy(fontSize = 9.sp, letterSpacing = 0.8.sp))
        Text(valor, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = cor, maxLines = 1)
    }
}

/** Linha de indicadores que quebra em telas estreitas. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinhaIndicadores(conteudo: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) { conteudo() }
}

/** Linha "rótulo ........ valor" para as telas de detalhe. */
@Composable
fun LinhaValor(rotulo: String, valor: String, cor: Color = Cores.Texto) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(rotulo, style = MaterialTheme.typography.bodyMedium, color = Cores.TextoApagado, modifier = Modifier.weight(1f))
        Text(valor, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = cor, textAlign = TextAlign.End)
    }
}

/** Barra horizontal de 0 a 100, com o rótulo e o peso. */
@Composable
fun BarraNota(rotulo: String, nota: Double, peso: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(rotulo, style = MaterialTheme.typography.bodyMedium, color = Cores.Texto, modifier = Modifier.weight(1f))
            Text("${Formatos.numero1(nota)} · peso $peso", style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(Cores.Superficie2, RoundedCornerShape(50)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth((nota / 100).toFloat().coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(Cores.Laranja, RoundedCornerShape(50)),
            )
        }
    }
}

/** Caixa de destaque (alertas, rebalanceamento). */
@Composable
fun CaixaDestaque(cor: Color, conteudo: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(cor.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
            .border(1.dp, cor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        content = conteudo,
    )
}

@Composable
fun RodapeInformativo(explicacao: String) {
    Spacer(Modifier.height(4.dp))
    Text(explicacao, style = MaterialTheme.typography.bodySmall, color = Cores.TextoMaisApagado)
    Text(
        TEXTO_INFORMATIVO,
        style = MaterialTheme.typography.bodySmall,
        color = Cores.TextoApagado,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
}

/** Textos de número usados nas duas ferramentas. */
object TextoMercado {
    fun pct(v: Double?, sinal: Boolean = false): String =
        if (v == null) "–" else (if (sinal && v > 0) "+" else "") + Formatos.numero1(v) + "%"

    fun multiplo(v: Double?): String = if (v == null) "–" else Formatos.numero2(v) + "x"

    fun divida(razao: Double?, caixaLiquido: Boolean): String = when {
        caixaLiquido -> "Caixa líquido"
        razao == null -> "Não se aplica"
        else -> Formatos.numero2(razao) + "x"
    }

    fun data(iso: String?): String? = iso?.let {
        runCatching { java.time.LocalDate.parse(it).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) }.getOrNull()
    }

    /** Valor por ação com até 4 casas (proventos costumam ter mais de 2): R$ 0,1234. */
    fun porAcao(v: Double): String {
        var t = java.math.BigDecimal(v.toString()).setScale(4, java.math.RoundingMode.HALF_UP).toPlainString()
        while (t.substringAfter('.').length > 2 && t.endsWith('0')) t = t.dropLast(1)
        return "R$${Formatos.ESPACO}" + t.replace('.', ',')
    }

    fun data(d: java.time.LocalDate): String = d.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
}
