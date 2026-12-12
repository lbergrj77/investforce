package com.bergforce.investforce.acoesbaratas

import com.bergforce.investforce.util.Formatos

/** O que o pente fino olha em cada ação da carteira. Kotlin puro, sem `android.*`. */
data class DadosPenteFino(
    val ticker: String,
    val posicao: Int,
    val reserva: Boolean,
    val alerta: TipoAlerta,
    /** DY recorrente em % (5 anos de proventos, sem extraordinários). */
    val dividendYield: Double?,
    val dividaEbitda: Double,
    val caixaLiquido: Boolean,
    val roic: Double,
    val lucro3m: Double?,
    val lucro12m: Double?,
    val ebit3m: Double,
    val ebit12m: Double,
    /** EBIT do mesmo trimestre do ano anterior; null enquanto o aparelho não tem o histórico. */
    val ebitAnoAnterior: Double?,
    val variacao12m: Double?,
    val liquidezCorrente: Double?,
)

enum class ClassePenteFino(val titulo: String, val explicacao: String) {
    DESTAQUE("Destaques", "Pelo menos dois pontos fortes e nenhum ponto de atenção."),
    RESSALVA("Com ressalvas", "Pontos fortes, mas com um ponto de atenção."),
    ATENCAO("Mais pontos de atenção", "Dívida acima de 2x o EBITDA ou dois ou mais pontos de atenção."),
}

data class AvaliacaoPenteFino(
    val dados: DadosPenteFino,
    val classe: ClassePenteFino,
    val pontosFortes: List<String>,
    val pontosAtencao: List<String>,
)

/**
 * Pente fino: pega as 15 primeiras da carteira, sem as que têm "⚠ queda própria", e separa
 * cada uma em destaque, com ressalvas ou com mais pontos de atenção, olhando dividendos,
 * dívida, ritmo do lucro e do EBIT e o quanto o preço já andou. Informativo.
 */
object PenteFino {

    const val QUANTIDADE = 15

    /** Dividend yield a partir do qual conta como ponto forte (em %). */
    const val DY_ALTO = 8.0

    /** Abaixo disto, o dividendo é baixo (em %). */
    const val DY_BAIXO = 3.0

    const val DIVIDA_BAIXA = 1.0

    /** Acima disto, a dívida pesa: a ação vai direto para "mais pontos de atenção". */
    const val DIVIDA_ALTA = 2.0

    const val ROIC_ALTO = 15.0

    /** Lucro do trimestre × 4 acima deste múltiplo do lucro de 12 meses: pode haver não recorrente. */
    const val LUCRO_FORA_DO_PADRAO = 1.4

    /** Lucro do trimestre × 4 abaixo deste múltiplo do lucro de 12 meses: trimestre fraco. */
    const val LUCRO_FRACO = 0.6

    /** Sem o ano anterior, EBIT do trimestre × 4 abaixo deste múltiplo do EBIT de 12 meses. */
    const val EBIT_FRACO = 0.85

    /** Alta em 12 meses (em %) a partir da qual parte do desconto pode já estar no preço. */
    const val ALTA_FORTE = 60.0

    /**
     * Cotação menos um ano de dividendos recorrentes, por ação, supondo que eles se repitam.
     * Mostra quanto os dividendos "barateiam" a ação para quem fica com ela por um ano. null sem DY.
     */
    fun precoMenosDividendos(cotacao: Double, dividendYield: Double?): Double? =
        dividendYield?.takeIf { it > 0 && cotacao > 0 }?.let { cotacao * (1 - it / 100) }

    /** DY recorrente alto o bastante para a ação ganhar a etiqueta 💰. */
    fun dyAlto(dividendYield: Double?): Boolean = (dividendYield ?: 0.0) >= DY_ALTO

    /** Carteira em ordem de posição, sem a reserva e sem queda própria, até [QUANTIDADE]. */
    fun selecionar(lista: List<DadosPenteFino>): List<DadosPenteFino> =
        lista.filter { !it.reserva && it.alerta != TipoAlerta.QUEDA_PROPRIA }
            .sortedBy { it.posicao }
            .take(QUANTIDADE)

