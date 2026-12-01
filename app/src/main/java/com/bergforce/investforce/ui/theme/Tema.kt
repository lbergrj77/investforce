package com.bergforce.investforce.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/** O app é só tema escuro, com as cores do site. */
private val EsquemaEscuro = darkColorScheme(
    primary = Cores.Laranja,
    onPrimary = Cores.Fundo,
    primaryContainer = Cores.Superficie2,
    onPrimaryContainer = Cores.Texto,
    secondary = Cores.Pessego,
    onSecondary = Cores.Fundo,
    tertiary = Cores.LaranjaForce,
    onTertiary = Cores.Fundo,
    background = Cores.Fundo,
    onBackground = Cores.Texto,
    surface = Cores.Fundo,
    onSurface = Cores.Texto,
    surfaceVariant = Cores.Superficie,
    onSurfaceVariant = Cores.TextoApagado,
    surfaceContainerLowest = Cores.Fundo,
    surfaceContainerLow = Cores.Superficie,
    surfaceContainer = Cores.Superficie,
    surfaceContainerHigh = Cores.Superficie2,
    surfaceContainerHighest = Cores.Superficie2,
    outline = Cores.Borda,
    outlineVariant = Cores.Linha,
)

@Composable
fun TemaInvestForce(conteudo: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EsquemaEscuro,
        typography = Tipografia,
        content = conteudo,
    )
}
