package com.bergforce.investforce.simulador

import kotlin.math.ceil
import kotlin.math.pow

/*
 * Cálculo do Simulador de Investimentos, em Kotlin puro (sem android.*).
 * Reproduz a função simulate() de referencia/simulador-de-investimentos.html.
 * Resumo das fórmulas em docs/SIMULADOR.md.
 */

/** Nomes curtos dos meses, como no site. */
val MESES = listOf("jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez")

/** Um mês do calendário. [mes] vai de 1 a 12. */
data class AnoMes(val ano: Int, val mes: Int) {
    init { require(mes in 1..12) { "Mês inválido: $mes" } }

    /** Soma [meses] meses a esta data. */
    fun mais(meses: Int): AnoMes {
        val idx = (mes - 1) + meses
        return AnoMes(ano + Math.floorDiv(idx, 12), Math.floorMod(idx, 12) + 1)
    }

    /** Formato do site: "mar/2038". */
    fun rotulo(): String = "${MESES[mes - 1]}/$ano"

    /** Formato AAAA-MM, usado nos aportes avulsos e nos links. */
    fun iso(): String = "$ano-${mes.toString().padStart(2, '0')}"

    companion object {
        /** Lê "AAAA-MM"; devolve null se o texto não estiver nesse formato. */
        fun deIso(texto: String): AnoMes? {
            val m = Regex("^(\\d{4})-(\\d{1,2})$").find(texto.trim()) ?: return null
            val mes = m.groupValues[2].toInt()
            return if (mes in 1..12) AnoMes(m.groupValues[1].toInt(), mes) else null
        }
    }
}

/** Uma etapa da simulação, com valores já validados. */
data class Etapa(
    /** Aporte inicial (etapa 1) ou aporte extra no início da etapa (etapas 2+). */
    val inicial: Double = 0.0,
    val mensal: Double = 0.0,
    val anual: Double = 0.0,
    /** Mês do aporte anual, de 1 (jan) a 12 (dez). */
    val mesAnual: Int = 12,
    /** Rentabilidade anual em %. */
    val taxa: Double,
    /** Inflação anual em %, ou null se não informada. */
    val inflacao: Double? = null,
    val anos: Int,
)

/** Aporte avulso num mês do calendário (venda de um bem, bônus...). */
data class AporteAvulso(val mes: AnoMes, val valor: Double)

/** Quando o aporte mensal entra: antes ou depois dos juros do mês. */
enum class MomentoAporte { INICIO, FIM }

/** Modo do gráfico e das metas: saldo acumulado ou rendimento do mês. */
enum class ModoGrafico { SALDO, RENDA }

/** Parâmetros completos de uma simulação. */
data class ParametrosSimulacao(
    val etapas: List<Etapa>,
    val avulsos: List<AporteAvulso> = emptyList(),
    /** Idade atual (parte inteira), ou null. */
    val idade: Int? = null,
    val inicio: AnoMes,
    val momento: MomentoAporte = MomentoAporte.FIM,
    /** "Descontar a inflação": só vale se alguma etapa tiver inflação diferente de zero. */
    val descontarInflacao: Boolean = false,
    /** "Reajustar o aporte mensal pela inflação": idem. */
    val reajustar: Boolean = false,
) {
    /** Alguma etapa informou inflação diferente de zero. */
    val temInflacao: Boolean get() = etapas.any { it.inflacao != null && it.inflacao != 0.0 }

    /** Valores exibidos em "valores de hoje". */
    val real: Boolean get() = temInflacao && descontarInflacao

    /** O reajuste só vale com inflação. */
    val reajusteAtivo: Boolean get() = temInflacao && reajustar

    /** Soma das durações das etapas. */
    val anosTotais: Int get() = etapas.sumOf { it.anos }

    /** A mesma inflação em todas as etapas (null se variar). */
    val inflacaoUnica: Double? get() = etapas.map { it.inflacao ?: 0.0 }.distinct().singleOrNull()

    /** Aporte inicial da etapa 1. */
    val inicial: Double get() = etapas.first().inicial
}

