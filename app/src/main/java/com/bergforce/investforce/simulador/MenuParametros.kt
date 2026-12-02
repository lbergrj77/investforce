package com.bergforce.investforce.simulador

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.bergforce.investforce.ui.componentes.IconeMais
import com.bergforce.investforce.ui.theme.Cores
import com.bergforce.investforce.util.ArquivoParametros
import com.bergforce.investforce.util.Arquivos
import com.bergforce.investforce.util.lembrarAbrirArquivo
import com.bergforce.investforce.util.lembrarSalvarEm
import java.time.LocalDate

/**
 * Menu ⋮ do Simulador (docs/PARAMETROS.md): exportar e importar o arquivo
 * .investforce.json, copiar, compartilhar e colar o link do site, e limpar.
 */
@Composable
fun MenuParametros(vm: SimuladorViewModel) {
    val contexto = LocalContext.current
    var aberto by remember { mutableStateOf(false) }
    fun aviso(texto: String) = Toast.makeText(contexto, texto, Toast.LENGTH_LONG).show()
    fun nomeArquivo() = ArquivoParametros.nomeArquivo("simulacao", LocalDate.now().toString())

    val salvarEm = lembrarSalvarEm(Arquivos.Tipos.JSON) { uri ->
        if (uri != null) {
            val ok = Arquivos.gravarNoUri(contexto, uri, vm.arquivoJson().toByteArray(Charsets.UTF_8))
            aviso(if (ok) "Parâmetros salvos." else "Não foi possível salvar o arquivo.")
        }
    }
    val abrir = lembrarAbrirArquivo { uri ->
        if (uri != null) {
            val bytes = Arquivos.lerDoUri(contexto, uri)
            aviso(if (bytes == null) "Não foi possível ler o arquivo." else vm.carregarArquivo(bytes.toString(Charsets.UTF_8)))
        }
    }

    Box {
        IconButton(onClick = { aberto = true }, modifier = Modifier.semantics { contentDescription = "Mais opções" }) {
            IconeMais()
        }
        // Grupos de ações; uma linha divisória entre os grupos
        val grupos: List<List<Pair<String, () -> Unit>>> = listOf(
            listOf(
                "Exportar parâmetros…" to {
                    val arquivo = Arquivos.gravarNoCache(contexto, nomeArquivo(), vm.arquivoJson().toByteArray(Charsets.UTF_8))
                    Arquivos.compartilhar(contexto, arquivo, Arquivos.Tipos.JSON, "Exportar parâmetros")
                },
                "Salvar parâmetros em…" to { salvarEm.launch(nomeArquivo()) },
                "Importar parâmetros…" to { abrir.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*")) },
            ),
            listOf(
                "Copiar link do site" to {
                    copiar(contexto, vm.link())
                    aviso("Link copiado. Quem abrir verá esta mesma simulação.")
                },
                "Compartilhar link" to { Arquivos.compartilharTexto(contexto, vm.link(), "Compartilhar simulação") },
                "Colar link" to {
                    val texto = colar(contexto)
                    aviso(if (texto.isNullOrBlank()) "A área de transferência está vazia." else vm.carregarLink(texto))
                },
            ),
            listOf("Limpar" to { vm.limpar() }),
        )
        DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
            grupos.forEachIndexed { i, grupo ->
                if (i > 0) HorizontalDivider(color = Cores.Linha)
                grupo.forEach { (texto, acao) ->
                    DropdownMenuItem(
                        text = { Text(texto) },
                        onClick = {
                            aberto = false
                            acao()
                        },
                    )
                }
            }
        }
    }
}

private fun copiar(contexto: Context, texto: String) {
    val cm = contexto.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Simulação InvestForce", texto))
}

private fun colar(contexto: Context): String? {
    val cm = contexto.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = cm.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(contexto)?.toString()
}
