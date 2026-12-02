package com.bergforce.investforce.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bergforce.investforce.ui.theme.Cores
import com.bergforce.investforce.ui.theme.EstiloRotulo
import com.bergforce.investforce.ui.theme.Inter
import com.bergforce.investforce.ui.theme.JetBrainsMono
import com.bergforce.investforce.util.Formatos

/** Cores padrão dos campos de texto do app. */
@Composable
private fun coresCampo() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Cores.Laranja,
    unfocusedBorderColor = Cores.Borda,
    disabledBorderColor = Cores.Linha,
    focusedLabelColor = Cores.Laranja,
    unfocusedLabelColor = Cores.TextoApagado,
    cursorColor = Cores.Laranja,
    focusedContainerColor = Cores.Superficie,
    unfocusedContainerColor = Cores.Superficie,
    focusedTextColor = Cores.Texto,
    unfocusedTextColor = Cores.Texto,
    focusedPrefixColor = Cores.TextoApagado,
    unfocusedPrefixColor = Cores.TextoApagado,
    focusedSuffixColor = Cores.TextoApagado,
    unfocusedSuffixColor = Cores.TextoApagado,
    focusedPlaceholderColor = Cores.TextoMaisApagado,
    unfocusedPlaceholderColor = Cores.TextoMaisApagado,
)

/**
 * Campo de dinheiro com máscara de caixa eletrônico: só dígitos, sempre 2 casas,
 * e cada dígito novo entra pela direita (100,00 + 0 → 1.000,00). Vazio = null.
 */
