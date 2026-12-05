package com.bergforce.investforce.mercado

import java.time.LocalDate

/** Fotografia dos fundamentos de um balanço, guardada para comparar com o do ano seguinte. */
data class Fundamentos(
    val ticker: String,
    val dataBalanco: LocalDate,
    val lucro12m: Double?,
    val ebitAtivo: Double?,
    val dividaPatrimonio: Double?,
    val liquidezCorrente: Double?,
    val numeroAcoes: Double?,
    val margemBruta: Double?,
    val giroAtivos: Double?,
)

/** Pontos obtidos e quantos critérios puderam ser avaliados. */
data class ResultadoFScore(val pontos: Int, val avaliados: Int) {
    val completo: Boolean get() = avaliados == FScore.MAXIMO
}

/**
 * F-Score adaptado de Piotroski (0 a 8), com o que o Fundamentus oferece. O critério de fluxo de
 * caixa do original fica de fora (o site não traz). Os critérios de "melhorou em relação ao ano
 * anterior" só contam quando o aparelho já guardou o balanço de um ano antes.
 * Por enquanto é só informativo: não entra na nota.
 */
object FScore {

    const val MAXIMO = 8

    fun Detalhes.fundamentos(): Fundamentos? = dataBalanco?.let {
        Fundamentos(ticker, it, lucro12m, ebitAtivo, dividaPatrimonio, liquidezCorrente, numeroAcoes, margemBruta, giroAtivos)
    }

    fun calcular(atual: Fundamentos, anoAnterior: Fundamentos?): ResultadoFScore {
        var pontos = 0
        var avaliados = 0
        fun criterio(ok: Boolean?) {
            if (ok == null) return
            avaliados++
            if (ok) pontos++
        }
        // Lucratividade
        criterio(atual.lucro12m?.let { it > 0 })
        criterio(atual.ebitAtivo?.let { it > 0 })
        if (anoAnterior != null) {
            criterio(comparar(atual.ebitAtivo, anoAnterior.ebitAtivo) { a, b -> a > b })
            // Endividamento e liquidez
            criterio(comparar(atual.dividaPatrimonio, anoAnterior.dividaPatrimonio) { a, b -> a < b })
            criterio(comparar(atual.liquidezCorrente, anoAnterior.liquidezCorrente) { a, b -> a > b })
            criterio(comparar(atual.numeroAcoes, anoAnterior.numeroAcoes) { a, b -> a <= b })
            // Eficiência
            criterio(comparar(atual.margemBruta, anoAnterior.margemBruta) { a, b -> a > b })
            criterio(comparar(atual.giroAtivos, anoAnterior.giroAtivos) { a, b -> a > b })
        }
        return ResultadoFScore(pontos, avaliados)
    }

    private fun comparar(a: Double?, b: Double?, regra: (Double, Double) -> Boolean): Boolean? =
        if (a == null || b == null) null else regra(a, b)
}
