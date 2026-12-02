package com.bergforce.investforce.simulador

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bergforce.investforce.ui.componentes.AvisoEducativo
import com.bergforce.investforce.ui.componentes.BotaoTexto
import com.bergforce.investforce.ui.componentes.CampoDinheiro
import com.bergforce.investforce.ui.componentes.CampoNumero
import com.bergforce.investforce.ui.componentes.CartaoKpi
import com.bergforce.investforce.ui.componentes.CartaoSecao
import com.bergforce.investforce.ui.componentes.IconeVoltar
import com.bergforce.investforce.ui.componentes.LinhaInterruptor
import com.bergforce.investforce.ui.componentes.Segmentado
import com.bergforce.investforce.ui.componentes.Seletor
import com.bergforce.investforce.ui.theme.Cores
import com.bergforce.investforce.ui.theme.EstiloRotulo
import com.bergforce.investforce.ui.theme.Inter
import com.bergforce.investforce.ui.theme.JetBrainsMono
import com.bergforce.investforce.util.Formatos

private val NOMES_MESES = listOf(
    "janeiro", "fevereiro", "março", "abril", "maio", "junho",
    "julho", "agosto", "setembro", "outubro", "novembro", "dezembro",
)

/** Tela do Simulador: abas Parâmetros, Resultado e Tabela. */
@Composable
fun SimuladorTela(aoVoltar: () -> Unit, vm: SimuladorViewModel = viewModel()) {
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
            Text("Simulador", style = MaterialTheme.typography.titleLarge, color = Cores.Texto, modifier = Modifier.weight(1f))
            BotaoTexto("Limpar", aoTocar = vm::limpar)
        }
        Segmentado(
            opcoes = listOf("Parâmetros", "Resultado", "Tabela"),
            selecionado = vm.aba,
            aoSelecionar = { vm.aba = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        HorizontalDivider(color = Cores.Linha)
        when (vm.aba) {
            0 -> AbaParametros(vm)
            1 -> AbaResultado(vm)
            else -> AbaTabela(vm)
        }
    }
}

// ------------------------------------------------------------------ Parâmetros

