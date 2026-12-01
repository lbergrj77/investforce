package com.bergforce.investforce.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bergforce.investforce.ui.theme.Cores

/**
 * Estrutura comum das telas de ferramenta: barra superior com "voltar" e título,
 * e o conteúdo com rolagem vertical.
 */
@Composable
fun TelaFerramenta(
    titulo: String,
    aoVoltar: () -> Unit,
    conteudo: @Composable ColumnScope.() -> Unit,
) {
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
            IconButton(
                onClick = aoVoltar,
                modifier = Modifier.semantics { contentDescription = "Voltar" },
            ) {
                IconeVoltar()
            }
            Spacer(Modifier.width(4.dp))
            Text(titulo, style = MaterialTheme.typography.titleLarge, color = Cores.Texto)
        }
        HorizontalDivider(color = Cores.Linha)
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            content = conteudo,
        )
    }
}

/** Conteúdo provisório das ferramentas na fase 1. */
@Composable
fun EmConstrucao(descricao: String) {
    Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("EM CONSTRUÇÃO", style = com.bergforce.investforce.ui.theme.EstiloRotulo.copy(color = Cores.Pessego))
            Text(
                descricao,
                style = MaterialTheme.typography.bodyMedium,
                color = Cores.TextoApagado,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.size(8.dp))
        }
    }
}
