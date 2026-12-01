package com.bergforce.investforce.ui.componentes

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.bergforce.investforce.ui.theme.Cores
import com.bergforce.investforce.ui.theme.Inter

/** Logo em texto: "Invest" claro + "Force" laranja, em negrito. */
@Composable
fun Logo(modifier: Modifier = Modifier, tamanho: TextUnit = 34.sp) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = Cores.Texto)) { append("Invest") }
            withStyle(SpanStyle(color = Cores.LaranjaForce)) { append("Force") }
        },
        fontFamily = Inter,
        fontWeight = FontWeight.Bold,
        fontSize = tamanho,
        letterSpacing = (-0.5).sp,
        modifier = modifier,
    )
}
