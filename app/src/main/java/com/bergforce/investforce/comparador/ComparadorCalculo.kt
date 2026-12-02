package com.bergforce.investforce.comparador

import com.bergforce.investforce.util.Formatos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToLong

/*
 * Cálculo do Comparador de Investimentos, em Kotlin puro (sem android.*).
 * Reproduz taxaAnual(), simular() e aliquota() de referencia/comparador-de-investimentos.html.
 * Resumo das fórmulas em docs/COMPARADOR.md.
 */

/** Indexadores, com o código usado no link do site. */
enum class Indexador(val codigo: String, val nome: String, val prefixo: String, val unidade: String, val taxaPadrao: String) {
    CDI("cdi", "% do CDI", "", "% do CDI", "100"),
    CDI_MAIS("cdimais", "CDI + taxa", "CDI +", "% a.a.", "1,00"),
    PRE("pre", "Prefixado", "", "% a.a.", "13,00"),
    IPCA("ipca", "IPCA + taxa", "IPCA +", "% a.a.", "7,00"),
    SELIC("selic", "Selic + taxa", "Selic +", "% a.a.", "0,00"),
    POUPANCA("poup", "Regra da poupança", "", "", "");

    companion object {
        fun doCodigo(c: String): Indexador? = entries.firstOrNull { it.codigo == c }
    }
}

/** Tipos de investimento, com IR, garantia, indexadores aceitos (o 1º é o padrão) e custo padrão. */
enum class TipoInvestimento(
    val codigo: String,
    val nome: String,
    val temIr: Boolean,
    val garantia: String,
    val indexadores: List<Indexador>,
    val custoPadrao: String = "",
) {
    CDB("cdb", "CDB / RDB / LC", true, "FGC", listOf(Indexador.CDI, Indexador.CDI_MAIS, Indexador.PRE, Indexador.IPCA)),
    LCI("lci", "LCI / LCA", false, "FGC", listOf(Indexador.CDI, Indexador.CDI_MAIS, Indexador.PRE, Indexador.IPCA)),
    CRI("cri", "CRI / CRA", false, "Sem FGC", listOf(Indexador.IPCA, Indexador.CDI, Indexador.CDI_MAIS, Indexador.PRE)),
    DEBENTURE_INCENTIVADA("debi", "Debênture incentivada", false, "Sem FGC", listOf(Indexador.IPCA, Indexador.CDI_MAIS, Indexador.CDI, Indexador.PRE)),
    DEBENTURE("deb", "Debênture comum", true, "Sem FGC", listOf(Indexador.CDI_MAIS, Indexador.CDI, Indexador.IPCA, Indexador.PRE)),
    TESOURO_SELIC("tsel", "Tesouro Selic", true, "Tesouro Nacional", listOf(Indexador.SELIC), "0,20"),
    TESOURO_PRE("tpre", "Tesouro Prefixado", true, "Tesouro Nacional", listOf(Indexador.PRE), "0,20"),
    TESOURO_IPCA("tipca", "Tesouro IPCA+", true, "Tesouro Nacional", listOf(Indexador.IPCA), "0,20"),
    POUPANCA("poup", "Poupança", false, "FGC", listOf(Indexador.POUPANCA));

    /** Nome curto sugerido ao trocar de tipo: "CDB", "LCI", "Tesouro Selic"... */
    val nomeCurto: String get() = nome.split(" / ")[0]

    companion object {
        fun doCodigo(c: String): TipoInvestimento? = entries.firstOrNull { it.codigo == c }
    }
}

/** Um investimento como digitado. [cor] é o índice fixo na paleta (0 a 5). */
data class InvestimentoFormulario(
    val nome: String,
    val tipo: TipoInvestimento,
    val indexador: Indexador,
    val taxa: String,
    val custo: String = "",
    val cor: Int,
) {
    /**
     * Troca de tipo como no site: se o indexador atual não servir, usa o primeiro do tipo
     * (com a taxa padrão); o custo volta ao padrão do tipo; se o nome era um nome padrão
     * (começa com o nome de algum tipo) ou estava vazio, vira o nome curto do novo tipo.
     */
    fun comTipo(novo: TipoInvestimento): InvestimentoFormulario {
        val nomePadrao = nome.isBlank() || TipoInvestimento.entries.any { nome.startsWith(it.nome.split(" ")[0]) }
        val idx = if (indexador in novo.indexadores) indexador else novo.indexadores.first()
        return copy(
            tipo = novo,
            indexador = idx,
            taxa = if (idx != indexador) idx.taxaPadrao else taxa,
            custo = novo.custoPadrao,
            nome = if (nomePadrao) novo.nomeCurto else nome,
        )
    }

    /** Troca de indexador: a taxa volta ao padrão do novo indexador. */
    fun comIndexador(novo: Indexador) = copy(indexador = novo, taxa = novo.taxaPadrao)
}

