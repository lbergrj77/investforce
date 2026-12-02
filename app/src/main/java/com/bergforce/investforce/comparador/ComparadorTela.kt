package com.bergforce.investforce.comparador

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bergforce.investforce.ui.componentes.BotaoTexto
import com.bergforce.investforce.ui.componentes.CampoDinheiro
import com.bergforce.investforce.ui.componentes.CampoNumero
import com.bergforce.investforce.ui.componentes.CartaoSecao
import com.bergforce.investforce.ui.componentes.IconeVoltar
import com.bergforce.investforce.ui.componentes.ParDeCampos
import com.bergforce.investforce.ui.componentes.Segmentado
import com.bergforce.investforce.ui.componentes.Seletor
import com.bergforce.investforce.ui.theme.Cores
import com.bergforce.investforce.ui.theme.EstiloRotulo
import com.bergforce.investforce.ui.theme.Inter
import com.bergforce.investforce.ui.theme.JetBrainsMono
import com.bergforce.investforce.util.Formatos

/** Tela do Comparador: abas Parâmetros e Resultado. */
@Composable
fun ComparadorTela(aoVoltar: () -> Unit, vm: ComparadorViewModel = viewModel()) {
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
        ) {
            IconButton(onClick = aoVoltar, modifier = Modifier.semantics { contentDescription = "Voltar" }) { IconeVoltar() }
            Text("Comparador", style = MaterialTheme.typography.titleLarge, color = Cores.Texto, modifier = Modifier.weight(1f))
            MenuComparador(vm)
        }
        Segmentado(
            opcoes = listOf("Parâmetros", "Resultado"),
            selecionado = vm.aba,
            aoSelecionar = { vm.aba = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        HorizontalDivider(color = Cores.Linha)
        if (vm.aba == 0) AbaParametros(vm) else AbaResultado(vm)
    }
}

// ------------------------------------------------------------------ Parâmetros