/** Uma linha mês a mês. Mês 0 é a data de início, com o aporte inicial. */
data class LinhaMes(
    val m: Int,
    val data: AnoMes,
    val etapa: Int,
    /** Tudo o que entrou no mês: mensal + anual + avulso + extra. */
    val aporte: Double,
    val mensal: Double,
    val anual: Double,
    val avulso: Double,
    val extra: Double,
    val juros: Double,
    val investido: Double,
    val jurosAcumulados: Double,
    val saldo: Double,
    /** Índice de preços acumulado desde o início (1 no mês 0). */
    val deflator: Double,
)

/** Resultado da simulação. */
data class ResultadoSimulacao(
    val parametros: ParametrosSimulacao,
    val linhas: List<LinhaMes>,
    /** Taxa mensal equivalente da última etapa. */
    val taxaMensalFinal: Double,
    /** Inflação mensal equivalente da última etapa. */
    val inflacaoMensalFinal: Double,
    /** Mês em que cada etapa começa (o mês anterior ao primeiro aporte da etapa). */
    val iniciosEtapas: List<Int>,
) {
    val ultima: LinhaMes get() = linhas.last()
}

/** Quando uma meta foi atingida. [linha] é null se não foi. */
data class MetaAtingida(val indice: Int, val valor: Double, val linha: LinhaMes?)

/** Uma linha da tabela, mensal ou anual, já com os valores a exibir. */
data class LinhaTabela(
    /** Mês (visão mensal) ou ano (visão anual). */
    val numero: Int,
    /** Mês da linha (na visão anual, o último mês do ano). */
    val m: Int,
    val data: AnoMes,
    val idade: Int?,
    val etapa: Int,
    /** Aporte pago (sempre nominal, como no site). */
    val aporte: Double,
    /** Aporte em valores de hoje (descontada a inflação). */
    val aporteReal: Double,
    val juros: Double,
    val investido: Double,
    val jurosAcumulados: Double,
    val saldo: Double,
)

/** Os quatro números de destaque da tela de resultado. */
data class Kpis(
    val saldoFinal: Double,
    val totalInvestido: Double,
    val jurosGanhos: Double,
    /** Juros como % do saldo final, ou null se o saldo for zero ou negativo. */
    val jurosPercentualDoSaldo: Double?,
    val rendimentoMensal: Double,
    /** Taxa mensal usada no rendimento, em %. */
    val taxaMensalPercentual: Double,
    /** Ganho real da última etapa em % a.a., ou null se ela não tiver inflação. */
    val ganhoRealAnual: Double?,
)

object SimuladorCalculo {

    /** Taxa mensal equivalente: (1 + a)^(1/12) − 1. */
    fun taxaMensal(taxaAnualPercentual: Double): Double = (1 + taxaAnualPercentual / 100).pow(1.0 / 12) - 1

