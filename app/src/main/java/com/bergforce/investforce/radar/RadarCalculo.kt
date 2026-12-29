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
    /** Soma bruta por ação em cada janela de 12 meses, sem os extraordinários. 10 janelas. */
    val porAno: List<Double>,
    /** Mediana bruta das 5 janelas mais recentes. */
    val medianaCincoAnos: Double,
    /** Em quantas das 10 janelas houve provento. */
    val anosComProventos: Int,
    /** Maior queda de um dos 2 últimos anos contra a mediana dos 3 anteriores a ele (0,35 = 35%). */
    val maiorCorte: Double,
    /** Pagamentos tratados como extraordinários e deixados de fora. */
    val extraordinarios: Int,
    /** Dividendo recorrente bruto: o menor entre a mediana de 5 anos e a média dos 2 últimos. */
    val recorrenteBruto: Double,
    /** O mesmo, com o JCP já líquido do imposto retido na fonte. */
    val recorrenteLiquido: Double,
    /** Quanto dos proventos de 5 anos veio como JCP, em %. */
    val percentualJcp: Double,
    /**
     * Nível atual, líquido: o menor entre a mediana de 3 anos e a média dos 2 últimos. Acompanha mais
     * rápido quem aumentou o dividendo, mas frustra mais (ver docs/ACOES.md): só serve para a
     * categoria "Dividendo em alta" e não entra na nota.
     */
    val atualLiquido: Double = recorrenteLiquido,
)

