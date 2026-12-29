package com.bergforce.investforce.acoesbaratas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bergforce.investforce.mercado.CabecalhoAtualizacao
import com.bergforce.investforce.mercado.CaixaDestaque
import com.bergforce.investforce.mercado.CalendarioB3
import com.bergforce.investforce.mercado.CartaoItem
import com.bergforce.investforce.mercado.CorAlerta
import com.bergforce.investforce.mercado.CorNegativo
import com.bergforce.investforce.mercado.CorPositivo
import com.bergforce.investforce.mercado.Etiqueta
import com.bergforce.investforce.mercado.Indicador
import com.bergforce.investforce.mercado.LinhaIndicadores
import com.bergforce.investforce.mercado.LinhaValor
import com.bergforce.investforce.mercado.BarraNota
import com.bergforce.investforce.mercado.MercadoViewModel
import com.bergforce.investforce.mercado.RodapeInformativo
import com.bergforce.investforce.mercado.TextoMercado
import com.bergforce.investforce.mercado.dados.AcaoBarataEntity
import com.bergforce.investforce.mercado.dados.listaEntraram
import com.bergforce.investforce.mercado.dados.listaSairam
import com.bergforce.investforce.ui.componentes.CartaoSecao
import com.bergforce.investforce.ui.componentes.TelaFerramenta
import com.bergforce.investforce.ui.theme.Cores
import com.bergforce.investforce.ui.theme.EstiloRotulo
import com.bergforce.investforce.ui.theme.Inter
import com.bergforce.investforce.util.Formatos
import java.time.LocalDate

private const val EXPLICACAO =
    "Como a lista é montada: 1) saem empresas com prejuízo em 12 meses ou no último trimestre, em recuperação " +
        "judicial (quando o nome indica), bancos, seguradoras e financeiras, varejo (como Magazine Luiza e " +
        "Americanas) e construção civil; 2) fica uma classe por empresa (a mais líquida), com EV/EBIT e ROIC " +
        "positivos; 3) a fila vai do menor para o maior EV/EBIT; 4) na ordem da fila, passam as que têm liquidez " +
        "de pelo menos R$ 1 milhão por dia, cotação de pelo menos R$ 1,00, margem EBIT e patrimônio líquido " +
        "positivos, dívida líquida/EBITDA até 3 e EBIT recorrente, até 45 aprovadas. A nota (0 a 100, por " +
        "percentil) pesa EV/EBIT 35%, DY recorrente 15% (o menor entre a mediana de 5 anos e a média dos 2 últimos anos de " +
        "proventos, sem os extraordinários e com o JCP líquido de IR, ÷ cotação; sem histórico conta como zero), qualidade financeira 20% (dívida líquida/EBITDA e liquidez corrente), ROIC " +
        "10%, estabilidade do EBIT 10% e liquidez 10%. A carteira tem 30 ações, com 3,33% cada e no máximo 5 por " +
        "setor; quem já estava nela só sai se cair abaixo da 45ª posição (faixa de tolerância). A queda de preço " +
        "não elimina nem entra na nota: só gera alerta. O F-Score (0 a 8) é só informativo e fica completo quando " +
        "o app tiver guardado o balanço de um ano antes. Rebalanceamento no 1º dia útil de janeiro, abril, julho e " +
        "outubro."

private fun nomeAlerta(a: AcaoBarataEntity): String? = when (a.alerta) {
    TipoAlerta.QUEDA_PROPRIA.name -> "⚠ queda própria"
    TipoAlerta.QUEDA_MERCADO.name -> "queda de mercado/setor"
    else -> null
}

