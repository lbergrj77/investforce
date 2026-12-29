package com.bergforce.investforce.mercado.dados

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** Uma atualização (com sucesso ou não). [entraram] e [sairam] são tickers separados por vírgula. */
@Entity(tableName = "atualizacao")
data class AtualizacaoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Momento da atualização, em milissegundos desde 1970. */
    val quando: Long,
    val sucesso: Boolean,
    /** Resumo (sucesso) ou mensagem de erro. */
    val mensagem: String,
    val entraram: String = "",
    val sairam: String = "",
    val alertas: Int = 0,
    val totalRadar: Int = 0,
)

// Calculados fora das entidades, para o Room não confundir com colunas.
val AtualizacaoEntity.listaEntraram: List<String> get() = entraram.split(',').filter { it.isNotBlank() }
val AtualizacaoEntity.listaSairam: List<String> get() = sairam.split(',').filter { it.isNotBlank() }

/** Ação da carteira (posições 1 a 30) ou da reserva (31 a 40). */
@Entity(tableName = "acao_barata", primaryKeys = ["atualizacaoId", "ticker"], indices = [Index("atualizacaoId")])
data class AcaoBarataEntity(
    val atualizacaoId: Long,
    val ticker: String,
    val empresa: String,
    val setor: String,
    val subsetor: String,
    val posicao: Int,
    val reserva: Boolean,
    val nova: Boolean,
    val nota: Double,
    val notaEvEbit: Double,
    val notaRoic: Double,
    /** Qualidade financeira: dívida líquida/EBITDA e liquidez corrente. */
    val notaQualidade: Double,
    val notaEstabilidade: Double,
    val notaLiquidez: Double,
    val cotacao: Double,
    val evEbit: Double,
    val roic: Double,
    val dividaEbitda: Double,
    val caixaLiquido: Boolean,
    val liquidez: Double,
    val ebit3m: Double,
    val ebit12m: Double,
    val variacao12m: Double?,
    /** Nome do [com.bergforce.investforce.acoesbaratas.TipoAlerta]. */
    val alerta: String,
    val motivoAlerta: String,
    /** Mantida pela faixa de tolerância, fora pelo limite do setor... vazio = nada a dizer. */
    val observacao: String,
    /** F-Score adaptado (informativo): pontos e critérios avaliados; null sem balanço. */
    val fScore: Int?,
    val fScoreAvaliados: Int?,
    /** Para o pente fino: dividend yield (%), lucros, liquidez corrente e EBIT do mesmo trimestre do ano anterior. */
    val dividendYield: Double? = null,
    val lucro3m: Double? = null,
    val lucro12m: Double? = null,
    val liquidezCorrente: Double? = null,
    val ebitAnoAnterior: Double? = null,
    /** DY recorrente em % (5 anos, sem extraordinários) e a nota dele. */
    val dyRecorrente: Double? = null,
    val notaDy: Double = 0.0,
)

