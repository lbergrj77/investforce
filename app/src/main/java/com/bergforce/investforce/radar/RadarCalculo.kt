package com.bergforce.investforce.radar

import com.bergforce.investforce.mercado.Detalhes
import com.bergforce.investforce.mercado.Indicadores
import com.bergforce.investforce.mercado.LinhaResultado
import com.bergforce.investforce.mercado.Provento
import com.bergforce.investforce.mercado.Setores
import java.time.LocalDate
import kotlin.math.sqrt

/** Histórico de proventos em janelas de 12 meses, da mais recente (índice 0) para a mais antiga. */
data class HistoricoProventos(
    /** Soma por ação em cada janela de 12 meses, sem os extraordinários. 10 janelas. */
    val porAno: List<Double>,
    /** Mediana das 5 janelas mais recentes. */
    val medianaCincoAnos: Double,
    /** Em quantas das 10 janelas houve provento. */
    val anosComProventos: Int,
    /** Maior corte de uma janela para a seguinte nos últimos 5 anos (0,35 = 35%). */
    val maiorCorte: Double,
    /** Pagamentos tratados como extraordinários e deixados de fora. */
    val extraordinarios: Int,
)

enum class Categoria(val titulo: String) {
    DIVIDENDOS("Dividendos"),
    RECUPERACAO("Recuperação"),
    DIVIDENDOS_RECUPERACAO("Dividendos + Recuperação"),
}

/** Ação com os fundamentos ok (tudo menos o piso de DY, que é aplicado na tela). */
data class AvaliadaRadar(
    val ticker: String,
    val empresa: String,
    val setor: String,
    val cotacao: Double,
    val roe: Double,
    val liquidez: Double,
    /** null quando não se aplica (bancos e seguradoras). */
    val dividaEbitda: Double?,
    val caixaLiquido: Boolean,
    val variacao12m: Double?,
    val historico: HistoricoProventos,
    /** DY recorrente em %: mediana do dividendo por ação de 5 anos ÷ cotação. */
    val dyRecorrente: Double,
    val precoBazin: Double,
    val precoGraham: Double?,
    val proximaDataCom: LocalDate?,
    val proximoValor: Double?,
    val proximoPagamento: LocalDate?,
    val subsetor: String = "",
    /** Payout em %: mediana do dividendo de 5 anos ÷ LPA. null sem lucro por ação positivo. */
    val payout: Double? = null,
    /** Crescimento anual do dividendo em %: média dos 2 anos mais recentes contra a dos anos 4 e 5. */
    val crescimentoDividendo: Double? = null,
    /** Constância: desvio-padrão ÷ média dos dividendos dos últimos 5 anos (0 = igual todo ano). */
    val variacaoDividendo: Double = 0.0,
    /** Lucro do trimestre × 4 abaixo do lucro de 12 meses. */
    val lucroCaindo: Boolean = false,
    val perene: Boolean = false,
) {
    /** Margem de segurança: preço justo ÷ cotação − 1, em %. */
    val margemBazin: Double get() = (precoBazin / cotacao - 1) * 100
    val margemGraham: Double? get() = precoGraham?.let { (it / cotacao - 1) * 100 }

    /** Alertas (não eliminam): payout alto e possível armadilha de dividendos. */
    val alertas: List<String>
        get() = buildList {
            if (payout != null && payout > RadarCalculo.PAYOUT_ALERTA) {
                add("Payout alto: paga ${payout.toInt()}% do lucro por ação; o dividendo pode não se manter.")
            }
            if ((variacao12m ?: 0.0) <= RadarCalculo.QUEDA_RECUPERACAO && lucroCaindo) {
                add("Possível armadilha de dividendos: o preço caiu ${(-(variacao12m ?: 0.0)).toInt()}% em 12 meses e o lucro do trimestre está abaixo da média dos últimos 12 meses. O DY alto pode vir da queda.")
            }
        }
}

/** Notas parciais de 0 a 100 do Radar e a nota final ponderada. */
data class NotasRadar(
    val dy: Double,
    val constancia: Double,
    val crescimento: Double,
    val payout: Double,
    val roe: Double,
    val divida: Double,
) {
    val final: Double
        get() = dy * RadarCalculo.PESO_DY + constancia * RadarCalculo.PESO_CONSTANCIA +
            crescimento * RadarCalculo.PESO_CRESCIMENTO + payout * RadarCalculo.PESO_PAYOUT +
            roe * RadarCalculo.PESO_ROE + divida * RadarCalculo.PESO_DIVIDA
}