    /** Simulação mês a mês, idêntica ao simulate() do site. */
    fun simular(p: ParametrosSimulacao): ResultadoSimulacao {
        require(p.etapas.isNotEmpty()) { "A simulação precisa de pelo menos uma etapa." }

        // Aportes avulsos somados por mês do calendário
        val avulsosPorMes = HashMap<AnoMes, Double>()
        p.avulsos.forEach { avulsosPorMes[it.mes] = (avulsosPorMes[it.mes] ?: 0.0) + it.valor }

        // Avulso no próprio mês de início entra junto com o aporte inicial (mês 0)
        val avulso0 = avulsosPorMes[p.inicio] ?: 0.0
        var saldo = p.inicial + avulso0
        var investido = p.inicial + avulso0
        var jurosAc = 0.0
        var m = 0
        var i = 0.0
        var iInf = 0.0
        var defl = 1.0

        val linhas = ArrayList<LinhaMes>(p.anosTotais * 12 + 1)
        val inicios = ArrayList<Int>(p.etapas.size)
        linhas += LinhaMes(
            m = 0, data = p.inicio, etapa = 1,
            aporte = p.inicial + avulso0, mensal = 0.0, anual = 0.0, avulso = avulso0, extra = p.inicial,
            juros = 0.0, investido = investido, jurosAcumulados = jurosAc, saldo = saldo, deflator = 1.0,
        )

        val reajuste = p.reajusteAtivo
        p.etapas.forEachIndexed { k, e ->
            i = taxaMensal(e.taxa)
            iInf = taxaMensal(e.inflacao ?: 0.0)
            inicios += m
            // Reajuste: mensal e anual começam no valor da etapa e, a cada 12 meses dentro
            // da etapa, são corrigidos pela inflação anual da etapa
            var fator = 1.0
            for (j in 1..e.anos * 12) {
                m++
                if (reajuste && j > 1 && (j - 1) % 12 == 0) fator *= 1 + (e.inflacao ?: 0.0) / 100
                defl *= 1 + iInf
                val data = p.inicio.mais(m)
                // Aporte extra das etapas 2+ entra no primeiro mês da etapa, antes dos juros
                val extra = if (k > 0 && j == 1) e.inicial else 0.0
                saldo += extra
                val mensal = e.mensal * fator
                val anual = if (e.anual > 0 && data.mes == e.mesAnual) e.anual * fator else 0.0
                val avulso = avulsosPorMes[data] ?: 0.0
                val aporte = mensal + anual + avulso
                val juros: Double
                if (p.momento == MomentoAporte.INICIO) {
                    saldo += aporte
                    juros = saldo * i
                    saldo += juros
                } else {
                    juros = saldo * i
                    saldo += juros + aporte
                }
                investido += aporte + extra
                jurosAc += juros
                linhas += LinhaMes(
                    m = m, data = data, etapa = k + 1,
                    aporte = aporte + extra, mensal = mensal, anual = anual, avulso = avulso, extra = extra,
                    juros = juros, investido = investido, jurosAcumulados = jurosAc, saldo = saldo, deflator = defl,
                )
            }
        }
        return ResultadoSimulacao(p, linhas, i, iInf, inicios)
    }

    /** Idade no mês m: idade + floor(m/12). */
    fun idadeNoMes(p: ParametrosSimulacao, m: Int): Int? = p.idade?.let { it + Math.floorDiv(m, 12) }

    /** Valor exibido: nominal ou dividido pelo deflator, em "valores de hoje". */
    fun exibido(valor: Double, linha: LinhaMes, real: Boolean): Double = if (real) valor / linha.deflator else valor

    /** Valor da série do gráfico/metas numa linha. */
    fun valorSerie(linha: LinhaMes, modo: ModoGrafico, real: Boolean): Double = when (modo) {
        ModoGrafico.SALDO -> exibido(linha.saldo, linha, real)
        ModoGrafico.RENDA -> exibido(linha.juros, linha, real)
    }

    /**
     * Primeiro mês em que cada meta é atingida (valor ≥ meta).
     * No modo rendimento, só conta a partir do mês 1, porque no mês 0 não há juros.
     * Metas nulas são ignoradas, mas o índice das demais é mantido.
     */
    fun metasAtingidas(r: ResultadoSimulacao, metas: List<Double?>, modo: ModoGrafico): List<MetaAtingida> {
        val real = r.parametros.real
        return metas.mapIndexedNotNull { k, v ->
            if (v == null) return@mapIndexedNotNull null
            val linha = r.linhas.firstOrNull { (modo == ModoGrafico.SALDO || it.m > 0) && valorSerie(it, modo, real) >= v }
            MetaAtingida(k, v, linha)
        }
    }

    /** Números dos cartões de destaque, como o renderKpis() do site. */
    fun kpis(r: ResultadoSimulacao): Kpis {
        val p = r.parametros
        val u = r.ultima
        val real = p.real
        val saldo = exibido(u.saldo, u, real)
        val inv = exibido(u.investido, u, real)
        val juros = saldo - inv
        val renda = u.saldo * r.taxaMensalFinal / (if (real) u.deflator else 1.0)
        val eFim = p.etapas.last()
        val ganhoReal = eFim.inflacao?.let { ((1 + eFim.taxa / 100) / (1 + it / 100) - 1) * 100 }
        return Kpis(
            saldoFinal = saldo,
            totalInvestido = inv,
            jurosGanhos = juros,
            jurosPercentualDoSaldo = if (saldo > 0) juros / saldo * 100 else null,
            rendimentoMensal = renda,
            taxaMensalPercentual = r.taxaMensalFinal * 100,
            ganhoRealAnual = ganhoReal,
        )
    }

