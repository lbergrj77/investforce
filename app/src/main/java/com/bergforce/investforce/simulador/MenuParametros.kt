package com.bergforce.investforce.simulador

import androidx.compose.runtime.Composable
import com.bergforce.investforce.ui.componentes.MenuParametros

/** Menu ⋮ do Simulador. */
@Composable
fun MenuSimulador(vm: SimuladorViewModel) = MenuParametros(
    prefixoArquivo = "simulacao",
    nomeCoisa = "simulação",
    gerarJson = vm::arquivoJson,
    gerarLink = vm::link,
    carregarArquivo = vm::carregarArquivo,
    carregarLink = vm::carregarLink,
    rotuloLimpar = "Limpar",
    limpar = vm::limpar,
)
