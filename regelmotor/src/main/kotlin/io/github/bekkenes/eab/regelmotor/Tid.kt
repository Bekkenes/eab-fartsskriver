package io.github.bekkenes.eab.regelmotor

import java.time.Duration
import java.time.Instant

internal fun timer(t: Long, m: Long = 0): Duration = Duration.ofHours(t).plusMinutes(m)
internal fun minutter(m: Long): Duration = Duration.ofMinutes(m)

internal fun maxOf(a: Instant, b: Instant): Instant = if (a.isAfter(b)) a else b
internal fun minOf(a: Instant, b: Instant): Instant = if (a.isBefore(b)) a else b

/** Overlapp mellom [fra1, til1) og [fra2, til2). */
internal fun overlapp(fra1: Instant, til1: Instant, fra2: Instant, til2: Instant): Duration {
    val s = maxOf(fra1, fra2)
    val e = minOf(til1, til2)
    return if (e.isAfter(s)) Duration.between(s, e) else Duration.ZERO
}

/** Formaterer som i appen: "4t 05m". Negative verdier får minus foran. */
fun Duration.somTekst(): String {
    val neg = isNegative
    val min = abs().toMinutes()
    return (if (neg) "-" else "") + "${min / 60}t %02dm".format(min % 60)
}

internal fun status(gjenstaaende: Duration, varselFor: Duration): Status = when {
    gjenstaaende.isNegative -> Status.BRUDD
    gjenstaaende <= varselFor -> Status.VARSEL
    else -> Status.OK
}