@Composable
private fun AbaParametros(vm: ComparadorViewModel) {
    val f = vm.formulario
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        CartaoSecao("Quanto e por quanto tempo") {
            CampoDinheiro("Valor inicial", f.inicialCentavos, { c -> vm.atualizar { it.copy(inicialCentavos = c) } })
            CampoDinheiro("Aporte mensal", f.mensalCentavos, { c -> vm.atualizar { it.copy(mensalCentavos = c) } }, dica = "opcional")
            ParDeCampos(
                { m -> CampoNumero("Prazo", f.prazo, { t -> vm.atualizar { it.copy(prazo = t) } }, m, decimal = true) },
                { m ->
                    Segmentado(
                        opcoes = listOf("Anos", "Meses"),
                        selecionado = if (f.emAnos) 0 else 1,
                        aoSelecionar = { vm.trocarUnidade(it == 0) },
                        modifier = m.padding(top = 8.dp),
                    )
                },
                pesoDireita = 1.2f,
            )
        }

        CartaoSecao("Indicadores (projeção média)") {
            val ind = f.indicadores
            ParDeCampos(
                { m -> CampoNumero("Selic", ind.selic, { t -> vm.atualizarIndicador("selic") { it.copy(selic = t) } }, m, sufixo = "% a.a.") },
                { m -> CampoNumero("CDI", ind.cdi, { t -> vm.atualizarIndicador("cdi") { it.copy(cdi = t) } }, m, sufixo = "% a.a.") },
            )
            ParDeCampos(
                { m -> CampoNumero("IPCA", ind.ipca, { t -> vm.atualizarIndicador("ipca") { it.copy(ipca = t) } }, m, sufixo = "% a.a.") },
                { m -> CampoNumero("TR (poupança)", ind.tr, { t -> vm.atualizarIndicador("tr") { it.copy(tr = t) } }, m, sufixo = "% a.a.", dica = "0") },
            )
            Text(vm.fonte, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
            Text(
                "Você pode editar: o ideal é usar a taxa média que espera para o prazo todo, não só a de hoje.",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.TextoMaisApagado,
            )
        }

        Text("INVESTIMENTOS", style = EstiloRotulo, modifier = Modifier.padding(top = 4.dp))
        f.investimentos.forEachIndexed { i, inv -> CartaoInvestimento(vm, i, inv, podeRemover = f.investimentos.size > 1) }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (f.investimentos.size < ComparadorCalculo.MAX_INVESTIMENTOS) BotaoTexto("+ Adicionar investimento", { vm.adicionarInvestimento() })
            BotaoTexto("Restaurar exemplo", { vm.restaurarExemplo() })
        }

        Erros(vm.validacao.erros)

        Button(
            onClick = { vm.aba = 1 },
            enabled = vm.resultados != null,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = Cores.Laranja, contentColor = Cores.Fundo),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) { Text("Ver resultado", fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun CartaoInvestimento(vm: ComparadorViewModel, i: Int, inv: InvestimentoFormulario, podeRemover: Boolean) {
    val cor = corDoInvestimento(inv.cor)
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Cores.Superficie, RoundedCornerShape(16.dp))
            .border(1.dp, Cores.Linha, RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(12.dp).background(cor, CircleShape))
            Text("INVESTIMENTO ${i + 1}", style = EstiloRotulo, modifier = Modifier.weight(1f))
            if (podeRemover) BotaoTexto("Remover", { vm.removerInvestimento(i) })
        }
        run {
            OutlinedTextField(
                value = inv.nome,
                onValueChange = { t -> vm.atualizarInvestimento(i) { it.copy(nome = t.take(40)) } },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Cores.Laranja, unfocusedBorderColor = Cores.Linha, cursorColor = Cores.Laranja,
                    focusedTextColor = Cores.Texto, unfocusedTextColor = Cores.Texto,
                    focusedContainerColor = Cores.Superficie, unfocusedContainerColor = Cores.Superficie,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Nome do investimento ${i + 1}" },
            )
        }
        val tipos = TipoInvestimento.entries
        Seletor(
            rotulo = "Tipo",
            opcoes = tipos.map { it.nome },
            selecionado = tipos.indexOf(inv.tipo),
            aoSelecionar = { k -> vm.atualizarInvestimento(i) { it.comTipo(tipos[k]) } },
            modifier = Modifier.fillMaxWidth(),
        )
        val idxs = inv.tipo.indexadores
        if (idxs.size > 1) {
            Seletor(
                rotulo = "Rentabilidade",
                opcoes = idxs.map { it.nome },
                selecionado = idxs.indexOf(inv.indexador).coerceAtLeast(0),
                aoSelecionar = { k -> vm.atualizarInvestimento(i) { it.comIndexador(idxs[k]) } },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Text("Rentabilidade: ${inv.indexador.nome}", style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
        }
        if (inv.indexador == Indexador.POUPANCA) {
            Text("Calculada pela regra oficial, com a Selic e a TR informadas.", style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
        } else {
            // Taxa e custos anuais sempre um embaixo do outro
            CampoNumero(
                if (inv.indexador.prefixo.isNotEmpty()) "${inv.indexador.prefixo} taxa" else "Taxa",
                inv.taxa,
                { t -> vm.atualizarInvestimento(i) { it.copy(taxa = t) } },
                sufixo = inv.indexador.unidade,
            )
            CampoNumero("Custos anuais", inv.custo, { t -> vm.atualizarInvestimento(i) { it.copy(custo = t) } }, sufixo = "% a.a.", dica = "0")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Etiqueta(if (inv.tipo.temIr) "IR regressivo" else "Isento de IR", destaque = true)
            Etiqueta(inv.tipo.garantia)
            if (inv.tipo == TipoInvestimento.TESOURO_SELIC) Etiqueta("Custódia isenta até R$ 10 mil")
        }
    }
}

@Composable
private fun Etiqueta(texto: String, destaque: Boolean = false) {
    Text(
        texto,
        fontFamily = JetBrainsMono,
        fontSize = 10.sp,
        color = if (destaque) Cores.Pessego else Cores.TextoApagado,
        modifier = Modifier
            .border(1.dp, if (destaque) Cores.Pessego.copy(alpha = 0.4f) else Cores.Borda, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun Erros(erros: List<String>) {
    if (erros.isEmpty()) return
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF2A1512), RoundedCornerShape(12.dp))
            .border(1.dp, Color(0xFF5C2A22), RoundedCornerShape(12.dp))
            .padding(14.dp),
    ) {
        erros.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = Color(0xFFF2B8AE)) }
    }
}