enum class Categoria(val titulo: String) {
    DIVIDENDOS("Dividendos"),
    RECUPERACAO("Recuperação"),
    DIVIDENDOS_RECUPERACAO("Dividendos + Recuperação"),
    EM_ALTA("Dividendo em alta"),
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
    /** DY recorrente em %: dividendo recorrente líquido do IR do JCP ÷ cotação. */
    val dyRecorrente: Double,
    val precoBazin: Double,
    val precoGraham: Double?,
    val proximaDataCom: LocalDate?,
    val proximoValor: Double?,
    val proximoPagamento: LocalDate?,
    val subsetor: String = "",
    /** Payout em %: dividendo recorrente bruto ÷ LPA. null sem lucro por ação positivo. */
    val payout: Double? = null,
    /** Crescimento anual do dividendo em %: média dos 2 anos mais recentes contra a dos anos 4 e 5. */
    val crescimentoDividendo: Double? = null,
    /** Constância: desvio-padrão ÷ média dos dividendos dos últimos 5 anos (0 = igual todo ano). */
    val variacaoDividendo: Double = 0.0,
    /** Lucro do trimestre × 4 abaixo do lucro de 12 meses. */
    val lucroCaindo: Boolean = false,
    val perene: Boolean = false,
    /** Setor com teto de dívida maior (energia, saneamento e telecomunicações). */
    val servicoPublico: Boolean = false,
    /** false = a B3 não respondeu e um desdobramento pode estar sem ajuste. */
    val eventosConferidos: Boolean = true,
    /** Crescimento anual da receita em 5 anos, em %; null quando o Fundamentus não informa. */
    val crescimentoReceita: Double? = null,
    /** DY pelo nível atual do dividendo, líquido, em %. */
    val dyAtual: Double = dyRecorrente,
) {
    /** Margem de segurança: preço justo ÷ cotação − 1, em %. */
    val margemBazin: Double get() = (precoBazin / cotacao - 1) * 100
    val margemGraham: Double? get() = precoGraham?.let { (it / cotacao - 1) * 100 }

    val payoutAlto: Boolean get() = payout != null && payout > RadarCalculo.PAYOUT_ALERTA
    val possivelArmadilha: Boolean get() = (variacao12m ?: 0.0) <= RadarCalculo.QUEDA_RECUPERACAO && lucroCaindo

    private val descontoReceita: Double
        get() = when {
            crescimentoReceita == null || crescimentoReceita >= 0 -> 0.0
            crescimentoReceita > RadarCalculo.QUEDA_FORTE_RECEITA -> RadarCalculo.DESCONTO_RECEITA
            else -> RadarCalculo.DESCONTO_RECEITA_FORTE
        }

    /** Pontos descontados da nota pelos alertas. */
    val desconto: Double
        get() = (if (payoutAlto) RadarCalculo.DESCONTO_PAYOUT else 0.0) +
            (if (possivelArmadilha) RadarCalculo.DESCONTO_ARMADILHA else 0.0) + descontoReceita

    /** Alertas: não eliminam. Payout alto e possível armadilha descontam pontos da nota. */
    val alertas: List<String>
        get() = buildList {
            if (payoutAlto) {
                add("Payout alto: paga ${payout?.toInt()}% do lucro por ação; o dividendo pode não se manter.")
            }
            if (possivelArmadilha) {
                add("Possível armadilha de dividendos: o preço caiu ${(-(variacao12m ?: 0.0)).toInt()}% em 12 meses e o lucro do trimestre está abaixo da média dos últimos 12 meses. O DY alto pode vir da queda.")
            }
            if (descontoReceita > 0) {
                add("Receita em queda: ${"%.1f".format(java.util.Locale("pt", "BR"), crescimentoReceita)}% ao ano em 5 anos. Comum em empresas de commodities, mas confira a tendência.")
            }
            if (!eventosConferidos) {
                add("Desdobramentos não conferidos: a B3 não respondeu nesta atualização. Se a empresa desdobrou as ações nos últimos anos, o dividendo recorrente pode estar acima do real.")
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
    /** Pontos descontados pelos alertas. */
    val desconto: Double = 0.0,
) {
    val final: Double
        get() = (dy * RadarCalculo.PESO_DY + constancia * RadarCalculo.PESO_CONSTANCIA +
            crescimento * RadarCalculo.PESO_CRESCIMENTO + payout * RadarCalculo.PESO_PAYOUT +
            roe * RadarCalculo.PESO_ROE + divida * RadarCalculo.PESO_DIVIDA - desconto).coerceAtLeast(0.0)
}

data class RadarPontuada(val avaliada: AvaliadaRadar, val notas: NotasRadar)

/**
 * Radar de dividendos. Kotlin puro, sem `android.*`.
 */
object RadarCalculo {

    const val PISO_DY_PADRAO = 6.0
    const val ROE_MINIMO = 12.0
    const val DIVIDA_MAXIMA = 2.0
    /** Energia, saneamento e telecomunicações. */
    const val DIVIDA_MAXIMA_SERVICO_PUBLICO = 3.5
    const val LIQUIDEZ_MINIMA = 10_000_000.0
    const val ANOS_HISTORICO = 10
    const val ANOS_MINIMOS_COM_PROVENTOS = 8
    /** Quem abriu capital há pouco entra com estes anos seguidos de pagamento. */
    const val ANOS_SEGUIDOS_HISTORICO_CURTO = 5
    /** Um corte mais antigo que isto não elimina (continua pesando na constância). */
    const val ANOS_CORTE = 2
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
    const val LIQUIDEZ_CORRENTE_MINIMA_SERVICO_PUBLICO = 0.7
    const val PAYOUT_ALERTA = 90.0
    const val DESCONTO_PAYOUT = 5.0
    const val DESCONTO_ARMADILHA = 15.0
    const val DESCONTO_RECEITA = 5.0
    const val DESCONTO_RECEITA_FORTE = 10.0
    /** Em % ao ano. */
    const val QUEDA_FORTE_RECEITA = -10.0

    /** As fronteiras entre os anos podem andar até estes dias (ver [historico]). */
    const val DESVIO_MAXIMO_DIAS = 30
    /** Só anda se a variação entre os anos cair pelo menos isto. */
    const val GANHO_MINIMO_DESVIO = 0.10

    const val PESO_DY = 0.30
    const val PESO_CONSTANCIA = 0.20
    const val PESO_CRESCIMENTO = 0.15
    const val PESO_PAYOUT = 0.15
    const val PESO_ROE = 0.10
    const val PESO_DIVIDA = 0.10

    const val DADOS_INCONSISTENTES =
        "dados inconsistentes no Fundamentus (receita de 12 meses menor que a do trimestre): não dá para avaliar"

    /**
     * Reprovada na tabela, mas com sinal de balanço errado: vale buscar o detalhe para dizer a causa.
     * Uma receita caindo 30% ao ano por 5 anos quase sempre é erro de dado.
     */
    fun suspeitaDeErro(l: LinhaResultado): Boolean = (l.crescimentoReceita5a ?: 0.0) <= -30.0

    /** Filtros que só precisam da tabela da bolsa toda. */
    fun filtroTabela(l: LinhaResultado): String? = when {
        (l.liquidez ?: 0.0) < LIQUIDEZ_MINIMA -> "liquidez abaixo de R$ 10 milhões por dia"
        (l.roeEfetivo ?: 0.0) < ROE_MINIMO -> "ROE abaixo de 12%"
        (l.cotacao ?: 0.0) <= 0 -> "sem cotação"
        else -> null
    }

    /**
     * Exclusão por setor, lucro, dívida e liquidez corrente. Bancos e seguradoras não têm
     * dívida líquida/EBITDA nem liquidez corrente: esses dois filtros não se aplicam a eles.
     */
    fun filtroDetalhes(d: Detalhes, l: LinhaResultado? = null): String? {
        Setores.excluidaRadar(d.setor, d.subsetor)?.let { return "setor excluído ($it)" }
        if (d.inconsistente) return DADOS_INCONSISTENTES
        val l3 = d.lucro3m
        val l12 = d.lucro12m
        if (l3 == null || l3 <= 0 || l12 == null || l12 <= 0) return "lucro não positivo no trimestre ou em 12 meses"
        val financeiro = Setores.ehFinanceiro(d.setor, d.subsetor)
        val servicoPublico = Setores.ehServicoPublico(d.setor, d.subsetor)
        if (!financeiro) {
            val lc = l?.liquidezCorrente
            val minima = if (servicoPublico) LIQUIDEZ_CORRENTE_MINIMA_SERVICO_PUBLICO else LIQUIDEZ_CORRENTE_MINIMA
            // 0 = não informada
            if (lc != null && lc > 0 && lc <= minima) return "liquidez corrente até ${rotulo(minima)}"
        }
        val e = Indicadores.endividamento(d)
        if (e.razao == null && !e.caixaLiquido && financeiro) return null
        val teto = tetoDivida(servicoPublico)
        if (!e.passa(teto)) return "dívida líquida/EBITDA acima de ${rotulo(teto)}"
        return null
    }

    fun tetoDivida(servicoPublico: Boolean): Double = if (servicoPublico) DIVIDA_MAXIMA_SERVICO_PUBLICO else DIVIDA_MAXIMA

    /** 2.0 → "2"; 3.5 → "3,5". */
    private fun rotulo(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString().replace('.', ',')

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

    fun payout(dividendoRecorrente: Double, lpa: Double?): Double? =
        if (lpa != null && lpa > 0) dividendoRecorrente / lpa * 100 else null

    /** Nota de 0 a 100 em linha reta: [zero] vale 0 e [cem] vale 100 (funciona nos dois sentidos). */
    private fun faixa(v: Double, zero: Double, cem: Double): Double =
        if (v.isFinite()) ((v - zero) / (cem - zero) * 100).coerceIn(0.0, 100.0) else 0.0

    fun notaDy(dy: Double): Double = faixa(dy, zero = 3.0, cem = 10.0)

    fun notaConstancia(variacao: Double): Double = faixa(variacao, zero = 0.50, cem = 0.05)

    /** Sem base de comparação = 0. */
    fun notaCrescimento(crescimento: Double?): Double = crescimento?.let { faixa(it, zero = -5.0, cem = 10.0) } ?: 0.0

    /** Cheia entre 30% e 70% do lucro; cai até 0 em 0% (quase não distribui) e em 110% (paga mais do que lucra). */
    fun notaPayout(payout: Double?): Double = when {
        payout == null -> 0.0
        payout < 30 -> faixa(payout, zero = 0.0, cem = 30.0)
        payout <= 70 -> 100.0
        else -> faixa(payout, zero = 110.0, cem = 70.0)
    }

    fun notaRoe(roe: Double): Double = faixa(roe, zero = 10.0, cem = 25.0)

    /** Caixa líquido = 100; no teto do setor = 0; bancos e seguradoras = 50, neutro. */
    fun notaDivida(a: AvaliadaRadar): Double = when {
        a.caixaLiquido -> 100.0
        a.dividaEbitda == null -> 50.0
        else -> faixa(a.dividaEbitda, zero = tetoDivida(a.servicoPublico), cem = 0.0)
    }

    /**
     * Nota de 0 a 100 por faixas fixas, então a nota de uma ação não muda quando outra entra ou sai
     * da lista: DY recorrente 30%, constância 20%, crescimento do dividendo 15%, payout 15%, ROE 10% e
     * endividamento 10%, menos o desconto dos alertas. Devolve da maior para a menor nota.
     */
    fun pontuar(lista: List<AvaliadaRadar>): List<RadarPontuada> = lista.map { a ->
        RadarPontuada(
            a,
            NotasRadar(
                dy = notaDy(a.dyRecorrente),
                constancia = notaConstancia(a.variacaoDividendo),
                crescimento = notaCrescimento(a.crescimentoDividendo),
                payout = notaPayout(a.payout),
                roe = notaRoe(a.roe),
                divida = notaDivida(a),
                desconto = a.desconto,
            ),
        )
    }.sortedWith(compareByDescending<RadarPontuada> { it.notas.final }.thenByDescending { it.avaliada.dyRecorrente })

    /**
     * Soma de cada janela de 12 meses até [hoje]. [desvio] move as fronteiras entre os anos, em dias;
     * o fim da janela mais recente é sempre hoje.
     */
    private fun somas(lista: List<Provento>, hoje: LocalDate, desvio: Int, valor: (Provento) -> Double): List<Double> {
        fun fronteira(k: Int) = if (k == 0) hoje else hoje.minusYears(k.toLong()).plusDays(desvio.toLong())
        return (0 until ANOS_HISTORICO).map { k ->
            val ini = fronteira(k + 1)
            val fim = fronteira(k)
            lista.filter { it.dataCom.isAfter(ini) && !it.dataCom.isAfter(fim) }.sumOf(valor)
        }
    }

    /**
     * Quem paga sempre na mesma época, com a data-com variando alguns dias, pode ter dois pagamentos
     * numa janela e nenhum na outra, conforme o dia da consulta. Procura o menor deslocamento das
     * fronteiras que deixa os anos mais parecidos e só o usa quando a diferença é clara.
     */
    private fun melhorDesvio(lista: List<Provento>, hoje: LocalDate): Int {
        fun variacao(d: Int) = variacaoDividendo(somas(lista, hoje, d) { it.valorPorAcao })
        val semDesvio = variacao(0)
        if (!semDesvio.isFinite()) return 0
        val melhor = (-DESVIO_MAXIMO_DIAS..DESVIO_MAXIMO_DIAS).minWithOrNull(compareBy<Int> { Math.round(variacao(it) * 1e6) }.thenBy { Math.abs(it) }) ?: 0
        return if (semDesvio - variacao(melhor) >= GANHO_MINIMO_DESVIO) melhor else 0
    }

    /** O menor entre a mediana de 5 anos e a média dos 2 mais recentes: não carrega um passado melhor que o presente. */
    private fun recorrente(porAno: List<Double>): Double =
        minOf(Indicadores.mediana(porAno.take(5)) ?: 0.0, porAno.take(2).average())

    /** [proventos] já ajustados pelos desdobramentos ([com.bergforce.investforce.mercado.EventosAcionarios.ajustar]). */
    fun historico(proventos: List<Provento>, hoje: LocalDate): HistoricoProventos {
        val passados = proventos.filter { !it.dataCom.isAfter(hoje) }
        // 1ª passada: mediana anual com tudo, para achar os extraordinários
        val brutas = somas(passados, hoje, melhorDesvio(passados, hoje)) { it.valorPorAcao }
        val medianaBruta = Indicadores.mediana(brutas.take(5)) ?: 0.0
        val inicio5 = hoje.minusYears(5).minusDays(DESVIO_MAXIMO_DIAS.toLong())
        val extra = if (brutas.take(5).count { it > 0 } >= 3 && medianaBruta > 0) {
            passados.filter { it.dataCom.isAfter(inicio5) && it.valorPorAcao > FATOR_EXTRAORDINARIO * medianaBruta }
        } else emptyList()
        val recorrentes = passados - extra.toSet()
        val desvio = melhorDesvio(recorrentes, hoje)
        val porAno = somas(recorrentes, hoje, desvio) { it.valorPorAcao }
        val liquidoPorAno = somas(recorrentes, hoje, desvio) { it.valorLiquido }
        val jcpPorAno = somas(recorrentes.filter { it.ehJcp }, hoje, desvio) { it.valorPorAcao }
        val total5 = porAno.take(5).sum()
        // Contra a mediana dos 3 anos anteriores: um ano generoso isolado não vira "corte" no ano
        // seguinte, e uma queda lenta, ano após ano, aparece.
        val maiorCorte = (0 until ANOS_CORTE).maxOf { k ->
            val base = Indicadores.mediana(porAno.subList(k + 1, k + 4)) ?: 0.0
            if (base > 0) (1 - porAno[k] / base).coerceAtLeast(0.0) else 0.0
        }
        return HistoricoProventos(
            porAno = porAno,
            medianaCincoAnos = Indicadores.mediana(porAno.take(5)) ?: 0.0,
            anosComProventos = porAno.count { it > 0 },
            maiorCorte = maiorCorte,
            extraordinarios = extra.size,
            recorrenteBruto = recorrente(porAno),
            recorrenteLiquido = recorrente(liquidoPorAno),
            atualLiquido = minOf(Indicadores.mediana(liquidoPorAno.take(3)) ?: 0.0, liquidoPorAno.take(2).average()),
            percentualJcp = if (total5 > 0) jcpPorAno.take(5).sum() / total5 * 100 else 0.0,
        )
    }

    /**
     * Filtros do histórico: proventos em 8 de 10 anos, ou nos 5 últimos seguidos (histórico curto), e
     * nenhum corte acima de 30%, contra a mediana dos 3 anos anteriores, nos 2 últimos anos.
     */
    fun filtroHistorico(h: HistoricoProventos): String? = when {
        h.anosComProventos < ANOS_MINIMOS_COM_PROVENTOS &&
            !h.porAno.take(ANOS_SEGUIDOS_HISTORICO_CURTO).all { it > 0 } -> "pagou proventos em só ${h.anosComProventos} dos últimos 10 anos"
        h.maiorCorte > CORTE_MAXIMO + 1e-9 -> "cortou ${Math.round(h.maiorCorte * 100)}% em relação aos anos anteriores"
        h.recorrenteBruto <= 0 -> "sem proventos recorrentes"
        else -> null
    }

    /** Graham: √(22,5 × LPA × VPA), só com LPA e VPA positivos e P/VP ≤ 3. */
    fun precoGraham(lpa: Double?, vpa: Double?, pvp: Double?): Double? {
        if (lpa == null || vpa == null || lpa <= 0 || vpa <= 0) return null
        if (pvp == null || pvp > PVP_MAXIMO_GRAHAM) return null
        return sqrt(22.5 * lpa * vpa)
    }

    fun precoBazin(dividendoRecorrente: Double): Double = dividendoRecorrente / TAXA_BAZIN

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
            roe = d.roe ?: l.roeEfetivo ?: 0.0,
            liquidez = l.liquidez ?: 0.0,
            dividaEbitda = if (e.razao == null && !e.caixaLiquido) null else e.razao,
            caixaLiquido = e.caixaLiquido,
            variacao12m = d.variacao12m,
            historico = h,
            dyRecorrente = h.recorrenteLiquido / cotacao * 100,
            precoBazin = precoBazin(h.recorrenteLiquido),
            precoGraham = precoGraham(d.lpa, d.vpa, d.pvp ?: l.pvp),
            proximaDataCom = futuro?.dataCom?.takeIf { it.isAfter(hoje) },
            proximoValor = futuro?.valorLiquido,
            proximoPagamento = futuro?.dataPagamento,
            subsetor = d.subsetor,
            payout = payout(h.recorrenteBruto, d.lpa),
            crescimentoDividendo = crescimentoDividendo(h.porAno),
            variacaoDividendo = variacaoDividendo(h.porAno),
            lucroCaindo = (d.lucro3m ?: 0.0) * 4 < (d.lucro12m ?: 0.0),
            perene = Setores.ehPerene(d.setor, d.subsetor),
            servicoPublico = Setores.ehServicoPublico(d.setor, d.subsetor),
            crescimentoReceita = l.crescimentoReceita5a,
            dyAtual = h.atualLiquido / cotacao * 100,
        )
    }

    /**
     * Categoria com o piso de DY escolhido. null = fica fora do radar.
     * - DY ≥ piso: "Dividendos" (ou "Dividendos + Recuperação" se caiu 20% ou mais em 12 meses);
     * - DY recorrente abaixo do piso, mas o DY pelo nível atual do dividendo chega lá: "Dividendo em alta";
     * - DY abaixo do piso, mas caiu 20% ou mais com os fundamentos ok: "Recuperação".
     */
    fun categoria(a: AvaliadaRadar, pisoDy: Double): Categoria? = categoria(a.dyRecorrente, a.dyAtual, a.variacao12m, pisoDy)

    fun categoria(dyRecorrente: Double, dyAtual: Double, variacao12m: Double?, pisoDy: Double): Categoria? {
        val caiu = (variacao12m ?: 0.0) <= QUEDA_RECUPERACAO
        val dyOk = dyRecorrente >= pisoDy
        return when {
            dyOk && caiu -> Categoria.DIVIDENDOS_RECUPERACAO
            dyOk -> Categoria.DIVIDENDOS
            dyAtual >= pisoDy -> Categoria.EM_ALTA
            caiu -> Categoria.RECUPERACAO
            else -> null
        }
    }
}
