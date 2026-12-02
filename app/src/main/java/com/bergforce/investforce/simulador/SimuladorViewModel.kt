package com.bergforce.investforce.simulador

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.app.Application
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bergforce.investforce.util.ArquivoParametros
import com.bergforce.investforce.util.Armazenamento
import com.bergforce.investforce.util.LeituraArquivo
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.YearMonth

/**
 * Estado da tela do Simulador. O cálculo é refeito sozinho a cada mudança no formulário,
 * e a última simulação fica guardada no aparelho (DataStore).
 */
@OptIn(FlowPreview::class)
class SimuladorViewModel(app: Application) : AndroidViewModel(app) {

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

    // ------------------------------------------------------------ parâmetros

    fun textos(): TextosSimulador = ParametrosSimulador.paraTextos(formulario, modoGrafico, tabelaAnual)

    fun link(): String = ParametrosSimulador.paraLink(textos())

    fun arquivoJson(): String = ArquivoParametros.gerarSimulador(textos(), OffsetDateTime.now().withNano(0).toString())

    /** Aplica parâmetros vindos de um link ou arquivo. */
    fun aplicar(imp: ImportacaoSimulador) {
        formulario = imp.formulario
        modoGrafico = imp.modoGrafico
        tabelaAnual = imp.tabelaAnual
        etapaAtual = 0
        inserindoClone = null
        mesSelecionado = null
    }

    /** Carrega um link do site. Devolve a mensagem para o usuário. */
    fun carregarLink(texto: String): String {
        val link = texto.trim()
        if (!ParametrosSimulador.ehLinkDoSimulador(link)) return "Não encontrei um link do Simulador na área de transferência."
        val t = ParametrosSimulador.deLink(link) ?: return "Esse link não tem parâmetros."
        val imp = ParametrosSimulador.deTextos(t, mesAtual())
        aplicar(imp)
        return mensagemCarregado(imp)
    }

    /** Carrega um arquivo .investforce.json. Devolve a mensagem para o usuário. */
    fun carregarArquivo(conteudo: String): String = when (val l = ArquivoParametros.ler(conteudo)) {
        is LeituraArquivo.Erro -> l.mensagem
        is LeituraArquivo.OutraFerramenta ->
            if (l.ferramenta == "comparador") "Este arquivo é do Comparador. Abra-o pelo Comparador."
            else "Este arquivo é de outra ferramenta (${l.ferramenta})."
        is LeituraArquivo.Simulador -> {
            val imp = ParametrosSimulador.deTextos(l.textos, mesAtual())
            aplicar(imp.copy(avisos = l.avisos + imp.avisos))
            mensagemCarregado(imp.copy(avisos = l.avisos + imp.avisos))
        }
    }

    private fun mensagemCarregado(imp: ImportacaoSimulador): String = when (imp.avisos.size) {
        0 -> "Parâmetros carregados."
        1 -> "Parâmetros carregados. ${imp.avisos[0]}"
        else -> "Parâmetros carregados (${imp.avisos.size} campos ignorados)."
    }

    // ------------------------------------------------------------ última simulação

    init {
        viewModelScope.launch {
            try {
                Armazenamento.ler(getApplication<Application>(), Armazenamento.ULTIMA_SIMULACAO)?.let { json ->
                    (ArquivoParametros.ler(json) as? LeituraArquivo.Simulador)?.let {
                        aplicar(ParametrosSimulador.deTextos(it.textos, mesAtual()))
                    }
                }
            } catch (e: Exception) {
                // Dados guardados ilegíveis: segue com o padrão
            }
            // Só começa a gravar depois de ler o que estava guardado, para não sobrescrever com o padrão
            snapshotFlow { Triple(formulario, modoGrafico, tabelaAnual) }
                .debounce(600)
                .collect {
                    try {
                        Armazenamento.gravar(getApplication<Application>(), Armazenamento.ULTIMA_SIMULACAO, arquivoJson())
                    } catch (e: Exception) {
                        // Falha ao gravar não pode travar a tela
                    }
                }
        }
    }

    companion object {
        fun mesAtual(): AnoMes = YearMonth.now().let { AnoMes(it.year, it.monthValue) }
    }
}
