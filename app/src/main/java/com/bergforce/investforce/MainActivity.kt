package com.bergforce.investforce

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import com.bergforce.investforce.mercado.AgendadorMercado
import com.bergforce.investforce.mercado.Notificacoes
import com.bergforce.investforce.ui.Navegacao
import com.bergforce.investforce.ui.theme.Cores
import com.bergforce.investforce.ui.theme.TemaInvestForce

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Barras do sistema escuras, com ícones claros, porque o app é só tema escuro.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Cores.Fundo.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Cores.Fundo.toArgb()),
        )
        super.onCreate(savedInstanceState)
        // Ações baratas e Radar de dividendos: atualização diária em segundo plano (dias úteis, ~19h)
        Notificacoes.criarCanal(this)
        AgendadorMercado.agendarDiaria(this)
        setContent {
            TemaInvestForce {
                Surface(modifier = Modifier.fillMaxSize(), color = Cores.Fundo) {
                    Navegacao()
                }
            }
        }
    }
}
