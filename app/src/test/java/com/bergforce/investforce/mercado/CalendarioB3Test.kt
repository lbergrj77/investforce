package com.bergforce.investforce.mercado

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class CalendarioB3Test {

    @Test
    fun pascoaEFeriadosMoveis() {
        assertEquals(LocalDate.of(2026, 4, 5), CalendarioB3.pascoa(2026))
        assertEquals(LocalDate.of(2027, 3, 28), CalendarioB3.pascoa(2027))
        assertTrue(CalendarioB3.ehFeriado(LocalDate.of(2026, 2, 16))) // Carnaval
        assertTrue(CalendarioB3.ehFeriado(LocalDate.of(2026, 2, 17)))
        assertTrue(CalendarioB3.ehFeriado(LocalDate.of(2026, 4, 3))) // Sexta-feira Santa
        assertTrue(CalendarioB3.ehFeriado(LocalDate.of(2026, 6, 4))) // Corpus Christi
        assertTrue(CalendarioB3.ehFeriado(LocalDate.of(2026, 11, 20))) // Consciência Negra
        assertFalse(CalendarioB3.ehFeriado(LocalDate.of(2026, 12, 2)))
    }

    @Test
    fun diasUteis() {
        assertTrue(CalendarioB3.ehDiaUtil(LocalDate.of(2026, 12, 2))) // quarta
        assertFalse(CalendarioB3.ehDiaUtil(LocalDate.of(2026, 12, 5))) // sábado
        assertFalse(CalendarioB3.ehDiaUtil(LocalDate.of(2026, 12, 24)))
        assertFalse(CalendarioB3.ehDiaUtil(LocalDate.of(2026, 12, 31)))
    }

    @Test
    fun rebalanceamento() {
        // 1/1/2027 é feriado (sexta), 2 e 3 são fim de semana: o 1º dia útil é 4/1
        assertEquals(LocalDate.of(2027, 1, 4), CalendarioB3.primeiroDiaUtil(2027, 1))
        assertEquals(LocalDate.of(2027, 1, 4), CalendarioB3.proximoRebalanceamento(LocalDate.of(2026, 12, 2)))
        assertTrue(CalendarioB3.ehDiaDeRebalanceamento(LocalDate.of(2026, 10, 1)))
        assertFalse(CalendarioB3.ehDiaDeRebalanceamento(LocalDate.of(2026, 10, 2)))
        assertEquals(LocalDate.of(2027, 4, 1), CalendarioB3.proximoRebalanceamento(LocalDate.of(2027, 1, 4)))
        assertEquals(LocalDate.of(2026, 7, 1), CalendarioB3.proximoRebalanceamento(LocalDate.of(2026, 4, 1)))
    }

    @Test
    fun horarios() {
        // Quarta às 7h: o último fechamento foi terça às 18h30
        assertEquals(
            LocalDateTime.of(2026, 12, 1, 18, 30),
            CalendarioB3.ultimoFechamento(LocalDateTime.of(2026, 12, 2, 7, 0)),
        )
        // Sábado: o último fechamento foi sexta
        assertEquals(
            LocalDateTime.of(2026, 12, 4, 18, 30),
            CalendarioB3.ultimoFechamento(LocalDateTime.of(2026, 12, 5, 12, 0)),
        )
        assertEquals(
            LocalDateTime.of(2026, 12, 2, 19, 0),
            CalendarioB3.proximaAtualizacao(LocalDateTime.of(2026, 12, 2, 7, 13)),
        )
        // Sexta às 20h: a próxima é segunda às 19h
        assertEquals(
            LocalDateTime.of(2026, 12, 7, 19, 0),
            CalendarioB3.proximaAtualizacao(LocalDateTime.of(2026, 12, 4, 20, 0)),
        )
    }
}
