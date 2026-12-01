package com.bergforce.investforce.ui.componentes

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.bergforce.investforce.ui.theme.Cores

/** Texto obrigatório em toda tela de resultado (regra 7 do CLAUDE.md). */
const val TEXTO_AVISO_EDUCATIVO = "Simulação educativa, não é recomendação de investimento."

@Composable
fun AvisoEducativo(modifier: Modifier = Modifier) {
    Text(
        text = TEXTO_AVISO_EDUCATIVO,
        style = MaterialTheme.typography.bodySmall,
        color = Cores.TextoApagado,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}
