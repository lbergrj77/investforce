package com.bergforce.investforce.mercado

import java.time.LocalDate

/**
 * Desdobramento, bonificação em ações ou grupamento. Quem tinha 1 ação no fim de [ultimaDataCom]
 * passa a ter [multiplicador] ações (desdobramento de 1 para 2 = 2,0; bonificação de 10% = 1,1).
 */
data class EventoAcionario(val ultimaDataCom: LocalDate, val multiplicador: Double)

/** Ajuste dos proventos antigos à quantidade de ações de hoje. Kotlin puro. */
object EventosAcionarios {

    /**
     * Eventos confirmados pela empresa que faltam na lista da B3, por empresa (4 letras).
     * CMIG: bonificação de 30% da AGO de 29/04/2022 (ri.cemig.com.br).
     */
    private val COMPLEMENTARES = mapOf(
        "CMIG" to listOf(EventoAcionario(LocalDate.of(2022, 4, 29), 1.3)),
    )

    /** Dois registros da mesma empresa a menos destes dias, com o mesmo fator, são o mesmo evento. */
    private const val DIAS_MESMO_EVENTO = 10L

    /** Junta os eventos da B3 com os complementares, sem repetir. */
    fun completar(ticker: String, daB3: List<EventoAcionario>): List<EventoAcionario> =
        daB3 + COMPLEMENTARES[ticker.take(4)].orEmpty().filter { c ->
            daB3.none {
                Math.abs(it.multiplicador - c.multiplicador) < 0.001 &&
                    Math.abs(it.ultimaDataCom.toEpochDay() - c.ultimaDataCom.toEpochDay()) <= DIAS_MESMO_EVENTO
            }
        }

    /**
     * O Fundamentus mostra o valor por ação da época. Um provento com data-com até a última data-com
     * do evento foi pago sobre a quantidade antiga de ações: divide pelo multiplicador.
     */
    fun ajustar(proventos: List<Provento>, eventos: List<EventoAcionario>): List<Provento> {
        if (eventos.isEmpty()) return proventos
        return proventos.map { p ->
            val fator = eventos.filter { !p.dataCom.isAfter(it.ultimaDataCom) }.fold(1.0) { f, e -> f * e.multiplicador }
            if (fator == 1.0) p else p.copy(valorPorAcao = p.valorPorAcao / fator)
        }
    }
}
