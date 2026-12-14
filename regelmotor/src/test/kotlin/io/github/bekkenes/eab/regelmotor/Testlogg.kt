package io.github.bekkenes.eab.regelmotor

import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

val OSLO: ZoneId = ZoneId.of("Europe/Oslo")

/** Lokal tid i Oslo som Instant. */
fun oslo(aar: Int, mnd: Int, dag: Int, t: Int = 0, m: Int = 0): Instant =
    LocalDateTime.of(aar, mnd, dag, t, m).atZone(OSLO).toInstant()

/** Mandag 7. desember 2026 kl. 06:00. */
val MANDAG_0600: Instant = oslo(2026, 12, 7, 6)

fun t(h: Long, m: Long = 0): Duration = Duration.ofHours(h).plusMinutes(m)
fun min(m: Long): Duration = Duration.ofMinutes(m)

/** Liten DSL for å bygge tidslinjer i tester. Aktivitetene legges etter hverandre fra [start]. */
class Testlogg(start: Instant = MANDAG_0600) {
    var tid: Instant = start
        private set
    val aktiviteter = mutableListOf<Aktivitet>()

    private fun legg(type: AktivitetType, d: Duration, merknad: String? = null, ferge: Boolean = false): Testlogg {
        aktiviteter += Aktivitet(type, tid, tid.plus(d), merknad, ferge)
        tid = tid.plus(d)
        return this
    }

    fun kjor(d: Duration, merknad: String? = null) = legg(AktivitetType.KJORING, d, merknad)
    fun arbeid(d: Duration) = legg(AktivitetType.ARBEID, d)
    fun disp(d: Duration) = legg(AktivitetType.DISPONIBEL, d)
    fun hvil(d: Duration) = legg(AktivitetType.HVILE, d)
    fun ferge(d: Duration) = legg(AktivitetType.KJORING, d, ferge = true)

    /** Hopp til et bestemt tidspunkt (hullet regnes som hvile). */
    fun til(t: Instant): Testlogg { tid = t; return this }

    /** Kjører [total] i økter på 4t 30m med 45 min pause mellom. */
    fun kjorMedPauser(total: Duration): Testlogg {
        var igjen = total
        while (igjen > Duration.ZERO) {
            val okt = if (igjen > t(4, 30)) t(4, 30) else igjen
            kjor(okt)
            igjen -= okt
            if (igjen > Duration.ZERO) hvil(min(45))
        }
        return this
    }

    /** Siste aktivitet pågår (slutt = null). */
    fun pagaar(): List<Aktivitet> = aktiviteter.toMutableList().also {
        val s = it.removeAt(it.lastIndex); it += s.copy(slutt = null)
    }

    fun tidslinje(naa: Instant = tid) = Tidslinje.bygg(aktiviteter, naa)
    fun vurder(naa: Instant = tid): Sammendrag = Regelmotor().vurder(aktiviteter, naa)
}

fun Sammendrag.brudd(regelId: String) = brudd.filter { it.regelId == regelId }
fun List<Brudd>.medId(regelId: String) = filter { it.regelId == regelId }
