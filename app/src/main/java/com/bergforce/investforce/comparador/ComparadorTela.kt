package com.bergforce.investforce.comparador

import androidx.compose.runtime.Composable
import com.bergforce.investforce.ui.componentes.EmConstrucao
import com.bergforce.investforce.ui.componentes.TelaFerramenta

/** Tela do Comparador. Na fase 1 é só o esqueleto; o conteúdo vem na fase 3. */
@Composable
fun ComparadorTela(aoVoltar: () -> Unit) {
    TelaFerramenta(titulo = "Comparador", aoVoltar = aoVoltar) {
        EmConstrucao("O Comparador de Investimentos chega numa próxima versão do app.")
    }
}