/** Parâmetros gerais já validados. Taxas em decimais (0,1365 = 13,65%). */
data class ParametrosComparacao(
    val inicial: Double,
    val mensal: Double,
    val meses: Int,
    val selic: Double,
    val cdi: Double,
    val ipca: Double,
    val tr: Double,
)

/** Resultado de um investimento. */
data class ResultadoInvestimento(
    val investimento: InvestimentoFormulario,
    /** Rentabilidade bruta anual (decimal). */
    val taxaBrutaAnual: Double,
    /** Valor líquido em cada mês (0..N): quanto teria se resgatasse naquele mês. */
    val liquidoPorMes: List<Double>,
    val brutoPorMes: List<Double>,
    val investidoPorMes: List<Double>,
    val saldoBruto: Double,
    val ir: Double,
    val liquido: Double,
    val investido: Double,
    val custos: Double,
    /** Rentabilidade líquida anual equivalente (TIR anualizada, decimal). */
    val taxaLiquidaAnual: Double,
    /** Ganho real anual acima do IPCA (decimal). */
    val ganhoReal: Double,
    /** Rentabilidade líquida como % do CDI, ou null se o CDI for zero. */
    val percentualDoCdi: Double?,
) {
    val rendimentoLiquido: Double get() = liquido - investido
}

object ComparadorCalculo {

    const val MAX_INVESTIMENTOS = 6

    /** Alíquota de IR pelo tempo aplicado (meses convertidos em dias corridos). */
    fun aliquota(meses: Int): Double {
        val d = meses * 30.4375
        return when {
            d <= 180 -> 0.225
            d <= 360 -> 0.20
            d <= 720 -> 0.175
            else -> 0.15
        }
    }

    /** Taxa anual bruta (decimal) do indexador. */
    fun taxaAnual(inv: InvestimentoFormulario, p: ParametrosComparacao): Double {
        val t = (Formatos.lerNumero(inv.taxa)?.takeUnless { it.isNaN() } ?: 0.0) / 100
        return when (inv.indexador) {
            Indexador.CDI -> {
                val d = ((1 + p.cdi).pow(1.0 / 252) - 1) * t
                (1 + d).pow(252) - 1
            }
            Indexador.CDI_MAIS -> (1 + p.cdi) * (1 + t) - 1
            Indexador.PRE -> t
            Indexador.IPCA -> (1 + p.ipca) * (1 + t) - 1
            Indexador.SELIC -> (1 + p.selic) * (1 + t) - 1
            Indexador.POUPANCA -> {
                val trm = (1 + p.tr).pow(1.0 / 12) - 1
                val m = if (p.selic > 0.085) 0.005 + trm else (1 + 0.7 * p.selic).pow(1.0 / 12) - 1 + trm
                (1 + m).pow(12) - 1
            }
        }
    }

