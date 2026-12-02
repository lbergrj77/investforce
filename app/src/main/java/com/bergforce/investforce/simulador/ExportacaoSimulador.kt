package com.bergforce.investforce.simulador

import com.bergforce.investforce.util.EscritorXlsx
import com.bergforce.investforce.util.EscritorXlsx.Celula
import com.bergforce.investforce.util.Formatos

/*
 * Conteúdo das exportações (CSV, Excel e PDF), igual às funções exportRows(),
 * paramLines() e exportCSV() do HTML de referência. Kotlin puro, com testes.
 * A exportação é sempre mês a mês, mesmo com a tabela na visão anual.
 */

/** Tabela mês a mês: as [colunasTexto] primeiras colunas são texto; as demais, dinheiro. */
data class PlanilhaExportacao(
    val cabecalho: List<String>,
    /** Cada célula é String (texto), Int (mês, idade, etapa) ou Double (dinheiro). */
    val linhas: List<List<Any>>,
    val colunasTexto: Int,
)

object ExportacaoSimulador {

    /** Nome do arquivo: simulacao-investimentos-2026-12-01.csv */
    fun nomeArquivo(dataIso: String, extensao: String) = "simulacao-investimentos-$dataIso.$extensao"

    fun planilha(r: ResultadoSimulacao): PlanilhaExportacao {
        val p = r.parametros
        val temInf = p.temInflacao
        val temIdade = p.idade != null
        val temEtapas = p.etapas.size > 1
        val cab = buildList {
            add("Mês"); add("Data")
            if (temIdade) add("Idade")
            if (temEtapas) add("Etapa")
            add("Aporte")
            if (temInf) add("Aporte em valores de hoje")
            add("Juros do mês"); add("Total investido"); add("Juros acumulados"); add("Saldo nominal")
            if (temInf) add("Saldo em valores de hoje")
        }
        val linhas = r.linhas.map { l ->
            buildList<Any> {
                add(l.m); add(l.data.rotulo())
                if (temIdade) add(SimuladorCalculo.idadeNoMes(p, l.m)!!)
                if (temEtapas) add(l.etapa)
                add(l.aporte)
                if (temInf) add(l.aporte / l.deflator)
                add(l.juros); add(l.investido); add(l.saldo - l.investido); add(l.saldo)
                if (temInf) add(l.saldo / l.deflator)
            }
        }
        return PlanilhaExportacao(cab, linhas, 2 + (if (temIdade) 1 else 0) + (if (temEtapas) 1 else 0))
    }

    /** "Valores nominais" ou "Valores de hoje (...)". */
    fun textoBase(p: ParametrosSimulacao): String = when {
        !p.real -> "Valores nominais"
        p.inflacaoUnica != null -> "Valores de hoje (descontada a inflação de ${Formatos.numero(p.inflacaoUnica!!)}% a.a.)"
        else -> "Valores de hoje (descontada a inflação de cada etapa)"
    }

