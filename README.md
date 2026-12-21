# EAB – Fartsskriver og hviletid

**Norsk** · [English](README.en.md)

Gratis Android-app med åpen kildekode som hjelper lastebilsjåfører å holde oversikt over **kjøre- og hviletid** etter EU-forordning 561/2006 og **arbeidstid** etter den norske forskriften om arbeidstid for sjåfører (FATS).

- Ingen reklame, ingen sporing og ingen konto.
- Alle data lagres kun lokalt på telefonen.
- På norsk og engelsk. Flere språk tas gjerne imot (se [Oversette](#oversette)).
- Lisensiert under GNU GPL v3.

> **Merk:** Appen er et hjelpemiddel. Den erstatter ikke fartsskriveren i bilen, og det er alltid fartsskriveren og regelverket som gjelder.

## Om navnet

EAB er initialene til Evald Atle Bekkenes, som jobbet mange år i transportbransjen, fra Norske Godslinjer til Bring. Appen er laget til minne om ham.

## Status

Appen er klar til testing, og publisering er i gang.

| Steg | Innhold | Status |
|---|---|---|
| 1 | Rammeverk: Android-prosjekt, tema, fire faner, CI | Ferdig |
| 2 | Regelmotor for EU 561/2006 og FATS, med tester | Ferdig |
| 3 | Appen etter designprototypen (Oversikt, Logg, Regler, Oppsett), med knapp for ukehvile / fri | Ferdig |
| 4 | Testing og publisering: oppdatering i appen, F-Droid (søknad på vei), Google Play senere | Pågår |

Sjåføren registrerer aktivitet med knappene **Kjøring**, **Arbeid**, **Disponibel** og **Pause / hvile**. Appen leser ikke sjåførkortet.

Valgfritt kan **Automatisk med GPS** slås på under Oppsett. Da bytter appen til Kjøring når bilen har kjørt over ca. 10 km/t en liten stund, og når bilen har stått stille i 3 minutter spør den om du jobber eller har pause (svaret gjelder fra da bilen stoppet). Appen gjetter ikke. Knappene overstyrer alltid: velger du pause eller hvile mens bilen er i fart, for eksempel på ferge, bytter appen ikke tilbake før bilen har stått stille. Bare farten brukes; posisjonen lagres ikke og forlater aldri telefonen.

## Faner

- **Oversikt** – aktivitetsknapper, nedtelling til neste påkrevde pause (4t 30m kjøring eller 6t arbeid), kjøretid, arbeidstid (FATS), pauser og hvile, og brudd siste 28 dager med artikkel 12-merknad.
- **Logg** – tidslinje 00–24 for valgt dag, hendelser (kan justeres eller slettes) og historikk for 28 dager.
- **Regler** – søkbar oversikt over regelverket og hvilken regelversjon appen bruker.
- **Oppsett** – firma, sjåfør, bilder, forhåndsvarsel 30 og 15 min før grensene, Automatisk med GPS, FATS av/på (for sjåfører som ikke jobber i Norge) og språk.

## Tillatelser

| Tillatelse | Hvorfor |
|---|---|
| Varsler | Forhåndsvarsel før pause, og spørsmål ved stopp når GPS-automatikk er på |
| Alarmer og påminnelser | Så varslene kommer på minuttet (valgfritt) |
| Posisjon (kun når GPS-automatikk er på) | For å lese farten. Lagres ikke |
| Forgrunnstjeneste | Holder GPS-automatikken i gang mens skjermen er av |
| Internett (bare GitHub-versjonen) | Se etter ny versjon på GitHub. Ingen data sendes med |

Nettet brukes bare til oppdateringssjekken: appen henter `versjon.json` fra utgivelsen `utvikling` på GitHub. Er det en nyere versjon, åpner «Oppdater» nedlastingen av APK-en i nettleseren, og Android installerer den derfra. Appen har ikke tillatelse til å installere apper selv, fordi Google Play Protect blokkerer apper som har det. Sjekken kan slås av under Oppsett.

Appen har to varianter: `github` (med oppdatering i appen) og `fdroid` (uten oppdateringssjekk og uten nettilgang). Det er `fdroid`-varianten F-Droid bygger. Beskrivelser, ikon og skjermbilder til F-Droid ligger i `fastlane/metadata/android/`.

Data lagres i appens private mappe: aktivitetene i `aktiviteter.json`, innstillingene med DataStore og bildene som filer. Sikkerhetskopiering er slått av.

## Oversette

Alle tekster i appen ligger i `app/src/main/res/values/strings.xml` (engelsk, standard når telefonen har et språk appen ikke kan) og `values-nb/strings.xml` (norsk bokmål). Nytt språk: kopier `values/strings.xml` til `values-xx/strings.xml`, oversett, og legg språket til i `Sprak.Stottede` (`app/src/main/java/io/github/bekkenes/eab/sprak/Sprak.kt`). Se [README.en.md](README.en.md#translating) for en oppskrift på engelsk.

Regelmotoren lager ikke tekst selv: bruddene kommer som `Bruddmelding`, og appen skriver dem på valgt språk.

## Bygge selv

Krever JDK 17 og Android SDK (enklest via Android Studio).

```sh
./gradlew assembleGithubDebug
```

APK-en havner i `app/build/outputs/apk/github/debug/`. GitHub Actions setter `-Peab.byggnummer=<byggnummer>`, som blir `versionCode`, slik at hvert bygg er nyere enn det forrige. Hver push og pull request bygges også automatisk i GitHub Actions, og APK-en kan lastes ned fra byggeresultatet.

Skjermbildene til nettsiden tas på en emulator i GitHub Actions med oppdiktede eksempeldata (`.github/workflows/skjermbilder.yml`), på norsk og engelsk (`en-*.png`), og legges på grenen `skjermbilder`.

## Teknologi

Kotlin, Jetpack Compose og Material 3. Se [docs/arkitektur-regelmotor.md](docs/arkitektur-regelmotor.md) for planlagt arkitektur for regelmotoren.

## Nettside

Nettsiden [eabapp.no](https://eabapp.no) ligger i `site/`, med engelsk versjon i `site/en/`. Forsiden velger språk automatisk (`nettside-worker/index.js`). Se [docs/nettside.md](docs/nettside.md) for oppsett med Cloudflare.

## Lisens

Copyright © 2026 Thomas Bekkenes og bidragsytere.

Dette programmet er fri programvare: du kan distribuere og/eller endre det under vilkårene i [GNU General Public License versjon 3](LICENSE).