@Composable
private fun AbaParametros(vm: SimuladorViewModel) {
    val f = vm.formulario
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        CartaoEtapas(vm)
        vm.validacao.parametros?.let {
            Text(ResumoEtapas.total(it), style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
        }

        CartaoSecao("Geral") {
            CampoNumero("Idade atual", f.idade, { t -> vm.atualizar { it.copy(idade = t) } }, sufixo = "anos", dica = "opcional", decimal = false)
            SeletorMesAno("Início", f.inicio) { novo -> vm.atualizar { it.copy(inicio = novo) } }
            Text("Aporte feito no", style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
            Segmentado(
                opcoes = listOf("Fim do mês", "Início do mês"),
                selecionado = if (f.momento == MomentoAporte.FIM) 0 else 1,
                aoSelecionar = { i -> vm.atualizar { it.copy(momento = if (i == 0) MomentoAporte.FIM else MomentoAporte.INICIO) } },
                modifier = Modifier.fillMaxWidth(),
            )
            val ajuda = "Informe uma inflação para usar esta opção."
            LinhaInterruptor(
                "Descontar a inflação (valores de hoje)",
                f.descontarInflacao,
                { v -> vm.atualizar { it.copy(descontarInflacao = v) } },
                habilitado = f.temInflacao,
                ajuda = ajuda,
            )
            LinhaInterruptor(
                "Reajustar o aporte mensal pela inflação",
                f.reajustar,
                { v -> vm.atualizar { it.copy(reajustar = v) } },
                habilitado = f.temInflacao,
                ajuda = ajuda,
            )
        }

        CartaoAvulsos(vm)

        Erros(vm.validacao.erros)

        Button(
            onClick = { vm.aba = 1 },
            enabled = vm.resultado != null,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = Cores.Laranja, contentColor = Cores.Fundo),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) { Text("Ver resultado", fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
        Spacer(Modifier.height(8.dp))
    }
}

/** Carrossel de etapas: cada etapa tem aportes, rentabilidade, inflação e duração próprios. */
@Composable
private fun CartaoEtapas(vm: SimuladorViewModel) {
    val contexto = LocalContext.current
    val f = vm.formulario
    val n = f.etapas.size
    val k = vm.etapaAtual.coerceIn(0, n - 1)
    val e = f.etapas[k]
    CartaoSecao("Etapas") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Etapa ${k + 1} de $n", fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Cores.Texto, modifier = Modifier.weight(1f))
            IconButton(onClick = { vm.irParaEtapa(k - 1) }, enabled = k > 0, modifier = Modifier.semantics { contentDescription = "Etapa anterior" }) {
                IconeVoltar(cor = if (k > 0) Cores.Laranja else Cores.TextoMaisApagado, tamanho = 20.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(n) { i ->
                    Box(
                        Modifier
                            .size(if (i == k) 9.dp else 7.dp)
                            .background(if (i == k) Cores.Laranja else Cores.Borda, CircleShape)
                    )
                }
            }
            IconButton(onClick = { vm.irParaEtapa(k + 1) }, enabled = k < n - 1, modifier = Modifier.semantics { contentDescription = "Próxima etapa" }) {
                com.bergforce.investforce.ui.componentes.IconeAvancar(cor = if (k < n - 1) Cores.Laranja else Cores.TextoMaisApagado, tamanho = 20.dp)
            }
        }

        // key(k): ao trocar de etapa, os campos são recriados com os valores da nova etapa
        androidx.compose.runtime.key(k) {
            CampoDinheiro(
                if (k == 0) "Aporte inicial" else "Aporte extra no início da etapa",
                e.inicialCentavos,
                { c -> vm.atualizarEtapa(k) { it.copy(inicialCentavos = c) } },
                dica = if (k == 0) "0,00" else "opcional",
            )
            CampoDinheiro("Aporte mensal", e.mensalCentavos, { c -> vm.atualizarEtapa(k) { it.copy(mensalCentavos = c) } })
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                CampoDinheiro(
                    "Aporte anual",
                    e.anualCentavos,
                    { c -> vm.atualizarEtapa(k) { it.copy(anualCentavos = c) } },
                    modifier = Modifier.weight(1.4f),
                    dica = "opcional",
                )
                Seletor(
                    rotulo = "No mês de",
                    opcoes = NOMES_MESES,
                    selecionado = e.mesAnual - 1,
                    aoSelecionar = { i -> vm.atualizarEtapa(k) { it.copy(mesAnual = i + 1) } },
                    modifier = Modifier.weight(1f).padding(top = 8.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CampoNumero("Rentabilidade", e.taxa, { t -> vm.atualizarEtapa(k) { it.copy(taxa = t) } }, Modifier.weight(1f), sufixo = "% a.a.")
                CampoNumero("Inflação", e.inflacao, { t -> vm.atualizarEtapa(k) { it.copy(inflacao = t) } }, Modifier.weight(1f), sufixo = "% a.a.", dica = "opc.")
            }
            CampoNumero("Duração", e.anos, { t -> vm.atualizarEtapa(k) { it.copy(anos = t) } }, sufixo = "anos", decimal = false)
        }
        vm.validacao.parametros?.let {
            Text(ResumoEtapas.daEtapa(it, k), style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
        }

        val clonar = vm.inserindoClone
        if (clonar == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (n < SimuladorFormulario.MAX_ETAPAS) {
                    BotaoTexto("+ Adicionar", { vm.abrirInsercao(clonar = false) })
                    BotaoTexto("Clonar", { vm.abrirInsercao(clonar = true) })
                }
                if (n > 1) BotaoTexto("Remover", { vm.removerEtapaAtual() })
            }
        } else {
            val opcoes = (0 until n).map { "Antes da etapa ${it + 1}" } + "Depois da etapa $n (no fim)"
            Seletor(
                rotulo = if (clonar) "Onde colocar a cópia da etapa ${k + 1}?" else "Onde colocar a nova etapa?",
                opcoes = opcoes,
                selecionado = vm.posicaoInsercao.coerceIn(0, n),
                aoSelecionar = { vm.posicaoInsercao = it },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        vm.confirmarInsercao()?.let { Toast.makeText(contexto, it, Toast.LENGTH_SHORT).show() }
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = Cores.Laranja, contentColor = Cores.Fundo),
                ) { Text("Inserir", fontFamily = Inter, fontWeight = FontWeight.SemiBold) }
                BotaoTexto("Cancelar", { vm.cancelarInsercao() })
            }
        }
    }
}