@Composable
fun AcoesBaratasTela(aoVoltar: () -> Unit, abrirDetalhe: (String) -> Unit, vm: MercadoViewModel = viewModel()) {
    val ultima by vm.ultima.collectAsState()
    val tentativa by vm.ultimaTentativa.collectAsState()
    val acoes by vm.acoes.collectAsState()
    val busca by vm.busca.collectAsState()
    var aba by rememberSaveable { mutableIntStateOf(0) }

    TelaFerramenta(titulo = "Ações baratas", aoVoltar = aoVoltar) {
        CabecalhoAtualizacao(ultima, tentativa, busca, vm::atualizarAgora)
        Rebalanceamento(LocalDate.now(CalendarioB3.FUSO))

        val lista = acoes
        if (lista == null) return@TelaFerramenta
        if (lista.isEmpty()) {
            Text(
                "Ainda não há dados no aparelho. Toque em \"Atualizar agora\": a busca leva alguns minutos e continua " +
                    "mesmo se você sair do app.",
                style = MaterialTheme.typography.bodyMedium,
                color = Cores.TextoApagado,
            )
            RodapeInformativo(EXPLICACAO)
            return@TelaFerramenta
        }

        val carteira = lista.filter { !it.reserva }
        val reserva = lista.filter { it.reserva }
        val u = ultima

        Abas(listOf("Carteira", "Considerações"), aba) { aba = it }
        if (aba == 1) {
            ConsideracoesAba(lista, abrirDetalhe)
            return@TelaFerramenta
        }

        CartaoSecao("Carteira") {
            Text(
                "${carteira.size} ações · ${Formatos.numero(AcoesBaratasCalculo.PESO_POR_ACAO)}% cada · " +
                    "${carteira.count { it.alerta == TipoAlerta.QUEDA_PROPRIA.name }} com alerta ⚠",
                style = MaterialTheme.typography.bodyMedium,
                color = Cores.Texto,
            )
            if (u != null) {
                val entraram = u.listaEntraram
                val sairam = u.listaSairam
                if (entraram.isNotEmpty()) LinhaValor("🆕 Entraram", entraram.joinToString(", "), CorPositivo)
                if (sairam.isNotEmpty()) LinhaValor("Saíram", sairam.joinToString(", "), CorNegativo)
                if (entraram.isEmpty() && sairam.isEmpty()) {
                    Text("Sem mudanças na carteira desde a atualização anterior.", style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
                }
            }
        }

        carteira.forEach { CartaoAcao(it) { abrirDetalhe(it.ticker) } }

        if (reserva.isNotEmpty()) {
            Text("RESERVA", style = EstiloRotulo.copy(color = Cores.Pessego))
            Text(
                "As próximas pela nota. Entram na carteira quando abre uma vaga.",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.TextoApagado,
            )
            reserva.forEach { CartaoAcao(it) { abrirDetalhe(it.ticker) } }
        }

        RodapeInformativo(EXPLICACAO)
    }
}

@Composable
private fun Rebalanceamento(hoje: LocalDate) {
    val proximo = CalendarioB3.proximoRebalanceamento(hoje)
    if (CalendarioB3.ehDiaDeRebalanceamento(hoje)) {
        CaixaDestaque(Cores.Laranja) {
            Text("DIA DE REBALANCEAMENTO", style = EstiloRotulo.copy(color = Cores.Laranja))
            Text("Próximo: ${TextoMercado.data(proximo)}", style = MaterialTheme.typography.bodySmall, color = Cores.Texto)
        }
    } else {
        Text(
            "Próximo rebalanceamento: ${TextoMercado.data(proximo)}",
            style = MaterialTheme.typography.bodySmall,
            color = Cores.TextoApagado,
        )
    }
}

@Composable
private fun CartaoAcao(a: AcaoBarataEntity, aoTocar: () -> Unit) {
    val alerta = nomeAlerta(a)
    CartaoItem(aoTocar = aoTocar, destaque = a.alerta == TipoAlerta.QUEDA_PROPRIA.name) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${a.posicao}º", style = EstiloRotulo.copy(fontSize = 12.sp, color = Cores.TextoMaisApagado))
            Column(Modifier.weight(1f)) {
                Text(
                    a.ticker + if (a.nova) "  🆕" else "",
                    fontFamily = Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = Cores.Texto,
                )
                Text(a.empresa, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("NOTA", style = EstiloRotulo.copy(fontSize = 9.sp))
                Text(
                    Formatos.numero1(a.nota),
                    fontFamily = Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = Cores.Laranja,
                )
            }
        }
        LinhaIndicadores {
            Indicador("EV/EBIT", TextoMercado.multiplo(a.evEbit))
            Indicador("DY rec.", TextoMercado.pct(a.dyRecorrente))
            Indicador("ROIC", TextoMercado.pct(a.roic))
            Indicador("Dív/EBITDA", TextoMercado.divida(a.dividaEbitda, a.caixaLiquido))
            Indicador("12 meses", TextoMercado.pct(a.variacao12m, sinal = true), if ((a.variacao12m ?: 0.0) < 0) CorNegativo else Cores.Texto)
        }
        EtiquetaDividendos(a)
        if (alerta != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Etiqueta(alerta, if (a.alerta == TipoAlerta.QUEDA_PROPRIA.name) CorAlerta else Cores.TextoApagado)
            }
        }
        if (a.observacao.isNotBlank()) {
            Text(a.observacao, style = MaterialTheme.typography.bodySmall, color = Cores.Pessego)
        }
    }
}

// ------------------------------------------------------------------ detalhe

