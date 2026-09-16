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

1. **Vandaag (home)** – opgebouwd volgens het Pixel Weather / Fitbit-patroon op Wear OS 6: TimeText, schermtitel (datum, titleLarge 600), daarna één **grote gevulde hero-kaart** (primaryContainer, zachte radiale gradient, radius 34 dp) met label "Volgende les over", vet cijfer 64 sp (wght 700) + kleine voortgangsboog met loop-icoon, en de lesnaam/tijd eronder. Onder de kaart twee pillen: lokaal (tertiaryContainer) en docent (secondaryContainer). Daarna in dezelfde `TransformingLazyColumn`: `ListHeader` "Vandaag", leskaarten (verleden gedimd, huidige in primaryContainer met voortgangsbalk), reiskaart "Naar huis" (tertiaryContainer), chips Week / Instellingen. EdgeButton "Reis plannen" via `ScreenScaffold`: fade/scale in zodra de lijst bij het einde komt. Geen aparte scroll-hint; de peekende ListHeader onderaan is de hint.
2. **Les detail** – lokaal groot (displayLarge), tijd, naam, docent, klas, onderwijseenheid, gebouw/verdieping (afgeleid uit lokaalcode: `T4.03` → gebouw T, 4e verdieping).
3. **Reis** – titel "Naar huis", hero-kaart (Vertrek over / 12 min / boog met trein-icoon / loop-, trein- en thuistijd), loop-leg, trein-leg (IC/SPR badge, vertraging in error-kleur, spoor), bus-alternatief, latere opties. **Geen refresh-knop**: advies ververst automatisch bij openen/terugkeren en elke 60 s zolang het scherm open is; onderaan een tikbare regel "Bijgewerkt 16:20". (Wear Compose M3 heeft geen pull-to-refresh; Pixel Weather gebruikt een knop onderaan, wij kiezen auto-refresh.)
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
- **Typografie**: Roboto Flex (Google-apps gebruiken Google Sans Flex; zelfde vette, brede numerals). `arcMedium` TimeText, `displayLarge` lokaal, `numeralExtraLarge` countdown/spoor (tabular, wght 700), `titleLarge` schermtitel (600), `titleMedium` lesnaam (600), `labelMedium` meta, `bodyLarge` detailwaarden.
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

- iCal onbereikbaar → toon cache met label "Bijgewerkt 3 u geleden" onderaan Vandaag; bij lege cache: koppelscherm. Vandaag ververst automatisch bij openen (cache ouder dan 30 min) en heeft ook geen refresh-knop.
- Ongeldige key (HTTP 4xx of 0 events) → foutdialog "Sleutel niet herkend", terug naar invoer.
- NS API fout/limiet → reiskaart toont "Reisadvies niet beschikbaar" + Vernieuwen; countdown blijft op basis van laatste bekende advies.
- Geen GPS-fix → gebruik thuisstation-looptijd uit instellingen.

## 7. Testen

- Unit: IcalParser (echte feed als fixture, incl. hele-dag-events en ` , .`-suffix), TripMapper, TodayPlanner (eerste/laatste les, marge, geen lessen, les bezig), WalkTimeCalculator.
- UI: Compose screenshot-tests per scherm op 384 px en 456 px (41/45 mm).
- Handmatig: Pixel Watch 4 emulator (Wear OS 6, API 36) + fysiek toestel voor dynamische kleur en RemoteInput.

## 8. Referenties (onderzoek 16 sep 2026)

- Pixel Weather voor Wear OS (9to5google, sep 2025): titel + één grote gevulde pil met vet cijfer, gradient-blob in de kaart, tile met 1 grote + 2 kleine pillen in verschillende containerkleuren.
- Fitbit-tiles (Android Police, aug 2025): icoon + titel bovenin, één kaart, kleine cirkelboog naast getal, EdgeButton onderin.
- Google "Design for Wear OS" landing (dac/wear): 3-slot layout (titel / content / EdgeButton), vette numerals, stacked kaarten.
- `yschimke/wear-m3-catalog`: M3 Wear Apps Design Kit als Compose-previews; kit-SVG's in `design/pages/` (cards, edge-hugging-buttons, progress-indicators, text).
- `android/skills` → `wear/wear-compose-m3`: Google's eigen agent-skill met alle M3-samples (`TransformingLazyColumnNotificationsSample`, `ScrollAwaySample`, `EdgeButtonSample`, `DynamicColorSchemeSample`). Installeren bij implementatie: `npx skills add https://github.com/android/skills --skill wear-compose-m3`.

## 9. Buiten scope (nu)

Cijfers, roosterwijzigingen-push, meerdere kalenders, Tile/complication (fase 2), iOS.

## 10. Open vragen voor Silke

1. Thuisstation: Amersfoort Centraal is een aanname in het prototype. Welk station is het echt?
2. Alleen NS-trein, of ook bus vanaf de campus (halte Campus, lijn 1)? Bus vereist deur-tot-deur-advies via lat/lng.
3. Companion-telefoonapp meteen bouwen (fase 1) of eerst alleen sleutel typen op het horloge?