@Composable
fun CampoDinheiro(
    rotulo: String,
    centavos: Long?,
    aoMudar: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    dica: String = "0,00",
) {
    val texto = if (centavos == null || centavos == 0L) "" else Formatos.textoDeCentavos(centavos)
    OutlinedTextField(
        // O cursor fica sempre no fim, porque os dígitos entram pela direita.
        value = TextFieldValue(texto, TextRange(texto.length)),
        onValueChange = { novo ->
            val digitos = novo.text.filter { it in '0'..'9' }
            val c = Formatos.centavosDeDigitos(digitos)
            aoMudar(if (c == 0L) null else c)
        },
        label = { Text(rotulo) },
        placeholder = { Text(dica) },
        prefix = { Text("R$ ") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        colors = coresCampo(),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Campo numérico livre (%, anos, idade). Aceita vírgula ou ponto. */
@Composable
fun CampoNumero(
    rotulo: String,
    texto: String,
    aoMudar: (String) -> Unit,
    modifier: Modifier = Modifier,
    sufixo: String? = null,
    dica: String? = null,
    decimal: Boolean = true,
) {
    OutlinedTextField(
        value = texto,
        onValueChange = { novo -> aoMudar(novo.filter { it.isDigit() || it == ',' || it == '.' || it == '-' }.take(12)) },
        label = { Text(rotulo) },
        placeholder = if (dica != null) { { Text(dica) } } else null,
        suffix = if (sufixo != null) { { Text(sufixo) } } else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        colors = coresCampo(),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Controle segmentado em pílula, como o do site (ANUAL | MENSAL, SALDO | RENDIMENTO...). */
@Composable
fun Segmentado(
    opcoes: List<String>,
    selecionado: Int,
    aoSelecionar: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .background(Cores.Superficie, CircleShape)
            .border(1.dp, Cores.Linha, CircleShape)
            .padding(3.dp),
    ) {
        opcoes.forEachIndexed { i, rotulo ->
            val ativo = i == selecionado
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .background(if (ativo) Cores.Laranja else Cores.Superficie, CircleShape)
                    .clickable { aoSelecionar(i) }
                    .semantics {
                        role = Role.Tab
                        selected = ativo
                    }
                    .padding(horizontal = 10.dp),
            ) {
                Text(
                    rotulo.uppercase(),
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    letterSpacing = 0.6.sp,
                    color = if (ativo) Cores.Fundo else Cores.TextoApagado,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Linha com texto e interruptor. Desabilitada, mostra o motivo em [ajuda]. */
@Composable
fun LinhaInterruptor(
    texto: String,
    marcado: Boolean,
    aoMudar: (Boolean) -> Unit,
    habilitado: Boolean = true,
    ajuda: String? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = habilitado) { aoMudar(!marcado) },
    ) {
        Column(Modifier.weight(1f)) {
            Text(texto, style = MaterialTheme.typography.bodyMedium, color = if (habilitado) Cores.Texto else Cores.TextoMaisApagado)
            if (ajuda != null && !habilitado) {
                Text(ajuda, style = MaterialTheme.typography.bodySmall, color = Cores.TextoMaisApagado)
            }
        }
        Switch(
            checked = marcado && habilitado,
            onCheckedChange = aoMudar,
            enabled = habilitado,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Cores.Fundo,
                checkedTrackColor = Cores.Laranja,
                uncheckedThumbColor = Cores.TextoApagado,
                uncheckedTrackColor = Cores.Superficie2,
                uncheckedBorderColor = Cores.Borda,
            ),
        )
    }
}

/** Botão de escolha com menu (mês do aporte anual, por exemplo). */
@Composable
fun Seletor(
    rotulo: String,
    opcoes: List<String>,
    selecionado: Int,
    aoSelecionar: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var aberto by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .background(Cores.Superficie, RoundedCornerShape(12.dp))
                .border(1.dp, Cores.Borda, RoundedCornerShape(12.dp))
                .clickable { aberto = true }
                .semantics { contentDescription = "$rotulo: ${opcoes[selecionado]}" }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(rotulo, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
            Text(opcoes[selecionado], style = MaterialTheme.typography.bodyLarge, color = Cores.Texto)
        }
        DropdownMenu(
            expanded = aberto,
            onDismissRequest = { aberto = false },
        ) {
            opcoes.forEachIndexed { i, texto ->
                DropdownMenuItem(
                    text = { Text(texto, color = if (i == selecionado) Cores.Laranja else Cores.Texto) },
                    onClick = {
                        aoSelecionar(i)
                        aberto = false
                    },
                )
            }
        }
    }
}

/** Cartão de seção com título em caixa alta. */
@Composable
fun CartaoSecao(
    titulo: String,
    modifier: Modifier = Modifier,
    conteudo: @Composable ColumnScope.() -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Cores.Superficie, contentColor = Cores.Texto),
        border = BorderStroke(1.dp, Cores.Linha),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(titulo, style = EstiloRotulo)
            conteudo()
        }
    }
}

/** Cartão de número de destaque (KPI), com explicação opcional atrás do botão "i". */
@Composable
fun CartaoKpi(
    titulo: String,
    valor: String,
    detalhe: String?,
    modifier: Modifier = Modifier,
    destaque: Boolean = false,
    explicacao: String? = null,
) {
    var mostrarExplicacao by remember { mutableStateOf(false) }
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .background(Cores.Superficie, RoundedCornerShape(14.dp))
            .border(1.dp, if (destaque) Cores.Laranja.copy(alpha = 0.5f) else Cores.Linha, RoundedCornerShape(14.dp))
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(titulo.uppercase(), style = EstiloRotulo.copy(fontSize = 10.sp), modifier = Modifier.weight(1f))
            if (explicacao != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .border(1.dp, Cores.Borda, CircleShape)
                        .clickable { mostrarExplicacao = !mostrarExplicacao }
                        .semantics { contentDescription = "O que é o $titulo?" },
                ) { Text("i", fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Cores.TextoApagado) }
            }
        }
        // O tamanho da fonte diminui sozinho até o valor caber inteiro numa linha
        BasicText(
            valor,
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.Bold,
                color = if (destaque) Cores.Laranja else Cores.Texto,
            ),
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = if (destaque) 28.sp else 22.sp, stepSize = 1.sp),
        )
        if (detalhe != null) Text(detalhe, style = MaterialTheme.typography.bodySmall, color = Cores.TextoApagado)
        if (mostrarExplicacao && explicacao != null) {
            Text(explicacao, style = MaterialTheme.typography.bodySmall, color = Cores.Texto, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** Botão de texto pequeno em laranja (ações secundárias: "Limpar", "Adicionar"...). */
@Composable
fun BotaoTexto(texto: String, aoTocar: () -> Unit, modifier: Modifier = Modifier, habilitado: Boolean = true) {
    TextButton(onClick = aoTocar, enabled = habilitado, modifier = modifier.heightIn(min = 48.dp)) {
        Text(texto, color = if (habilitado) Cores.Laranja else Cores.TextoMaisApagado, fontFamily = Inter, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Dois campos lado a lado; com fonte grande do sistema (ou tela estreita) eles ficam
 * um embaixo do outro, para nada ser cortado. Cada bloco recebe o Modifier a usar.
 */
@Composable
fun ParDeCampos(
    esquerda: @Composable (Modifier) -> Unit,
    direita: @Composable (Modifier) -> Unit,
    pesoEsquerda: Float = 1f,
    pesoDireita: Float = 1f,
) {
    val escala = androidx.compose.ui.platform.LocalDensity.current.fontScale
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Largura "útil" em termos de texto: telas estreitas ou fonte grande empilham
        val empilhar = escala > 1.1f || maxWidth < 360.dp
        if (empilhar) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                esquerda(Modifier.fillMaxWidth())
                direita(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                esquerda(Modifier.weight(pesoEsquerda))
                direita(Modifier.weight(pesoDireita))
            }
        }
    }
}
