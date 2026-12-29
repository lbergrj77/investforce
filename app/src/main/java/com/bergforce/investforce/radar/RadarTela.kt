package com.bergforce.investforce.radar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bergforce.investforce.mercado.CabecalhoAtualizacao
import com.bergforce.investforce.mercado.BarraNota
import com.bergforce.investforce.mercado.CaixaDestaque
import com.bergforce.investforce.mercado.CartaoItem
import com.bergforce.investforce.mercado.CorAlerta
import com.bergforce.investforce.mercado.CorNegativo
import com.bergforce.investforce.mercado.CorPositivo
import com.bergforce.investforce.mercado.Etiqueta
import com.bergforce.investforce.mercado.Indicador
import com.bergforce.investforce.mercado.LinhaIndicadores
import com.bergforce.investforce.mercado.LinhaValor
import com.bergforce.investforce.mercado.MercadoViewModel
import com.bergforce.investforce.mercado.RodapeInformativo
import com.bergforce.investforce.mercado.TextoMercado
import com.bergforce.investforce.mercado.dados.RadarEntity
import com.bergforce.investforce.mercado.dados.listaAlertas
import com.bergforce.investforce.mercado.dados.listaProventosPorAno
import com.bergforce.investforce.mercado.dados.margemBazin
import com.bergforce.investforce.mercado.dados.margemGraham
import com.bergforce.investforce.ui.componentes.BotaoTexto
import com.bergforce.investforce.ui.componentes.CampoNumero
import com.bergforce.investforce.ui.componentes.CartaoSecao
import com.bergforce.investforce.ui.componentes.Segmentado
import com.bergforce.investforce.ui.componentes.TelaFerramenta
import com.bergforce.investforce.ui.theme.Cores
import com.bergforce.investforce.ui.theme.EstiloRotulo
import com.bergforce.investforce.ui.theme.Inter
import com.bergforce.investforce.util.Formatos

private const val EXPLICACAO =
    "Como o radar funciona: fora varejo e construção civil. Dividendo recorrente = o menor valor entre a mediana " +
        "de 5 anos e a média dos 2 últimos anos do que a empresa pagou por ação (dividendos + JCP, sem os " +
        "extraordinários). O JCP entra líquido do imposto de 17,5% retido na fonte. DY recorrente = dividendo " +
        "recorrente ÷ cotação. Os valores antigos são ajustados pelos desdobramentos, bonificações e grupamentos " +
        "informados pela B3. Entra quem pagou proventos em pelo menos 8 dos últimos 10 anos (ou nos 5 últimos " +
        "seguidos, com a etiqueta \"Histórico curto\"), não pagou em nenhum dos 2 últimos anos menos de 70% da mediana dos " +
        "3 anos anteriores a ele, tem ROE de pelo menos 12%, dívida " +
        "líquida/EBITDA até 2 (até 3,5 em energia, saneamento e telecomunicações; não se aplica a bancos e " +
        "seguradoras) e liquidez de pelo menos R$ 10 milhões por dia. Os anos são períodos de 12 meses até hoje, " +
        "pela data-com, e a divisão entre eles pode andar até 30 dias para não juntar dois pagamentos anuais no mesmo " +
        "ano. Como o Fundamentus não marca os extraordinários, um pagamento é tratado assim quando passa sozinho de 2× " +
        "a mediana anual. Preço justo: Bazin = dividendo recorrente ÷ 6%; Graham = √(22,5 × LPA × VPA), só com P/VP " +
        "até 3. Margem de segurança = preço justo ÷ cotação − 1. \"Recuperação\": caiu 20% ou mais em 12 meses com os " +
        "fundamentos ok. \"Dividendo em alta\": o DY recorrente ainda não chega ao piso, mas chega pelo nível dos últimos " +
        "2 a 3 anos; o aumento é recente e pode não se manter. Também exige lucro positivo no trimestre e em 12 meses e " +
        "liquidez corrente acima de 1 (0,7 em energia, saneamento e telecomunicações; fora bancos e seguradoras). A " +
        "nota (0 a 100, por faixas fixas) pesa DY recorrente 30%, constância dos dividendos 20%, crescimento do " +
        "dividendo 15%, payout 15% (nota cheia entre 30% e 70%), ROE 10% e endividamento 10%. Alertas descontam " +
        "pontos: payout acima de 90% (−5) e possível armadilha de dividendos, quando o preço caiu 20% ou mais e o " +
        "lucro do trimestre está abaixo da média do ano (−15) e receita em queda em 5 anos (−5, ou −10 se cair 10% ou mais ao " +
        "ano). Setores perenes: energia elétrica, saneamento, bancos, " +
        "seguros e telecomunicações."

