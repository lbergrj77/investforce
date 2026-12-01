package com.bergforce.investforce.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Os valores esperados foram gerados com o Intl.NumberFormat("pt-BR") e o parseNum do site,
 * para garantir que o app mostra exatamente os mesmos textos.
 */
class FormatosTest {

    /** Troca o espaço comum pelo espaço sem quebra, para os textos esperados ficarem legíveis. */
    private fun e(texto: String) = texto.replace(' ', Formatos.ESPACO)

    @Test
    fun moeda() {
        assertEquals(e("R$ 1.234,56"), Formatos.moeda(1234.56))
        assertEquals(e("R$ 0,00"), Formatos.moeda(0.0))
        assertEquals(e("-R$ 1.234,56"), Formatos.moeda(-1234.56))
        assertEquals(e("R$ 1.000.000,00"), Formatos.moeda(1_000_000.0))
        assertEquals(e("R$ 0,01"), Formatos.moeda(0.005))
        assertEquals(e("-R$ 0,00"), Formatos.moeda(-0.001))
        assertEquals(e("R$ 999,50"), Formatos.moeda(999.5))
        assertEquals(e("R$ 1.234.567,89"), Formatos.moeda(1234567.891))
    }

    @Test
    fun moedaSemCentavos() {
        assertEquals(e("R$ 1.235"), Formatos.moedaSemCentavos(1234.5))
        assertEquals(e("R$ 1.000"), Formatos.moedaSemCentavos(999.5))
        assertEquals(e("R$ 0"), Formatos.moedaSemCentavos(0.4))
        assertEquals(e("-R$ 1.000"), Formatos.moedaSemCentavos(-999.5))
    }

    @Test
    fun numeros() {
        assertEquals("1.234,50", Formatos.numero2(1234.5))
        assertEquals("0,00", Formatos.numero2(0.0))
        assertEquals("10,56", Formatos.numero2(10.555))
        assertEquals("-3,00", Formatos.numero2(-3.0))

        assertEquals("10,5", Formatos.numero(10.5))
        assertEquals("10", Formatos.numero(10.0))
        assertEquals("1.234,57", Formatos.numero(1234.567))
        assertEquals("0,13", Formatos.numero(0.125))
        assertEquals("-0", Formatos.numero(-0.001))

        assertEquals("10,5%", Formatos.percentual(10.5))
    }

    @Test
    fun compacto() {
        assertEquals(e("R$ 999"), Formatos.compacto(999.0))
        assertEquals(e("R$ 1.000"), Formatos.compacto(999.6))
        assertEquals(e("R$ 1 mil"), Formatos.compacto(1000.0))
        assertEquals(e("R$ 1,3 mil"), Formatos.compacto(1250.0))
        assertEquals(e("R$ 1,2 mil"), Formatos.compacto(1249.0))
        assertEquals(e("R$ 12,3 mil"), Formatos.compacto(12345.0))
        assertEquals(e("R$ 1.000 mil"), Formatos.compacto(999_999.0))
        assertEquals(e("R$ 1,23 mi"), Formatos.compacto(1_234_567.0))
        assertEquals(e("R$ 3,4 mi"), Formatos.compacto(3_400_000.0))
        assertEquals(e("R$ 1,1 bi"), Formatos.compacto(1_100_000_000.0))
        assertEquals(e("R$ -2,5 mil"), Formatos.compacto(-2500.0))
        assertEquals(e("R$ 0"), Formatos.compacto(0.0))
    }

    @Test
    fun lerNumero() {
        assertEquals(1234.56, Formatos.lerNumero("1.234,56")!!, 0.0)
        assertEquals(5.5, Formatos.lerNumero("5.5")!!, 0.0)
        assertEquals(1000.0, Formatos.lerNumero("1.000")!!, 0.0)
        assertEquals(1234.56, Formatos.lerNumero("R$ 1.234,56")!!, 0.0)
        assertEquals(10.5, Formatos.lerNumero("10,5%")!!, 0.0)
        assertEquals(1234567.0, Formatos.lerNumero("1.234.567")!!, 0.0)
        assertEquals(-1000.0, Formatos.lerNumero("-1.000")!!, 0.0)
        assertEquals(12.34, Formatos.lerNumero("12.34")!!, 0.0)
        assertEquals(0.5, Formatos.lerNumero(".5")!!, 0.0)
        assertEquals(1000.0, Formatos.lerNumero("1e3")!!, 0.0)
        assertEquals(1000.0, Formatos.lerNumero("1 000")!!, 0.0)
        assertEquals(1234.56, Formatos.lerNumero(e("R$ 1.234,56"))!!, 0.0)

        assertNull(Formatos.lerNumero(""))
        assertNull(Formatos.lerNumero("   "))
        assertNull(Formatos.lerNumero(null))

        assertTrue(Formatos.lerNumero("abc")!!.isNaN())
        assertTrue(Formatos.lerNumero("1,2,3")!!.isNaN())
        assertTrue(Formatos.lerNumero("Infinity")!!.isNaN())
        assertTrue(Formatos.lerNumero("1.5.2")!!.isNaN())
        assertTrue(Formatos.lerNumero("1d")!!.isNaN())
    }

    @Test
    fun mascaraDeCaixaEletronico() {
        // Cada dígito novo entra pela direita: 100,00 + 0 → 1.000,00
        assertEquals(10000L, Formatos.centavosDeDigitos("10000"))
        assertEquals(100000L, Formatos.centavosDeDigitos("100000"))
        assertEquals("1.000,00", Formatos.textoDeCentavos(100000L))
        assertEquals("0,00", Formatos.textoDeCentavos(0L))
        assertEquals("0,05", Formatos.textoDeCentavos(5L))
        assertEquals("12.345.678,90", Formatos.textoDeCentavos(1234567890L))

        // Ignora o que não é dígito, inclusive a máscara já aplicada
        assertEquals(100000L, Formatos.centavosDeDigitos("1.000,00"))
        assertEquals(0L, Formatos.centavosDeDigitos(""))
        assertEquals(5L, Formatos.centavosDeDigitos("0,05"))

        assertEquals(123456L, Formatos.centavosDeValor(1234.56))
        assertEquals(1L, Formatos.centavosDeValor(0.005))
    }
}