    /** Linhas "Parâmetro | Valor", como o paramLines() do site. */
    fun parametros(r: ResultadoSimulacao, metas: List<MetaAtingida>, modo: ModoGrafico): List<Pair<String, String>> {
        val p = r.parametros
        val fmt = Formatos::moeda
        val saida = mutableListOf<Pair<String, String>>()
        var ano = 0
        p.etapas.forEachIndexed { k, e ->
            val im = SimuladorCalculo.taxaMensal(e.taxa)
            val nome = if (p.etapas.size > 1) "Etapa ${k + 1}" else "Etapa única"
            val idades = p.idade?.let { ", dos ${it + ano} aos ${it + ano + e.anos} anos de idade" } ?: ""
            val anual = if (e.anual > 0) " · aporte anual ${fmt(e.anual)} em ${MESES[e.mesAnual - 1]}" else ""
            val inflacao = e.inflacao?.let { Formatos.numero(it) + "% a.a." } ?: "não informada"
            saida += nome to "${e.anos} anos$idades · ${if (k == 0) "aporte inicial" else "aporte extra"} ${fmt(e.inicial)} · " +
                "aporte mensal ${fmt(e.mensal)}$anual · ${Formatos.numero(e.taxa)}% a.a. (${Formatos.numero(im * 100)}% a.m.) · inflação $inflacao"
            ano += e.anos
        }
        if (p.reajusteAtivo) {
            saida += "Reajuste dos aportes" to "mensal e anual começam no valor de cada etapa e são corrigidos pela inflação da etapa a cada 12 meses"
        }
        p.avulsos.forEachIndexed { k, a -> saida += "Aporte avulso ${k + 1}" to "${fmt(a.valor)} em ${a.mes.rotulo()}" }
        saida += "Idade atual" to (p.idade?.let { "$it anos (no fim: ${it + p.anosTotais} anos)" } ?: "não informada")
        saida += "Período total" to "${p.anosTotais} anos, de ${r.linhas.first().data.rotulo()} a ${r.ultima.data.rotulo()}"
        saida += "Aporte feito no" to (if (p.momento == MomentoAporte.INICIO) "início do mês" else "fim do mês")
        saida += "Valores exibidos" to textoBase(p)
        metas.forEach { h ->
            val tipo = if (modo == ModoGrafico.RENDA) " de rendimento mensal" else " de saldo"
            val l = h.linha
            val idade = l?.let { SimuladorCalculo.idadeNoMes(p, it.m) }
            saida += "Meta ${h.indice + 1}$tipo (${fmt(h.valor)})" to
                (if (l != null) "atingida em ${l.data.rotulo()}, ${SimuladorCalculo.duracao(l.m)}" + (idade?.let { " · aos $it anos" } ?: "")
                else "não atingida no período")
        }
        return saida
    }

    /**
     * CSV no padrão brasileiro: separador ";", vírgula decimal sem separador de milhar,
     * textos entre aspas, BOM UTF-8 e quebra de linha \r\n.
     */
    fun csv(r: ResultadoSimulacao): ByteArray {
        val pl = planilha(r)
        fun celula(v: Any): String = when (v) {
            is Double -> Formatos.numero2(v).replace(".", "")
            is Int -> "\"$v\""
            else -> "\"" + v.toString().replace("\"", "\"\"") + "\""
        }
        val linhas = listOf(pl.cabecalho.joinToString(";") { celula(it) }) +
            pl.linhas.map { linha ->
                linha.mapIndexed { k, v -> if (k < pl.colunasTexto && v is Int) v.toString() else celula(v) }.joinToString(";")
            }
        return ("﻿" + linhas.joinToString("\r\n")).toByteArray(Charsets.UTF_8)
    }

    /**
     * Excel com 2 abas, como o exportXLSX() do site: "Parâmetros" (título, linha em branco,
     * "Parâmetro | Valor" e as linhas) e "Mês a mês" (moeda nas colunas de dinheiro,
     * 1ª linha congelada).
     */
    fun xlsx(r: ResultadoSimulacao, metas: List<MetaAtingida>, modo: ModoGrafico): ByteArray {
        val params = buildList<List<Celula?>> {
            add(listOf(Celula.Texto("Simulador de Investimentos · InvestForce", negrito = true)))
            add(emptyList())
            add(listOf(Celula.Texto("Parâmetro", negrito = true), Celula.Texto("Valor", negrito = true)))
            parametros(r, metas, modo).forEach { (k, v) -> add(listOf(Celula.Texto(k), Celula.Texto(v))) }
        }
        val pl = planilha(r)
        val mensal = buildList<List<Celula?>> {
            add(pl.cabecalho.map { Celula.Texto(it, negrito = true) })
            pl.linhas.forEach { linha ->
                add(linha.mapIndexed { k, v ->
                    when (v) {
                        is Double -> Celula.Numero(v, moeda = k >= pl.colunasTexto)
                        is Int -> Celula.Numero(v.toDouble())
                        else -> Celula.Texto(v.toString())
                    }
                })
            }
        }
        return EscritorXlsx.gerar(
            listOf(
                EscritorXlsx.Aba("Parâmetros", params, larguras = listOf(30, 70)),
                EscritorXlsx.Aba(
                    "Mês a mês", mensal,
                    larguras = pl.cabecalho.indices.map { if (it < pl.colunasTexto) 10 else 20 },
                    congelarPrimeiraLinha = true,
                ),
            ),
        )
    }
}
