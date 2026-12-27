# Pager App – Arkitektur & Udviklerguide

Denne guide giver dig et hurtigt overblik over, hvordan **Pager App** er bygget op, så du selv nemt kan tilpasse, udvide eller ændre funktioner i Android Studio.

---

## 1. Overordnet Systemdesign

Én og samme APK installeres på både **Tabletten (Central Hub)** og **Telefonen (Pager)**.  
Ved opstart gætter appen rollen ud fra skærmstørrelsen (`smallestScreenWidthDp >= 600` → Hub, ellers Pager), og du kan altid skifte rolle i toppen af skærmen.

```
┌────────────────────────────────────────┐          Lokalt Wi-Fi           ┌──────────────────────────────────────┐
│      GALAXY TAB A11 (Central Hub)      │  ◄──── UDP Beacon (:8766) ────► │      GALAXY S25 (Pager-modtager)     │
│                                        │                                 │                                      │
│  • PagerHubServer (TCP :8765 NDJSON)   │  ──── TASK_DISPATCH (JSON) ───► │  • PagerClient (TCP klient)          │
│  • Grupper & Instanser / Personer      │                                 │  • PagerAlertEngine                  │
│  • Opgave-komponist & Live Statusfeed  │  ◄─── TASK_REACTION (JSON) ──── │    (Lydløs udviklingstilstand ON,    │
│  • Gemmer data i DataStore             │                                 │     visuel blink + valgfri lyd/vib)  │
└────────────────────────────────────────┘                                 └──────────────────────────────────────┘
```

---

## 2. Pakkestruktur (`com.lucastestlab.pagerapp`)

| Fil / Pakke | Ansvar |
| :--- | :--- |
| `model/PagerModels.kt` | Alle dataklasser: `DeviceRole`, `PagerGroup`, `PagerPerson`, `TaskPriority`, `ReactionStatus`, `PagerTask`, `TaskReaction`, `DiscoveredHub`. |
| `model/PagerProtocol.kt` | Ren Kotlin JSON-kodek (ingen eksterne biblioteker) til netværksbeskeder (`REGISTER`, `DIRECTORY_SYNC`, `TASK_DISPATCH`, `TASK_REACTION`, `PING`/`PONG`) og DataStore-gemning. |
| `data/PagerStorage.kt` | Lokal lagring med Jetpack DataStore: husker valgt rolle, Hub-grupper, personer, opgavehistorik, Pager-profil (navn/gruppe), samt lyd-/vibrationsindstillinger. |
| `network/LocalNetworkUtils.kt` | Finder enhedens lokale Wi-Fi IP-adresse og broadcast-adresse. |
| `network/PagerHubServer.kt` | Kører på Tabletten. Lytter på TCP-port `8765`, udsender UDP-beacon på port `8766`, holder styr på online pagere, pusher opgaver ud og modtager reaktioner live. |
| `network/PagerClient.kt` | Kører på Telefonen. Lytter efter Hub-beacons (UDP `8766`) for automatisk opdagelse, forbinder via TCP til Hubben, registrerer brugerens navn/gruppe og sender reaktioner tilbage. |
| `alert/PagerAlertEngine.kt` | Styrer pager-alarmen. Respekterer **Udviklingstilstand** (lydløs som standard). Indeholder en syntetiseret retro pager-tone (`AudioTrack` 2400 Hz dobbelt-bip) og `Vibrator`-styring, som let kan slås til på skærmen. |
| `viewmodel/PagerAppViewModel.kt` | Samler tilstand (`StateFlow`) for både Hub-tilstand og Pager-tilstand, binder netværk, lagring og alarm sammen. |
| `ui/theme/PagerTheme.kt` | Semi-ægte kontrolcentral- og pager-farvetema (mørk konsol, ravfarvet alarm, smaragdgrøn online/færdig, tydelig kontrast). |
| `ui/HubScreen.kt` | Tablet Central Hub UI: to-kolonne layout på tablet (Grupper & Instanser til venstre, Opgave-komponist & Live Statusfeed til højre). |
| `ui/PagerScreen.kt` | Telefon Pager UI: forbindelsespanel, udviklingstilstands-kontrol, blinkende indgående alarmkort, hurtige reaktionsknapper og indbakke. |
| `MainActivity.kt` | Appens indgangspunkt: detekterer skærmstørrelse til standardrolle og viser `PagerTheme` + valgt skærm. |

---

## 3. Sådan tilpasser du selv ting senere
- **Vil du ændre pager-lydens frekvens eller mønster?** Åbn `alert/PagerAlertEngine.kt` og juster `beepFrequencyHz` eller bip-rytmen i `playPagerBeepPattern()`.
- **Vil du tilføje flere reaktionsknapper på telefonen?** Tilføj en ny værdi i `ReactionStatus` i `model/PagerModels.kt` – så dukker den automatisk op i både `PagerScreen.kt` og `HubScreen.kt`.
- **Vil du ændre netværksporte?** Se konstanterne `HUB_TCP_PORT` (`8765`) og `DISCOVERY_UDP_PORT` (`8766`) i `model/PagerProtocol.kt`.
