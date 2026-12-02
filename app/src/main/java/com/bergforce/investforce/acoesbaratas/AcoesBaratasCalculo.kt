package com.bergforce.investforce.acoesbaratas

import com.bergforce.investforce.mercado.Detalhes
import com.bergforce.investforce.mercado.Indicadores
import com.bergforce.investforce.mercado.LinhaResultado
import com.bergforce.investforce.mercado.Setores
import com.bergforce.investforce.util.Formatos
import java.time.LocalDate
import kotlin.math.ln
import kotlin.math.roundToInt

/** Ação na fila, com as posições nos dois rankings. Menor [soma] = mais à frente. */
data class NaFila(val linha: LinhaResultado, val posicaoEvEbit: Int, val posicaoRoic: Int) {
    val soma: Int get() = posicaoEvEbit + posicaoRoic
}

/** Ação aprovada em todos os filtros, com o que é preciso para a nota e os alertas. */
data class Candidata(
    val ticker: String,
    val empresa: String,
    val setor: String,
    val subsetor: String,
    val setorId: Int?,
    val ordemNaFila: Int,
    val cotacao: Double,
    val evEbit: Double,
    val roic: Double,
    val liquidez: Double,
    /** Dívida líquida ÷ EBITDA (negativa ou zero quando há caixa líquido). */
    val dividaEbitda: Double,
    val caixaLiquido: Boolean,
    val ebit3m: Double,
    val ebit12m: Double,
    val variacao12m: Double?,
    val dataBalanco: LocalDate?,
)

/** Notas parciais de 0 a 100 e a nota final ponderada. */
data class Notas(
    val evEbit: Double,
    val roic: Double,
    val divida: Double,
    val estabilidade: Double,
    val liquidez: Double,
) {
    val final: Double
        get() = evEbit * AcoesBaratasCalculo.PESO_EV_EBIT + roic * AcoesBaratasCalculo.PESO_ROIC +
            divida * AcoesBaratasCalculo.PESO_DIVIDA + estabilidade * AcoesBaratasCalculo.PESO_ESTABILIDADE +
            liquidez * AcoesBaratasCalculo.PESO_LIQUIDEZ
}

data class Pontuada(val candidata: Candidata, val notas: Notas, val posicao: Int) {
    val reserva: Boolean get() = posicao > AcoesBaratasCalculo.TAMANHO_CARTEIRA
}

enum class TipoAlerta { NENHUM, QUEDA_PROPRIA, QUEDA_MERCADO }

data class Alerta(val tipo: TipoAlerta, val motivo: String) {
    companion object {
        val NENHUM = Alerta(TipoAlerta.NENHUM, "")
    }
}

/**
 * Ferramenta "Ações baratas": EV/EBIT baixo com ROIC alto, filtros de qualidade e nota de 0 a 100.
 * Kotlin puro, sem `android.*`.
 */
object AcoesBaratasCalculo {

    const val TAMANHO_CARTEIRA = 30
    const val TAMANHO_APROVADAS = 40
    const val PESO_POR_ACAO = 100.0 / TAMANHO_CARTEIRA

    const val LIQUIDEZ_MINIMA = 1_000_000.0
    const val COTACAO_MINIMA = 1.0
    const val DIVIDA_MAXIMA = 3.0

    /** EBIT do trimestre × 4 acima deste múltiplo do EBIT de 12 meses reprova (não recorrente). */
    const val LIMITE_EBIT_ANUALIZADO = 2.0

    const val PESO_EV_EBIT = 0.40
    const val PESO_ROIC = 0.20
    const val PESO_DIVIDA = 0.15
    const val PESO_ESTABILIDADE = 0.15
    const val PESO_LIQUIDEZ = 0.10

    /** Queda em 12 meses a partir da qual há alerta (em %). */
    const val QUEDA_ALERTA = -25.0

    /** Diferença para a mediana dos pares, em pontos percentuais, para a queda ser "própria". */
    const val DISTANCIA_PARES = 20.0

    // ---------------------------------------------------------------- universo e fila

    /** Base: EV/EBIT > 0, ROIC > 0, P/L > 0; depois, uma classe por empresa (a mais líquida). */
    fun universo(linhas: List<LinhaResultado>): List<LinhaResultado> =
        Indicadores.umaClassePorEmpresa(
            linhas.filter { (it.evEbit ?: 0.0) > 0 && (it.roic ?: 0.0) > 0 && (it.pl ?: 0.0) > 0 }
        )

