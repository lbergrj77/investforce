package com.bergforce.investforce.mercado

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.bergforce.investforce.MainActivity
import com.bergforce.investforce.R
import com.bergforce.investforce.mercado.dados.RepositorioMercado
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * Atualização das Ações baratas e do Radar de dividendos, em segundo plano.
 * Roda todo dia útil por volta das 19h (depois do fechamento da B3) e quando a pessoa toca em
 * "Atualizar agora". Não depende de servidor: busca direto no Fundamentus.
 */
class AtualizacaoWorker(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        val repositorio = RepositorioMercado(applicationContext)
        val forcar = inputData.getBoolean(CHAVE_FORCAR, false)
        return try {
            // A tarefa diária pula fins de semana e feriados: se a última atualização já cobre
            // o fechamento mais recente, não há nada novo para buscar.
            if (!forcar && repositorio.estaEmDia(LocalDateTime.now(CalendarioB3.FUSO))) return Result.success()
            primeiroPlano("Começando a busca…")
            val r = repositorio.atualizar { etapa ->
                setProgress(workDataOf(CHAVE_ETAPA to etapa))
                primeiroPlano(etapa)
            }
            val hoje = LocalDate.now(CalendarioB3.FUSO)
            val prefixo = if (CalendarioB3.ehDiaDeRebalanceamento(hoje)) "Dia de rebalanceamento · " else ""
            Notificacoes.mostrar(
                applicationContext,
                titulo = "Ações baratas e Radar de dividendos atualizados",
                texto = prefixo + RepositorioMercado.resumo(r) + " · Radar: ${r.radar.size} ações com fundamentos ok",
            )
            Result.success()
        } catch (e: CancellationException) {
            // O Android parou a tarefa (tempo, bateria, rede...). Ela volta sozinha; registramos o motivo.
            val motivo = motivoParada(stopReason)
            withContext(NonCancellable) {
                runCatching {
                    repositorio.registrarFalha("A tentativa ${runAttemptCount + 1} foi interrompida pelo Android ($motivo). Ela recomeça sozinha.")
                }
            }
            throw e
        } catch (e: Exception) {
            // Cada tentativa que falha fica registrada, para a tela mostrar o motivo na hora
            val tentativa = runAttemptCount + 1
            val causa = "${e.javaClass.simpleName}: ${e.message ?: "sem detalhes"}"
            if (tentativa < MAX_TENTATIVAS) {
                runCatching { repositorio.registrarFalha("Tentativa $tentativa de $MAX_TENTATIVAS falhou ($causa). Tentando de novo em instantes.") }
                Result.retry()
            } else {
                val msg = "Não foi possível atualizar depois de $MAX_TENTATIVAS tentativas ($causa)."
                runCatching { repositorio.registrarFalha(msg) }
                Result.failure(workDataOf(CHAVE_ERRO to msg))
            }
        }
    }

    private var ultimoAviso = 0L

    /**
     * Mantém a busca em primeiro plano, com uma notificação de andamento, para o Android não
     * interrompê-la no meio. Se o sistema não deixar (ex.: tarefa diária com o app fechado em
     * alguns aparelhos), a busca segue normal em segundo plano.
     */
    private suspend fun primeiroPlano(texto: String) {
        val agora = System.currentTimeMillis()
        if (agora - ultimoAviso < 2_000) return
        ultimoAviso = agora
        try {
            setForeground(Notificacoes.andamento(applicationContext, texto))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Sem primeiro plano: continua assim mesmo
        }
    }

    companion object {
        const val CHAVE_FORCAR = "forcar"
        const val CHAVE_ETAPA = "etapa"
        const val CHAVE_ERRO = "erro"
        const val MAX_TENTATIVAS = 4
    }
}

/** Motivo da parada informado pelo Android (códigos do JobScheduler). */
fun motivoParada(codigo: Int): String = when (codigo) {
    1 -> "cancelada"
    2 -> "o sistema precisou dos recursos"
    3 -> "passou do tempo máximo"
    4 -> "mudança no estado do aparelho"
    5, 6 -> "bateria"
    7 -> "internet caiu"
    8 -> "aparelho em repouso"
    10 -> "cota de tarefas do sistema"
    11 -> "restrição de segundo plano"
    12 -> "economia de bateria"
    13 -> "parada pelo usuário"
    14 -> "manutenção do sistema"
    -128 -> "tempo limite do primeiro plano"
    else -> "código $codigo"
}

/** Agenda a tarefa diária e a atualização manual. */
object AgendadorMercado {

    const val DIARIA = "mercado-diaria"
    const val AGORA = "mercado-agora"

    private val comRede = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Tarefa diária a partir das próximas 19h de um dia útil. KEEP: não reagenda se já existe. */
    fun agendarDiaria(context: Context) {
        val agora = LocalDateTime.now(CalendarioB3.FUSO)
        val atraso = Duration.between(agora, CalendarioB3.proximaAtualizacao(agora))
        val pedido = PeriodicWorkRequestBuilder<AtualizacaoWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(atraso.toMinutes(), TimeUnit.MINUTES)
            .setConstraints(comRede)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(DIARIA, ExistingPeriodicWorkPolicy.KEEP, pedido)
    }

    /**
     * "Atualizar agora": roda assim que houver rede, mesmo que os dados já estejam em dia.
     * REPLACE: um novo toque recomeça na hora uma busca que estava esperando nova tentativa.
     */
    fun atualizarAgora(context: Context) {
        val pedido = OneTimeWorkRequestBuilder<AtualizacaoWorker>()
            .setInputData(workDataOf(AtualizacaoWorker.CHAVE_FORCAR to true))
            .setConstraints(comRede)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(AGORA, ExistingWorkPolicy.REPLACE, pedido)
    }
}

/** Notificação com o resumo da atualização. */
object Notificacoes {

    private const val CANAL = "atualizacoes-mercado"
    private const val CANAL_ANDAMENTO = "andamento-mercado"
    private const val ID = 1001
    private const val ID_ANDAMENTO = 1002

    fun criarCanal(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(CANAL, "Atualizações das ações", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Resumo diário das Ações baratas e do Radar de dividendos"
            }
            val andamento = NotificationChannel(CANAL_ANDAMENTO, "Busca das ações em andamento", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Aparece enquanto o app busca os dados no Fundamentus"
            }
            val gerenciador = context.getSystemService(NotificationManager::class.java)
            gerenciador.createNotificationChannel(canal)
            gerenciador.createNotificationChannel(andamento)
        }
    }

    /** Notificação discreta enquanto a busca roda em primeiro plano. */
    fun andamento(context: Context, texto: String): ForegroundInfo {
        criarCanal(context)
        val n = NotificationCompat.Builder(context, CANAL_ANDAMENTO)
            .setSmallIcon(R.drawable.ic_notificacao)
            .setContentTitle("Atualizando ações e dividendos")
            .setContentText(texto)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(0, 0, true)
            .setSilent(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(ID_ANDAMENTO, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(ID_ANDAMENTO, n)
        }
    }

    fun podeNotificar(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun mostrar(context: Context, titulo: String, texto: String) {
        if (!podeNotificar(context)) return
        criarCanal(context)
        val abrir = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.drawable.ic_notificacao)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$texto\n\nInformativo; não é recomendação de investimento."))
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ID, n)
        } catch (e: SecurityException) {
            // Permissão retirada entre a checagem e o aviso: sem notificação
        }
    }
}
