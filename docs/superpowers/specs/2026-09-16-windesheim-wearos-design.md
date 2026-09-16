# Windesheim op je pols – Wear OS app (design spec)

Datum: 2026-09-16 · Status: concept, wacht op review van Silke
Prototype: `design/prototype/index.html` (open via `python3 -m http.server` in die map)

## 1. Doel

Wear OS-app voor Pixel Watch 4 (Wear OS 6, Material 3 Expressive) die in één blik toont:

1. Welke lessen je vandaag hebt, waar (lokaal) en van wie (docent).
2. Voor de **eerste les**: hoe laat je van huis moet, welke trein/bus, hoe lang lopen naar het station.
3. Voor de **laatste les**: welke trein/bus je haalt na de les, en of je nu moet vertrekken.

Alles in dynamische wijzerplaatkleuren, met expressieve motion.

## 2. Databronnen

### 2.1 Rooster (Windesheim iCal)

- URL-patroon: `https://ical.windesheim.nl/api/Rooster-v10?culture=en&key=<GUID>`
- Alleen de GUID is gebruikersspecifiek. De app slaat dus alleen de **key** op, niet de hele URL.
- Formaat: standaard iCalendar, `VEVENT` per les. Gebruikte velden:
  - `DTSTART`/`DTEND` (TZID Europe/Amsterdam)
  - `LOCATION` → lokaal, bijv. `T4.03` (leeg bij vrije dagen)
  - `SUMMARY` → lesnaam, bijv. `BC1 1.2a , .` (trailing ` , .` strippen)
  - `CATEGORIES` → klascode, bijv. `ICTBC1c`
  - `DESCRIPTION` → regels `Room:`, `Class:`, `Teacher(s):`, `OE/EvL/UoE:` (module | code). Docent en module komen **alleen** hieruit.
- Hele-dag-events zonder tijd (`College free`, `Christmas holiday`) tonen als "vrije dag", nooit als les.
- Refresh: bij app-open indien ouder dan 30 min, plus WorkManager-job elke 6 uur. Cache in Room/DataStore zodat de app offline werkt.

### 2.2 Reisinformatie (NS API)

- Product **Reisinformatie API** op apiportal.ns.nl; header `Ocp-Apim-Subscription-Key`.
- `GET /reisinformatie-api/api/v3/trips` met `fromStation`/`toStation` (of `originLat/Lng` + `destinationLat/Lng` voor deur-tot-deur incl. bus), `dateTime`, `searchForArrival`.
- Gebruikte responsevelden per `trips[].legs[]`: `origin.name`, `origin.plannedDateTime`, `origin.actualDateTime`, `origin.plannedTrack`, `origin.actualTrack`, `product.categoryCode` (IC / SPR / BUS), `direction`, `cancelled`, `transfers`, `plannedDurationInMinutes`.
- NS-key zit in de app (BuildConfig, niet in git). Rate limit: max 1 request/s; app cachet reisadvies 2 min.

### 2.3 Looptijd naar station

- Zonder Google Directions API (kosten, extra key). Berekening: hemelsbrede afstand × 1.3 (straatfactor) / 4.8 km/u, afgerond naar boven.
- Bekende vaste waarde: Windesheim Campus ↔ station Zwolle ≈ 700 m ≈ 9 min. Gebruiker kan looptijd per station overschrijven in Instellingen.
- Startpunt ochtend: laatst bekende GPS-locatie van het horloge (of thuisstation als geen fix). Startpunt middag: campus-coördinaat.

### 2.4 Reislogica

| Moment | Berekening |
|---|---|
| Eerste les (start S) | Zoek reis met `searchForArrival=true`, aankomst Zwolle ≤ S − loop(campus) − 5 min marge. Toon "Vertrek thuis om …" = vertrektijd trein − loop(thuis→station). |
| Laatste les (eind E) | Zoek reis met vertrek ≥ E + loop(campus→Zwolle). Toon eerste haalbare + 2 alternatieven. Countdown "vertrek over X min" = (vertrek trein − loop) − nu. |
| Bus | Deur-tot-deur-advies via lat/lng levert buslegs; toon als alternatief-kaart met tertiary-kleur. |

Melding (optioneel, aan/uit in Instellingen): 10 min voor het moment dat je moet gaan lopen.

## 3. Schermen (zie prototype)

1. **Vandaag (home)** – eerste item is een **schermvullende hero**: gebogen TimeText, datum, grote ring (236 dp) met countdown naar volgende les (of "les bezig" met voortgang), lokaal + lesnaam eronder, springende chevron onderin als scroll-hint. Daarna in dezelfde `TransformingLazyColumn`: lijst lessen (verleden gedimd, huidige in primaryContainer, laatste les gemarkeerd), reiskaart "Naar huis", chips Week / Instellingen. EdgeButton "Reis plannen" verschijnt pas zodra de hero uit beeld is.
2. **Les detail** – lokaal groot (displayLarge), tijd, naam, docent, klas, onderwijseenheid, gebouw/verdieping (afgeleid uit lokaalcode: `T4.03` → gebouw T, 4e verdieping).
3. **Reis** – countdown, loop-leg, trein-leg (IC/SPR badge, vertraging in error-kleur, spoor), bus-alternatief, latere opties, EdgeButton Vernieuwen.
4. **Trein detail** – actuele vertrektijd, vertraging, spoor groot (numeralExtraLarge), richting, aankomst thuis, advies "nu vertrekken?".
5. **Week** – verticale `TransformingLazyColumn` ma–vr. Per dag een `ListSubHeader`-achtige separator (dot + dagnaam + lijn + datum/aantal; vandaag in primary), reisregel in tertiary boven en onder de lessen, compacte leskaarten, "Geen lessen" bij vrije dag.
6. **Instellingen** – Rooster koppelen, thuisstation, schoolstation + looptijd, vertrekmelding (switch), dynamische kleur (switch).
7. **Rooster koppelen** – twee opties:
   - *Sleutel typen*: Wear `RemoteInput` (toetsenbord, dicteren, of "typ op telefoon"-handoff van Gboard). Alleen de GUID.
   - *Via telefoon*: `OpenOnPhoneDialog` + companion-intent; telefoon-app ontvangt de gedeelde iCal-link via share-sheet en stuurt de key via Wearable DataLayer.
