package com.bergforce.investforce.mercado

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.bergforce.investforce.mercado.dados.AcaoBarataEntity
import com.bergforce.investforce.mercado.dados.AtualizacaoEntity
import com.bergforce.investforce.mercado.dados.BancoMercado
import com.bergforce.investforce.mercado.dados.RadarEntity
import com.bergforce.investforce.mercado.dados.RadarForaEntity
import com.bergforce.investforce.radar.RadarCalculo
import com.bergforce.investforce.util.Armazenamento
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Situação da busca em segundo plano. */
data class EstadoBusca(
    /** Rodando ou esperando para rodar. */
    val rodando: Boolean = false,
    val etapa: String? = null,
    /** Rodando neste momento (sem botão). Esperando nova tentativa, o botão recomeça na hora. */
    val executando: Boolean = false,
)

/**
 * Estado das telas Ações baratas e Radar de dividendos. Os dados vêm do banco do aparelho,
 * então tudo funciona offline com a última atualização.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MercadoViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = BancoMercado.obter(app).dao()
    private val inicio = SharingStarted.WhileSubscribed(5_000)

    val ultima: StateFlow<AtualizacaoEntity?> = dao.ultimaComSucesso().stateIn(viewModelScope, inicio, null)

    val ultimaTentativa: StateFlow<AtualizacaoEntity?> = dao.ultimaTentativa().stateIn(viewModelScope, inicio, null)

    /** null enquanto carrega do banco. */
    val acoes: StateFlow<List<AcaoBarataEntity>?> = dao.ultimaComSucesso()
        .flatMapLatest { a -> if (a == null) flowOf(emptyList()) else dao.acoes(a.id) }
        .stateIn(viewModelScope, inicio, null)

    val radar: StateFlow<List<RadarEntity>?> = dao.ultimaComSucesso()
        .flatMapLatest { a -> if (a == null) flowOf(emptyList()) else dao.radar(a.id) }
        .stateIn(viewModelScope, inicio, null)

    val radarFora: StateFlow<List<RadarForaEntity>?> = dao.ultimaComSucesso()
        .flatMapLatest { a -> if (a == null) flowOf(emptyList()) else dao.radarFora(a.id) }
        .stateIn(viewModelScope, inicio, null)

    private val trabalhos = WorkManager.getInstance(app)

    val busca: StateFlow<EstadoBusca> = combine(
        trabalhos.getWorkInfosForUniqueWorkFlow(AgendadorMercado.AGORA),
        trabalhos.getWorkInfosForUniqueWorkFlow(AgendadorMercado.DIARIA),
    ) { agora, diaria ->
        val rodando = (agora + diaria).firstOrNull { it.state == WorkInfo.State.RUNNING }
        // A manual na fila (esperando rede ou nova tentativa) também conta como "atualizando"
        val naFila = agora.firstOrNull { it.state == WorkInfo.State.ENQUEUED }
        when {
            rodando != null -> EstadoBusca(true, rodando.progress.getString(AtualizacaoWorker.CHAVE_ETAPA) ?: "Começando…", executando = true)
            naFila != null && naFila.runAttemptCount > 0 ->
                EstadoBusca(true, "A tentativa ${naFila.runAttemptCount} não terminou. Nova tentativa em instantes, ou toque em \"Atualizar agora\" para recomeçar já.")
            naFila != null -> EstadoBusca(true, "Na fila: começa assim que houver internet…")
            else -> EstadoBusca()
        }
    }.stateIn(viewModelScope, inicio, EstadoBusca())

    /** Piso de DY do Radar, em %. */
    var pisoDy by mutableDoubleStateOf(RadarCalculo.PISO_DY_PADRAO)
        private set

    init {
        viewModelScope.launch {
            runCatching { Armazenamento.ler(getApplication<Application>(), Armazenamento.PISO_DY)?.toDoubleOrNull() }
                .getOrNull()?.let { pisoDy = it }
        }
    }

    fun mudarPisoDy(v: Double) {
        pisoDy = v.coerceIn(0.0, 30.0)
        viewModelScope.launch {
            runCatching { Armazenamento.gravar(getApplication<Application>(), Armazenamento.PISO_DY, pisoDy.toString()) }
        }
    }

    fun atualizarAgora() = AgendadorMercado.atualizarAgora(getApplication<Application>())

    companion object {
        private val FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm")

        fun textoQuando(a: AtualizacaoEntity): String =
            LocalDateTime.ofInstant(Instant.ofEpochMilli(a.quando), CalendarioB3.FUSO).format(FORMATO)
    }
}
