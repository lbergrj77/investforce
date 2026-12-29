package com.bergforce.investforce.mercado

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LeitorB3Test {

    private fun evento(isin: String, fator: String, rotulo: String, data: String) =
        """{"assetIssued":"$isin","factor":"$fator","approvedOn":"13/03/2025","isinCode":"$isin","label":"$rotulo","lastDatePrior":"$data","remarks":""}"""

    private fun resposta(vararg eventos: String) = """[{"code":"X","cashDividends":[],"stockDividends":[${eventos.joinToString(",")}],"subscriptions":[]}]"""

    @Test
    fun grupamentoEDesdobramento() {
        val json = resposta(
            evento("BRVIVTACNOR0", "7.900,00000000000", "DESDOBRAMENTO", "14/04/2025"),
            evento("BRVIVTACNOR0", "0,02500000000", "GRUPAMENTO", "14/04/2025"),
        )
        val e = LeitorB3.lerEventos("VIVT3", json)
        assertEquals(2, e.size)
        assertEquals(LocalDate.of(2025, 4, 14), e[0].ultimaDataCom)
        assertEquals(2.0, e.fold(1.0) { f, x -> f * x.multiplicador }, 1e-9)
    }

    @Test
    fun soAClasseDoTicker() {
        val json = resposta(
            evento("BRCMIGACNOR6", "30,00000002726", "BONIFICACAO", "29/04/2024"),
            evento("BRCMIGACNPR3", "30,00000002726", "BONIFICACAO", "29/04/2024"),
        )
        assertEquals(1.3, LeitorB3.lerEventos("CMIG4", json).single().multiplicador, 1e-6)
        // Unit sem registro próprio: usa o das ordinárias
        assertEquals(1, LeitorB3.lerEventos("CMIG11", json).size)
    }

    @Test
    fun semEventosEJsonDentroDeTexto() {
        assertTrue(LeitorB3.lerEventos("AAAA3", resposta()).isEmpty())
        val texto = kotlinx.serialization.json.JsonPrimitive(resposta()).toString()
        assertTrue(LeitorB3.lerEventos("AAAA3", texto).isEmpty())
    }
}
