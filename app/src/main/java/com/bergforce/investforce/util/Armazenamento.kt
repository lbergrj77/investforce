package com.bergforce.investforce.util

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

/** DataStore único do app. Guarda a última simulação (e, na fase 3, a última comparação). */
private val Context.dadosInvestForce: DataStore<Preferences> by preferencesDataStore(name = "investforce")

object Armazenamento {
    /** Última simulação, no mesmo formato do arquivo .investforce.json. */
    val ULTIMA_SIMULACAO = stringPreferencesKey("ultima_simulacao")

    /** Última comparação, no mesmo formato do arquivo .investforce.json. */
    val ULTIMA_COMPARACAO = stringPreferencesKey("ultima_comparacao")

    /** Piso de DY recorrente do Radar de dividendos, em % (texto: "6.0"). */
    val PISO_DY = stringPreferencesKey("radar_piso_dy")

    suspend fun ler(context: Context, chave: Preferences.Key<String>): String? =
        context.applicationContext.dadosInvestForce.data.first()[chave]

    suspend fun gravar(context: Context, chave: Preferences.Key<String>, valor: String) {
        context.applicationContext.dadosInvestForce.edit { it[chave] = valor }
    }
}
