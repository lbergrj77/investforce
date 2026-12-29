package com.bergforce.investforce.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.bergforce.investforce.acoesbaratas.AcaoDetalheTela
import com.bergforce.investforce.acoesbaratas.AcoesBaratasTela
import com.bergforce.investforce.comparador.ComparadorTela
import com.bergforce.investforce.mercado.MercadoViewModel
import com.bergforce.investforce.radar.RadarDetalheTela
import com.bergforce.investforce.radar.RadarForaTela
import com.bergforce.investforce.radar.RadarTela
import com.bergforce.investforce.simulador.SimuladorTela
import com.bergforce.investforce.ui.home.InicioTela

/** Rotas do app. */
object Rotas {
    const val INICIO = "inicio"
    const val SIMULADOR = "simulador"
    const val COMPARADOR = "comparador"
    const val ACOES_BARATAS = "acoes-baratas"
    const val ACAO_DETALHE = "acoes-baratas/{ticker}"
    const val RADAR = "radar"
    const val RADAR_FORA = "radar-fora"
    const val RADAR_DETALHE = "radar/{ticker}"
}

/** Início → ferramentas (e detalhes das ações). O "voltar" do Android desempilha a tela. */
@Composable
fun Navegacao() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Rotas.INICIO) {
        composable(Rotas.INICIO) {
            val mercado: MercadoViewModel = viewModel()
            val ultima by mercado.ultima.collectAsState()
            InicioTela(
                abrirSimulador = { nav.navigate(Rotas.SIMULADOR) { launchSingleTop = true } },
                abrirComparador = { nav.navigate(Rotas.COMPARADOR) { launchSingleTop = true } },
                abrirAcoesBaratas = { nav.navigate(Rotas.ACOES_BARATAS) { launchSingleTop = true } },
                abrirRadar = { nav.navigate(Rotas.RADAR) { launchSingleTop = true } },
                ultimaAtualizacao = ultima?.let { MercadoViewModel.textoQuando(it) },
                resumoAcoes = ultima?.mensagem,
                totalRadar = ultima?.totalRadar,
            )
        }
        composable(Rotas.SIMULADOR) {
            SimuladorTela(aoVoltar = { nav.popBackStack() })
        }
        composable(Rotas.COMPARADOR) {
            ComparadorTela(aoVoltar = { nav.popBackStack() })
        }
        composable(Rotas.ACOES_BARATAS) {
            AcoesBaratasTela(aoVoltar = { nav.popBackStack() }, abrirDetalhe = { nav.navigate("acoes-baratas/$it") })
        }
        composable(Rotas.ACAO_DETALHE) { entrada ->
            AcaoDetalheTela(entrada.arguments?.getString("ticker").orEmpty(), aoVoltar = { nav.popBackStack() })
        }
        composable(Rotas.RADAR) {
            RadarTela(aoVoltar = { nav.popBackStack() }, abrirDetalhe = { nav.navigate("radar/$it") }, abrirFora = { nav.navigate(Rotas.RADAR_FORA) })
        }
        composable(Rotas.RADAR_FORA) {
            RadarForaTela(aoVoltar = { nav.popBackStack() })
        }
        composable(Rotas.RADAR_DETALHE) { entrada ->
            RadarDetalheTela(entrada.arguments?.getString("ticker").orEmpty(), aoVoltar = { nav.popBackStack() })
        }
    }
}
