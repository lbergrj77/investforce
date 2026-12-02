package com.bergforce.investforce.comparador

import androidx.compose.runtime.Composable
import com.bergforce.investforce.ui.componentes.MenuParametros

/** Menu ⋮ do Comparador. */
@Composable
fun MenuComparador(vm: ComparadorViewModel) = MenuParametros(
    prefixoArquivo = "comparacao",
    nomeCoisa = "comparação",
    gerarJson = vm::arquivoJson,
    gerarLink = vm::link,
    carregarArquivo = vm::carregarArquivo,
    carregarLink = vm::carregarLink,
    rotuloLimpar = "Restaurar exemplo",
    limpar = vm::restaurarExemplo,
)
