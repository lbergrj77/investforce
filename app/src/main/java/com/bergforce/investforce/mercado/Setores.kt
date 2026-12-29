package com.bergforce.investforce.mercado

/**
 * Exclusões por setor, a partir do "Setor" e do "Subsetor" do Fundamentus.
 * Os nomes são comparados sem acentos e em minúsculas (ver [LeitorFundamentus.chave]).
 */
object Setores {

    private fun norm(s: String) = LeitorFundamentus.chave(s)

    /** Bancos, seguradoras, previdência e financeiras. */
    fun ehFinanceiro(setor: String, subsetor: String): Boolean {
        val t = norm(setor) + "|" + norm(subsetor)
        return FINANCEIRO.any { t.contains(it) }
    }

    /**
     * Varejo (comércio ao consumidor, inclusive farmácias e atacarejo). Distribuidoras de
     * combustível e de máquinas e equipamentos não contam como varejo.
     */
    fun ehVarejo(setor: String, subsetor: String): Boolean {
        val s = norm(setor)
        val sub = norm(subsetor)
        if (sub.contains("varejo") || s.contains("varejo")) return true
        if (s == "comercio" || s.startsWith("comercio")) {
            // "Comércio e Distribuição" inclui distribuidoras que não são varejo
            return NAO_VAREJO.none { sub.contains(it) }
        }
        return false
    }

    /**
     * Construção civil e incorporadoras. Materiais de construção e fabricantes
     * (ex.: ALPA, VULC, LEVE) não são excluídos.
     */
    fun ehConstrucaoCivil(setor: String, subsetor: String): Boolean {
        val s = norm(setor)
        val sub = norm(subsetor)
        if (sub.contains("materiaisdeconstrucao") || sub.contains("materialdeconstrucao")) return false
        return s.contains("construcaocivil") || sub.contains("incorpora") || sub.contains("edificac") ||
            sub == "construcaocivil"
    }

    /** Ações baratas: fora bancos/seguradoras/financeiras, varejo e construção civil. */
    fun excluidaAcoesBaratas(setor: String, subsetor: String): String? = when {
        ehFinanceiro(setor, subsetor) -> "setor financeiro"
        ehVarejo(setor, subsetor) -> "varejo"
        ehConstrucaoCivil(setor, subsetor) -> "construção civil"
        else -> null
    }

    /** Radar de dividendos: fora varejo e construção civil (bancos e seguradoras ficam). */
    fun excluidaRadar(setor: String, subsetor: String): String? = when {
        ehVarejo(setor, subsetor) -> "varejo"
        ehConstrucaoCivil(setor, subsetor) -> "construção civil"
        else -> null
    }

    /**
     * Setores perenes (lucro mais previsível): energia elétrica, saneamento, bancos,
     * seguros e telecomunicações. Só uma etiqueta e um filtro opcional no Radar.
     */
    fun ehPerene(setor: String, subsetor: String): Boolean {
        val t = norm(setor) + "|" + norm(subsetor)
        return PERENE.any { t.contains(it) }
    }

    /**
     * Energia elétrica, saneamento e telecomunicações: receita previsível e muito investimento
     * financiado, então convivem com mais dívida e menos liquidez corrente.
     */
    fun ehServicoPublico(setor: String, subsetor: String): Boolean {
        val t = norm(setor) + "|" + norm(subsetor)
        return SERVICO_PUBLICO.any { t.contains(it) }
    }

    private val SERVICO_PUBLICO = listOf("energiaeletrica", "aguaesaneamento", "saneamento", "telecomunicacoes", "telefonia")

    private val PERENE = listOf(
        "energiaeletrica",
        "agua",
        "saneamento",
        "intermediariosfinanceiros",
        "bancos",
        "seguros",
        "seguradoras",
        "previdencia",
        "telecomunicacoes",
        "telefonia",
    )

    private val FINANCEIRO = listOf(
        "intermediariosfinanceiros",
        "bancos",
        "seguros",
        "seguradoras",
        "previdencia",
        "servicosfinanceiros",
        "financeiras",
        "sociedadedecredito",
        "securitizadoras",
        "corretorasdeseguros",
    )

    private val NAO_VAREJO = listOf(
        "combustiveis",
        "petroleo",
        "maquinas",
        "equipamentos",
    )
}
