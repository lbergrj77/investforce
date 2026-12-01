package com.bergforce.investforce.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.core.content.FileProvider
import java.io.File

/**
 * Infraestrutura de arquivos, sem permissão de armazenamento:
 * - "Compartilhar": grava no cache e envia com `ACTION_SEND` via `FileProvider`;
 * - "Salvar em…": o usuário escolhe onde salvar (`ACTION_CREATE_DOCUMENT`);
 * - "Abrir arquivo": o usuário escolhe o arquivo (`ACTION_OPEN_DOCUMENT`).
 */
object Arquivos {

    /** Tipos MIME usados pelas exportações. */
    object Tipos {
        const val CSV = "text/csv"
        const val XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        const val PDF = "application/pdf"
        const val JSON = "application/json"
    }

    private const val PASTA_COMPARTILHADOS = "compartilhados"

    private fun autoridade(context: Context) = "${context.packageName}.arquivos"

    /** Grava os bytes num arquivo do cache, pronto para compartilhar. */
    fun gravarNoCache(context: Context, nomeArquivo: String, conteudo: ByteArray): File {
        val pasta = File(context.cacheDir, PASTA_COMPARTILHADOS).apply { mkdirs() }
        // Evita nomes com barras ou caracteres que o FileProvider não aceita.
        val nomeSeguro = nomeArquivo.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        return File(pasta, nomeSeguro).apply { writeBytes(conteudo) }
    }

    /** Abre a folha de compartilhamento do Android com o arquivo. */
    fun compartilhar(context: Context, arquivo: File, tipoMime: String, titulo: String = "Compartilhar") {
        val uri = FileProvider.getUriForFile(context, autoridade(context), arquivo)
        val envio = Intent(Intent.ACTION_SEND).apply {
            type = tipoMime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, arquivo.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        abrirComSeguranca(context, Intent.createChooser(envio, titulo))
    }

    /** Grava os bytes no destino escolhido pelo usuário em "Salvar em…". */
    fun gravarNoUri(context: Context, uri: Uri, conteudo: ByteArray): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(conteudo) } != null
    }.getOrDefault(false)

    /** Lê o arquivo escolhido pelo usuário em "Abrir arquivo". Limite de 5 MB por segurança. */
    fun lerDoUri(context: Context, uri: Uri, limiteBytes: Int = 5 * 1024 * 1024): ByteArray? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { entrada ->
            val bytes = entrada.readNBytesCompat(limiteBytes + 1)
            if (bytes.size > limiteBytes) null else bytes
        }
    }.getOrNull()

    /** Compartilha um texto simples (por exemplo, um link do site). */
    fun compartilharTexto(context: Context, texto: String, titulo: String = "Compartilhar") {
        val envio = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texto)
        }
        abrirComSeguranca(context, Intent.createChooser(envio, titulo))
    }

    private fun abrirComSeguranca(context: Context, intent: Intent) {
        try {
            if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "Nenhum app disponível para esta ação.", Toast.LENGTH_SHORT).show()
        }
    }

    /** `readNBytes` só existe no Android 13+; esta versão funciona desde o minSdk 26. */
    private fun java.io.InputStream.readNBytesCompat(maximo: Int): ByteArray {
        val saida = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (saida.size() < maximo) {
            val lidos = read(buffer, 0, minOf(buffer.size, maximo - saida.size()))
            if (lidos < 0) break
            saida.write(buffer, 0, lidos)
        }
        return saida.toByteArray()
    }
}

/**
 * "Salvar em…": devolve um launcher. Chame `launcher.launch("nome-do-arquivo.csv")`;
 * o resultado é o Uri escolhido (ou null se o usuário cancelar).
 */
@Composable
fun lembrarSalvarEm(
    tipoMime: String,
    aoEscolher: (Uri?) -> Unit,
): ManagedActivityResultLauncher<String, Uri?> =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(tipoMime), aoEscolher)

/**
 * "Abrir arquivo": devolve um launcher. Chame `launcher.launch(arrayOf("application/json"))` com os tipos aceitos;
 * o resultado é o Uri escolhido (ou null se o usuário cancelar).
 */
@Composable
fun lembrarAbrirArquivo(
    aoEscolher: (Uri?) -> Unit,
): ManagedActivityResultLauncher<Array<String>, Uri?> =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), aoEscolher)