    /**
     * Fila: soma das posições no ranking de EV/EBIT (crescente) e de ROIC (decrescente).
     * Empate na soma: fica à frente quem tem o menor EV/EBIT.
     */
    fun fila(universo: List<LinhaResultado>): List<NaFila> {
        val posEv = universo.sortedWith(compareBy({ it.evEbit!! }, { it.ticker }))
            .mapIndexed { i, l -> l.ticker to i + 1 }.toMap()
        val posRoic = universo.sortedWith(compareByDescending<LinhaResultado> { it.roic!! }.thenBy { it.ticker })
            .mapIndexed { i, l -> l.ticker to i + 1 }.toMap()
        return universo.map { NaFila(it, posEv.getValue(it.ticker), posRoic.getValue(it.ticker)) }
            .sortedWith(compareBy({ it.soma }, { it.linha.evEbit!! }, { it.linha.ticker }))
    }

    // ---------------------------------------------------------------- filtros

    /**
     * Filtros que só precisam da tabela da bolsa toda (evitam buscar detalhes à toa).
     * Devolve o motivo da reprovação, ou null se passou.
     */
    fun filtroTabela(l: LinhaResultado): String? = when {
        (l.liquidez ?: 0.0) < LIQUIDEZ_MINIMA -> "liquidez abaixo de R$ 1 milhão por dia"
        (l.cotacao ?: 0.0) < COTACAO_MINIMA -> "cotação abaixo de R$ 1,00"
        (l.margemEbit ?: 0.0) <= 0 -> "margem EBIT não positiva"
        else -> null
    }

    /** Exclusão por setor e filtros que dependem da página de detalhes, na ordem pedida. */
    fun filtroDetalhes(d: Detalhes): String? {
        Setores.excluidaAcoesBaratas(d.setor, d.subsetor)?.let { return "setor excluído ($it)" }
        val l3 = d.lucro3m
        val l12 = d.lucro12m
        if (l3 == null || l3 <= 0 || l12 == null || l12 <= 0) return "lucro não positivo no trimestre ou em 12 meses"
        if ((d.patrimonioLiquido ?: 0.0) <= 0) return "patrimônio líquido não positivo"
        if (!Indicadores.endividamento(d).passa(DIVIDA_MAXIMA)) return "dívida líquida/EBITDA acima de 3"
        val e3 = d.ebit3m
        val e12 = d.ebit12m
        if (e3 == null || e12 == null || e12 <= 0) return "EBIT indisponível"
        if (naoRecorrente(e3, e12)) return "EBIT do trimestre fora do padrão (não recorrente)"
        return null
    }

    /** EBIT do trimestre anualizado acima de 2× o EBIT de 12 meses. */
    fun naoRecorrente(ebit3m: Double, ebit12m: Double): Boolean = ebit3m * 4 > LIMITE_EBIT_ANUALIZADO * ebit12m

    fun candidata(f: NaFila, ordem: Int, d: Detalhes): Candidata {
        val l = f.linha
        val e = Indicadores.endividamento(d)
        return Candidata(
            ticker = l.ticker,
            empresa = d.empresa.ifBlank { l.ticker },
            setor = d.setor,
            subsetor = d.subsetor,
            setorId = d.setorId,
            ordemNaFila = ordem,
            cotacao = l.cotacao ?: d.cotacao ?: 0.0,
            evEbit = l.evEbit!!,
            roic = l.roic!!,
            liquidez = l.liquidez ?: 0.0,
            dividaEbitda = e.razao ?: 0.0,
            caixaLiquido = e.caixaLiquido,
            ebit3m = d.ebit3m!!,
            ebit12m = d.ebit12m!!,
            variacao12m = d.variacao12m,
            dataBalanco = d.dataBalanco,
        )
    }

    // ---------------------------------------------------------------- nota