private val CATEGORIAS = listOf<Categoria?>(null, Categoria.DIVIDENDOS, Categoria.RECUPERACAO, Categoria.DIVIDENDOS_RECUPERACAO, Categoria.EM_ALTA)

private fun corCategoria(c: Categoria) = when (c) {
    Categoria.DIVIDENDOS -> Cores.Pessego
    Categoria.RECUPERACAO -> Cores.SerieInvestido
    Categoria.DIVIDENDOS_RECUPERACAO -> Cores.Laranja
    Categoria.EM_ALTA -> CorPositivo
}

private fun categoria(r: RadarEntity, piso: Double): Categoria? = RadarCalculo.categoria(r.dyRecorrente, r.dyAtual, r.variacao12m, piso)

private val RadarEntity.historicoCurto: Boolean get() = anosComProventos < RadarCalculo.ANOS_MINIMOS_COM_PROVENTOS

@Composable
fun RadarTela(aoVoltar: () -> Unit, abrirDetalhe: (String) -> Unit, abrirFora: () -> Unit, vm: MercadoViewModel = viewModel()) {
    val ultima by vm.ultima.collectAsState()
    val tentativa by vm.ultimaTentativa.collectAsState()
    val radar by vm.radar.collectAsState()
    val busca by vm.busca.collectAsState()
    val fora by vm.radarFora.collectAsState()
    var filtro by rememberSaveable { mutableIntStateOf(0) }
    var soPerenes by rememberSaveable { mutableIntStateOf(0) }
    var textoPiso by remember { mutableStateOf<String?>(null) }

    TelaFerramenta(titulo = "Radar de dividendos", aoVoltar = aoVoltar) {
        CabecalhoAtualizacao(ultima, tentativa, busca, vm::atualizarAgora)

        CartaoSecao("Filtro") {
            CampoNumero(
                rotulo = "Piso de DY recorrente",
                texto = textoPiso ?: Formatos.numero(vm.pisoDy),
                aoMudar = { t ->
                    textoPiso = t
                    Formatos.lerNumero(t)?.takeIf { it.isFinite() }?.let(vm::mudarPisoDy)
                },
                sufixo = "%",
            )
            Segmentado(
                opcoes = listOf("Todas", "Dividendos", "Recuper.", "Div.+Rec.", "Em alta"),
                selecionado = filtro,
                aoSelecionar = { filtro = it },
            )
            Segmentado(
                opcoes = listOf("Todos os setores", "Só perenes"),
                selecionado = soPerenes,
                aoSelecionar = { soPerenes = it },
            )
        }

        val lista = radar ?: return@TelaFerramenta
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

        val comCategoria = lista.filter { soPerenes == 0 || it.perene }
            .mapNotNull { r -> categoria(r, vm.pisoDy)?.let { r to it } }
        val filtradas = CATEGORIAS[filtro]?.let { c -> comCategoria.filter { it.second == c } } ?: comCategoria
        Text(
            "${filtradas.size} ${if (filtradas.size == 1) "ação" else "ações"} · ordenadas pela nota",
            style = MaterialTheme.typography.bodySmall,
            color = Cores.TextoApagado,
        )
        if (filtradas.isEmpty()) {
            Text("Nenhuma ação nesta categoria com o piso escolhido.", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoApagado)
        }
        val abaixoDoPiso = lista.count { categoria(it, vm.pisoDy) == null }
        BotaoTexto("Por que ficou de fora (${(fora?.size ?: 0) + abaixoDoPiso})", aoTocar = abrirFora)
        filtradas.forEach { (r, c) -> CartaoRadar(r, c) { abrirDetalhe(r.ticker) } }

        RodapeInformativo(EXPLICACAO)
    }
}

