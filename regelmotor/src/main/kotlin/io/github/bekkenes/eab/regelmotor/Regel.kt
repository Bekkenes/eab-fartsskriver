package io.github.bekkenes.eab.regelmotor

/** Felles grensesnitt for alle regler. Hver regel er liten, ren og testes for seg. */
interface Regel<out R : RegelResultat> {
    /** Stabil id, for eksempel "EU561-art7". */
    val id: String
    /** Henvisning til rettskilden, for eksempel "EU 561/2006 art. 7". */
    val kilde: String
    fun vurder(tidslinje: Tidslinje): R
}

interface RegelResultat {
    val status: Status
    val brudd: List<Brudd>
}