@Composable
fun AcaoDetalheTela(ticker: String, aoVoltar: () -> Unit, vm: MercadoViewModel = viewModel()) {
    val acoes by vm.acoes.collectAsState()
    val a = acoes?.firstOrNull { it.ticker == ticker }
    TelaFerramenta(titulo = ticker, aoVoltar = aoVoltar) {
        if (a == null) {
            if (acoes != null) Text("Esta ação não está na lista atual.", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoApagado)
            return@TelaFerramenta
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(a.empresa, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Cores.Texto)
            Text(listOf(a.setor, a.subsetor).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
            Text(
                if (a.reserva) "${a.posicao}º · reserva" else "${a.posicao}º · ${Formatos.numero(AcoesBaratasCalculo.PESO_POR_ACAO)}% da carteira" +
                    if (a.nova) " · 🆕 entrou nesta atualização" else "",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.Pessego,
            )
        }

        nomeAlerta(a)?.let { titulo ->
            CaixaDestaque(if (a.alerta == TipoAlerta.QUEDA_PROPRIA.name) CorAlerta else Cores.TextoApagado) {
                Text(titulo.uppercase(), style = EstiloRotulo.copy(color = if (a.alerta == TipoAlerta.QUEDA_PROPRIA.name) CorAlerta else Cores.Texto))
                Text(a.motivoAlerta, style = MaterialTheme.typography.bodySmall, color = Cores.Texto)
                Text(
                    "A queda não tira a ação da lista nem muda a nota: é só um sinal para olhar com mais cuidado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Cores.TextoApagado,
                )
            }
        }

        CartaoSecao("Nota ${Formatos.numero1(a.nota)} de 100") {
            Text(
                "Percentil entre as ${AcoesBaratasCalculo.TAMANHO_APROVADAS} aprovadas: 100 = a melhor delas naquele critério.",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.TextoApagado,
            )
            BarraNota("EV/EBIT (menor é melhor)", a.notaEvEbit, "35%")
            BarraNota("DY recorrente", a.notaDy, "15%")
            BarraNota("Qualidade financeira", a.notaQualidade, "20%")
            BarraNota("ROIC", a.notaRoic, "10%")
            BarraNota("EBIT estável", a.notaEstabilidade, "10%")
            BarraNota("Liquidez", a.notaLiquidez, "10%")
            if (a.observacao.isNotBlank()) {
                Text(a.observacao, style = MaterialTheme.typography.bodySmall, color = Cores.Pessego)
            }
        }

        CartaoSecao("F-Score (informativo)") {
            val pontos = a.fScore
            val avaliados = a.fScoreAvaliados
            if (pontos == null || avaliados == null) {
                Text("Sem dados de balanço para calcular.", style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
            } else {
                LinhaValor("Pontos", "$pontos de $avaliados avaliados (máximo 8)", Cores.Laranja)
                Text(
                    if (avaliados < 8) {
                        "Por enquanto só dá para avaliar lucro e EBIT sobre ativo. Os outros 6 critérios comparam " +
                            "com o balanço de um ano antes, que o app ainda está guardando."
                    } else {
                        "Lucro e EBIT/ativo positivos; e, contra um ano antes: EBIT/ativo, endividamento, liquidez " +
                            "corrente, número de ações, margem bruta e giro do ativo."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Cores.TextoApagado,
                )
            }
        }

        CartaoSecao("Indicadores") {
            LinhaValor("Cotação", Formatos.moeda(a.cotacao))
            LinhaValor("DY recorrente (líquido de IR)", TextoMercado.pct(a.dyRecorrente), if (PenteFino.dyAlto(a.dyRecorrente)) CorPositivo else Cores.Texto)
            LinhaValor("DY dos últimos 12 meses", TextoMercado.pct(a.dividendYield))
            PenteFino.precoMenosDividendos(a.cotacao, a.dyRecorrente)?.let { efetivo ->
                LinhaValor("Preço menos 1 ano de dividendos", Formatos.moeda(efetivo), if (PenteFino.dyAlto(a.dyRecorrente)) CorPositivo else Cores.Texto)
                Text(
                    "Se o dividendo recorrente se repetir, quem compra hoje e fica um ano recebe " +
                        "${Formatos.moeda(a.cotacao - efetivo)} por ação. É como pagar ${Formatos.moeda(efetivo)}, " +
                        "mesmo que venda depois. Dividendo passado não garante o futuro.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Cores.TextoApagado,
                )
            }
            LinhaValor("EV/EBIT", TextoMercado.multiplo(a.evEbit))
            LinhaValor("ROIC", TextoMercado.pct(a.roic))
            LinhaValor("Dívida líquida/EBITDA", TextoMercado.divida(a.dividaEbitda, a.caixaLiquido))
            LinhaValor("EBIT do trimestre", Formatos.compacto(a.ebit3m))
            LinhaValor("EBIT de 12 meses", Formatos.compacto(a.ebit12m))
            LinhaValor(
                "Trimestre × 4 ÷ 12 meses",
                Formatos.numero2(if (a.ebit12m != 0.0) a.ebit3m * 4 / a.ebit12m else 0.0) + "x",
            )
            LinhaValor("Liquidez média diária", Formatos.compacto(a.liquidez))
            LinhaValor("Variação em 12 meses", TextoMercado.pct(a.variacao12m, sinal = true), if ((a.variacao12m ?: 0.0) < 0) CorNegativo else Cores.Texto)
        }

        RodapeInformativo(
            "EBIT estável: quanto mais perto de 1 for o EBIT do trimestre × 4 ÷ EBIT de 12 meses, maior a nota. " +
                "Reprova quem passa de 2 (aproximação, porque o Fundamentus não traz 3 anos de EBIT). Dívida líquida/" +
                "EBITDA usa o EBITDA derivado de valor da firma ÷ (EV/EBITDA).",
        )
    }
}
