package com.bergforce.investforce.comparador

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bergforce.investforce.util.Armazenamento
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import java.time.OffsetDateTime

/**
 * Estado da tela do Comparador. O cálculo é refeito sozinho a cada mudança,
 * e a última comparação fica guardada no aparelho (DataStore).
 */
@OptIn(FlowPreview::class)
class ComparadorViewModel(app: Application) : AndroidViewModel(app) {

    var formulario by mutableStateOf(ComparadorFormulario())
        private set

    /** Aba aberta: 0 = Parâmetros, 1 = Resultado. */
    var aba by mutableIntStateOf(0)

    /** Mês tocado no gráfico. */
    var mesSelecionado by mutableStateOf<Int?>(null)

    /** Texto de fonte dos indicadores. */
    var fonte by mutableStateOf("Buscando os indicadores mais recentes no Banco Central…")
        private set

    /** Indicadores que a pessoa já editou não são sobrescritos pela busca. */
    private val editados = mutableSetOf<String>()

    val validacao by derivedStateOf { ValidadorComparador.validar(formulario) }

    /** Resultados na ordem em que os investimentos foram cadastrados (a ordem exibida). */
    val resultadosNaOrdem by derivedStateOf {
        validacao.parametros?.let { p -> formulario.investimentos.map { ComparadorCalculo.simular(it, p) } }
    }

    /** Os mesmos resultados do maior para o menor valor líquido (define a posição no ranking). */
    val resultados by derivedStateOf { resultadosNaOrdem?.sortedByDescending { it.liquido } }

    private var busca: Job? = null

    init {
        viewModelScope.launch {
            // Restaura a última comparação; os indicadores voltam a ser buscados no Banco Central
            try {
                Armazenamento.ler(getApplication<Application>(), Armazenamento.ULTIMA_COMPARACAO)?.let { json ->
                    (ParametrosComparador.lerArquivo(json) as? LeituraComparador.Ok)?.let { formulario = it.importacao.formulario }
                }
            } catch (e: Exception) {
                // Dados guardados ilegíveis: segue com o exemplo
            }
            buscarIndicadores()
            snapshotFlow { formulario }
                .debounce(600)
                .collect {
                    try {
                        Armazenamento.gravar(getApplication<Application>(), Armazenamento.ULTIMA_COMPARACAO, arquivoJson())
                    } catch (e: Exception) {
                        // Falha ao gravar não pode travar a tela
                    }
                }
        }
    }

    fun buscarIndicadores() {
        fonte = "Buscando os indicadores mais recentes no Banco Central…"
        busca?.cancel()
        busca = viewModelScope.launch {
            val b = IndicadoresBcb.buscar()
            var ind = formulario.indicadores
            if (b.selic != null && "selic" !in editados) ind = ind.copy(selic = IndicadoresBcb.textoCampo(b.selic.valor))
            if (b.cdi != null && "cdi" !in editados) ind = ind.copy(cdi = IndicadoresBcb.textoCampo(b.cdi.valor))
            if (b.ipca != null && "ipca" !in editados) ind = ind.copy(ipca = IndicadoresBcb.textoCampo(b.ipca.valor))
            if (b.tr != null && "tr" !in editados) ind = ind.copy(tr = IndicadoresBcb.textoCampo(b.tr.valor))
            formulario = formulario.copy(indicadores = ind)
            fonte = IndicadoresBcb.textoFonte(b)
        }
    }

    fun atualizar(mudanca: (ComparadorFormulario) -> ComparadorFormulario) {
        formulario = mudanca(formulario)
        mesSelecionado = null
    }

    fun atualizarIndicador(nome: String, mudanca: (IndicadoresTexto) -> IndicadoresTexto) {
        editados += nome
        atualizar { it.copy(indicadores = mudanca(it.indicadores)) }
    }

    fun atualizarInvestimento(indice: Int, mudanca: (InvestimentoFormulario) -> InvestimentoFormulario) = atualizar { f ->
        f.copy(investimentos = f.investimentos.mapIndexed { i, inv -> if (i == indice) mudanca(inv) else inv })
    }

    fun adicionarInvestimento() = atualizar { f ->
        if (f.investimentos.size >= ComparadorCalculo.MAX_INVESTIMENTOS) f
        else f.copy(investimentos = f.investimentos + ComparadorFormulario.novoInvestimento(f.investimentos))
    }

    fun removerInvestimento(indice: Int) = atualizar { f ->
        if (f.investimentos.size <= 1) f else f.copy(investimentos = f.investimentos.filterIndexed { i, _ -> i != indice })
    }

    /** Troca a unidade do prazo, convertendo o número (2 anos → 24 meses). */
    fun trocarUnidade(emAnos: Boolean) = atualizar { f ->
        if (f.emAnos == emAnos) f else f.copy(emAnos = emAnos, prazo = ComparadorCalculo.converterPrazo(f.prazo, paraMeses = !emAnos))
    }

    // ------------------------------------------------------------ parâmetros

    fun link(): String = ParametrosComparador.paraLink(formulario)

    fun arquivoJson(): String = ParametrosComparador.gerarArquivo(formulario, OffsetDateTime.now().withNano(0).toString())

    private fun aplicar(imp: ImportacaoComparador) {
        formulario = imp.formulario
        mesSelecionado = null
        if (imp.doLink) {
            // Link compartilhado mantém os indicadores de quem compartilhou (igual ao site)
            busca?.cancel()
            editados += listOf("selic", "cdi", "ipca", "tr")
            fonte = "Indicadores do link compartilhado. Edite se quiser usar os valores atuais."
        }
    }

    private fun mensagem(imp: ImportacaoComparador): String = when (imp.avisos.size) {
        0 -> "Parâmetros carregados."
        1 -> "Parâmetros carregados. ${imp.avisos[0]}"
        else -> "Parâmetros carregados (${imp.avisos.size} campos ignorados)."
    }

    fun carregarLink(texto: String): String {
        if (!ParametrosComparador.ehLinkDoComparador(texto)) return "Não encontrei um link do Comparador na área de transferência."
        val imp = ParametrosComparador.deLink(texto, formulario) ?: return "Esse link não tem parâmetros válidos."
        aplicar(imp)
        return mensagem(imp)
    }

    fun carregarArquivo(conteudo: String): String = when (val l = ParametrosComparador.lerArquivo(conteudo)) {
        is LeituraComparador.Erro -> l.mensagem
        is LeituraComparador.OutraFerramenta ->
            if (l.ferramenta == "simulador") "Este arquivo é do Simulador. Abra-o pelo Simulador."
            else "Este arquivo é de outra ferramenta (${l.ferramenta})."
        is LeituraComparador.Ok -> {
            aplicar(l.importacao)
            mensagem(l.importacao)
        }
    }

    /** "Restaurar exemplo": volta tudo ao padrão e busca os indicadores de novo. */
    fun restaurarExemplo() {
        editados.clear()
        formulario = ComparadorFormulario()
        mesSelecionado = null
        buscarIndicadores()
    }
}