/** Ação com os fundamentos ok no Radar de dividendos (o piso de DY é aplicado na tela). */
@Entity(tableName = "radar", primaryKeys = ["atualizacaoId", "ticker"], indices = [Index("atualizacaoId")])
data class RadarEntity(
    val atualizacaoId: Long,
    val ticker: String,
    val empresa: String,
    val setor: String,
    val cotacao: Double,
    val roe: Double,
    val liquidez: Double,
    val dividaEbitda: Double?,
    val caixaLiquido: Boolean,
    val variacao12m: Double?,
    val dyRecorrente: Double,
    val medianaDividendo: Double,
    val anosComProventos: Int,
    val maiorCorte: Double,
    val extraordinarios: Int,
    /** Soma por ação de cada janela de 12 meses, da mais recente para a mais antiga, separadas por ";". */
    val proventosPorAno: String,
    val precoBazin: Double,
    val precoGraham: Double?,
    /** Datas no formato ISO (aaaa-mm-dd). */
    val proximaDataCom: String?,
    val proximoValor: Double?,
    val proximoPagamento: String?,
    val subsetor: String,
    /** Setor perene (energia, saneamento, bancos, seguros, telecom). */
    val perene: Boolean,
    /** Payout em %; null sem LPA positivo. */
    val payout: Double?,
    /** Crescimento anual do dividendo em %; null sem base de comparação. */
    val crescimentoDividendo: Double?,
    /** Desvio-padrão ÷ média dos dividendos de 5 anos. */
    val variacaoDividendo: Double,
    /** Motivos dos alertas, um por linha; vazio = sem alerta. */
    val alertas: String,
    val nota: Double,
    val notaDy: Double,
    val notaConstancia: Double,
    val notaCrescimento: Double,
    val notaPayout: Double,
    val notaRoe: Double,
    val notaDivida: Double,
    /** Dividendo recorrente por ação, líquido do IR do JCP (base do DY e do Bazin). */
    @ColumnInfo(defaultValue = "0") val dividendoRecorrente: Double = 0.0,
    /** O mesmo, antes do IR. */
    @ColumnInfo(defaultValue = "0") val dividendoRecorrenteBruto: Double = 0.0,
    /** Parte dos proventos de 5 anos paga como JCP, em %. */
    @ColumnInfo(defaultValue = "0") val percentualJcp: Double = 0.0,
    /** Pontos descontados da nota pelos alertas. */
    @ColumnInfo(defaultValue = "0") val desconto: Double = 0.0,
    /** DY pelo nível atual do dividendo (categoria "Dividendo em alta"). */
    @ColumnInfo(defaultValue = "0") val dyAtual: Double = 0.0,
)

/** Empresa com liquidez que ficou fora do Radar e o motivo. */
@Entity(tableName = "radar_fora", primaryKeys = ["atualizacaoId", "ticker"], indices = [Index("atualizacaoId")])
data class RadarForaEntity(
    val atualizacaoId: Long,
    val ticker: String,
    val empresa: String,
    val motivo: String,
)

val RadarEntity.margemBazin: Double get() = (precoBazin / cotacao - 1) * 100
val RadarEntity.margemGraham: Double? get() = precoGraham?.let { (it / cotacao - 1) * 100 }
val RadarEntity.listaAlertas: List<String> get() = alertas.split('\n').filter { it.isNotBlank() }
val RadarEntity.listaProventosPorAno: List<Double> get() = proventosPorAno.split(';').mapNotNull { it.toDoubleOrNull() }

/** EBIT de cada trimestre já visto, para comparar com o mesmo trimestre do ano seguinte. */
@Entity(tableName = "ebit_trimestre", primaryKeys = ["ticker", "dataBalanco"])
data class EbitTrimestreEntity(
    val ticker: String,
    /** Data do balanço, ISO (aaaa-mm-dd). */
    val dataBalanco: String,
    val ebit: Double,
)

/** Fundamentos de cada balanço, para o F-Score comparar com o balanço de um ano antes. */
@Entity(tableName = "fundamentos", primaryKeys = ["ticker", "dataBalanco"])
data class FundamentosEntity(
    val ticker: String,
    /** ISO (aaaa-mm-dd). */
    val dataBalanco: String,
    val lucro12m: Double?,
    val ebitAtivo: Double?,
    val dividaPatrimonio: Double?,
    val liquidezCorrente: Double?,
    val numeroAcoes: Double?,
    val margemBruta: Double?,
    val giroAtivos: Double?,
)

@Dao
interface MercadoDao {

    @Query("SELECT * FROM atualizacao WHERE sucesso = 1 ORDER BY quando DESC LIMIT 1")
    fun ultimaComSucesso(): Flow<AtualizacaoEntity?>

    @Query("SELECT * FROM atualizacao WHERE sucesso = 1 ORDER BY quando DESC LIMIT 1")
    suspend fun ultimaComSucessoAgora(): AtualizacaoEntity?

    @Query("SELECT * FROM atualizacao ORDER BY quando DESC LIMIT 1")
    fun ultimaTentativa(): Flow<AtualizacaoEntity?>

    @Query("SELECT * FROM acao_barata WHERE atualizacaoId = :id ORDER BY posicao")
    fun acoes(id: Long): Flow<List<AcaoBarataEntity>>

    @Query("SELECT * FROM acao_barata WHERE atualizacaoId = :id ORDER BY posicao")
    suspend fun acoesAgora(id: Long): List<AcaoBarataEntity>