data class RadarPontuada(val avaliada: AvaliadaRadar, val notas: NotasRadar)

/**
 * Radar de dividendos. Kotlin puro, sem `android.*`.
 */
object RadarCalculo {

    const val PISO_DY_PADRAO = 6.0
    const val ROE_MINIMO = 12.0
    const val DIVIDA_MAXIMA = 2.0
    const val LIQUIDEZ_MINIMA = 10_000_000.0
    const val ANOS_HISTORICO = 10
    const val ANOS_MINIMOS_COM_PROVENTOS = 8
    const val CORTE_MAXIMO = 0.30
    const val TAXA_BAZIN = 0.06
    const val PVP_MAXIMO_GRAHAM = 3.0
    const val QUEDA_RECUPERACAO = -20.0

    /**
     * Um pagamento é tratado como extraordinário quando, sozinho, passa de 2× a mediana
     * da soma anual dos últimos 5 anos. O Fundamentus não marca os extraordinários.
     */
    const val FATOR_EXTRAORDINARIO = 2.0

    const val LIQUIDEZ_CORRENTE_MINIMA = 1.0
    const val PAYOUT_ALERTA = 90.0

    const val PESO_DY = 0.30
    const val PESO_CONSTANCIA = 0.20
    const val PESO_CRESCIMENTO = 0.15
    const val PESO_PAYOUT = 0.15
    const val PESO_ROE = 0.10
    const val PESO_DIVIDA = 0.10

    /** Filtros que só precisam da tabela da bolsa toda. */
    fun filtroTabela(l: LinhaResultado): String? = when {
        (l.liquidez ?: 0.0) < LIQUIDEZ_MINIMA -> "liquidez abaixo de R$ 10 milhões por dia"
        (l.roe ?: 0.0) < ROE_MINIMO -> "ROE abaixo de 12%"
        (l.cotacao ?: 0.0) <= 0 -> "sem cotação"
        l.crescimentoReceita5a != null && l.crescimentoReceita5a <= 0 -> "receita não cresceu em 5 anos"
        else -> null
    }

    /**
     * Exclusão por setor, lucro, dívida e liquidez corrente. Bancos e seguradoras não têm
     * dívida líquida/EBITDA nem liquidez corrente: esses dois filtros não se aplicam a eles.
     */
    fun filtroDetalhes(d: Detalhes, l: LinhaResultado? = null): String? {
        Setores.excluidaRadar(d.setor, d.subsetor)?.let { return "setor excluído ($it)" }
        val l3 = d.lucro3m
        val l12 = d.lucro12m
        if (l3 == null || l3 <= 0 || l12 == null || l12 <= 0) return "lucro não positivo no trimestre ou em 12 meses"
        val financeiro = Setores.ehFinanceiro(d.setor, d.subsetor)
        if (!financeiro) {
            val lc = l?.liquidezCorrente
            if (lc != null && lc <= LIQUIDEZ_CORRENTE_MINIMA) return "liquidez corrente até 1"
        }
        val e = Indicadores.endividamento(d)
        if (e.razao == null && !e.caixaLiquido && financeiro) return null
        if (!e.passa(DIVIDA_MAXIMA)) return "dívida líquida/EBITDA acima de 2"
        return null
    }

    /** Crescimento anual do dividendo, em %: média dos anos 1–2 contra a dos anos 4–5 (3 anos de distância). */
    fun crescimentoDividendo(porAno: List<Double>): Double? {
        if (porAno.size < 5) return null
        val recente = (porAno[0] + porAno[1]) / 2
        val antigo = (porAno[3] + porAno[4]) / 2
        if (antigo <= 0 || recente <= 0) return null
        return (Math.pow(recente / antigo, 1.0 / 3) - 1) * 100
    }

    /** Coeficiente de variação dos 5 anos mais recentes (desvio-padrão ÷ média). */
    fun variacaoDividendo(porAno: List<Double>): Double {
        val v = porAno.take(5)
        val media = v.average()
        if (v.isEmpty() || media <= 0) return Double.POSITIVE_INFINITY
        val variancia = v.sumOf { (it - media) * (it - media) } / v.size
        return sqrt(variancia) / media
    }

