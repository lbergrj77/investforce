package com.bergforce.investforce.simulador

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bergforce.investforce.ui.theme.Cores
import com.bergforce.investforce.ui.theme.Inter
import com.bergforce.investforce.util.Arquivos
import com.bergforce.investforce.util.lembrarSalvarEm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private enum class Formato(val rotulo: String, val extensao: String, val mime: String) {
    EXCEL("Excel", "xlsx", Arquivos.Tipos.XLSX),
    CSV("CSV", "csv", Arquivos.Tipos.CSV),
    PDF("PDF", "pdf", Arquivos.Tipos.PDF),
}

/**
 * Botões Excel, CSV e PDF. Exportam sempre mês a mês (como o site).
 * Cada um oferece "Compartilhar…" (WhatsApp, Drive, e-mail…) ou "Salvar em…".
 */
@Composable
fun BotoesExportacao(resultado: ResultadoSimulacao, metas: List<MetaAtingida>, modo: ModoGrafico) {
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    var gerando by remember { mutableStateOf(false) }
    // Conteúdo aguardando o usuário escolher onde salvar
    var pendente by remember { mutableStateOf<ByteArray?>(null) }

    suspend fun gerar(f: Formato): ByteArray = withContext(Dispatchers.Default) {
        when (f) {
            Formato.CSV -> ExportacaoSimulador.csv(resultado)
            Formato.EXCEL -> ExportacaoSimulador.xlsx(resultado, metas, modo)
            Formato.PDF -> PdfSimulador.gerar(resultado, metas, modo)
        }
    }

    fun nome(f: Formato) = ExportacaoSimulador.nomeArquivo(LocalDate.now().toString(), f.extensao)

    fun avisarErro() = Toast.makeText(contexto, "Não foi possível exportar. Tente de novo.", Toast.LENGTH_SHORT).show()

    val salvarExcel = lembrarSalvarEm(Formato.EXCEL.mime) { uri -> salvar(contexto, uri, pendente) { pendente = null } }
    val salvarCsv = lembrarSalvarEm(Formato.CSV.mime) { uri -> salvar(contexto, uri, pendente) { pendente = null } }
    val salvarPdf = lembrarSalvarEm(Formato.PDF.mime) { uri -> salvar(contexto, uri, pendente) { pendente = null } }

    fun executar(f: Formato, compartilhar: Boolean) {
        if (gerando) return
        gerando = true
        escopo.launch {
            try {
                val bytes = gerar(f)
                if (compartilhar) {
                    val arquivo = withContext(Dispatchers.IO) { Arquivos.gravarNoCache(contexto, nome(f), bytes) }
                    Arquivos.compartilhar(contexto, arquivo, f.mime, "Exportar simulação")
                } else {
                    pendente = bytes
                    when (f) {
                        Formato.EXCEL -> salvarExcel.launch(nome(f))
                        Formato.CSV -> salvarCsv.launch(nome(f))
                        Formato.PDF -> salvarPdf.launch(nome(f))
                    }
                }
            } catch (e: Exception) {
                avisarErro()
            } finally {
                gerando = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            if (gerando) "Gerando arquivo…" else "Exportar mês a mês",
            style = MaterialTheme.typography.bodySmall,
            color = Cores.TextoApagado,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Formato.entries.forEach { f ->
                var menu by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(
                        onClick = { menu = true },
                        enabled = !gerando,
                        border = BorderStroke(1.dp, Cores.Borda),
                        modifier = Modifier.heightIn(min = 44.dp),
                    ) { Text(f.rotulo, fontFamily = Inter, fontWeight = FontWeight.SemiBold, color = Cores.Texto) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Compartilhar…") }, onClick = { menu = false; executar(f, compartilhar = true) })
                        DropdownMenuItem(text = { Text("Salvar em…") }, onClick = { menu = false; executar(f, compartilhar = false) })
                    }
                }
            }
        }
    }
}

private fun salvar(contexto: android.content.Context, uri: android.net.Uri?, bytes: ByteArray?, limpar: () -> Unit) {
    if (uri != null && bytes != null) {
        val ok = Arquivos.gravarNoUri(contexto, uri, bytes)
        Toast.makeText(contexto, if (ok) "Arquivo salvo." else "Não foi possível salvar o arquivo.", Toast.LENGTH_SHORT).show()
    }
    limpar()
}
