package com.bergforce.investforce.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.bergforce.investforce.comparador.ComparadorTela
import com.bergforce.investforce.simulador.SimuladorTela
import com.bergforce.investforce.ui.home.InicioTela

/** Rotas do app. */
object Rotas {
    const val INICIO = "inicio"
    const val SIMULADOR = "simulador"
    const val COMPARADOR = "comparador"
}

/** Início → Simulador / Comparador. O "voltar" do Android desempilha a tela. */
@Composable
fun Navegacao() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Rotas.INICIO) {
        composable(Rotas.INICIO) {
            InicioTela(
                abrirSimulador = { nav.navigate(Rotas.SIMULADOR) { launchSingleTop = true } },
                abrirComparador = { nav.navigate(Rotas.COMPARADOR) { launchSingleTop = true } },
            )
        }
        composable(Rotas.SIMULADOR) {
            SimuladorTela(aoVoltar = { nav.popBackStack() })
        }
        composable(Rotas.COMPARADOR) {
            ComparadorTela(aoVoltar = { nav.popBackStack() })
        }
    }
}
