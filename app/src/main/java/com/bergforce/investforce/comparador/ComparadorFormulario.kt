package com.bergforce.investforce.comparador

import com.bergforce.investforce.util.Formatos

/** Indicadores como digitados (% a.a.). */
data class IndicadoresTexto(
    val selic: String = "13,75",
    val cdi: String = "13,65",
    val ipca: String = "4,96",
    val tr: String = "2,05",
)

/** Tudo o que o usuário preenche no Comparador. */
data class ComparadorFormulario(
    val inicialCentavos: Long? = 1_000_000L,
    val mensalCentavos: Long? = 100_000L,
    /** Prazo padrão do app: 2 anos (no site são 5; pedido do dono do app). */
    val prazo: String = "2",
    val emAnos: Boolean = true,
    val indicadores: IndicadoresTexto = IndicadoresTexto(),
    val investimentos: List<InvestimentoFormulario> = EXEMPLO,
    /** Campo "% do CDI" da taxa equivalente isento × tributado. */
    val taxaEquivalente: String = "90",
) {
    companion object {
        /**
         * Exemplo inicial do app (pedido do dono, diferente do site): três CDBs e as
         * LCAs equivalentes com taxas 20% menores (80% do CDI, prefixado 12%, IPCA + 5,6%).
         */
        val EXEMPLO = listOf(
            InvestimentoFormulario("CDB 100% do CDI", TipoInvestimento.CDB, Indexador.CDI, "100", cor = 0),
            InvestimentoFormulario("CDB Prefixado 15%", TipoInvestimento.CDB, Indexador.PRE, "15,00", cor = 1),
            InvestimentoFormulario("CDB IPCA+ 7%", TipoInvestimento.CDB, Indexador.IPCA, "7,00", cor = 2),
            InvestimentoFormulario("LCA 80% do CDI", TipoInvestimento.LCI, Indexador.CDI, "80", cor = 3),
            InvestimentoFormulario("LCA Prefixado 12%", TipoInvestimento.LCI, Indexador.PRE, "12,00", cor = 4),
            InvestimentoFormulario("LCA IPCA+ 5,6%", TipoInvestimento.LCI, Indexador.IPCA, "5,60", cor = 5),
        )

        /** Investimento novo ao tocar em "Adicionar": CDB 110% do CDI, na primeira cor livre. */
        fun novoInvestimento(atuais: List<InvestimentoFormulario>) =
            InvestimentoFormulario("CDB", TipoInvestimento.CDB, Indexador.CDI, "110", cor = ComparadorCalculo.primeiraCorLivre(atuais))
    }
}

data class ValidacaoComparador(val parametros: ParametrosComparacao?, val erros: List<String>)

/** Mesmas regras do lerParams() do site. */
object ValidadorComparador {

    fun validar(f: ComparadorFormulario): ValidacaoComparador {
        val erros = mutableListOf<String>()
        fun ler(texto: String, nome: String, min: Double, max: Double, obrigatorio: Boolean): Double {
            val v = Formatos.lerNumero(texto)
            if (v == null) {
                if (obrigatorio) erros += "Informe $nome."
                return 0.0
            }
            if (v.isNaN() || v < min || v > max) {
                erros += "Valor inválido para $nome."
                return 0.0
            }
            return v
        }
        val inicial = (f.inicialCentavos ?: 0L) / 100.0
        val mensal = (f.mensalCentavos ?: 0L) / 100.0
        val ind = f.indicadores
        val selic = ler(ind.selic, "a Selic", 0.0, 100.0, true) / 100
        val cdi = ler(ind.cdi, "o CDI", 0.0, 100.0, true) / 100
        val ipca = ler(ind.ipca, "o IPCA", -20.0, 100.0, false) / 100
        val tr = ler(ind.tr, "a TR", 0.0, 20.0, false) / 100
        val prazo = ler(f.prazo, "o prazo", 1.0, if (f.emAnos) 50.0 else 600.0, true)
        val meses = Math.max(1, Math.round(if (f.emAnos) prazo * 12 else prazo).toInt())
        if (erros.isEmpty() && inicial == 0.0 && mensal == 0.0) erros += "Informe o valor inicial ou o aporte mensal."
        f.investimentos.forEach { inv ->
            if (inv.indexador == Indexador.POUPANCA) return@forEach
            val nome = inv.nome.ifBlank { "investimento" }
            val t = Formatos.lerNumero(inv.taxa)
            val c = Formatos.lerNumero(inv.custo)
            if (t == null || t.isNaN() || t < -50 || t > 1000) erros += "Confira a taxa de \"$nome\"."
            if (c != null && (c.isNaN() || c < 0 || c > 20)) erros += "Confira os custos de \"$nome\"."
        }
        if (erros.isNotEmpty()) return ValidacaoComparador(null, erros)
        return ValidacaoComparador(ParametrosComparacao(inicial, mensal, meses, selic, cdi, ipca, tr), emptyList())
    }
}