    @Query("SELECT * FROM radar WHERE atualizacaoId = :id ORDER BY nota DESC, dyRecorrente DESC")
    fun radar(id: Long): Flow<List<RadarEntity>>

    @Query("SELECT * FROM radar_fora WHERE atualizacaoId = :id ORDER BY ticker")
    fun radarFora(id: Long): Flow<List<RadarForaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserirRadarFora(l: List<RadarForaEntity>)

    @Query("DELETE FROM radar_fora WHERE atualizacaoId NOT IN (SELECT id FROM atualizacao)")
    suspend fun apagarRadarForaOrfao()

    @Query("SELECT * FROM ebit_trimestre")
    suspend fun ebits(): List<EbitTrimestreEntity>

    @Query("SELECT * FROM fundamentos")
    suspend fun fundamentos(): List<FundamentosEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserirFundamentos(l: List<FundamentosEntity>)

    @Query("DELETE FROM fundamentos WHERE dataBalanco < :limite")
    suspend fun apagarFundamentosAntigos(limite: String)

    @Insert
    suspend fun inserirAtualizacao(a: AtualizacaoEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserirAcoes(l: List<AcaoBarataEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserirRadar(l: List<RadarEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserirEbits(l: List<EbitTrimestreEntity>)

    /** Guarda só as últimas atualizações, para o banco não crescer sem limite. */
    @Query("DELETE FROM atualizacao WHERE id NOT IN (SELECT id FROM atualizacao ORDER BY quando DESC LIMIT :manter)")
    suspend fun apagarAntigas(manter: Int)

    @Query("DELETE FROM acao_barata WHERE atualizacaoId NOT IN (SELECT id FROM atualizacao)")
    suspend fun apagarAcoesOrfas()

    @Query("DELETE FROM radar WHERE atualizacaoId NOT IN (SELECT id FROM atualizacao)")
    suspend fun apagarRadarOrfao()

    /** Mais de 2 anos: já não serve para comparar trimestres. */
    @Query("DELETE FROM ebit_trimestre WHERE dataBalanco < :limite")
    suspend fun apagarEbitsAntigos(limite: String)
}

/** Quantas atualizações ficam guardadas. */
const val ATUALIZACOES_GUARDADAS = 10

@Database(
    entities = [AtualizacaoEntity::class, AcaoBarataEntity::class, RadarEntity::class, RadarForaEntity::class, EbitTrimestreEntity::class, FundamentosEntity::class],
    // v2: nota do Radar, payout, crescimento e constância dos dividendos, alertas e setor perene
    // v3: Ações baratas com qualidade financeira, observação, F-Score e histórico de fundamentos
    // v4: dados do pente fino (dividend yield, lucros, liquidez corrente, EBIT do ano anterior)
    // v5: DY recorrente na nota das Ações baratas
    // v6: Radar com dividendo recorrente líquido do JCP desconto dos alertas, DY atual e motivos de quem ficou fora (migração sem perder o histórico)
    version = 6,
    exportSchema = false,
)
abstract class BancoMercado : RoomDatabase() {
    abstract fun dao(): MercadoDao

    companion object {
        @Volatile
        private var instancia: BancoMercado? = null

        /**
         * Mantém os balanços e EBITs guardados (o F-Score precisa de um ano deles). O Radar antigo é
         * apagado porque foi calculado com outras regras: volta na próxima atualização.
         */
        private val DE_5_PARA_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf("dividendoRecorrente", "dividendoRecorrenteBruto", "percentualJcp", "desconto", "dyAtual").forEach {
                    db.execSQL("ALTER TABLE radar ADD COLUMN $it REAL NOT NULL DEFAULT 0")
                }
                db.execSQL("DELETE FROM radar")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `radar_fora` (`atualizacaoId` INTEGER NOT NULL, `ticker` TEXT NOT NULL, " +
                        "`empresa` TEXT NOT NULL, `motivo` TEXT NOT NULL, PRIMARY KEY(`atualizacaoId`, `ticker`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_radar_fora_atualizacaoId` ON `radar_fora` (`atualizacaoId`)")
            }
        }

        fun obter(context: Context): BancoMercado =
            instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(context.applicationContext, BancoMercado::class.java, "mercado.db")
                    .addMigrations(DE_5_PARA_6)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instancia = it }
            }
    }
}