// ------------------------------------------------------------------ Resultado

@Composable
private fun AbaResultado(vm: ComparadorViewModel) {
    // ord: do maior para o menor (posições); lista: na ordem cadastrada (como é exibido)
    val ord = vm.resultados
    val lista = vm.resultadosNaOrdem
    val p = vm.validacao.parametros
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        if (ord == null || lista == null || p == null) {
            Text("Corrija os parâmetros para ver o resultado.", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoApagado)
            Erros(vm.validacao.erros)
            return@Column
        }

        CartaoSecao("Ranking: valor líquido no resgate") {
            Text(
                "${ComparadorCalculo.prazoTexto(p.meses)} · ${Formatos.moeda(ord[0].investido)} investidos",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.TextoApagado,
            )
            val minRend = minOf(0.0, ord.minOf { it.rendimentoLiquido })
            val maxRend = ord.maxOf { it.rendimentoLiquido }
            // Exibidos na ordem cadastrada; o "1º, 2º..." mostra a posição pelo valor líquido
            lista.forEach { r -> ItemRanking(ord.indexOfFirst { it === r }, r, ord, minRend, maxRend) }
        }

        CartaoSecao("Valor líquido ao longo do tempo") {
            Text(
                "Quanto você teria se resgatasse naquele mês, já descontados IR e custos",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.TextoApagado,
            )
            Legenda(lista)
            GraficoComparador(lista, p.meses, vm.mesSelecionado, { vm.mesSelecionado = it })
            val sel = vm.mesSelecionado
            if (sel != null) DetalheMes(lista, sel)
            else Text("Toque ou arraste no gráfico para ver cada mês.", style = MaterialTheme.typography.bodySmall, color = Cores.TextoMaisApagado)
        }

        CartaoSecao("Comparação detalhada") {
            Text(
                "Na ordem dos investimentos · ${Formatos.moeda(ord[0].investido)} investidos em todos · em laranja, o de maior valor líquido",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.TextoApagado,
            )
            TabelaDetalhada(lista, ord[0], p)
        }

        CartaoTaxaEquivalente(vm, p.meses)

        Text(
            "Simulação educativa, não é recomendação de investimento. Premissas: taxas constantes durante todo o prazo; " +
                "aportes no fim de cada mês; \"% do CDI\" aplicado sobre a taxa diária (base 252 dias úteis); Imposto de Renda " +
                "pela tabela regressiva (22,5% até 180 dias, 20% até 360, 17,5% até 720 e 15% acima), calculado separadamente " +
                "para cada aporte conforme o tempo dele aplicado; IOF ignorado (só incide em resgates com menos de 30 dias). " +
                "Custos anuais (taxa de custódia da B3 no Tesouro Direto, 0,20% a.a., ou taxa de administração) descontados mês " +
                "a mês. Títulos prefixados e IPCA+ considerados levados até o vencimento, sem marcação a mercado. Poupança: 0,5% " +
                "a.m. + TR com a Selic acima de 8,5% a.a., ou 70% da Selic + TR caso contrário. Isenções de IR valem para pessoa " +
                "física. Não considera come-cotas, spread de corretoras nem risco de crédito do emissor.",
            style = MaterialTheme.typography.bodySmall,
            color = Cores.TextoApagado,
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ItemRanking(k: Int, r: ResultadoInvestimento, ord: List<ResultadoInvestimento>, minRend: Double, maxRend: Double) {
    val cor = corDoInvestimento(r.investimento.cor)
    val vencedor = k == 0
    val diferenca = if (vencedor) ord.getOrNull(1)?.let { "${Formatos.moeda(r.liquido - it.liquido)} a mais que o 2º" } ?: ""
    else "${Formatos.moeda(ord[0].liquido - r.liquido)} a menos"
    val fracao = if (maxRend > minRend) ((r.rendimentoLiquido - minRend) / (maxRend - minRend)).coerceIn(0.0, 1.0).toFloat() else 1f
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(if (vencedor) Cores.Laranja.copy(alpha = 0.08f) else Cores.Superficie2, RoundedCornerShape(12.dp))
            .border(1.dp, if (vencedor) Cores.Laranja.copy(alpha = 0.5f) else Cores.Linha, RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${k + 1}º", fontFamily = JetBrainsMono, fontSize = 13.sp, color = Cores.TextoApagado)
            Box(Modifier.size(10.dp).background(cor, CircleShape))
            Text(
                r.investimento.nome.ifBlank { r.investimento.tipo.nome },
                fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Cores.Texto,
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            Formatos.moeda(r.liquido),
            fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 20.sp,
            color = if (vencedor) Cores.Laranja else Cores.Texto,
        )
        Text(
            "Rendimento líquido ${Formatos.moeda(r.rendimentoLiquido)} · ${Formatos.numero2(r.taxaLiquidaAnual * 100)}% a.a. líquido" +
                (r.percentualDoCdi?.let { " (${Formatos.numero1(it)}% do CDI)" } ?: ""),
            style = MaterialTheme.typography.bodySmall,
            color = Cores.TextoApagado,
        )
        if (diferenca.isNotEmpty()) Text(diferenca, style = MaterialTheme.typography.bodySmall, color = if (vencedor) Cores.Pessego else Cores.TextoMaisApagado)
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(Cores.Linha, RoundedCornerShape(2.dp))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fracao)
                    .fillMaxHeight()
                    .background(cor, RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
private fun Legenda(ord: List<ResultadoInvestimento>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        (ord.map { corDoInvestimento(it.investimento.cor) to it.investimento.nome } + (Color(0xFF5E5E5E) to "Total investido"))
            .chunked(2)
            .forEach { par ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    par.forEach { (cor, nome) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            Box(Modifier.size(9.dp).background(cor, CircleShape))
                            Text(nome, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado, maxLines = 1)
                        }
                    }
                    if (par.size == 1) Spacer(Modifier.weight(1f))
                }
            }
    }
}

/** Valores do mês tocado, do maior para o menor (como a dica do gráfico do site). */
@Composable
private fun DetalheMes(ord: List<ResultadoInvestimento>, m: Int) {
    val titulo = if (m == 0) "Início" else "Mês $m (${ComparadorCalculo.prazoTexto(m)})"
    val linhas = (ord.map { Triple(corDoInvestimento(it.investimento.cor), it.investimento.nome, it.liquidoPorMes[m]) } +
        Triple(Color(0xFF5E5E5E), "Total investido", ord[0].investidoPorMes[m]))
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Cores.Superficie2, RoundedCornerShape(12.dp))
            .border(1.dp, Cores.Borda, RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Text(titulo, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Cores.Texto)
        linhas.forEach { (cor, nome, valor) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).background(cor, CircleShape))
                Text(nome, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado, modifier = Modifier.weight(1f), maxLines = 1)
                Text(Formatos.moeda(valor), style = MaterialTheme.typography.bodySmall, color = Cores.Texto)
            }
        }
    }
}

