package com.bergforce.investforce.mercado

import com.bergforce.investforce.radar.RadarCalculo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class EventosAcionariosTest {

    private fun p(data: LocalDate, valor: Double, tipo: String = "JRS CAP PROPRIO") = Provento(data, valor, tipo, null)

    @Test
    fun ajustaAteAUltimaDataComInclusive() {
        val split = listOf(EventoAcionario(LocalDate.of(2024, 4, 15), 2.0))
        val r = EventosAcionarios.ajustar(
            listOf(p(LocalDate.of(2024, 4, 14), 1.0), p(LocalDate.of(2024, 4, 15), 1.0), p(LocalDate.of(2024, 4, 16), 1.0)),
            split,
        )
        assertEquals(listOf(0.5, 0.5, 1.0), r.map { it.valorPorAcao })
    }

    @Test
    fun grupamentoEDesdobramentoNoMesmoDiaSeCombinam() {
        // VIVT3 em 14/04/2025: grupamento 40:1 e desdobramento 1:80 → 1 ação vira 2
        val dia = LocalDate.of(2025, 4, 14)
        val r = EventosAcionarios.ajustar(listOf(p(dia, 1.0)), listOf(EventoAcionario(dia, 80.0), EventoAcionario(dia, 0.025)))
        assertEquals(0.5, r.single().valorPorAcao, 1e-12)
    }

    @Test
    fun complementarNaoRepeteODaB3() {
        val daB3 = listOf(EventoAcionario(LocalDate.of(2022, 4, 29), 1.29999999976))
        assertEquals(1, EventosAcionarios.completar("CMIG4", daB3).size)
        assertEquals(1, EventosAcionarios.completar("CMIG4", emptyList()).size)
        assertTrue(EventosAcionarios.completar("AAAA3", emptyList()).isEmpty())
    }

    @Test
    fun jcpLiquido() {
        assertEquals(0.825, p(LocalDate.of(2026, 5, 1), 1.0).valorLiquido, 1e-12)
        assertTrue(p(LocalDate.of(2026, 5, 1), 1.0, "JUROS SOBRE CAPITAL").ehJcp)
        assertFalse(p(LocalDate.of(2026, 5, 1), 1.0, "DIVIDENDO").ehJcp)
        assertEquals(1.0, p(LocalDate.of(2026, 5, 1), 1.0, "DIVIDENDO").valorLiquido, 1e-12)
    }

    /** Proventos do BBAS3 no Fundamentus (consulta de 29/12/2026), antes e depois do desdobramento de 1 para 2. */
    @Test
    fun bancoDoBrasilComDesdobramento() {
        val texto = """
            01/09/2026;0,1025;J
            01/09/2026;0,0345;J
            01/06/2026;0,0816;J
            01/06/2026;0,0597;J
            02/03/2026;0,0701;J
            23/02/2026;0,2163;J
            02/12/2025;0,0458;J
            01/12/2025;0,0719;J
            02/06/2025;0,3343;J
            02/06/2025;0,0904;J
            11/03/2025;0,3426;J
            11/03/2025;0,1494;J
            11/03/2025;0,1360;D
            11/12/2024;0,1765;J
            25/11/2024;0,4833;J
            11/09/2024;0,1866;J
            21/08/2024;0,3145;J
            21/08/2024;0,1519;D
            13/06/2024;0,2042;J
            11/06/2024;0,2932;J
            11/06/2024;0,1648;D
            11/03/2024;0,4100;J
            21/02/2024;0,6136;J
            21/02/2024;0,2208;D
            11/12/2023;0,3423;J
            21/11/2023;0,6862;J
            21/11/2023;0,1020;D
            11/09/2023;0,3342;J
            21/08/2023;0,6547;J
            21/08/2023;0,1437;D
            12/06/2023;0,3386;J
            01/06/2023;0,6544;J
            01/06/2023;0,1230;D
            13/03/2023;0,3520;J
            23/02/2023;0,5735;J
            23/02/2023;0,2355;D
            12/12/2022;0,3455;J
            21/11/2022;0,6345;J
            21/11/2022;0,1702;D
            12/09/2022;0,2737;J
            22/08/2022;0,5707;J
            22/08/2022;0,2002;D
            13/06/2022;0,2503;J
            23/05/2022;0,5177;J
            23/05/2022;0,1553;D
            14/03/2022;0,2106;J
            02/03/2022;0,4542;J
            02/03/2022;0,3558;D
        """
        val brutos = texto.trim().lines().map { l ->
            val (d, v, t) = l.trim().split(";")
            p(LeitorFundamentus.data(d)!!, LeitorFundamentus.numero(v)!!, if (t == "J") "JRS CAP PROPRIO" else "DIVIDENDO")
        }
        val hoje = LocalDate.of(2026, 12, 29)
        assertEquals(3.2194, RadarCalculo.historico(brutos, hoje).medianaCincoAnos, 1e-3)
        val ajustados = EventosAcionarios.ajustar(brutos, listOf(EventoAcionario(LocalDate.of(2024, 4, 15), 2.0)))
        val h = RadarCalculo.historico(ajustados, hoje)
        assertEquals(2.0694, h.medianaCincoAnos, 1e-3)
        // Os dois últimos anos caíram: o recorrente acompanha o presente
        assertEquals(0.8676, h.recorrenteBruto, 1e-3)
        assertTrue(h.recorrenteLiquido < h.recorrenteBruto)
    }
}
