/*
 * EAB – Fartsskriver og hviletid
 * Copyright (C) 2026 Thomas Bekkenes og bidragsytere
 *
 * Dette programmet er fri programvare: du kan distribuere og/eller endre det
 * under vilkårene i GNU General Public License versjon 3, publisert av
 * Free Software Foundation. Se LICENSE i rotmappen.
 */
package io.github.bekkenes.eab.oppdatering

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class OppdateringsreglerTest {

    private val sha = "a".repeat(64)
    private fun info(kode: Long = 20, apk: String = "eab-fartsskriver.apk", sha256: String = sha, navn: String = "0.3.0-bygg.20") =
        Versjonsinfo(kode, navn, apk, sha256)

    @Test
    fun `nyere versjonskode gir oppdatering`() {
        assertTrue(Oppdateringsregler.erNyere(19, info(kode = 20)))
    }

    @Test
    fun `samme eller eldre versjonskode gir ingen oppdatering`() {
        assertFalse(Oppdateringsregler.erNyere(20, info(kode = 20)))
        assertFalse(Oppdateringsregler.erNyere(21, info(kode = 20)))
    }

    @Test
    fun `ugyldig filnavn godtas ikke`() {
        assertFalse(Oppdateringsregler.erGyldig(info(apk = "../annet.apk")))
        assertFalse(Oppdateringsregler.erGyldig(info(apk = "https://eksempel.no/x.apk")))
        assertFalse(Oppdateringsregler.erGyldig(info(apk = "eab.zip")))
        assertFalse(Oppdateringsregler.erNyere(1, info(apk = "a/b.apk")))
    }

    @Test
    fun `ugyldig sjekksum godtas ikke`() {
        assertFalse(Oppdateringsregler.erGyldig(info(sha256 = "abc")))
        assertFalse(Oppdateringsregler.erGyldig(info(sha256 = "A".repeat(64))))
        assertFalse(Oppdateringsregler.erGyldig(info(sha256 = "g".repeat(64))))
    }

    @Test
    fun `tom versjonskode eller navn godtas ikke`() {
        assertFalse(Oppdateringsregler.erGyldig(info(kode = 0)))
        assertFalse(Oppdateringsregler.erGyldig(info(navn = " ")))
    }

    @Test
    fun `apk lastes bare fra utgivelsen på GitHub`() {
        assertEquals(
            "https://github.com/Bekkenes/eab-fartsskriver/releases/download/utvikling/eab-fartsskriver.apk",
            Oppdateringsregler.apkAdresse(info()),
        )
    }

    @Test
    fun `sjekksum sammenlignes som hex`() {
        val bytes = MessageDigest.getInstance("SHA-256").digest("hei".toByteArray())
        val hex = Oppdateringsregler.hex(bytes)
        assertEquals("f9d1af62d004d4da648929bc7dde552685979d6e6a78dc8f9b64eb08e9c4ccb7", hex)
        assertTrue(Oppdateringsregler.sammeSjekksum(hex, bytes))
        assertTrue(Oppdateringsregler.sammeSjekksum(hex.uppercase(), bytes))
        assertFalse(Oppdateringsregler.sammeSjekksum("0".repeat(64), bytes))
        assertEquals("00ff10", Oppdateringsregler.hex(byteArrayOf(0, -1, 16)))
    }
}