private class ColunaTabela(val titulo: String, val largura: Dp, val valor: (ResultadoInvestimento) -> String)

@Composable
private fun TabelaDetalhada(ord: List<ResultadoInvestimento>, melhor: ResultadoInvestimento, p: ParametrosComparacao) {
    val pct = { v: Double -> Formatos.numero2(v * 100) + "%" }
    val colunas = buildList {
        add(ColunaTabela("Investimento", 150.dp) { it.investimento.nome.ifBlank { it.investimento.tipo.nome } })
        add(ColunaTabela("Tipo", 130.dp) { it.investimento.tipo.nome })
        add(ColunaTabela("Taxa contratada", 130.dp) { ComparadorCalculo.taxaTexto(it.investimento) })
        add(ColunaTabela("Rentab. bruta a.a.", 96.dp) { pct(it.taxaBrutaAnual) })
        add(ColunaTabela("Saldo bruto", 120.dp) { Formatos.moeda(it.saldoBruto) })
        add(ColunaTabela("Custos", 110.dp) { if (it.custos > 0.005) "− " + Formatos.moeda(it.custos) else "—" })
        add(ColunaTabela("Imposto de Renda", 120.dp) { if (it.investimento.tipo.temIr) "− " + Formatos.moeda(it.ir) else "Isento" })
        add(ColunaTabela("Valor líquido", 120.dp) { Formatos.moeda(it.liquido) })
        add(ColunaTabela("Rendimento líquido", 120.dp) { Formatos.moeda(it.rendimentoLiquido) })
        add(ColunaTabela("Rentab. líquida a.a.", 100.dp) { pct(it.taxaLiquidaAnual) })
        add(ColunaTabela("% do CDI líquido", 96.dp) { r -> r.percentualDoCdi?.let { Formatos.numero1(it) + "%" } ?: "—" })
        if (p.ipca != 0.0) add(ColunaTabela("Ganho real a.a. (acima do IPCA)", 120.dp) { pct(it.ganhoReal) })
    }
    Column(Modifier.horizontalScroll(rememberScrollState())) {
        Row(Modifier.background(Cores.Superficie2).padding(vertical = 8.dp)) {
            colunas.forEach { c ->
                Text(
                    c.titulo.uppercase(),
                    style = EstiloRotulo.copy(fontSize = 9.sp, letterSpacing = 0.5.sp),
                    modifier = Modifier.width(c.largura).padding(horizontal = 6.dp),
                )
            }
        }
        ord.forEachIndexed { k, r ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(if (r === melhor) Cores.Laranja.copy(alpha = 0.08f) else Color.Transparent)
                    .padding(vertical = 10.dp),
            ) {
                colunas.forEachIndexed { i, c ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.width(c.largura).padding(horizontal = 6.dp)) {
                        if (i == 0) {
                            Box(Modifier.size(8.dp).background(corDoInvestimento(r.investimento.cor), CircleShape))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            c.valor(r),
                            fontFamily = Inter,
                            fontSize = 12.sp,
                            fontWeight = if (c.titulo == "Valor líquido" || i == 0) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (c.titulo == "Valor líquido" && r === melhor) Cores.Laranja else if (i == 0 || c.titulo == "Valor líquido") Cores.Texto else Cores.TextoApagado,
                        )
                    }
                }
            }
            HorizontalDivider(color = Cores.Linha, modifier = Modifier.width(colunas.fold(0.dp) { a, c -> a + c.largura }))
        }
    }
}