@Composable
private fun CartaoRadar(r: RadarEntity, c: Categoria, aoTocar: () -> Unit) {
    CartaoItem(aoTocar = aoTocar) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(r.ticker, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Cores.Texto)
                Text(r.empresa, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("NOTA", style = EstiloRotulo.copy(fontSize = 9.sp))
                Text(Formatos.numero1(r.nota), fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Cores.Laranja)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Etiqueta(c.titulo, corCategoria(c))
            if (r.perene) Etiqueta("Setor perene", Cores.TextoApagado)
            if (r.historicoCurto) Etiqueta("Histórico curto", Cores.TextoApagado)
            if (r.alertas.isNotBlank()) Etiqueta("⚠ alerta", CorAlerta)
        }
        LinhaIndicadores {
            Indicador("DY rec. líquido", TextoMercado.pct(r.dyRecorrente), Cores.Laranja)
            Indicador("Payout", TextoMercado.pct(r.payout))
            Indicador("Cotação", Formatos.moeda(r.cotacao))
            Indicador("Bazin", "${Formatos.moeda(r.precoBazin)} (${TextoMercado.pct(r.margemBazin, sinal = true)})", corMargem(r.margemBazin))
            r.precoGraham?.let { g ->
                Indicador("Graham", "${Formatos.moeda(g)} (${TextoMercado.pct(r.margemGraham, sinal = true)})", corMargem(r.margemGraham))
            }
            Indicador("ROE", TextoMercado.pct(r.roe))
            Indicador("12 meses", TextoMercado.pct(r.variacao12m, sinal = true), if ((r.variacao12m ?: 0.0) < 0) CorNegativo else Cores.Texto)
        }
        proximoProvento(r)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Cores.Pessego) }
    }
}

private fun corMargem(m: Double?): Color = when {
    m == null -> Cores.Texto
    m >= 0 -> CorPositivo
    else -> CorNegativo
}

private fun proximoProvento(r: RadarEntity): String? {
    val dataCom = TextoMercado.data(r.proximaDataCom)
    val pagamento = TextoMercado.data(r.proximoPagamento)
    val valor = r.proximoValor?.let { " · ${TextoMercado.porAcao(it)} por ação, líquido" } ?: ""
    return when {
        dataCom != null -> "Próxima data-com: $dataCom$valor" + (pagamento?.let { " · paga em $it" } ?: "")
        pagamento != null -> "Próximo pagamento: $pagamento$valor"
        else -> null
    }
}

// ------------------------------------------------------------------ detalhe

