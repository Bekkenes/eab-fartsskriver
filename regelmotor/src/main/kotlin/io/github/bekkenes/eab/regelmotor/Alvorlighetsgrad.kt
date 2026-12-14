package io.github.bekkenes.eab.regelmotor

import java.time.Duration

/**
 * Terskler fra kommisjonsforordning (EU) 2016/403, vedlegg III (overtredelser av forordning 561/2006).
 * MI er alt under SI-terskelen.
 */
internal object Alvorlighetsgrad {

    /** For grenser som overskrides (kjøretid). [verdi] er faktisk tid; tersklene er nedre grense for kategorien. */
    fun overskridelse(verdi: Duration, si: Duration, vsi: Duration, msi: Duration? = null): Alvorlighet = when {
        msi != null && verdi >= msi -> Alvorlighet.MSI
        verdi >= vsi -> Alvorlighet.VSI
        verdi >= si -> Alvorlighet.SI
        else -> Alvorlighet.MI
    }

    /** For hvile som er for kort. [verdi] er faktisk hvile; [siUnder] og [vsiUnder] er øvre grense (ikke inkludert). */
    fun mangel(verdi: Duration, siUnder: Duration, vsiUnder: Duration): Alvorlighet = when {
        verdi < vsiUnder -> Alvorlighet.VSI
        verdi < siUnder -> Alvorlighet.SI
        else -> Alvorlighet.MI
    }

    // Kjøretid (art. 6 og 7)
    fun dagligKjoring9(v: Duration) = overskridelse(v, si = timer(10), vsi = timer(11), msi = timer(13, 30))
    fun dagligKjoring10(v: Duration) = overskridelse(v, si = timer(11), vsi = timer(12), msi = timer(15))
    fun ukentligKjoring(v: Duration) = overskridelse(v, si = timer(60), vsi = timer(65), msi = timer(70))
    fun toUkersKjoring(v: Duration) = overskridelse(v, si = timer(100), vsi = timer(105), msi = timer(112, 30))
    fun sammenhengendeKjoring(v: Duration) = overskridelse(v, si = timer(5), vsi = timer(6))

    // Hvile (art. 8)
    fun dognhvile11(v: Duration) = mangel(v, siUnder = timer(10), vsiUnder = timer(8, 30))
    fun redusertDognhvile9(v: Duration) = mangel(v, siUnder = timer(8), vsiUnder = timer(7))
    fun deltDognhvile9(v: Duration) = mangel(v, siUnder = timer(8), vsiUnder = timer(7))
    fun ukehvile45(v: Duration) = mangel(v, siUnder = timer(42), vsiUnder = timer(36))
    fun redusertUkehvile24(v: Duration) = mangel(v, siUnder = timer(22), vsiUnder = timer(20))

    /** Ukehvile startet for sent etter seks 24-timersperioder. [forSent] er overskridelsen. */
    fun seksDogn(forSent: Duration) = overskridelse(forSent, si = timer(3), vsi = timer(12))
}