    fun payout(medianaDividendo: Double, lpa: Double?): Double? =
        if (lpa != null && lpa > 0) medianaDividendo / lpa * 100 else null

    /**
     * Nota de 0 a 100 por percentil entre as ações com fundamentos ok: DY recorrente 30%,
     * constância 20%, crescimento do dividendo 15%, payout 15% (menor é melhor), ROE 10% e
     * endividamento 10% (caixa líquido = nota cheia; bancos e seguradoras = 50, neutro).
     * Devolve da maior para a menor nota.
     */
    fun pontuar(lista: List<AvaliadaRadar>): List<RadarPontuada> {
        if (lista.isEmpty()) return emptyList()
        val pDy = Indicadores.percentis(lista.map { it.dyRecorrente }, maiorMelhor = true)
        val pConst = Indicadores.percentis(lista.map { it.variacaoDividendo }, maiorMelhor = false)
        val pCresc = Indicadores.percentis(lista.map { it.crescimentoDividendo ?: Double.NEGATIVE_INFINITY }, maiorMelhor = true)
        val pPayout = Indicadores.percentis(lista.map { it.payout ?: Double.POSITIVE_INFINITY }, maiorMelhor = false)
        val pRoe = Indicadores.percentis(lista.map { it.roe }, maiorMelhor = true)
        val pDiv = Indicadores.percentis(
            lista.map { if (it.caixaLiquido) -1.0 else it.dividaEbitda ?: 0.0 },
            maiorMelhor = false,
        ).mapIndexed { i, p ->
            val a = lista[i]
            when {
                a.caixaLiquido -> 1.0
                a.dividaEbitda == null -> 0.5
                else -> p
            }
        }
        return lista.mapIndexed { i, a ->
            RadarPontuada(
                a,
                NotasRadar(
                    dy = pDy[i] * 100,
                    constancia = pConst[i] * 100,
                    crescimento = pCresc[i] * 100,
                    payout = pPayout[i] * 100,
                    roe = pRoe[i] * 100,
                    divida = pDiv[i] * 100,
                ),
            )
        }.sortedWith(compareByDescending<RadarPontuada> { it.notas.final }.thenByDescending { it.avaliada.dyRecorrente })
    }

    /** Início (exclusivo) e fim (inclusivo) da janela k de 12 meses: (hoje − k−1 anos, hoje − k anos]. */
    private fun janela(hoje: LocalDate, k: Int): Pair<LocalDate, LocalDate> =
        hoje.minusYears((k + 1).toLong()) to hoje.minusYears(k.toLong())

    fun historico(proventos: List<Provento>, hoje: LocalDate): HistoricoProventos {
        val passados = proventos.filter { !it.dataCom.isAfter(hoje) }
        fun somas(lista: List<Provento>) = (0 until ANOS_HISTORICO).map { k ->
            val (ini, fim) = janela(hoje, k)
            lista.filter { it.dataCom.isAfter(ini) && !it.dataCom.isAfter(fim) }.sumOf { it.valorPorAcao }
        }
        // 1ª passada: mediana anual com tudo, para achar os extraordinários
        val brutas = somas(passados)
        val medianaBruta = Indicadores.mediana(brutas.take(5)) ?: 0.0
        val inicio5 = janela(hoje, 4).first
        val extra = if (brutas.take(5).count { it > 0 } >= 3 && medianaBruta > 0) {
            passados.filter { it.dataCom.isAfter(inicio5) && it.valorPorAcao > FATOR_EXTRAORDINARIO * medianaBruta }
        } else emptyList()
        val porAno = somas(passados - extra.toSet())
        var maiorCorte = 0.0
        for (k in 0 until 4) {
            val anterior = porAno[k + 1]
            if (anterior > 0) maiorCorte = maxOf(maiorCorte, 1 - porAno[k] / anterior)
        }
        return HistoricoProventos(
            porAno = porAno,
            medianaCincoAnos = Indicadores.mediana(porAno.take(5)) ?: 0.0,
            anosComProventos = porAno.count { it > 0 },
            maiorCorte = maiorCorte,
            extraordinarios = extra.size,
        )
    }