@Composable
fun RadarDetalheTela(ticker: String, aoVoltar: () -> Unit, vm: MercadoViewModel = viewModel()) {
    val radar by vm.radar.collectAsState()
    val r = radar?.firstOrNull { it.ticker == ticker }
    TelaFerramenta(titulo = ticker, aoVoltar = aoVoltar) {
        if (r == null) {
            if (radar != null) Text("Esta ação não está no radar atual.", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoApagado)
            return@TelaFerramenta
        }
        val c = categoria(r, vm.pisoDy)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(r.empresa, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Cores.Texto)
            Text(r.setor, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
            if (c != null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Etiqueta(c.titulo, corCategoria(c))
                if (r.perene) Etiqueta("Setor perene", Cores.TextoApagado)
                if (r.historicoCurto) Etiqueta("Histórico curto", Cores.TextoApagado)
            }
            else Text("Abaixo do piso de DY de ${TextoMercado.pct(vm.pisoDy)}, sem queda para \"Recuperação\".", style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
            proximoProvento(r)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Cores.Pessego) }
        }

        r.listaAlertas.forEach { motivo ->
            CaixaDestaque(CorAlerta) {
                Text("⚠ ALERTA", style = EstiloRotulo.copy(color = CorAlerta))
                Text(motivo, style = MaterialTheme.typography.bodySmall, color = Cores.Texto)
            }
        }

        CartaoSecao("Nota ${Formatos.numero1(r.nota)} de 100") {
            Text(
                "Cada critério vale de 0 a 100 por faixas fixas: a nota não depende das outras ações da lista.",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.TextoApagado,
            )
            BarraNota("DY recorrente", r.notaDy, "30%")
            BarraNota("Constância dos dividendos", r.notaConstancia, "20%")
            BarraNota("Crescimento do dividendo", r.notaCrescimento, "15%")
            BarraNota("Payout (ideal: 30% a 70%)", r.notaPayout, "15%")
            BarraNota("ROE", r.notaRoe, "10%")
            BarraNota("Endividamento", r.notaDivida, "10%")
            if (r.desconto > 0) LinhaValor("Desconto pelos alertas", "−${Formatos.numero1(r.desconto)} pontos", CorAlerta)
        }

        CartaoSecao("Dividendos por ação, ano a ano") {
            val anos = r.listaProventosPorAno
            GraficoAnos(anos)
            Text(
                "Janelas de 12 meses até hoje, da mais antiga (esquerda) para a mais recente. Em laranja, os 5 anos da " +
                    "mediana. Valores brutos, ajustados por desdobramentos e bonificações. Sem os extraordinários${if (r.extraordinarios > 0) " (${r.extraordinarios} deixado${if (r.extraordinarios > 1) "s" else ""} de fora)" else ""}.",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.TextoApagado,
            )
            LinhaValor("Mediana de 5 anos", Formatos.moeda(r.medianaDividendo))
            LinhaValor("Dividendo recorrente (bruto)", Formatos.moeda(r.dividendoRecorrenteBruto))
            LinhaValor("Pago como JCP (5 anos)", TextoMercado.pct(r.percentualJcp))
            LinhaValor("Dividendo recorrente (líquido do IR do JCP)", Formatos.moeda(r.dividendoRecorrente))
            LinhaValor("DY recorrente líquido", TextoMercado.pct(r.dyRecorrente), Cores.Laranja)
            LinhaValor("DY pelo nível atual (2 a 3 anos)", TextoMercado.pct(r.dyAtual))
            LinhaValor("Anos com proventos (de 10)", r.anosComProventos.toString())
            LinhaValor("Maior corte nos 2 últimos anos", if (r.maiorCorte <= 0) "Nenhum" else TextoMercado.pct(r.maiorCorte * 100))
            LinhaValor("Crescimento do dividendo (ao ano)", TextoMercado.pct(r.crescimentoDividendo, sinal = true))
            LinhaValor("Variação entre os anos (desvio ÷ média)", Formatos.numero2(r.variacaoDividendo))
            LinhaValor("Payout (dividendo ÷ lucro por ação)", TextoMercado.pct(r.payout))
        }

        CartaoSecao("Preço justo") {
            LinhaValor("Cotação", Formatos.moeda(r.cotacao))
            LinhaValor("Bazin (recorrente líquido ÷ 6%)", Formatos.moeda(r.precoBazin))
            LinhaValor("Margem de segurança (Bazin)", TextoMercado.pct(r.margemBazin, sinal = true), corMargem(r.margemBazin))
            if (r.precoGraham != null) {
                LinhaValor("Graham (√22,5 × LPA × VPA)", Formatos.moeda(r.precoGraham))
                LinhaValor("Margem de segurança (Graham)", TextoMercado.pct(r.margemGraham, sinal = true), corMargem(r.margemGraham))
            } else {
                LinhaValor("Graham", "Não se aplica")
                Text("Graham só é calculado com LPA e VPA positivos e P/VP até 3.", style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
            }
        }

        CartaoSecao("Fundamentos") {
            LinhaValor("ROE", TextoMercado.pct(r.roe))
            LinhaValor("Dívida líquida/EBITDA", TextoMercado.divida(r.dividaEbitda, r.caixaLiquido))
            LinhaValor("Liquidez média diária", Formatos.compacto(r.liquidez))
            LinhaValor("Variação em 12 meses", TextoMercado.pct(r.variacao12m, sinal = true), if ((r.variacao12m ?: 0.0) < 0) CorNegativo else Cores.Texto)
        }

        RodapeInformativo(EXPLICACAO)
    }
}

