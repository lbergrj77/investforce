package com.bergforce.investforce.acoesbaratas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bergforce.investforce.mercado.CartaoItem
import com.bergforce.investforce.mercado.CorAlerta
import com.bergforce.investforce.mercado.CorNegativo
import com.bergforce.investforce.mercado.CorPositivo
import com.bergforce.investforce.mercado.Etiqueta
import com.bergforce.investforce.mercado.Indicador
import com.bergforce.investforce.mercado.LinhaIndicadores
import com.bergforce.investforce.mercado.RodapeInformativo
import com.bergforce.investforce.mercado.TextoMercado
import com.bergforce.investforce.mercado.dados.AcaoBarataEntity
import com.bergforce.investforce.ui.componentes.CartaoSecao
import com.bergforce.investforce.ui.theme.Cores
import com.bergforce.investforce.ui.theme.EstiloRotulo
import com.bergforce.investforce.ui.theme.Inter
import com.bergforce.investforce.util.Formatos

private const val EXPLICACAO_CONSIDERACOES =
    "Considerações: as ${PenteFino.QUANTIDADE} primeiras da carteira, sem as que têm \"⚠ queda própria\". " +
        "Pontos fortes: DY recorrente de ${PenteFino.DY_ALTO.toInt()}% ou mais, caixa líquido ou dívida líquida até " +
        "1x o EBITDA, ROIC de ${PenteFino.ROIC_ALTO.toInt()}% ou mais, lucro do trimestre no ritmo dos 12 meses e EBIT " +
        "acima do mesmo trimestre do ano anterior. Pontos de atenção: DY recorrente abaixo de " +
        "${PenteFino.DY_BAIXO.toInt()}%, dívida acima de 2x o EBITDA, lucro do trimestre acima de 1,4x ou abaixo de " +
        "0,6x a média de 12 meses, EBIT em queda, alta de ${PenteFino.ALTA_FORTE.toInt()}% ou mais em 12 meses, queda " +
        "junto com o setor e liquidez corrente abaixo de 1. DY recorrente = o menor entre a mediana de " +
        "5 anos e a média dos 2 últimos anos de proventos por ação, sem os extraordinários e com o JCP líquido de IR, ÷ cotação. A etiqueta 💰 marca DY recorrente de " +
        "${PenteFino.DY_ALTO.toInt()}% ou mais e mostra o preço efetivo: a cotação menos um ano desses dividendos. Enquanto o aparelho não guarda um ano de histórico, o EBIT " +
        "é comparado com a média de 12 meses. As opiniões de bancos e corretoras não entram: confira as notícias antes " +
        "de decidir."

/** Abas simples, com toque de 48 dp. */
@Composable
fun Abas(titulos: List<String>, selecionada: Int, aoSelecionar: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Cores.Superficie, RoundedCornerShape(50))
            .border(1.dp, Cores.Linha, RoundedCornerShape(50))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        titulos.forEachIndexed { i, t ->
            val ativa = i == selecionada
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .background(if (ativa) Cores.Laranja else Color.Transparent, RoundedCornerShape(50))
                    .semantics { selected = ativa }
                    .clickable(role = Role.Tab) { aoSelecionar(i) },
            ) {
                Text(
                    t,
                    fontFamily = Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = if (ativa) Cores.Fundo else Cores.TextoApagado,
                )
            }
        }
    }
}

/** Etiqueta para DY recorrente de 8% ou mais: o preço efetivo depois de um ano de dividendos. */
@Composable
fun EtiquetaDividendos(a: AcaoBarataEntity) {
    if (!PenteFino.dyAlto(a.dyRecorrente)) return
    val efetivo = PenteFino.precoMenosDividendos(a.cotacao, a.dyRecorrente) ?: return
    Etiqueta("💰 DY rec. ${TextoMercado.pct(a.dyRecorrente)} · efetivo ${Formatos.moeda(efetivo)}", CorPositivo)
}

