package com.bergforce.investforce.ui.theme

import androidx.compose.ui.graphics.Color

/** Paleta do site bergforce.com (ver "Identidade visual" no CLAUDE.md). */
object Cores {
    val Fundo = Color(0xFF0B0B0B)
    val Superficie = Color(0xFF141414)
    val Superficie2 = Color(0xFF1A1A1A)
    val Linha = Color(0xFF232323)
    val Borda = Color(0xFF303030)

    val Laranja = Color(0xFFEE7430)
    val LaranjaForce = Color(0xFFD9824B)
    val Pessego = Color(0xFFEBC3A3)

    val Texto = Color(0xFFEDEDED)
    val TextoApagado = Color(0xFF8C8C8C)
    val TextoMaisApagado = Color(0xFF5E5E5E)

    /** Séries do gráfico do Simulador. */
    val SerieSaldo = Color(0xFFE0682A)
    val SerieInvestido = Color(0xFF3B88D6)

    /** Séries do Comparador, na ordem dos investimentos. */
    val SeriesComparador = listOf(
        Color(0xFFE0682A),
        Color(0xFF3B88D6),
        Color(0xFF199E70),
        Color(0xFFC98500),
        Color(0xFFD55181),
        Color(0xFF9085E9),
    )
}