@Composable
private fun CartaoTaxaEquivalente(vm: ComparadorViewModel, meses: Int) {
    CartaoSecao("Taxa equivalente: isento × tributado") {
        Text(
            "Um investimento isento (LCI, LCA, CRI, CRA) que paga",
            style = MaterialTheme.typography.bodySmall,
            color = Cores.TextoApagado,
        )
        CampoNumero("Taxa do isento", vm.formulario.taxaEquivalente, { t -> vm.atualizar { it.copy(taxaEquivalente = t) } }, sufixo = "% do CDI")
        Text("equivale a um CDB que paga:", style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
        val v = Formatos.lerNumero(vm.formulario.taxaEquivalente)
        val ok = v != null && !v.isNaN() && v > 0
        val faixa = ComparadorCalculo.aliquota(meses)
        ComparadorCalculo.FAIXAS_IR.chunked(2).forEach { par ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                par.forEach { (aliquota, rotulo) ->
                    val ativa = aliquota == faixa
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .background(if (ativa) Cores.Laranja.copy(alpha = 0.1f) else Cores.Superficie2, RoundedCornerShape(12.dp))
                            .border(1.dp, if (ativa) Cores.Laranja.copy(alpha = 0.6f) else Cores.Linha, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                    ) {
                        Text(rotulo, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
                        Text(
                            if (ok) Formatos.numero1(ComparadorCalculo.taxaEquivalente(v!!, aliquota)) + "%" else "—",
                            fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 20.sp,
                            color = if (ativa) Cores.Laranja else Cores.Texto,
                        )
                        Text("do CDI · IR ${Formatos.numero1(aliquota * 100)}%", style = MaterialTheme.typography.bodySmall, color = Cores.TextoMaisApagado)
                    }
                }
            }
        }
        Text(
            "Regra prática: taxa do isento ÷ (1 − alíquota de IR). Vale para um aporte único mantido até o fim. " +
                "Em destaque, a faixa de IR do prazo que você escolheu.",
            style = MaterialTheme.typography.bodySmall,
            color = Cores.TextoMaisApagado,
            textAlign = TextAlign.Start,
        )
    }
}