fun AcaoBarataEntity.paraPenteFino(): DadosPenteFino = DadosPenteFino(
    ticker = ticker,
    posicao = posicao,
    reserva = reserva,
    alerta = runCatching { TipoAlerta.valueOf(alerta) }.getOrDefault(TipoAlerta.NENHUM),
    dividendYield = dyRecorrente,
    dividaEbitda = dividaEbitda,
    caixaLiquido = caixaLiquido,
    roic = roic,
    lucro3m = lucro3m,
    lucro12m = lucro12m,
    ebit3m = ebit3m,
    ebit12m = ebit12m,
    ebitAnoAnterior = ebitAnoAnterior,
    variacao12m = variacao12m,
    liquidezCorrente = liquidezCorrente,
)

private fun corClasse(c: ClassePenteFino): Color = when (c) {
    ClassePenteFino.DESTAQUE -> CorPositivo
    ClassePenteFino.RESSALVA -> Cores.Pessego
    ClassePenteFino.ATENCAO -> CorAlerta
}

@Composable
fun ConsideracoesAba(lista: List<AcaoBarataEntity>, abrirDetalhe: (String) -> Unit) {
    val porTicker = lista.associateBy { it.ticker }
    val avaliacoes = PenteFino.executar(lista.map { it.paraPenteFino() })
    val semDados = lista.none { it.dyRecorrente != null || it.lucro12m != null }

    CartaoSecao("Considerações") {
        val excluidas = lista.count { !it.reserva && it.alerta == TipoAlerta.QUEDA_PROPRIA.name }
        Text(
            "Pente fino nas ${avaliacoes.size} primeiras da carteira" +
                if (excluidas > 0) ", sem as $excluidas com ⚠ queda própria." else ".",
            style = MaterialTheme.typography.bodyMedium,
            color = Cores.Texto,
        )
        ClassePenteFino.entries.forEach { c ->
            val n = avaliacoes.count { it.classe == c }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("●", color = corClasse(c), fontSize = 12.sp)
                Text("${c.titulo}: $n", style = MaterialTheme.typography.bodySmall, color = Cores.Texto)
            }
        }
        if (semDados) {
            Text(
                "Faltam dados desta atualização (dividendos e lucros). Toque em \"Atualizar agora\" para completar.",
                style = MaterialTheme.typography.bodySmall,
                color = CorAlerta,
            )
        }
    }

    ClassePenteFino.entries.forEach { classe ->
        val doGrupo = avaliacoes.filter { it.classe == classe }
        if (doGrupo.isEmpty()) return@forEach
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(classe.titulo.uppercase(), style = EstiloRotulo.copy(color = corClasse(classe)))
            Text(classe.explicacao, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
        }
        doGrupo.forEach { av ->
            val a = porTicker.getValue(av.dados.ticker)
            CartaoConsideracao(a, av) { abrirDetalhe(a.ticker) }
        }
    }

    RodapeInformativo(EXPLICACAO_CONSIDERACOES)
}

@Composable
private fun CartaoConsideracao(a: AcaoBarataEntity, av: AvaliacaoPenteFino, aoTocar: () -> Unit) {
    CartaoItem(aoTocar = aoTocar, destaque = av.classe == ClassePenteFino.ATENCAO) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${a.posicao}º", style = EstiloRotulo.copy(fontSize = 12.sp, color = Cores.TextoMaisApagado))
            Column(Modifier.weight(1f)) {
                Text(a.ticker, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Cores.Texto)
                Text(a.empresa, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado, maxLines = 1)
            }
            Text(av.classe.titulo, style = EstiloRotulo.copy(fontSize = 10.sp, color = corClasse(av.classe)))
        }
        LinhaIndicadores {
            Indicador("DY rec.", TextoMercado.pct(a.dyRecorrente))
            Indicador("Dív/EBITDA", TextoMercado.divida(a.dividaEbitda, a.caixaLiquido))
            Indicador("ROIC", TextoMercado.pct(a.roic))
            Indicador("12 meses", TextoMercado.pct(a.variacao12m, sinal = true), if ((a.variacao12m ?: 0.0) < 0) CorNegativo else Cores.Texto)
        }
        EtiquetaDividendos(a)
        av.pontosFortes.forEach { Text("+ $it", style = MaterialTheme.typography.bodySmall, color = CorPositivo) }
        av.pontosAtencao.forEach { Text("! $it", style = MaterialTheme.typography.bodySmall, color = CorAlerta) }
    }
}
