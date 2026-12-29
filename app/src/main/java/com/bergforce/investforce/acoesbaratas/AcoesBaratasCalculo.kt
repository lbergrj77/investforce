package com.bergforce.investforce.acoesbaratas

import com.bergforce.investforce.mercado.Detalhes
import com.bergforce.investforce.mercado.Indicadores
import com.bergforce.investforce.mercado.LeitorFundamentus
import com.bergforce.investforce.mercado.LinhaResultado
import com.bergforce.investforce.mercado.Setores
import com.bergforce.investforce.util.Formatos
import java.time.LocalDate
import kotlin.math.ln
import kotlin.math.roundToInt

/** Ação na fila, com a posição no ranking de EV/EBIT (1 = a mais barata) e no de ROIC. */
data class NaFila(val linha: LinhaResultado, val posicaoEvEbit: Int, val posicaoRoic: Int)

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
    val liquidezCorrente: Double? = null,
    /** Dividend yield dos últimos 12 meses, em % (tabela da bolsa). */
    val dividendYield: Double? = null,
    val lucro3m: Double? = null,
    val lucro12m: Double? = null,
    /**
     * DY recorrente em %: o menor entre a mediana de 5 anos e a média dos 2 últimos anos de proventos
     * por ação, sem os extraordinários e com o JCP líquido de IR, ÷ cotação. null quando não há histórico.
     */
    val dyRecorrente: Double? = null,
)

/** Notas parciais de 0 a 100 e a nota final ponderada. */
data class Notas(
    val evEbit: Double,
    /** Qualidade financeira: dívida líquida/EBITDA e liquidez corrente. */
    val qualidade: Double,
    val roic: Double,
    val estabilidade: Double,
    val liquidez: Double,
    /** DY recorrente (dividendos de 5 anos, sem extraordinários). */
    val dy: Double = 0.0,
) {
    val final: Double
        get() = evEbit * AcoesBaratasCalculo.PESO_EV_EBIT + dy * AcoesBaratasCalculo.PESO_DY +
            qualidade * AcoesBaratasCalculo.PESO_QUALIDADE +
            roic * AcoesBaratasCalculo.PESO_ROIC + estabilidade * AcoesBaratasCalculo.PESO_ESTABILIDADE +
            liquidez * AcoesBaratasCalculo.PESO_LIQUIDEZ
}

/**
 * Ação pontuada. [posicao] = lugar pela nota entre as aprovadas. [naCarteira] decide quem
 * compõe as 30 (faixa de tolerância e limite por setor); as demais são reserva.
 */
data class Pontuada(
    val candidata: Candidata,
    val notas: Notas,
    val posicao: Int,
    val naCarteira: Boolean = posicao <= AcoesBaratasCalculo.TAMANHO_CARTEIRA,
    /** Explicação curta: mantida pela faixa de tolerância, fora pelo limite do setor... */
    val observacao: String = "",
) {
    val reserva: Boolean get() = !naCarteira
}

enum class TipoAlerta { NENHUM, QUEDA_PROPRIA, QUEDA_MERCADO }

data class Alerta(val tipo: TipoAlerta, val motivo: String) {
    companion object {
        val NENHUM = Alerta(TipoAlerta.NENHUM, "")
    }
}

/**
 * Ferramenta "Ações baratas": fila pelo EV/EBIT (mais barata primeiro), exclusões e filtros de
 * qualidade, nota de 0 a 100 e carteira de 30 com faixa de tolerância e limite por setor.
 * Kotlin puro, sem `android.*`.
 */
object AcoesBaratasCalculo {

    const val TAMANHO_CARTEIRA = 30
    const val TAMANHO_RESERVA = 10

    /** Quem já está na carteira só sai se cair abaixo desta posição na nota. */
    const val POSICAO_TOLERANCIA = 45

    /** Aprovadas que a fila precisa reunir: até a última posição da faixa de tolerância. */
    const val TAMANHO_APROVADAS = POSICAO_TOLERANCIA
    const val MAXIMO_POR_SETOR = 5
    const val PESO_POR_ACAO = 100.0 / TAMANHO_CARTEIRA

    const val LIQUIDEZ_MINIMA = 1_000_000.0
    const val COTACAO_MINIMA = 1.0
    const val DIVIDA_MAXIMA = 3.0

    /** EBIT do trimestre × 4 acima deste múltiplo do EBIT de 12 meses reprova (não recorrente). */
    const val LIMITE_EBIT_ANUALIZADO = 2.0