/** Aportes avulsos: valores únicos num mês do calendário (venda de um bem, bônus...). */
@Composable
private fun CartaoAvulsos(vm: SimuladorViewModel) {
    val f = vm.formulario
    val p = vm.validacao.parametros
    CartaoSecao("Aportes avulsos") {
        if (f.avulsos.isEmpty()) {
            Text(
                "Valores únicos, como a venda de um bem ou um bônus. Avulsos no mesmo mês são somados.",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.TextoApagado,
            )
        }
        f.avulsos.forEachIndexed { i, a ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Aporte avulso ${i + 1}", style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado, modifier = Modifier.weight(1f))
                    BotaoTexto("Remover", { vm.removerAvulso(i) })
                }
                SeletorMesAno("Data do aporte", a.mes) { novo -> vm.atualizarAvulso(i, a.copy(mes = novo)) }
                CampoDinheiro("Valor", a.valorCentavos, { c -> vm.atualizarAvulso(i, a.copy(valorCentavos = c)) })
                p?.let { ValidadorSimulador.avisoAvulsoForaDoPeriodo(it, a.mes) }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Cores.Pessego)
                }
            }
            if (i < f.avulsos.size - 1) HorizontalDivider(color = Cores.Linha)
        }
        BotaoTexto("+ Adicionar aporte avulso", { vm.adicionarAvulso() })
    }
}

/**
 * Mês e ano em campos separados: o mês num menu e o ano digitado (4 dígitos).
 * O ano só é aplicado quando for válido; enquanto isso o campo mostra o que foi digitado.
 */
