package com.bergforce.investforce.mercado

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.MonthDay
import java.time.ZoneId

/**
 * Dias de pregão da B3: segunda a sexta, menos os feriados nacionais, Carnaval,
 * Sexta-feira Santa, Corpus Christi, 24/12 e 31/12 (sem pregão).
 */
object CalendarioB3 {

    val FUSO: ZoneId = ZoneId.of("America/Sao_Paulo")

    /** Horário da atualização automática, depois do fechamento do pregão. */
    val HORA_ATUALIZACAO: LocalTime = LocalTime.of(19, 0)

    /** A partir deste horário os dados do dia já estão fechados. */
    val HORA_FECHAMENTO: LocalTime = LocalTime.of(18, 30)

    private val FIXOS = listOf(
        MonthDay.of(1, 1),
        MonthDay.of(4, 21),
        MonthDay.of(5, 1),
        MonthDay.of(9, 7),
        MonthDay.of(10, 12),
        MonthDay.of(11, 2),
        MonthDay.of(11, 15),
        MonthDay.of(12, 24),
        MonthDay.of(12, 25),
        MonthDay.of(12, 31),
    )

    /** Domingo de Páscoa (algoritmo de Meeus/Jones/Butcher). */
    fun pascoa(ano: Int): LocalDate {
        val a = ano % 19
        val b = ano / 100
        val c = ano % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val mes = (h + l - 7 * m + 114) / 31
        val dia = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate.of(ano, mes, dia)
    }

    fun ehFeriado(d: LocalDate): Boolean {
        if (MonthDay.from(d) in FIXOS) return true
        // Consciência Negra virou feriado nacional em 2024
        if (d.year >= 2024 && d.month == Month.NOVEMBER && d.dayOfMonth == 20) return true
        val p = pascoa(d.year)
        return d == p.minusDays(48) || d == p.minusDays(47) || // Carnaval (segunda e terça)
            d == p.minusDays(2) || // Sexta-feira Santa
            d == p.plusDays(60) // Corpus Christi
    }

    fun ehDiaUtil(d: LocalDate): Boolean =
        d.dayOfWeek != DayOfWeek.SATURDAY && d.dayOfWeek != DayOfWeek.SUNDAY && !ehFeriado(d)

    fun primeiroDiaUtil(ano: Int, mes: Int): LocalDate {
        var d = LocalDate.of(ano, mes, 1)
        while (!ehDiaUtil(d)) d = d.plusDays(1)
        return d
    }

    private val MESES_REBALANCEAMENTO = listOf(1, 4, 7, 10)

    /** Rebalanceamento: 1º dia útil de janeiro, abril, julho e outubro. */
    fun ehDiaDeRebalanceamento(d: LocalDate): Boolean =
        d.monthValue in MESES_REBALANCEAMENTO && d == primeiroDiaUtil(d.year, d.monthValue)

    /** Próximo rebalanceamento estritamente depois de [d]. */
    fun proximoRebalanceamento(d: LocalDate): LocalDate {
        var ano = d.year
        var mes = d.monthValue
        while (true) {
            val candidato = MESES_REBALANCEAMENTO.firstOrNull { it >= mes }
            if (candidato == null) {
                ano++
                mes = 1
                continue
            }
            val dia = primeiroDiaUtil(ano, candidato)
            if (dia.isAfter(d)) return dia
            mes = candidato + 1
            if (mes > 12) {
                ano++
                mes = 1
            }
        }
    }

    /**
     * Momento do último fechamento já disponível: o dia útil mais recente (hoje, se já passou
     * das 18h30) às 18h30. Serve para saber se a atualização de hoje ainda falta.
     */
    fun ultimoFechamento(agora: LocalDateTime): LocalDateTime {
        var d = agora.toLocalDate()
        if (!ehDiaUtil(d) || agora.toLocalTime().isBefore(HORA_FECHAMENTO)) {
            d = d.minusDays(1)
            while (!ehDiaUtil(d)) d = d.minusDays(1)
        }
        return d.atTime(HORA_FECHAMENTO)
    }

    /** Próximo horário de atualização automática (19h de um dia útil) depois de [agora]. */
    fun proximaAtualizacao(agora: LocalDateTime): LocalDateTime {
        var d = agora.toLocalDate()
        if (!agora.toLocalTime().isBefore(HORA_ATUALIZACAO)) d = d.plusDays(1)
        while (!ehDiaUtil(d)) d = d.plusDays(1)
        return d.atTime(HORA_ATUALIZACAO)
    }
}