    /**
     * Simula mês a mês. Cada aporte é um "lote" com IR próprio, pela alíquota do tempo dele aplicado.
     * Valor do lote s no mês t = aporte × F[t]/F[s], com F já sem os custos.
     */
    fun simular(inv: InvestimentoFormulario, p: ParametrosComparacao): ResultadoInvestimento {
        val n = p.meses
        val aa = taxaAnual(inv, p)
        val rm = (1 + aa).pow(1.0 / 12) - 1
        val custo = (Formatos.lerNumero(inv.custo)?.takeUnless { it.isNaN() } ?: 0.0) / 100
        val g = (1 + rm) * (1 + custo).pow(-1.0 / 12)
        val ap = DoubleArray(n + 1) { if (it == 0) p.inicial else p.mensal }
        val f = DoubleArray(n + 1)
        val f0 = DoubleArray(n + 1)
        f[0] = 1.0; f0[0] = 1.0
        for (t in 1..n) {
            f[t] = f[t - 1] * g
            f0[t] = f0[t - 1] * (1 + rm)
        }
        val temIr = inv.tipo.temIr
        val liq = ArrayList<Double>(n + 1)
        val bruto = ArrayList<Double>(n + 1)
        val investidoMes = ArrayList<Double>(n + 1)
        var investido = 0.0
        var saldoFim = 0.0
        var irFim = 0.0
        for (t in 0..n) {
            investido += ap[t]
            var saldo = 0.0
            var ir = 0.0
            for (s in 0..t) {
                if (ap[s] == 0.0) continue
                val v = ap[s] * f[t] / f[s]
                saldo += v
                if (temIr) {
                    val ganho = v - ap[s]
                    if (ganho > 0) ir += ganho * aliquota(t - s)
                }
            }
            bruto += saldo
            liq += saldo - ir
            investidoMes += investido
            if (t == n) {
                saldoFim = saldo
                irFim = ir
            }
        }
        var semCusto = 0.0
        for (s in 0..n) semCusto += ap[s] * f0[n] / f0[s]
        val liquido = saldoFim - irFim

        // TIR mensal dos fluxos (aportes saem, valor líquido volta no fim), por bissecção
        fun vpl(r: Double): Double {
            var v = 0.0
            for (s in 0..n) v -= ap[s] / (1 + r).pow(s)
            return v + liquido / (1 + r).pow(n)
        }
        var lo = -0.99
        var hi = 1.0
        repeat(200) {
            val meio = (lo + hi) / 2
            if (vpl(meio) > 0) lo = meio else hi = meio
        }
        val tirA = (1 + (lo + hi) / 2).pow(12) - 1

        return ResultadoInvestimento(
            investimento = inv,
            taxaBrutaAnual = aa,
            liquidoPorMes = liq,
            brutoPorMes = bruto,
            investidoPorMes = investidoMes,
            saldoBruto = saldoFim,
            ir = irFim,
            liquido = liquido,
            investido = investido,
            custos = semCusto - saldoFim,
            taxaLiquidaAnual = tirA,
            ganhoReal = (1 + tirA) / (1 + p.ipca) - 1,
            percentualDoCdi = if (p.cdi > 0) tirA / p.cdi * 100 else null,
        )
    }

    /** Simula todos e ordena pelo valor líquido (maior primeiro). */
    fun comparar(investimentos: List<InvestimentoFormulario>, p: ParametrosComparacao): List<ResultadoInvestimento> =
        investimentos.map { simular(it, p) }.sortedByDescending { it.liquido }

    /** "5 anos", "1 ano e 6 meses", "7 meses". */
    fun prazoTexto(meses: Int): String {
        val a = meses / 12
        val r = meses % 12
        return listOfNotNull(
            if (a > 0) "$a ${if (a == 1) "ano" else "anos"}" else null,
            if (r > 0) "$r ${if (r == 1) "mês" else "meses"}" else null,
        ).joinToString(" e ")
    }

    /** Taxa contratada por extenso: "100% do CDI", "IPCA + 7,00% a.a.", "Regra da poupança". */
    fun taxaTexto(inv: InvestimentoFormulario): String {
        if (inv.indexador == Indexador.POUPANCA) return "Regra da poupança"
        val t = Formatos.lerNumero(inv.taxa)?.takeUnless { it.isNaN() } ?: 0.0
        return if (inv.indexador == Indexador.CDI) Formatos.numero1(t) + "% do CDI"
        else (if (inv.indexador.prefixo.isNotEmpty()) inv.indexador.prefixo + " " else "") + Formatos.numero2(t) + "% a.a."
    }

    /** Faixas de IR para a taxa equivalente isento × tributado. */
    val FAIXAS_IR = listOf(0.225 to "Até 180 dias", 0.20 to "181 a 360 dias", 0.175 to "361 a 720 dias", 0.15 to "Acima de 720 dias")

    /** Taxa de um CDB equivalente a um isento que paga [percentualCdi]% do CDI: taxa ÷ (1 − alíquota). */
    fun taxaEquivalente(percentualCdi: Double, aliquota: Double): Double = percentualCdi / (1 - aliquota)

    /** Conversão do prazo ao trocar a unidade, como no site. */
    fun converterPrazo(texto: String, paraMeses: Boolean): String {
        val v = Formatos.lerNumero(texto)
        if (v == null || v.isNaN() || v == 0.0) return texto
        return if (paraMeses) (v * 12).roundToLong().toString() else Formatos.numero1(v / 12).removeSuffix(",0")
    }

    /** Primeira cor livre da paleta. */
    fun primeiraCorLivre(investimentos: List<InvestimentoFormulario>): Int {
        val usadas = investimentos.map { it.cor }.toSet()
        var c = 0
        while (c in usadas) c++
        return max(0, c)
    }
}
