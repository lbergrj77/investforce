package com.bergforce.investforce.simulador

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import java.time.YearMonth

/** Estado da tela do Simulador. O cálculo é refeito sozinho a cada mudança no formulário. */
class SimuladorViewModel : ViewModel() {

    var formulario by mutableStateOf(SimuladorFormulario(inicio = mesAtual()))
        private set

    /** Aba aberta: 0 = Parâmetros, 1 = Resultado, 2 = Tabela. */
    var aba by mutableIntStateOf(0)

    var modoGrafico by mutableStateOf(ModoGrafico.SALDO)

    var tabelaAnual by mutableStateOf(true)

    /** Mês tocado no gráfico (null = nenhum). */
    var mesSelecionado by mutableStateOf<Int?>(null)

    val validacao by derivedStateOf { ValidadorSimulador.validar(formulario) }

    val resultado by derivedStateOf { validacao.parametros?.let { SimuladorCalculo.simular(it) } }

    val metasDoModo by derivedStateOf { ValidadorSimulador.metas(formulario, modoGrafico) }

    val metasAtingidas by derivedStateOf {
        resultado?.let { SimuladorCalculo.metasAtingidas(it, metasDoModo, modoGrafico) } ?: emptyList()
    }

    fun atualizar(mudanca: (SimuladorFormulario) -> SimuladorFormulario) {
        formulario = mudanca(formulario)
        mesSelecionado = null
    }

    fun atualizarEtapa(indice: Int, mudanca: (EtapaFormulario) -> EtapaFormulario) = atualizar { f ->
        f.copy(etapas = f.etapas.mapIndexed { i, e -> if (i == indice) mudanca(e) else e })
    }

    fun atualizarMeta(indice: Int, centavos: Long?) = atualizar { f ->
        if (modoGrafico == ModoGrafico.SALDO) {
            f.copy(metasSaldo = f.metasSaldo.mapIndexed { i, v -> if (i == indice) centavos else v })
        } else {
            f.copy(metasRenda = f.metasRenda.mapIndexed { i, v -> if (i == indice) centavos else v })
        }
    }

    /** Volta tudo ao padrão do site. */
    fun limpar() {
        formulario = SimuladorFormulario(inicio = mesAtual())
        mesSelecionado = null
    }

    companion object {
        fun mesAtual(): AnoMes = YearMonth.now().let { AnoMes(it.year, it.monthValue) }
    }
}