    /** Barateza = EV/EBIT (35%) + DY recorrente (15%): os dividendos também barateiam a ação. */
    const val PESO_EV_EBIT = 0.35
    const val PESO_DY = 0.15
    const val PESO_QUALIDADE = 0.20
    const val PESO_ROIC = 0.10
    const val PESO_ESTABILIDADE = 0.10
    const val PESO_LIQUIDEZ = 0.10

    /** Queda em 12 meses a partir da qual há alerta (em %). */
    const val QUEDA_ALERTA = -25.0

    /** Diferença para a mediana dos pares, em pontos percentuais, para a queda ser "própria". */
    const val DISTANCIA_PARES = 20.0

    // ---------------------------------------------------------------- universo e fila

    /**
     * Base: EV/EBIT > 0, ROIC > 0 e P/L > 0 (P/L positivo = lucro positivo em 12 meses);
     * depois, uma classe por empresa (a mais líquida).
     */
    fun universo(linhas: List<LinhaResultado>): List<LinhaResultado> =
        Indicadores.umaClassePorEmpresa(
            linhas.filter { (it.evEbit ?: 0.0) > 0 && (it.roic ?: 0.0) > 0 && (it.pl ?: 0.0) > 0 }
        )

    /** Fila: do menor para o maior EV/EBIT. Empate: maior ROIC primeiro. */
    fun fila(universo: List<LinhaResultado>): List<NaFila> {
        val posRoic = universo.sortedWith(compareByDescending<LinhaResultado> { it.roic!! }.thenBy { it.ticker })
            .mapIndexed { i, l -> l.ticker to i + 1 }.toMap()
        return universo.sortedWith(compareBy<LinhaResultado> { it.evEbit!! }.thenByDescending { it.roic!! }.thenBy { it.ticker })
            .mapIndexed { i, l -> NaFila(l, i + 1, posRoic.getValue(l.ticker)) }
    }

    // ---------------------------------------------------------------- exclusões e filtros

    /**
     * Exclusões feitas antes de qualquer filtro: empresa em recuperação judicial, setor excluído
     * (bancos, seguradoras e financeiras; varejo, como Magazine Luiza e Americanas; construção
     * civil) e prejuízo no último trimestre ou em 12 meses.
     */
    fun exclusaoPrevia(d: Detalhes): String? {
        if (emRecuperacaoJudicial(d.empresa)) return "em recuperação judicial"
        Setores.excluidaAcoesBaratas(d.setor, d.subsetor)?.let { return "setor excluído ($it)" }
        val l3 = d.lucro3m
        val l12 = d.lucro12m
        if (l3 == null || l3 <= 0 || l12 == null || l12 <= 0) return "lucro não positivo no trimestre ou em 12 meses"
        return null
    }

    /** O Fundamentus não marca a recuperação judicial; algumas empresas trazem isso no nome. */
    fun emRecuperacaoJudicial(empresa: String): Boolean {
        val c = LeitorFundamentus.chave(empresa)
        return c.contains("recuperacaojudicial") || c.contains("recjudicial") || c.contains("emrecuperacao")
    }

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

