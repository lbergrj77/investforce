package com.bergforce.investforce.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bergforce.investforce.BuildConfig
import com.bergforce.investforce.ui.componentes.IconeAvancar
import com.bergforce.investforce.ui.componentes.IconeComparador
import com.bergforce.investforce.ui.componentes.IconeSimulador
import com.bergforce.investforce.ui.componentes.Logo
import com.bergforce.investforce.ui.theme.Cores
import com.bergforce.investforce.ui.theme.EstiloRotulo

/** Tela inicial: logo, frase e a lista de ferramentas. */
@Composable
fun InicioTela(
    abrirSimulador: () -> Unit,
    abrirComparador: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
    ) {
        Logo()
        Spacer(Modifier.height(8.dp))
        Text(
            "Ferramentas para planejar e comparar seus investimentos.",
            style = MaterialTheme.typography.bodyLarge,
            color = Cores.TextoApagado,
        )

        Spacer(Modifier.height(32.dp))
        Text("FERRAMENTAS", style = EstiloRotulo)
        Spacer(Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CartaoFerramenta(
                titulo = "Simulador de Investimentos",
                resumo = "Simule mês a mês a evolução do seu patrimônio com aporte inicial, aportes mensais, " +
                    "rentabilidade e inflação. Marque metas e veja quando cada uma é atingida.",
                icone = { IconeSimulador() },
                aoTocar = abrirSimulador,
            )
            CartaoFerramenta(
                titulo = "Comparador de Investimentos",
                resumo = "Compare até 6 investimentos de renda fixa lado a lado e veja qual deixa mais dinheiro " +
                    "no seu bolso depois do Imposto de Renda e dos custos.",
                icone = { IconeComparador() },
                aoTocar = abrirComparador,
            )
        }

        Spacer(Modifier.height(40.dp))
        Text(
            "Conteúdo educativo, não é recomendação de investimento. · bergforce.com · versão ${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.bodySmall,
            color = Cores.TextoMaisApagado,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CartaoFerramenta(
    titulo: String,
    resumo: String,
    icone: @Composable () -> Unit,
    aoTocar: () -> Unit,
) {
    Card(
        onClick = aoTocar,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Cores.Superficie, contentColor = Cores.Texto),
        border = BorderStroke(1.dp, Cores.Linha),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            icone()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium, color = Cores.Texto)
                Text(resumo, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
            }
            IconeAvancar()
        }
    }
}