    /** Filtros do histórico: 8 de 10 anos com proventos e nenhum corte acima de 30% em 5 anos. */
    fun filtroHistorico(h: HistoricoProventos): String? = when {
        h.anosComProventos < ANOS_MINIMOS_COM_PROVENTOS -> "pagou proventos em só ${h.anosComProventos} dos últimos 10 anos"
        h.maiorCorte > CORTE_MAXIMO + 1e-9 -> "cortou ${(h.maiorCorte * 100).toInt()}% de um ano para o outro"
        h.medianaCincoAnos <= 0 -> "sem proventos recorrentes"
        else -> null
    }

    /** Graham: √(22,5 × LPA × VPA), só com LPA e VPA positivos e P/VP ≤ 3. */
    fun precoGraham(lpa: Double?, vpa: Double?, pvp: Double?): Double? {
        if (lpa == null || vpa == null || lpa <= 0 || vpa <= 0) return null
        if (pvp == null || pvp > PVP_MAXIMO_GRAHAM) return null
        return sqrt(22.5 * lpa * vpa)
    }

    fun precoBazin(medianaDividendo: Double): Double = medianaDividendo / TAXA_BAZIN

    /** Avalia uma ação que já passou nos filtros de tabela e de detalhes. null = reprovada no histórico. */
    fun avaliar(l: LinhaResultado, d: Detalhes, proventos: List<Provento>, hoje: LocalDate): AvaliadaRadar? {
        val h = historico(proventos, hoje)
        if (filtroHistorico(h) != null) return null
        val cotacao = l.cotacao ?: d.cotacao ?: return null
        val e = Indicadores.endividamento(d)
        val futuro = proventos.filter { it.dataCom.isAfter(hoje) || (it.dataPagamento?.isAfter(hoje) == true) }
            .minByOrNull { it.dataCom }
        return AvaliadaRadar(
            ticker = l.ticker,
            empresa = d.empresa.ifBlank { l.ticker },
            setor = d.setor,
            cotacao = cotacao,
            roe = l.roe ?: d.roe ?: 0.0,
            liquidez = l.liquidez ?: 0.0,
            dividaEbitda = if (e.razao == null && !e.caixaLiquido) null else e.razao,
            caixaLiquido = e.caixaLiquido,
            variacao12m = d.variacao12m,
            historico = h,
            dyRecorrente = h.medianaCincoAnos / cotacao * 100,
            precoBazin = precoBazin(h.medianaCincoAnos),
            precoGraham = precoGraham(d.lpa, d.vpa, d.pvp ?: l.pvp),
            proximaDataCom = futuro?.dataCom?.takeIf { it.isAfter(hoje) },
            proximoValor = futuro?.valorPorAcao,
            proximoPagamento = futuro?.dataPagamento,
            subsetor = d.subsetor,
            payout = payout(h.medianaCincoAnos, d.lpa),
            crescimentoDividendo = crescimentoDividendo(h.porAno),
            variacaoDividendo = variacaoDividendo(h.porAno),
            lucroCaindo = (d.lucro3m ?: 0.0) * 4 < (d.lucro12m ?: 0.0),
            perene = Setores.ehPerene(d.setor, d.subsetor),
        )
    }

    /**
     * Categoria com o piso de DY escolhido. null = fica fora do radar.
     * - DY ≥ piso: "Dividendos" (ou "Dividendos + Recuperação" se caiu 20% ou mais em 12 meses);
     * - DY abaixo do piso, mas caiu 20% ou mais com os fundamentos ok: "Recuperação".
     */
    fun categoria(a: AvaliadaRadar, pisoDy: Double): Categoria? = categoria(a.dyRecorrente, a.variacao12m, pisoDy)

    fun categoria(dyRecorrente: Double, variacao12m: Double?, pisoDy: Double): Categoria? {
        val caiu = (variacao12m ?: 0.0) <= QUEDA_RECUPERACAO
        val dyOk = dyRecorrente >= pisoDy
        return when {
            dyOk && caiu -> Categoria.DIVIDENDOS_RECUPERACAO
            dyOk -> Categoria.DIVIDENDOS
            caiu -> Categoria.RECUPERACAO
            else -> null
        }
    }
}
