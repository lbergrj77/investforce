package com.bergforce.investforce.simulador

import com.bergforce.investforce.util.Formatos

/*
 * Estado do formulário do Simulador, como o usuário digitou (textos), e a validação
 * que transforma esses textos em ParametrosSimulacao. Reproduz o readParams() do site.
 * Kotlin puro, para ter testes JVM.
 */

/** Campos de uma etapa, como digitados. Dinheiro é guardado em centavos (null = vazio). */
data class EtapaFormulario(
    val inicialCentavos: Long? = 1_000_000L,
    val mensalCentavos: Long? = 100_000L,
    val anualCentavos: Long? = null,
    val mesAnual: Int = 12,
    val taxa: String = "10",
    val inflacao: String = "",
    val anos: String = "20",
)

/** Um aporte avulso como digitado. */
data class AvulsoFormulario(val mes: AnoMes, val valorCentavos: Long?)

/** Tudo o que o usuário preenche no Simulador. */
data class SimuladorFormulario(
    val etapas: List<EtapaFormulario> = listOf(EtapaFormulario()),
    val avulsos: List<AvulsoFormulario> = emptyList(),
    val idade: String = "",
    val inicio: AnoMes,
    val momento: MomentoAporte = MomentoAporte.FIM,
    val descontarInflacao: Boolean = false,
    val reajustar: Boolean = false,
    /** 4 metas de saldo, em centavos. */
    val metasSaldo: List<Long?> = List(4) { null },
    /** 4 metas de rendimento mensal, em centavos. */
    val metasRenda: List<Long?> = List(4) { null },
) {
    /** Alguma etapa tem inflação diferente de zero (habilita "valores de hoje" e "reajuste"). */
    val temInflacao: Boolean
        get() = etapas.any { e -> Formatos.lerNumero(e.inflacao).let { it != null && !it.isNaN() && it != 0.0 } }

    companion object {
        const val MAX_ETAPAS = 8
        const val MAX_ANOS = 80
    }
}

/** Resultado da validação: parâmetros prontos (se não houver erro) e as mensagens de erro. */
data class Validacao(val parametros: ParametrosSimulacao?, val erros: List<String>)

object ValidadorSimulador {

    private fun centavosParaReais(c: Long?): Double? = c?.let { it / 100.0 }

    /**
     * Mesmas regras do site:
     * - dinheiro ≥ 0 e opcional (vazio = 0);
     * - rentabilidade obrigatória, de −90 a 500;
     * - inflação opcional, de −50 a 500;
     * - duração obrigatória, de 1 a 80 (arredondada);
     * - soma das durações até 80 anos;
     * - idade opcional, de 0 a 120 (parte inteira);
     * - metas opcionais, maiores que zero.
     */
    fun validar(f: SimuladorFormulario): Validacao {
        val erros = mutableListOf<String>()

        fun numero(texto: String, nome: String, min: Double, max: Double, obrigatorio: Boolean): Double? {
            val v = Formatos.lerNumero(texto)
            if (v == null) {
                if (obrigatorio) erros += "Informe $nome."
                return null
            }
            if (v.isNaN() || v < min || v > max) {
                erros += "${nome.replaceFirstChar { it.uppercase() }} inválido(a)."
                return null
            }
            return v
        }

        val varias = f.etapas.size > 1
        val etapas = f.etapas.mapIndexed { k, e ->
            val sufixo = if (varias) " na etapa ${k + 1}" else ""
            Etapa(
                inicial = centavosParaReais(e.inicialCentavos) ?: 0.0,
                mensal = centavosParaReais(e.mensalCentavos) ?: 0.0,
                anual = centavosParaReais(e.anualCentavos) ?: 0.0,
                mesAnual = e.mesAnual.coerceIn(1, 12),
                taxa = numero(e.taxa, "a rentabilidade anual$sufixo", -90.0, 500.0, true) ?: 0.0,
                inflacao = numero(e.inflacao, "a inflação anual$sufixo", -50.0, 500.0, false),
                anos = Math.round(numero(e.anos, "a duração$sufixo", 1.0, 80.0, true) ?: 1.0).toInt(),
            )
        }
        if (etapas.sumOf { it.anos } > SimuladorFormulario.MAX_ANOS) {
            erros += "O período total das etapas passa de 80 anos."
        }
        val idade = numero(f.idade, "a idade atual", 0.0, 120.0, false)?.let { Math.floor(it).toInt() }
        val avulsos = f.avulsos.mapNotNull { a ->
            val v = centavosParaReais(a.valorCentavos)
            if (v != null && v > 0) AporteAvulso(a.mes, v) else null
        }

        if (erros.isNotEmpty()) return Validacao(null, erros)
        val p = ParametrosSimulacao(
            etapas = etapas,
            avulsos = avulsos,
            idade = idade,
            inicio = f.inicio,
            momento = f.momento,
            descontarInflacao = f.descontarInflacao,
            reajustar = f.reajustar,
        )
        return Validacao(p, emptyList())
    }

    /** Metas do modo pedido, em reais (null = vazia). */
    fun metas(f: SimuladorFormulario, modo: ModoGrafico): List<Double?> =
        (if (modo == ModoGrafico.SALDO) f.metasSaldo else f.metasRenda).map { c -> c?.takeIf { it > 0 }?.let { it / 100.0 } }

    /** Aviso para aporte avulso fora do período simulado, como no site; null se estiver dentro. */
    fun avisoAvulsoForaDoPeriodo(p: ParametrosSimulacao, mes: AnoMes): String? {
        val fim = p.inicio.mais(p.anosTotais * 12)
        val dentro = indice(mes) in indice(p.inicio)..indice(fim)
        return if (dentro) null
        else "Fora do período simulado (${p.inicio.rotulo()} a ${fim.rotulo()}): não será considerado."
    }

    private fun indice(a: AnoMes) = a.ano * 12 + (a.mes - 1)
}
