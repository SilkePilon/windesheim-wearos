# Windesheim op je pols

A Wear OS 6 app for the Google Pixel Watch (and other Wear OS 5+ watches) that shows your
Windesheim timetable on your wrist: today's classes with room and teacher, the whole week, and
NS train advice for getting to your first class and home after your last one, including the
walk to the station.

Built with Compose for Wear OS **Material 3 Expressive**, dynamic colour from your watch face,
no companion phone app and no backend: the watch talks directly to the Windesheim iCal feed and
the NS API.

| Today | Week | Travel |
|---|---|---|
| ![Today](design/screenshots/01-home.png) | ![Week](design/screenshots/06-week.png) | ![Travel](design/screenshots/04-travel.png) |

## Install (users)

1. Download the latest `windesheim-wearos-<version>.apk` from the
   [Releases](../../releases) page.
2. Enable developer options on the watch: Settings → System → About → tap *Build number* 7×.
   Then Settings → Developer options → enable **ADB debugging** and **Wireless debugging**.
3. Pair and install from a computer with [adb](https://developer.android.com/tools/releases/platform-tools):

   ```bash
   adb pair <watch-ip>:<pair-port>      # code shown on the watch under Wireless debugging → Pair new device
   adb connect <watch-ip>:<port>
   adb install windesheim-wearos-<version>.apk
   ```

4. Open the app on the watch → **Instellingen** → **Rooster koppelen** → **Sleutel typen** and
   enter the key from your Windesheim iCal link.

### Where do I find my iCal key?

In the Windesheim rooster app / [Windesheim rooster website](https://roosters.windesheim.nl),
choose *Rooster as iCal* (agenda-koppeling). You get a link like

```
https://ical.windesheim.nl/api/Rooster-v10?culture=en&key=6015c61d-105f-48ca-aabc-d160903aa30e
```

Only the part after `key=` (the GUID) is needed. The app stores just that GUID on the watch.
Pasting the whole link also works: the app extracts the GUID.

### Settings

- **Thuisstation**: your home station (used for the NS advice).
- **Loop campus → Zwolle**: walking minutes from the campus to Zwolle station (default 9).
- **Vertrekmelding**: notification 10 minutes before you need to start walking.
- **Wijzerplaatkleur**: follow the watch face colours (dynamic colour) or use the built-in theme.

## Build from source (developers)

Requirements: JDK 17, Android SDK with `platforms;android-37.0` and `build-tools;37.0.0`
(command-line tools are enough, no Android Studio needed).

```bash
git clone https://github.com/SilkePilon/windesheim-wearos.git
cd windesheim-wearos
cat > local.properties <<EOF
sdk.dir=/path/to/Android/Sdk
NS_API_KEY=<your NS Reisinformatie API key>
EOF
./gradlew :wear:testDebugUnitTest      # unit tests
./gradlew :wear:installRelease         # build + install on the connected watch (needs release signing, see below)
```

- **NS API key**: register at <https://apiportal.ns.nl>, subscribe to the product
  *Reisinformatie API* and copy the subscription key. Without it the app works, but the travel
  screen shows "Reisadvies niet beschikbaar".
- **Release signing** is required for release builds. Set `RELEASE_STORE_FILE`,
  `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD` in `local.properties`
  (or as environment variables). Without them every release task (`assembleRelease`,
  `installRelease`, `bundleRelease`) fails instead of silently signing with the debug key. To
  test a release build locally without the keystore, opt in explicitly:
  `./gradlew :wear:installRelease -PallowDebugSigningForRelease=true`. Never publish an APK built
  that way: anyone has the debug key, so it cannot prove the APK came from you.
- **Debug builds** are slow on a watch (no R8, Compose debug overhead). Always test performance
  with `installRelease`.
- Developer shortcut (debug builds only): set the iCal key without typing on the watch:

  ```bash
  adb shell am start -n nl.silkepilon.windesheim/.MainActivity --es ical_key <GUID>
  ```

### Project layout

```
wear/src/main/kotlin/nl/silkepilon/windesheim/
  domain/   iCal parser, TodayPlanner, TravelPlanner, WalkTime   (pure Kotlin, unit-tested)
  data/     Ktor clients (Windesheim iCal, NS trips), JSON cache, DataStore settings
  ui/       Compose for Wear OS Material 3 screens and components
  work/     background refresh + departure notification
design/     clickable HTML prototype (design/prototype), reference screenshots
docs/       design spec and implementation plan
```

## Releases and CI

Creating a GitHub **release** (tag like `v0.2.0`) runs
[`.github/workflows/release.yml`](.github/workflows/release.yml), which builds the release APK,
runs the unit tests and attaches `windesheim-wearos-<tag>.apk` to the release. Configure these
repository secrets:

| Secret | Required | Purpose |
|---|---|---|
| `NS_API_KEY` | yes, for travel advice | baked into the APK as `BuildConfig.NS_API_KEY` |
| `RELEASE_KEYSTORE_BASE64` | yes | `base64 -w0 release.jks`; the workflow fails without it |
| `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` | yes | keystore credentials |

Check the key algorithm and size of the keystore with
`keytool -list -v -keystore release.jks` (look at *Signature algorithm name* and *Subject Public
Key Algorithm*). APK signing (v2/v3) only supports RSA, EC and DSA keys; Android has no
post-quantum signing option yet.

### The NS API key is public

`NS_API_KEY` is compiled into the APK as `BuildConfig.NS_API_KEY`, so anyone who downloads the
APK can extract it (for example with `apktool` or `strings`). Keep it out of the repository
(`local.properties` is git-ignored; CI reads it from the `NS_API_KEY` secret) and treat it as
public once a release is out. The options:

- **Accept it.** NS Reisinformatie keys are free and rate-limited per key; the worst case is
  someone using up your quota. Rotate the key at <https://apiportal.ns.nl> if that happens.
- **Proxy it.** Put a small server-side proxy in front of `gateway.apiportal.ns.nl` (for example
  on a homelab, behind an ingress) that adds the key, and point the app at the proxy. The key
  then never ships in the APK, at the cost of running and securing that endpoint.

The workflow can also be started manually (*Actions → Release APK → Run workflow*), which
uploads the APK as a workflow artifact instead.

## Privacy

The app stores your iCal GUID and settings on the watch only. It requests coarse location once,
to estimate the walk from where you are to your home station in the morning; nothing is sent
anywhere except the requests to `ical.windesheim.nl` and `gateway.apiportal.ns.nl`.

## License

MIT