// ------------------------------------------------------------------ quem ficou de fora

/** Empresas com liquidez que não aparecem no radar, com o motivo e busca pelo ticker. */
@Composable
fun RadarForaTela(aoVoltar: () -> Unit, vm: MercadoViewModel = viewModel()) {
    val radar by vm.radar.collectAsState()
    val fora by vm.radarFora.collectAsState()
    var procura by rememberSaveable { mutableStateOf("") }
    TelaFerramenta(titulo = "Por que ficou de fora", aoVoltar = aoVoltar) {
        Text(
            "Empresas que negociam pelo menos R$ 10 milhões por dia e não aparecem no radar. O motivo é o do primeiro " +
                "filtro em que cada uma caiu: pode haver outros.",
            style = MaterialTheme.typography.bodySmall,
            color = Cores.TextoApagado,
        )
        OutlinedTextField(
            value = procura,
            onValueChange = { procura = it },
            label = { Text("Procurar por código ou nome") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val semPiso = radar.orEmpty().filter { categoria(it, vm.pisoDy) == null }.map {
            Triple(it.ticker, it.empresa, "DY recorrente de ${TextoMercado.pct(it.dyRecorrente)}, abaixo do piso de ${TextoMercado.pct(vm.pisoDy)}")
        }
        val todas = (fora.orEmpty().map { Triple(it.ticker, it.empresa, it.motivo) } + semPiso).sortedBy { it.first }
        val t = procura.trim()
        val visiveis = todas.filter { it.first.contains(t, ignoreCase = true) || it.second.contains(t, ignoreCase = true) }
        if (visiveis.isEmpty()) {
            Text(
                if (todas.isEmpty()) "Ainda não há dados. Volte e toque em \"Atualizar agora\"."
                else "Nenhuma empresa encontrada. Ela pode estar no radar ou negociar menos de R$ 10 milhões por dia.",
                style = MaterialTheme.typography.bodyMedium,
                color = Cores.TextoApagado,
            )
        }
        visiveis.forEach { (ticker, empresa, motivo) ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (empresa.isBlank()) ticker else "$ticker · $empresa",
                    fontFamily = Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Cores.Texto,
                )
                Text(motivo.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
            }
        }
        RodapeInformativo(EXPLICACAO)
    }
}

/** Barras dos 10 anos, desenhadas com Canvas. */
@Composable
private fun GraficoAnos(anos: List<Double>) {
    if (anos.isEmpty()) return
    val doMaisAntigo = anos.reversed()
    val maximo = (doMaisAntigo.maxOrNull() ?: 0.0).takeIf { it > 0 } ?: 1.0
    val descricao = "Dividendos por ano, do mais antigo ao mais recente: " + doMaisAntigo.joinToString("; ") { Formatos.moeda(it) }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(110.dp)
            .semantics { contentDescription = descricao },
    ) {
        val n = doMaisAntigo.size
        val vao = size.width / n
        val largura = vao * 0.62f
        doMaisAntigo.forEachIndexed { i, v ->
            val h = (v / maximo).toFloat() * (size.height - 4.dp.toPx())
            val recente = i >= n - 5
            drawRoundRect(
                color = if (recente) Cores.Laranja else Cores.Borda,
                topLeft = Offset(i * vao + (vao - largura) / 2, size.height - h),
                size = Size(largura, maxOf(h, 1.dp.toPx())),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
        }
    }
}