    /** Seleciona e avalia; devolve por classe (destaques primeiro) e, dentro dela, pela posição. */
    fun executar(lista: List<DadosPenteFino>): List<AvaliacaoPenteFino> =
        selecionar(lista).map(::avaliar).sortedWith(compareBy({ it.classe.ordinal }, { it.dados.posicao }))

    fun avaliar(d: DadosPenteFino): AvaliacaoPenteFino {
        val fortes = mutableListOf<String>()
        val atencao = mutableListOf<String>()

        // Dividendos
        val dy = d.dividendYield
        when {
            dy != null && dy >= DY_ALTO -> fortes += "DY recorrente de ${pct(dy)}"
            dy == null || dy < DY_BAIXO -> atencao += "Paga pouco dividendo recorrente (${if (dy == null) "sem histórico" else pct(dy)})"
        }

        // Dívida
        val dividaAlta = !d.caixaLiquido && d.dividaEbitda > DIVIDA_ALTA
        when {
            d.caixaLiquido -> fortes += "Caixa líquido (mais caixa do que dívida)"
            d.dividaEbitda <= DIVIDA_BAIXA -> fortes += "Dívida baixa (${x(d.dividaEbitda)} o EBITDA)"
            dividaAlta -> atencao += "Dívida líquida de ${x(d.dividaEbitda)} o EBITDA"
        }

        // Retorno sobre o capital
        if (d.roic >= ROIC_ALTO) fortes += "ROIC de ${pct(d.roic)}"

        // Ritmo do lucro
        val l3 = d.lucro3m
        val l12 = d.lucro12m
        if (l3 != null && l12 != null && l12 > 0) {
            val ritmo = l3 * 4 / l12
            when {
                ritmo > LUCRO_FORA_DO_PADRAO ->
                    atencao += "Lucro do trimestre ${x(ritmo)} a média de 12 meses: confira se há ganho não recorrente"
                ritmo < LUCRO_FRACO -> atencao += "Lucro do trimestre fraco (${x(ritmo)} a média de 12 meses)"
                ritmo >= 1.0 -> fortes += "Lucro do trimestre no ritmo ou acima da média de 12 meses"
            }
        }

        // EBIT contra o mesmo trimestre do ano anterior (ou, sem histórico, contra a média de 12 meses)
        val anterior = d.ebitAnoAnterior
        if (anterior != null && anterior > 0) {
            val variacao = (d.ebit3m / anterior - 1) * 100
            if (variacao >= 0) fortes += "EBIT ${pct(variacao, sinal = true)} contra o mesmo trimestre do ano anterior"
            else atencao += "EBIT ${pct(variacao, sinal = true)} contra o mesmo trimestre do ano anterior"
        } else if (d.ebit12m > 0 && d.ebit3m * 4 < EBIT_FRACO * d.ebit12m) {
            atencao += "EBIT do trimestre abaixo da média de 12 meses (${x(d.ebit3m * 4 / d.ebit12m)})"
        }

        // Preço
        val v = d.variacao12m
        if (v != null && v >= ALTA_FORTE) atencao += "Subiu ${pct(v, sinal = true)} em 12 meses: parte do desconto pode já estar no preço"
        if (d.alerta == TipoAlerta.QUEDA_MERCADO && v != null) atencao += "Caiu ${pct(kotlin.math.abs(v))} em 12 meses, junto com o setor"

        // Folga de caixa no curto prazo
        val lc = d.liquidezCorrente
        if (lc != null && lc < 1.0) atencao += "Liquidez corrente de ${Formatos.numero2(lc)} (abaixo de 1)"

        val classe = when {
            dividaAlta || atencao.size >= 2 -> ClassePenteFino.ATENCAO
            atencao.isEmpty() && fortes.size >= 2 -> ClassePenteFino.DESTAQUE
            else -> ClassePenteFino.RESSALVA
        }
        return AvaliacaoPenteFino(d, classe, fortes, atencao)
    }

    private fun pct(v: Double, sinal: Boolean = false) = (if (sinal && v > 0) "+" else "") + Formatos.numero1(v) + "%"

    private fun x(v: Double) = Formatos.numero1(v) + "x"
}