    /**
     * Nota de 0 a 100 por percentil entre as aprovadas. Devolve da maior para a menor nota,
     * já com a posição (1 a 30 = carteira; 31 a 40 = reserva).
     */
    fun pontuar(aprovadas: List<Candidata>): List<Pontuada> {
        if (aprovadas.isEmpty()) return emptyList()
        val pEv = Indicadores.percentis(aprovadas.map { it.evEbit }, maiorMelhor = false)
        val pRoic = Indicadores.percentis(aprovadas.map { it.roic }, maiorMelhor = true)
        // Caixa líquido é o melhor caso: nota cheia. As demais, pelo percentil da razão.
        val pDiv = Indicadores.percentis(aprovadas.map { if (it.caixaLiquido) -1.0 else it.dividaEbitda }, maiorMelhor = false)
            .mapIndexed { i, p -> if (aprovadas[i].caixaLiquido) 1.0 else p }
        val pEst = Indicadores.percentis(aprovadas.map { Indicadores.desvioEbit(it.ebit3m, it.ebit12m) }, maiorMelhor = false)
        val pLiq = Indicadores.percentis(aprovadas.map { ln(maxOf(it.liquidez, 1.0)) }, maiorMelhor = true)
        val comNotas = aprovadas.mapIndexed { i, c ->
            c to Notas(
                evEbit = pEv[i] * 100,
                roic = pRoic[i] * 100,
                divida = pDiv[i] * 100,
                estabilidade = pEst[i] * 100,
                liquidez = pLiq[i] * 100,
            )
        }
        return comNotas
            .sortedWith(compareByDescending<Pair<Candidata, Notas>> { arredondar(it.second.final) }.thenBy { it.first.ordemNaFila })
            .mapIndexed { i, (c, n) -> Pontuada(c, n, i + 1) }
    }

    /** Nota exibida, com 1 casa. */
    fun arredondar(v: Double): Double = (v * 10).roundToInt() / 10.0

    // ---------------------------------------------------------------- alertas

    /**
     * A queda de preço não elimina nem entra na nota: só gera alerta.
     *
     * "Queda própria" quando: caiu 25% ou mais em 12 meses, ficou 20 p.p. ou mais abaixo da
     * mediana dos pares do setor e o EBIT do trimestre é menor que o do mesmo trimestre do ano
     * anterior. Se ainda não há o EBIT do ano anterior guardado no aparelho, compara o EBIT do
     * trimestre com a média trimestral dos últimos 12 meses (aproximação, avisada no motivo).
     * Caso contrário, quem caiu 25% ou mais recebe "queda de mercado/setor".
     */
    fun alerta(
        c: Candidata,
        medianaPares: Double?,
        descricaoPares: String,
        ebitMesmoTrimestreAnoAnterior: Double?,
    ): Alerta {
        val v = c.variacao12m ?: return Alerta.NENHUM
        if (v > QUEDA_ALERTA) return Alerta.NENHUM
        val abaixoDosPares = medianaPares != null && v <= medianaPares - DISTANCIA_PARES
        val (ebitCaiu, textoEbit) = if (ebitMesmoTrimestreAnoAnterior != null) {
            (c.ebit3m < ebitMesmoTrimestreAnoAnterior) to
                "EBIT do trimestre de ${Formatos.compacto(c.ebit3m)} contra ${Formatos.compacto(ebitMesmoTrimestreAnoAnterior)} no mesmo trimestre do ano anterior"
        } else {
            (c.ebit3m * 4 < c.ebit12m) to
                "EBIT do trimestre de ${Formatos.compacto(c.ebit3m)} contra média trimestral de ${Formatos.compacto(c.ebit12m / 4)} em 12 meses (aproximação: ainda sem o mesmo trimestre do ano anterior)"
        }
        val textoQueda = "Caiu ${pct(v)} em 12 meses"
        val textoPares = if (medianaPares != null) "mediana dos pares ($descricaoPares): ${pct(medianaPares)}" else "sem pares para comparar"
        return if (abaixoDosPares && ebitCaiu) {
            Alerta(TipoAlerta.QUEDA_PROPRIA, "$textoQueda; $textoPares; $textoEbit.")
        } else {
            val porque = when {
                !abaixoDosPares -> "a queda acompanha os pares"
                else -> "o EBIT não piorou"
            }
            Alerta(TipoAlerta.QUEDA_MERCADO, "$textoQueda; $textoPares; $textoEbit. Classificada como queda de mercado/setor porque $porque.")
        }
    }

    private fun pct(v: Double): String = (if (v > 0) "+" else "") + Formatos.numero1(v) + "%"

    // ---------------------------------------------------------------- entradas e saídas

    /** Compara a carteira atual com a anterior. Sem atualização anterior, ninguém "entra". */
    fun comparar(anterior: List<String>?, atual: List<String>): Pair<List<String>, List<String>> {
        if (anterior == null) return emptyList<String>() to emptyList()
        val a = anterior.toSet()
        val b = atual.toSet()
        return atual.filter { it !in a } to anterior.filter { it !in b }
    }
}
