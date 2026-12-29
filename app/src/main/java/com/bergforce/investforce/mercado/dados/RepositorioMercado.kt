package com.bergforce.investforce.mercado.dados

import android.content.Context
import androidx.room.withTransaction
import com.bergforce.investforce.mercado.AtualizadorMercado
import com.bergforce.investforce.mercado.CalendarioB3
import com.bergforce.investforce.mercado.ClienteFundamentus
import com.bergforce.investforce.mercado.FonteMercado
import com.bergforce.investforce.mercado.Fundamentos
import com.bergforce.investforce.mercado.ResultadoAtualizacao
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

/** Junta a atualização (Kotlin puro) com o banco do aparelho. */
class RepositorioMercado(
    context: Context,
    private val fonte: FonteMercado = ClienteFundamentus(),
) {
    private val banco = BancoMercado.obter(context)
    private val dao = banco.dao()

    /** A última atualização com sucesso já cobre o fechamento mais recente da B3? */
    suspend fun estaEmDia(agora: LocalDateTime): Boolean {
        val ultima = dao.ultimaComSucessoAgora() ?: return false
        val quando = LocalDateTime.ofInstant(Instant.ofEpochMilli(ultima.quando), CalendarioB3.FUSO)
        return !quando.isBefore(CalendarioB3.ultimoFechamento(agora))
    }

    /** Busca, calcula e grava. Devolve o resultado para o resumo da notificação. */
    suspend fun atualizar(progresso: suspend (String) -> Unit): ResultadoAtualizacao {
        val hoje = LocalDate.now(CalendarioB3.FUSO)
        val anterior = dao.ultimaComSucessoAgora()
        val carteiraAnterior = anterior?.let { a -> dao.acoesAgora(a.id).filter { !it.reserva }.map { it.ticker } }
        val ebits = dao.ebits().associate { (it.ticker to it.dataBalanco) to it.ebit }
        val historico = dao.fundamentos().associateBy { it.ticker to it.dataBalanco }

        val r = AtualizadorMercado(fonte, progresso).executar(
            hoje,
            carteiraAnterior,
            ebitAnoAnterior = { t, d -> ebits[t to d.toString()] },
            fundamentosAnoAnterior = { t, d ->
                historico[t to d.toString()]?.let {
                    Fundamentos(it.ticker, d, it.lucro12m, it.ebitAtivo, it.dividaPatrimonio, it.liquidezCorrente, it.numeroAcoes, it.margemBruta, it.giroAtivos)
                }
            },
        )

        progresso("Gravando no aparelho…")
        banco.withTransaction {
            val id = dao.inserirAtualizacao(
                AtualizacaoEntity(
                    quando = System.currentTimeMillis(),
                    sucesso = true,
                    mensagem = resumo(r),
                    entraram = r.entraram.joinToString(","),
                    sairam = r.sairam.joinToString(","),
                    alertas = r.alertas,
                    totalRadar = r.radar.size,
                )
            )
            dao.inserirAcoes(r.acoes.map { a ->
                val c = a.pontuada.candidata
                val n = a.pontuada.notas
                AcaoBarataEntity(
                    atualizacaoId = id,
                    ticker = c.ticker,
                    empresa = c.empresa,
                    setor = c.setor,
                    subsetor = c.subsetor,
                    posicao = a.pontuada.posicao,
                    reserva = a.pontuada.reserva,
                    nova = a.nova,
                    nota = n.final,
                    notaEvEbit = n.evEbit,
                    notaRoic = n.roic,
                    notaQualidade = n.qualidade,
                    notaEstabilidade = n.estabilidade,
                    notaLiquidez = n.liquidez,
                    cotacao = c.cotacao,
                    evEbit = c.evEbit,
                    roic = c.roic,
                    dividaEbitda = c.dividaEbitda,
                    caixaLiquido = c.caixaLiquido,
                    liquidez = c.liquidez,
                    ebit3m = c.ebit3m,
                    ebit12m = c.ebit12m,
                    variacao12m = c.variacao12m,
                    alerta = a.alerta.tipo.name,
                    motivoAlerta = a.alerta.motivo,
                    observacao = a.pontuada.observacao,
                    fScore = a.fScore?.pontos,
                    fScoreAvaliados = a.fScore?.avaliados,
                    dividendYield = c.dividendYield,
                    lucro3m = c.lucro3m,
                    lucro12m = c.lucro12m,
                    liquidezCorrente = c.liquidezCorrente,
                    ebitAnoAnterior = a.ebitAnoAnterior,
                    dyRecorrente = c.dyRecorrente,
                    notaDy = n.dy,
                )
            })
            dao.inserirRadar(r.radar.map { rp ->
                val a = rp.avaliada
                val n = rp.notas
                RadarEntity(
                    atualizacaoId = id,
                    ticker = a.ticker,
                    empresa = a.empresa,
                    setor = a.setor,
                    cotacao = a.cotacao,
                    roe = a.roe,
                    liquidez = a.liquidez,
                    dividaEbitda = a.dividaEbitda,
                    caixaLiquido = a.caixaLiquido,
                    variacao12m = a.variacao12m,
                    dyRecorrente = a.dyRecorrente,
                    medianaDividendo = a.historico.medianaCincoAnos,
                    anosComProventos = a.historico.anosComProventos,
                    maiorCorte = a.historico.maiorCorte,
                    extraordinarios = a.historico.extraordinarios,
                    proventosPorAno = a.historico.porAno.joinToString(";"),
                    precoBazin = a.precoBazin,
                    precoGraham = a.precoGraham,
                    proximaDataCom = a.proximaDataCom?.toString(),
                    proximoValor = a.proximoValor,
                    proximoPagamento = a.proximoPagamento?.toString(),
                    subsetor = a.subsetor,
                    perene = a.perene,
                    payout = a.payout,
                    crescimentoDividendo = a.crescimentoDividendo,
                    variacaoDividendo = a.variacaoDividendo.takeIf { it.isFinite() } ?: 9.99,
                    alertas = a.alertas.joinToString("\n"),
                    nota = n.final,
                    notaDy = n.dy,
                    notaConstancia = n.constancia,
                    notaCrescimento = n.crescimento,
                    notaPayout = n.payout,
                    notaRoe = n.roe,
                    notaDivida = n.divida,
                    dividendoRecorrente = a.historico.recorrenteLiquido,
                    dividendoRecorrenteBruto = a.historico.recorrenteBruto,
                    percentualJcp = a.historico.percentualJcp,
                    desconto = n.desconto,
                    dyAtual = a.dyAtual,
                )
            })
            dao.inserirRadarFora(r.fora.map { RadarForaEntity(id, it.ticker, it.empresa, it.motivo) })
            dao.inserirEbits(r.ebits.map { EbitTrimestreEntity(it.ticker, it.dataBalanco.toString(), it.ebit) })
            dao.inserirFundamentos(r.fundamentos.map {
                FundamentosEntity(it.ticker, it.dataBalanco.toString(), it.lucro12m, it.ebitAtivo, it.dividaPatrimonio, it.liquidezCorrente, it.numeroAcoes, it.margemBruta, it.giroAtivos)
            })
            dao.apagarFundamentosAntigos(hoje.minusYears(2).toString())
            dao.apagarAntigas(ATUALIZACOES_GUARDADAS)
            dao.apagarAcoesOrfas()
            dao.apagarRadarOrfao()
            dao.apagarRadarForaOrfao()
            dao.apagarEbitsAntigos(hoje.minusYears(2).toString())
        }
        return r
    }

    /** Guarda a falha para a tela mostrar o motivo. */
    suspend fun registrarFalha(mensagem: String) {
        dao.inserirAtualizacao(AtualizacaoEntity(quando = System.currentTimeMillis(), sucesso = false, mensagem = mensagem))
        dao.apagarAntigas(ATUALIZACOES_GUARDADAS)
    }

    companion object {
        /** "2 entraram, 1 saiu, 3 alertas ⚠" */
        fun resumo(r: ResultadoAtualizacao): String = resumo(r.entraram.size, r.sairam.size, r.alertas)

        fun resumo(entraram: Int, sairam: Int, alertas: Int): String =
            "$entraram ${if (entraram == 1) "entrou" else "entraram"}, " +
                "$sairam ${if (sairam == 1) "saiu" else "saíram"}, " +
                "$alertas ${if (alertas == 1) "alerta" else "alertas"} ⚠"
    }
}
