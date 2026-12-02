package com.bergforce.investforce.mercado

import kotlin.math.abs

/** Dívida líquida ÷ EBITDA. [caixaLiquido] quando a dívida líquida é zero ou negativa. */
data class Endividamento(val razao: Double?, val caixaLiquido: Boolean) {
    /** Passa no limite? Caixa líquido sempre passa; dado ausente não passa. */
    fun passa(maximo: Double): Boolean = caixaLiquido || (razao != null && razao <= maximo)
}

/** Cálculos comuns às duas ferramentas. Kotlin puro. */
object Indicadores {

    fun endividamento(d: Detalhes): Endividamento {
        val dl = d.dividaLiquida ?: return Endividamento(null, false)
        val ebitda = d.ebitda
        if (dl <= 0) return Endividamento(if (ebitda != null && ebitda > 0) dl / ebitda else 0.0, true)
        if (ebitda == null || ebitda <= 0) return Endividamento(Double.POSITIVE_INFINITY, false)
        return Endividamento(dl / ebitda, false)
    }

    /** Mediana; lista vazia → null. */
    fun mediana(valores: List<Double>): Double? {
        if (valores.isEmpty()) return null
        val o = valores.sorted()
        val m = o.size / 2
        return if (o.size % 2 == 1) o[m] else (o[m - 1] + o[m]) / 2
    }

    /**
     * Percentil de cada valor entre os demais, de 0 a 1: a fração dos outros que ficaram
     * estritamente piores. Empates recebem a mesma nota. Com um só valor, 1.
     */
    fun percentis(valores: List<Double>, maiorMelhor: Boolean): List<Double> {
        val n = valores.size
        if (n == 0) return emptyList()
        if (n == 1) return listOf(1.0)
        return valores.map { v ->
            val piores = valores.count { o -> if (maiorMelhor) o < v else o > v }
            piores.toDouble() / (n - 1)
        }
    }

    /** Estabilidade do EBIT: |EBIT do trimestre × 4 ÷ EBIT de 12 meses − 1|. Menor é melhor. */
    fun desvioEbit(ebit3m: Double, ebit12m: Double): Double = abs(ebit3m * 4 / ebit12m - 1)

    /**
     * Uma classe por empresa (4 primeiras letras do ticker): fica a de maior liquidez.
     * Mantém a ordem original entre as escolhidas.
     */
    fun umaClassePorEmpresa(linhas: List<LinhaResultado>): List<LinhaResultado> {
        val escolhidas = linhas.groupBy { it.empresaRaiz }
            .mapValues { (_, l) -> l.maxByOrNull { it.liquidez ?: -1.0 }!!.ticker }
            .values.toSet()
        return linhas.filter { it.ticker in escolhidas }
    }
}