8. **Bevestiging** – `ConfirmationDialog`-stijl: "175 lessen geladen · ICTBC1c".

Terug = swipe-to-dismiss (systeem) of EdgeButton "Terug".

## 4. Material 3 Expressive – toepassing

- **Thema**: `MaterialTheme(colorScheme = dynamicColorScheme(context) ?: brandScheme, motionScheme = MotionScheme.expressive())`. Brand-fallback: seed-hue 265 (Windesheim-blauw is te fel; paars-blauw leest beter op zwart).
- **Kleurrollen**: primary = EdgeButton/ring/actieve items; primaryContainer = huidige les en gekozen trein; tertiary(Container) = reis/bus-acties; error = vertraging; surfaceContainer(Low/High) = kaarten; achtergrond zwart.
- **Typografie**: Roboto Flex. `arcMedium` TimeText, `displayLarge` lokaal, `numeralExtraLarge` spoor/countdown (tabular), `titleMedium` lesnaam, `labelMedium` meta, `bodyLarge` detailwaarden.
- **Componenten**: `AppScaffold` + `ScreenScaffold` (TimeText + ScrollIndicator automatisch), `TransformingLazyColumn` voor alle lijsten, `EdgeButton` (Large) voor de hoofdactie, `Card`/`TitleCard`, `SwitchButton`, `ListHeader`, `CircularProgressIndicator` voor de ring, `ConfirmationDialog`, `OpenOnPhoneDialog`.
- **Motion**: shape-morphing op druk (hoekradius 26→14 dp), items schalen/vervagen langs de schermrand én krimpen horizontaal naar de koorde-breedte van de cirkel (`TransformingLazyColumn` + custom `TransformationSpec`), zodat kaarten zichtbaar in de ronde rand passen, ring vult met emphasized easing, pagina's schuiven met fade + scale, pop-animatie op bevestiging.
- **Rond scherm**: content 30 dp zijmarge, bovenste 82 px vrij voor TimeText, onderste item eindigt boven de EdgeButton.

## 5. Architectuur (Kotlin, single-module + companion)

```
wear/
  data/ical/     IcalClient (Ktor) · IcalParser · LessonRepository (Room cache)
  data/ns/       NsClient · TripMapper · TravelRepository
  data/settings/ SettingsStore (DataStore: icalKey, homeStation, schoolStation, walkMinutes, notifyEnabled, dynamicColor)
  domain/        TodayPlanner (eerste/laatste les + reisadvies) · WalkTimeCalculator
  ui/            theme/ · today/ · lesson/ · travel/ · week/ · settings/ · link/
  work/          RefreshWorker · DepartureAlarmWorker
  tile/          (fase 2) TodayTile met 3-slot layout
phone/ (fase 2)  ShareReceiverActivity → DataLayer "icalKey"
```

- Compose for Wear OS Material 3 (`androidx.wear.compose:compose-material3` 1.5+), Horologist voor DataLayer + Ambient.
- Geen eigen backend. Alle calls rechtstreeks vanaf het horloge (Wi-Fi/LTE of via telefoon-proxy).

## 6. Foutafhandeling

- iCal onbereikbaar → toon cache met label "bijgewerkt 3 u geleden"; bij lege cache: koppelscherm.
- Ongeldige key (HTTP 4xx of 0 events) → foutdialog "Sleutel niet herkend", terug naar invoer.
- NS API fout/limiet → reiskaart toont "Reisadvies niet beschikbaar" + Vernieuwen; countdown blijft op basis van laatste bekende advies.
- Geen GPS-fix → gebruik thuisstation-looptijd uit instellingen.

## 7. Testen

- Unit: IcalParser (echte feed als fixture, incl. hele-dag-events en ` , .`-suffix), TripMapper, TodayPlanner (eerste/laatste les, marge, geen lessen, les bezig), WalkTimeCalculator.
- UI: Compose screenshot-tests per scherm op 384 px en 456 px (41/45 mm).
- Handmatig: Pixel Watch 4 emulator (Wear OS 6, API 36) + fysiek toestel voor dynamische kleur en RemoteInput.

## 8. Buiten scope (nu)

Cijfers, roosterwijzigingen-push, meerdere kalenders, Tile/complication (fase 2), iOS.

## 9. Open vragen voor Silke

1. Thuisstation: Amersfoort Centraal is een aanname in het prototype. Welk station is het echt?
2. Alleen NS-trein, of ook bus vanaf de campus (halte Campus, lijn 1)? Bus vereist deur-tot-deur-advies via lat/lng.
3. Companion-telefoonapp meteen bouwen (fase 1) of eerst alleen sleutel typen op het horloge?
