package com.bergforce.investforce.simulador

import androidx.compose.runtime.Composable
import com.bergforce.investforce.ui.componentes.EmConstrucao
import com.bergforce.investforce.ui.componentes.TelaFerramenta

/** Tela do Simulador. Na fase 1 é só o esqueleto; o conteúdo vem na fase 2. */
@Composable
fun SimuladorTela(aoVoltar: () -> Unit) {
    TelaFerramenta(titulo = "Simulador", aoVoltar = aoVoltar) {
        EmConstrucao("O Simulador de Investimentos chega na próxima versão do app.")
    }
}