@Composable
private fun SeletorMesAno(rotulo: String, valor: AnoMes, aoMudar: (AnoMes) -> Unit) {
    var anoTexto by remember(valor.ano) { mutableStateOf(valor.ano.toString()) }
    Text(rotulo, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Seletor(
            rotulo = "Mês",
            opcoes = NOMES_MESES,
            selecionado = valor.mes - 1,
            aoSelecionar = { i -> aoMudar(AnoMes(valor.ano, i + 1)) },
            modifier = Modifier.weight(1.3f).padding(top = 8.dp),
        )
        CampoNumero(
            "Ano",
            anoTexto,
            { t ->
                anoTexto = t.filter { it.isDigit() }.take(4)
                anoTexto.toIntOrNull()?.takeIf { anoTexto.length == 4 && it in 1900..2200 }?.let { aoMudar(AnoMes(it, valor.mes)) }
            },
            Modifier.weight(1f),
            decimal = false,
        )
    }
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
private fun AbaResultado(vm: SimuladorViewModel) {
    val r = vm.resultado
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        if (r == null) {
            Text("Corrija os parâmetros para ver o resultado.", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoApagado)
            Erros(vm.validacao.erros)
            return@Column
        }
        val p = r.parametros
        val k = SimuladorCalculo.kpis(r)
        val u = r.ultima
        val idadeFim = SimuladorCalculo.idadeNoMes(p, u.m)
        val nEtapas = p.etapas.size

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CartaoKpi(
                "Saldo final",
                Formatos.moedaSemCentavos(k.saldoFinal),
                "em ${u.data.rotulo()}" + (idadeFim?.let { " · aos $it anos" } ?: "") + (if (p.real) " · valores de hoje" else ""),
                destaque = true,
                modifier = Modifier.weight(1f),
            )
            CartaoKpi(
                "Total investido",
                Formatos.moedaSemCentavos(k.totalInvestido),
                "${p.anosTotais * 12} meses" + (if (nEtapas > 1) " em $nEtapas etapas" else ""),
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CartaoKpi(
                "Juros ganhos",
                Formatos.moedaSemCentavos(k.jurosGanhos),
                k.jurosPercentualDoSaldo?.let { Formatos.numero(it) + "% do saldo final" } ?: "—",
                modifier = Modifier.weight(1f),
            )
            CartaoKpi(
                "Rendimento mensal",
                Formatos.moedaSemCentavos(k.rendimentoMensal),
                null,
                modifier = Modifier.weight(1f),
                explicacao = "É quanto o saldo final rende em um mês (saldo final × ${Formatos.numero(k.taxaMensalPercentual)}% a.m." +
                    (if (nEtapas > 1) ", taxa da última etapa" else "") +
                    "). Mostra quanto você poderia sacar por mês, só dos rendimentos, sem diminuir o valor acumulado, " +
                    "se parasse de aportar no fim do período." +
                    (k.ganhoRealAnual?.let { "\n\nGanho real: ${Formatos.numero(it)}% a.a. (rentabilidade descontada a inflação)." } ?: ""),
            )
        }
        Text(textoBase(p), style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)

        CartaoSecao("Evolução") {
            Segmentado(
                opcoes = listOf("Saldo", "Rendimento mensal"),
                selecionado = if (vm.modoGrafico == ModoGrafico.SALDO) 0 else 1,
                aoSelecionar = { i ->
                    vm.modoGrafico = if (i == 0) ModoGrafico.SALDO else ModoGrafico.RENDA
                    vm.mesSelecionado = null
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Legenda(vm.modoGrafico)
            GraficoSimulador(
                resultado = r,
                modo = vm.modoGrafico,
                metas = vm.metasAtingidas,
                mesSelecionado = vm.mesSelecionado,
                aoSelecionarMes = { vm.mesSelecionado = it },
                resumoAcessivel = "Gráfico: saldo final de ${Formatos.moeda(k.saldoFinal)} em ${u.data.rotulo()}, " +
                    "com ${Formatos.moeda(k.totalInvestido)} investidos.",
            )
            val sel = vm.mesSelecionado
            if (sel != null) DetalheMes(r, sel, vm.modoGrafico)
            else Text("Toque ou arraste no gráfico para ver cada mês.", style = MaterialTheme.typography.bodySmall, color = Cores.TextoMaisApagado)
        }

        CartaoMetas(vm, r)

        BotoesExportacao(r, vm.metasAtingidas, vm.modoGrafico)

        Text(
            "Simulação educativa, não é recomendação de investimento. A rentabilidade anual é convertida na taxa mensal " +
                "equivalente, (1 + a)^(1/12) − 1, e considerada constante. Não considera Imposto de Renda, IOF, taxas de " +
                "administração ou custódia. Rentabilidade passada não garante rentabilidade futura.",
            style = MaterialTheme.typography.bodySmall,
            color = Cores.TextoApagado,
        )
        Spacer(Modifier.height(8.dp))
    }
}

private fun textoBase(p: ParametrosSimulacao): String = when {
    !p.real -> "Valores nominais"
    p.inflacaoUnica != null -> "Valores de hoje (descontada a inflação de ${Formatos.numero(p.inflacaoUnica!!)}% a.a.)"
    else -> "Valores de hoje (descontada a inflação de cada etapa)"
}

@Composable
private fun Legenda(modo: ModoGrafico) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        if (modo == ModoGrafico.SALDO) {
            ItemLegenda(Cores.SerieSaldo, "Saldo")
            ItemLegenda(Cores.SerieInvestido, "Total investido")
        } else {
            ItemLegenda(Cores.SerieSaldo, "Rendimento do mês")
        }
    }
}

@Composable
private fun ItemLegenda(cor: Color, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).background(cor, CircleShape))
        Text(texto, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
    }
}