    /** Exclusões prévias e depois os filtros que dependem da página de detalhes. */
    fun filtroDetalhes(d: Detalhes): String? {
        exclusaoPrevia(d)?.let { return it }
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
            liquidezCorrente = l.liquidezCorrente ?: d.liquidezCorrente,
            dividendYield = l.dividendYield,
            lucro3m = d.lucro3m,
            lucro12m = d.lucro12m,
        )
    }

    // ---------------------------------------------------------------- nota

    /**
     * Nota de 0 a 100 por percentil entre as aprovadas: EV/EBIT 35% (menor é melhor), DY recorrente
     * 15% (sem histórico de proventos conta como zero), qualidade
     * financeira 20% (média dos percentis de dívida líquida/EBITDA, com caixa líquido = nota cheia,
     * e de liquidez corrente), ROIC 10%, EBIT estável 10% e liquidez 10%.
     * Devolve da maior para a menor nota, com a posição.
     */
    fun pontuar(aprovadas: List<Candidata>): List<Pontuada> {
        if (aprovadas.isEmpty()) return emptyList()
        val pEv = Indicadores.percentis(aprovadas.map { it.evEbit }, maiorMelhor = false)
        val pRoic = Indicadores.percentis(aprovadas.map { it.roic }, maiorMelhor = true)
        val pDy = Indicadores.percentis(aprovadas.map { it.dyRecorrente ?: 0.0 }, maiorMelhor = true)
        val pDiv = Indicadores.percentis(aprovadas.map { if (it.caixaLiquido) -1.0 else it.dividaEbitda }, maiorMelhor = false)
            .mapIndexed { i, p -> if (aprovadas[i].caixaLiquido) 1.0 else p }
        // Liquidez corrente: percentil só entre quem tem o dado
        val comLc = aprovadas.withIndex().filter { it.value.liquidezCorrente != null }
        val pLcLista = Indicadores.percentis(comLc.map { it.value.liquidezCorrente!! }, maiorMelhor = true)
        val pLc = comLc.mapIndexed { j, iv -> iv.index to pLcLista[j] }.toMap()
        val pEst = Indicadores.percentis(aprovadas.map { Indicadores.desvioEbit(it.ebit3m, it.ebit12m) }, maiorMelhor = false)
        val pLiq = Indicadores.percentis(aprovadas.map { ln(maxOf(it.liquidez, 1.0)) }, maiorMelhor = true)
        val comNotas = aprovadas.mapIndexed { i, c ->
            val qualidade = pLc[i]?.let { (pDiv[i] + it) / 2 } ?: pDiv[i]
            c to Notas(
                evEbit = pEv[i] * 100,
                qualidade = qualidade * 100,
                roic = pRoic[i] * 100,
                estabilidade = pEst[i] * 100,
                liquidez = pLiq[i] * 100,
                dy = pDy[i] * 100,
            )
        }
        return comNotas
            .sortedWith(compareByDescending<Pair<Candidata, Notas>> { arredondar(it.second.final) }.thenBy { it.first.ordemNaFila })
            .mapIndexed { i, (c, n) -> Pontuada(c, n, i + 1) }
    }

    /** Nota exibida, com 1 casa. */
    fun arredondar(v: Double): Double = (v * 10).roundToInt() / 10.0

    // ---------------------------------------------------------------- carteira

    /**
     * Monta a carteira de 30 a partir das pontuadas (em ordem de nota):
     * 1. faixa de tolerância: quem já estava na carteira anterior fica enquanto estiver até a 45ª posição;
     * 2. as vagas restantes vão para as maiores notas;
     * 3. no máximo 5 ações por setor nos dois passos.
     * As que não entram formam a reserva (as 10 primeiras são guardadas).
     * Devolve a carteira (por posição) seguida da reserva.
     */
    fun montarCarteira(pontuadas: List<Pontuada>, carteiraAnterior: List<String>?): List<Pontuada> {
        val anteriores = carteiraAnterior.orEmpty().toSet()
        val escolhidas = linkedMapOf<String, Pontuada>()
        val porSetor = mutableMapOf<String, Int>()
        fun cabe(p: Pontuada) = (porSetor[chaveSetor(p)] ?: 0) < MAXIMO_POR_SETOR
        fun incluir(p: Pontuada, observacao: String) {
            escolhidas[p.candidata.ticker] = p.copy(naCarteira = true, observacao = observacao)
            porSetor.merge(chaveSetor(p), 1, Int::plus)
        }
        // 1. Mantidas pela faixa de tolerância
        for (p in pontuadas) {
            if (p.candidata.ticker in anteriores && p.posicao <= POSICAO_TOLERANCIA && cabe(p)) {
                incluir(p, if (p.posicao > TAMANHO_CARTEIRA) "Mantida pela faixa de tolerância (até a ${POSICAO_TOLERANCIA}ª posição)." else "")
            }
        }
        // 2. Vagas restantes pelas maiores notas
        val foraPeloSetor = mutableSetOf<String>()
        for (p in pontuadas) {
            if (escolhidas.size >= TAMANHO_CARTEIRA) break
            if (p.candidata.ticker in escolhidas) continue
            if (!cabe(p)) {
                foraPeloSetor += p.candidata.ticker
                continue
            }
            incluir(p, "")
        }
        val carteira = escolhidas.values.sortedBy { it.posicao }
        val reserva = pontuadas.filter { it.candidata.ticker !in escolhidas }
            .take(TAMANHO_RESERVA)
            .map { p ->
                val obs = when {
                    p.candidata.ticker in foraPeloSetor ->
                        "Ficou de fora pelo limite de $MAXIMO_POR_SETOR ações do setor ${p.candidata.setor}."
                    p.posicao <= TAMANHO_CARTEIRA -> "Ficou de fora porque a faixa de tolerância manteve ações da carteira anterior."
                    else -> ""
                }
                p.copy(naCarteira = false, observacao = obs)
            }
        return carteira + reserva
    }

    private fun chaveSetor(p: Pontuada) = LeitorFundamentus.chave(p.candidata.setor).ifBlank { p.candidata.ticker }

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
