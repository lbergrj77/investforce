package com.bergforce.investforce.comparador

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Leitura das respostas do Banco Central (usa kotlinx.serialization; roda no CI). */
class IndicadoresBcbTest {

    @Test
    fun lerSgs() {
        assertEquals(Dado(13.65, "28/11/2026"), IndicadoresBcb.lerSgs("""[{"data":"28/11/2026","valor":"13.65"}]"""))
        assertNull(IndicadoresBcb.lerSgs("[]"))
        assertNull(IndicadoresBcb.lerSgs("<html>erro</html>"))
    }

    @Test
    fun lerFocus() {
        assertEquals(Dado(4.53, "27/11/2026"), IndicadoresBcb.lerFocus("""{"@odata.context":"x","value":[{"Data":"2026-11-27","Mediana":4.53}]}"""))
        assertNull(IndicadoresBcb.lerFocus("""{"value":[]}"""))
    }

    @Test
    fun trAnualizada() {
        assertEquals(2.05062440747541, IndicadoresBcb.trAnual(0.1693), 1e-9)
    }

    @Test
    fun textoDaFonte() {
        val tudo = IndicadoresBuscados(Dado(13.75, "28/11/2026"), Dado(13.65, "28/11/2026"), Dado(2.05, "28/11/2026"), Dado(4.5, "27/11/2026"))
        assertEquals(
            "Selic, CDI e TR: Banco Central, dado de 28/11/2026 · IPCA: expectativa do Boletim Focus para 12 meses, de 27/11/2026.",
            IndicadoresBcb.textoFonte(tudo),
        )
        assertEquals(
            "Selic e CDI: Banco Central, dado de 28/11/2026. TR, IPCA: não foi possível buscar agora, usando valor de referência de 08/11/2026.",
            IndicadoresBcb.textoFonte(tudo.copy(tr = null, ipca = null)),
        )
        assertEquals(
            "Selic, CDI, TR, IPCA: não foi possível buscar agora, usando valor de referência de 08/11/2026.",
            IndicadoresBcb.textoFonte(IndicadoresBuscados(null, null, null, null)),
        )
    }
}
