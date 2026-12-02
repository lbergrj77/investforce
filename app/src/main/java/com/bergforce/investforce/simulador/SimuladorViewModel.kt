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

    /** Etapa mostrada no carrossel. */
    var etapaAtual by mutableIntStateOf(0)
        private set

    /** Inserção de etapa em andamento: null = nenhuma, true = clonar, false = nova. */
    var inserindoClone by mutableStateOf<Boolean?>(null)
        private set

    /** Posição escolhida para a nova etapa (0 = antes da primeira). */
    var posicaoInsercao by mutableIntStateOf(1)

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

    fun irParaEtapa(indice: Int) {
        inserindoClone = null
        etapaAtual = indice.coerceIn(formulario.etapas.indices)
    }

    /** Abre a escolha de posição; o padrão é logo depois da etapa atual. */
    fun abrirInsercao(clonar: Boolean) {
        if (formulario.etapas.size >= SimuladorFormulario.MAX_ETAPAS) return
        inserindoClone = clonar
        posicaoInsercao = etapaAtual + 1
    }

    fun cancelarInsercao() {
        inserindoClone = null
    }

    /** Insere a etapa e mostra ela. Devolve a mensagem de confirmação. */
    fun confirmarInsercao(): String? {
        val clonar = inserindoClone ?: return null
        val pos = posicaoInsercao.coerceIn(0, formulario.etapas.size)
        atualizar { it.inserirEtapa(etapaAtual, pos, clonar) }
        inserindoClone = null
        etapaAtual = pos
        return if (clonar) "Cópia inserida como etapa ${pos + 1}." else "Etapa ${pos + 1} criada."
    }

    fun removerEtapaAtual() {
        if (formulario.etapas.size <= 1) return
        atualizar { it.removerEtapa(etapaAtual) }
        etapaAtual = etapaAtual.coerceAtMost(formulario.etapas.size - 1)
    }

    /** Novo aporte avulso, sugerindo o mês de início + 1 ano (como no site). */
    fun adicionarAvulso() = atualizar { f ->
        f.copy(avulsos = f.avulsos + AvulsoFormulario(f.inicio.mais(12), null))
    }

    fun atualizarAvulso(indice: Int, novo: AvulsoFormulario) = atualizar { f ->
        f.copy(avulsos = f.avulsos.mapIndexed { i, a -> if (i == indice) novo else a })
    }

    fun removerAvulso(indice: Int) = atualizar { f ->
        f.copy(avulsos = f.avulsos.filterIndexed { i, _ -> i != indice })
    }

    /** Zera o formulário, como o botão "Limpar" do site. */
    fun limpar() {
        formulario = SimuladorFormulario.limpo(mesAtual())
        etapaAtual = 0
        inserindoClone = null
        mesSelecionado = null
    }

    companion object {
        fun mesAtual(): AnoMes = YearMonth.now().let { AnoMes(it.year, it.monthValue) }
    }
}