/** Detalhe do mês tocado, como a dica do gráfico do site. */
@Composable
private fun DetalheMes(r: ResultadoSimulacao, m: Int, modo: ModoGrafico) {
    val l = r.linhas[m]
    val p = r.parametros
    val real = p.real
    fun v(x: Double) = Formatos.moeda(SimuladorCalculo.exibido(x, l, real))
    val idade = SimuladorCalculo.idadeNoMes(p, m)
    val titulo = "${l.data.rotulo()} · mês $m (${SimuladorCalculo.duracaoCurta(m)})" +
        (idade?.let { " · aos $it anos" } ?: "") +
        (if (p.etapas.size > 1) " · etapa ${l.etapa}" else "")
    val linhas = buildList {
        if (modo == ModoGrafico.SALDO) {
            add("Saldo" to v(l.saldo))
            add("Total investido" to v(l.investido))
            add("Rendimento do mês" to v(l.juros))
            add("Juros acumulados" to Formatos.moeda(SimuladorCalculo.exibido(l.saldo, l, real) - SimuladorCalculo.exibido(l.investido, l, real)))
        } else {
            add("Rendimento do mês" to v(l.juros))
            add("Saldo" to v(l.saldo))
            add("Aporte do mês" to v(l.aporte))
        }
        if (l.anual > 0) add("Aporte anual" to v(l.anual))
        if (l.avulso > 0) add("Aporte avulso" to v(l.avulso))
        if (l.extra > 0 && m > 0) add("Aporte extra da etapa" to v(l.extra))
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Cores.Superficie2, RoundedCornerShape(12.dp))
            .border(1.dp, Cores.Borda, RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Text(titulo, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Cores.Texto)
        linhas.forEach { (rotulo, valor) ->
            Row {
                Text(rotulo, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado, modifier = Modifier.weight(1f))
                Text(valor, style = MaterialTheme.typography.bodySmall, color = Cores.Texto)
            }
        }
    }
}

@Composable
private fun CartaoMetas(vm: SimuladorViewModel, r: ResultadoSimulacao) {
    val renda = vm.modoGrafico == ModoGrafico.RENDA
    val centavos = if (renda) vm.formulario.metasRenda else vm.formulario.metasSaldo
    CartaoSecao(if (renda) "Metas de rendimento mensal" else "Metas de saldo") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CampoDinheiro("Meta 1", centavos[0], { vm.atualizarMeta(0, it) }, Modifier.weight(1f), dica = if (renda) "5.000,00" else "250.000,00")
            CampoDinheiro("Meta 2", centavos[1], { vm.atualizarMeta(1, it) }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CampoDinheiro("Meta 3", centavos[2], { vm.atualizarMeta(2, it) }, Modifier.weight(1f))
            CampoDinheiro("Meta 4", centavos[3], { vm.atualizarMeta(3, it) }, Modifier.weight(1f))
        }
        val p = r.parametros
        vm.metasAtingidas.forEach { meta ->
            val l = meta.linha
            val texto = if (l != null) {
                val idade = SimuladorCalculo.idadeNoMes(p, l.m)
                "Atingida em ${l.data.rotulo()}, mês ${l.m}" + (idade?.let { " · aos $it anos" } ?: "") + " · ${SimuladorCalculo.duracao(l.m)}"
            } else {
                val u = r.ultima
                val atual = SimuladorCalculo.valorSerie(u, vm.modoGrafico, p.real)
                "Não atingida em ${p.anosTotais} anos · Faltam ${Formatos.moeda(meta.valor - atual)} no fim do período"
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Cores.Superficie2, RoundedCornerShape(10.dp))
                    .padding(10.dp),
            ) {
                Text(
                    "Meta ${meta.indice + 1} · ${Formatos.moeda(meta.valor)}",
                    fontFamily = JetBrainsMono, fontSize = 11.sp, color = Cores.Pessego,
                )
                Text(texto, style = MaterialTheme.typography.bodySmall, color = if (l != null) Cores.Texto else Cores.TextoApagado)
            }
        }
    }
}

// ------------------------------------------------------------------ Tabela

private data class Coluna(val titulo: String, val largura: Dp, val valor: (LinhaTabela) -> String)