    /** Linhas da tabela mês a mês, com os valores a exibir (nominais ou de hoje). */
    fun tabelaMensal(r: ResultadoSimulacao): List<LinhaTabela> {
        val real = r.parametros.real
        return r.linhas.map { l ->
            LinhaTabela(
                numero = l.m, m = l.m, data = l.data, idade = idadeNoMes(r.parametros, l.m), etapa = l.etapa,
                aporte = l.aporte,
                aporteReal = l.aporte / l.deflator,
                juros = exibido(l.juros, l, real),
                investido = exibido(l.investido, l, real),
                jurosAcumulados = exibido(l.saldo, l, real) - exibido(l.investido, l, real),
                saldo = exibido(l.saldo, l, real),
            )
        }
    }

    /**
     * Tabela anual, como o tableRows() do site: a linha 0 e, a cada 12 meses,
     * aportes e juros somados no ano e o saldo do último mês do ano.
     * Como no site, a coluna "Aporte" é sempre o valor pago (nominal); com inflação,
     * a coluna "Aporte (valores de hoje)" traz a soma mês a mês descontada.
     */
    fun tabelaAnual(r: ResultadoSimulacao): List<LinhaTabela> {
        val real = r.parametros.real
        val ls = r.linhas
        val saida = ArrayList<LinhaTabela>()
        val l0 = ls[0]
        saida += LinhaTabela(
            numero = 0, m = 0, data = l0.data, idade = idadeNoMes(r.parametros, 0), etapa = l0.etapa,
            aporte = l0.aporte, aporteReal = l0.aporte / l0.deflator,
            juros = exibido(l0.juros, l0, real), investido = exibido(l0.investido, l0, real),
            jurosAcumulados = exibido(l0.saldo, l0, real) - exibido(l0.investido, l0, real),
            saldo = exibido(l0.saldo, l0, real),
        )
        var k = 12
        while (k < ls.size) {
            val fatia = ls.subList(k - 11, k + 1)
            val u = ls[k]
            val aporteNominal = fatia.sumOf { it.aporte }
            val aporteReal = fatia.sumOf { it.aporte / it.deflator }
            val jurosNominal = fatia.sumOf { it.juros }
            val jurosReal = fatia.sumOf { it.juros / it.deflator }
            saida += LinhaTabela(
                numero = u.m / 12, m = u.m, data = u.data, idade = idadeNoMes(r.parametros, u.m), etapa = u.etapa,
                aporte = aporteNominal,
                aporteReal = aporteReal,
                juros = if (real) jurosReal else jurosNominal,
                investido = exibido(u.investido, u, real),
                jurosAcumulados = exibido(u.saldo, u, real) - exibido(u.investido, u, real),
                saldo = exibido(u.saldo, u, real),
            )
            k += 12
        }
        return saida
    }

    /** Mês da linha destacada na tabela para uma meta atingida no mês [m]. */
    fun mesDestacado(m: Int, anual: Boolean): Int = if (anual) (ceil(m / 12.0) * 12).toInt() else m

    /** Duração por extenso: "12 anos e 2 meses", "1 ano", "no início". */
    fun duracao(m: Int): String {
        val a = m / 12
        val r = m % 12
        val partes = listOfNotNull(
            if (a > 0) "$a ${if (a == 1) "ano" else "anos"}" else null,
            if (r > 0) "$r ${if (r == 1) "mês" else "meses"}" else null,
        )
        return if (partes.isEmpty()) "no início" else partes.joinToString(" e ")
    }

    /** Duração curta, para o gráfico: "12a 3m", "5a", "7m", "0m". */
    fun duracaoCurta(m: Int): String {
        val a = m / 12
        val r = m % 12
        val s = (if (a > 0) "${a}a" else "") + (if (a > 0 && r > 0) " " else "") + (if (r > 0) "${r}m" else "")
        return s.ifEmpty { "0m" }
    }

    /** Espaçamento das marcas do eixo X, conforme a duração total em meses. */
    fun passoEixoX(totalMeses: Int): Int = when {
        totalMeses <= 120 -> 12
        totalMeses <= 360 -> 24
        totalMeses <= 600 -> 60
        else -> 120
    }

}
