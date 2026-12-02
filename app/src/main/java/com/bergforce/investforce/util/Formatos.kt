package com.bergforce.investforce.util

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Formatos numéricos do app, iguais aos do site (Intl.NumberFormat "pt-BR").
 *
 * Kotlin puro, sem `android.*`, para rodar nos testes JVM. A formatação é feita à mão
 * para não depender das tabelas de locale do aparelho, que variam entre versões do Android.
 */
object Formatos {

    /** Espaço sem quebra, o mesmo que o Intl usa entre "R$" e o número. */
    const val ESPACO = ' '

    /** Moeda com 2 casas: `R$ 1.234,56` (igual ao `fmt` do site). */
    fun moeda(valor: Double): String = prefixoMoeda(valor) + decimal(kotlin.math.abs(valor), 2, 2)

    /** Moeda sem centavos: `R$ 1.235` (igual ao `BRL0` do site). */
    fun moedaSemCentavos(valor: Double): String = prefixoMoeda(valor) + decimal(kotlin.math.abs(valor), 0, 0)

    /** Número com exatamente 2 casas: `1.234,50` (igual ao `NUM2` do site). */
    fun numero2(valor: Double): String = decimal(valor, 2, 2)

    /** Número com até 2 casas, sem zeros sobrando: `10,5` (igual ao `PCT` do site). */
    fun numero(valor: Double): String = decimal(valor, 0, 2)

    /** Número com até 1 casa: `86,8` (igual ao `PCT1` do Comparador). */
    fun numero1(valor: Double): String = decimal(valor, 0, 1)

    /**
     * Valores compactos do Comparador (igual ao `compact` dele, com 1 casa):
     * `R$ 97,6 mil`, `R$ 1,2 mi`. Abaixo de mil, moeda sem centavos.
     */
    fun compactoComparador(valor: Double): String {
        val a = kotlin.math.abs(valor)
        return when {
            a >= 1e9 -> "R$$ESPACO" + numero1(valor / 1e9) + "${ESPACO}bi"
            a >= 1e6 -> "R$$ESPACO" + numero1(valor / 1e6) + "${ESPACO}mi"
            a >= 1e3 -> "R$$ESPACO" + numero1(valor / 1e3) + "${ESPACO}mil"
            else -> moedaSemCentavos(valor)
        }
    }

    /** Percentual com até 2 casas: `10,5%`. */
    fun percentual(valor: Double): String = numero(valor) + "%"

    /**
     * Valores compactos para os eixos do gráfico (igual ao `compact` do site):
     * `R$ 1,2 mil`, `R$ 3,4 mi`, `R$ 1,1 bi`. Abaixo de mil, moeda sem centavos.
     */
    fun compacto(valor: Double): String {
        val a = kotlin.math.abs(valor)
        return when {
            a >= 1e9 -> "R$$ESPACO" + numero(valor / 1e9) + "${ESPACO}bi"
            a >= 1e6 -> "R$$ESPACO" + numero(valor / 1e6) + "${ESPACO}mi"
            // O site arredonda para 1 casa antes de formatar: Math.round(v/100)/10
            a >= 1e3 -> "R$$ESPACO" + numero(arredondarJs(valor / 100) / 10) + "${ESPACO}mil"
            else -> moedaSemCentavos(valor)
        }
    }

    /**
     * Lê números no formato brasileiro (`1.234,56`) ou com ponto decimal (`5.5`).
     * Mesmo comportamento do `parseNum` do site:
     * - texto vazio → `null`;
     * - texto que não é número → `Double.NaN`;
     * - remove `R`, `$`, espaços e `%`;
     * - se tem vírgula, os pontos são separadores de milhar;
     * - sem vírgula, `1.000` e `1.234.567` são milhares, mas `5.5` é decimal.
     */
    fun lerNumero(texto: String?): Double? {
        var s = (texto ?: "").trim().replace(REMOVER, "")
        if (s.isEmpty()) return null
        if (s.contains(',')) {
            s = s.replace(".", "").replaceFirst(",", ".")
        } else if (MILHARES.matches(s)) {
            s = s.replace(".", "")
        }
        if (!NUMERO_JS.matches(s)) return Double.NaN
        val n = s.toDoubleOrNull() ?: return Double.NaN
        return if (n.isFinite()) n else Double.NaN
    }

    // ---------- Máscara de caixa eletrônico para os campos de dinheiro ----------

    /** Limite de dígitos do campo de dinheiro (até R$ 99.999.999.999,99). */
    const val MAX_DIGITOS_DINHEIRO = 13

    /**
     * Converte o que o usuário digitou em centavos, considerando só os dígitos.
     * Cada dígito novo entra pela direita: `"1000"` → 1000 centavos (R$ 10,00).
     */
    fun centavosDeDigitos(texto: String): Long {
        val digitos = texto.filter { it in '0'..'9' }.trimStart('0').take(MAX_DIGITOS_DINHEIRO)
        return if (digitos.isEmpty()) 0L else digitos.toLong()
    }

    /** Mostra centavos no campo de dinheiro, sempre com 2 casas: 100000 → `1.000,00`. */
    fun textoDeCentavos(centavos: Long): String =
        decimal(BigDecimal.valueOf(centavos).movePointLeft(2), 2, 2)

    /** Converte um valor em reais para centavos (arredondando como o site). */
    fun centavosDeValor(valor: Double): Long =
        BigDecimal.valueOf(valor).setScale(2, RoundingMode.HALF_UP).movePointRight(2).toLong()

    // ---------- Internos ----------

    private val REMOVER = Regex("[R$\\s\\u00A0%]")
    private val MILHARES = Regex("^-?\\d{1,3}(\\.\\d{3})+$")
    private val NUMERO_JS = Regex("^[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?$")

    /** Como o Intl: qualquer valor negativo leva o sinal antes do "R$" (-0,001 → "-R$ 0,00"). */
    private fun prefixoMoeda(valor: Double): String = (if (valor < 0) "-" else "") + "R$$ESPACO"

    /** Igual ao Math.round do JavaScript: metades sobem (em direção a +∞). */
    private fun arredondarJs(v: Double): Double = kotlin.math.floor(v + 0.5)

    private fun decimal(valor: Double, minCasas: Int, maxCasas: Int): String {
        if (!valor.isFinite()) return valor.toString()
        return decimal(BigDecimal(valor.toString()), minCasas, maxCasas)
    }

    /**
     * Formata no padrão pt-BR: ponto no milhar e vírgula no decimal.
     * Arredonda metades para longe do zero, como o Intl.NumberFormat.
     */
    private fun decimal(valor: BigDecimal, minCasas: Int, maxCasas: Int): String {
        // Como o Intl, o sinal vem do valor original: -0,001 com 2 casas vira "-0,00".
        val negativo = valor.signum() < 0
        val texto = valor.abs().setScale(maxCasas, RoundingMode.HALF_UP).toPlainString()
        val inteiro = texto.substringBefore('.')
        var fracao = if (texto.contains('.')) texto.substringAfter('.') else ""
        while (fracao.length > minCasas && fracao.endsWith('0')) fracao = fracao.dropLast(1)

        val agrupado = StringBuilder()
        inteiro.forEachIndexed { i, c ->
            if (i > 0 && (inteiro.length - i) % 3 == 0) agrupado.append('.')
            agrupado.append(c)
        }
        return (if (negativo) "-" else "") + agrupado + (if (fracao.isNotEmpty()) ",$fracao" else "")
    }
}