@Composable
private fun AbaTabela(vm: SimuladorViewModel) {
    val r = vm.resultado
    if (r == null) {
        Box(Modifier.fillMaxSize().padding(16.dp)) {
            Text("Corrija os parâmetros para ver a tabela.", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoApagado)
        }
        return
    }
    val p = r.parametros
    val anual = vm.tabelaAnual
    val linhas = if (anual) SimuladorCalculo.tabelaAnual(r) else SimuladorCalculo.tabelaMensal(r)
    val destacados = vm.metasAtingidas.mapNotNull { it.linha?.m?.let { m -> SimuladorCalculo.mesDestacado(m, anual) } }.toSet()

    val dinheiro: (Double) -> String = { Formatos.moeda(it) }
    val colunas = buildList {
        add(Coluna(if (anual) "Ano" else "Mês", 52.dp) { it.numero.toString() })
        add(Coluna("Data", 80.dp) { it.data.rotulo() })
        if (p.idade != null) add(Coluna("Idade", 52.dp) { it.idade.toString() })
        if (p.etapas.size > 1) add(Coluna("Etapa", 52.dp) { it.etapa.toString() })
        add(Coluna(if (anual) "Aportes no ano" else "Aporte", 124.dp) { dinheiro(it.aporte) })
        if (p.temInflacao) add(Coluna(if (anual) "Aportes (valores de hoje)" else "Aporte (valores de hoje)", 124.dp) { dinheiro(it.aporteReal) })
        add(Coluna(if (anual) "Juros no ano" else "Juros do mês", 124.dp) { dinheiro(it.juros) })
        add(Coluna("Total investido", 136.dp) { dinheiro(it.investido) })
        add(Coluna("Juros acumulados", 136.dp) { dinheiro(it.jurosAcumulados) })
        add(Coluna("Saldo", 148.dp) { dinheiro(it.saldo) })
    }
    val larguraTotal = colunas.fold(0.dp) { acc, c -> acc + c.largura } + 16.dp

    Column(Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Segmentado(
                opcoes = listOf("Anual", "Mensal"),
                selecionado = if (anual) 0 else 1,
                aoSelecionar = { vm.tabelaAnual = it == 0 },
                modifier = Modifier.width(200.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(textoBase(p).substringBefore(" ("), style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
        }
        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
            BotoesExportacao(r, vm.metasAtingidas, vm.modoGrafico)
        }
        Box(
            Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState())
        ) {
            LazyColumn(Modifier.width(larguraTotal).fillMaxSize()) {
                item {
                    Row(
                        Modifier
                            .background(Cores.Superficie2)
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        colunas.forEach { c ->
                            Text(
                                c.titulo.uppercase(),
                                style = EstiloRotulo.copy(fontSize = 9.sp, letterSpacing = 0.5.sp),
                                textAlign = if (c.largura > 100.dp) TextAlign.End else TextAlign.Start,
                                modifier = Modifier.width(c.largura).padding(horizontal = 4.dp),
                            )
                        }
                    }
                }
                items(linhas, key = { it.m }) { l ->
                    val destaque = l.m in destacados
                    Row(
                        Modifier
                            .background(if (destaque) Cores.Pessego.copy(alpha = 0.12f) else Color.Transparent)
                            .padding(horizontal = 8.dp, vertical = 9.dp)
                    ) {
                        colunas.forEach { c ->
                            Text(
                                c.valor(l),
                                fontFamily = Inter,
                                fontSize = 12.sp,
                                color = if (c.titulo == "Saldo") Cores.Texto else Cores.TextoApagado,
                                fontWeight = if (c.titulo == "Saldo") FontWeight.SemiBold else FontWeight.Normal,
                                textAlign = if (c.largura > 100.dp) TextAlign.End else TextAlign.Start,
                                maxLines = 1,
                                modifier = Modifier.width(c.largura).padding(horizontal = 4.dp),
                            )
                        }
                    }
                    HorizontalDivider(color = Cores.Linha, modifier = Modifier.width(larguraTotal))
                }
                item {
                    AvisoEducativo(Modifier.width(360.dp).padding(16.dp))
                }
            }
        }
    }
}
