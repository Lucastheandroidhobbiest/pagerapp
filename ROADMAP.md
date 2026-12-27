# Pager App – ROADMAP & Projektvision

**Sidst opdateret:** 2026-12-26  
**Status:** Aktiv udvikling – skiftet fra nødalarm (112/SMS) til lokal, semi-ægte **Service- & Opgave-Pager** til Lucas og folk han kender.

---

## 1. Vision & Formål
Pager App er en **"for sjov, men semi-ægte og brugbar" servicetjeneste** til lukkede rammer (Lucas, familie og venner).  
Appen har **ingen 112-opkald, ingen nød-SMS og ingen GPS-sporing** – de ting hører til rigtige nødsystemer.

I stedet forvandler appen dine eksisterende Android-enheder til en komplet lokal kontrolcentral og pager-tjeneste med **0 kr. i serverdrift**:

| Enhed | Model | Rolle i Pager App |
| :--- | :--- | :--- |
| **Tablet** | Samsung Galaxy Tab A11 (`SM_X130`) | **Central Hub (Kontrolcentral)** – opret grupper, vælg instanser/personer, skriv opgaver og følg live status. |
| **Telefon** | Samsung Galaxy S25 (`SM_S931B`) | **Pager-modtager** – modtager opgaver live over lokalt Wi-Fi, giver pager-alarm og sender reaktioner tilbage. |

---

## 2. Netværk & Forbindelse
- **100% lokalt Wi-Fi (0 kr. i drift):**
  - Tabletten starter automatisk en lokal **Pager Hub TCP-server** (port `8765`) + **UDP-opdagelsesbeacon** (port `8766`) + Android **NSD** (`_pagerhub._tcp.`).
  - Telefonen finder automatisk tabletten på samme Wi-Fi inden for 1–2 sekunder (med manuel IP-forbindelse som fallback).
  - Live tovejs-synkronisering (NDJSON): Opgaver sendes øjeblikkeligt fra Tablet → Telefon, og reaktioner sendes øjeblikkeligt tilbage fra Telefon → Tablet.

---

## 3. Udviklingsundtagelse for Pager-lyd 🔇➡️🔔
Da appen udvikles i rammer, hvor høje pager-lyde kan forstyrre andre:
- **Udviklingstilstand (Lydløs Pager)** er slået **TIL som standard**.
- Under udvikling reagerer telefonen med en **tydelig visuel, blinkende pager-alarm** (uden lyd og uden støjende vibration, medmindre brugeren selv slår det til).
- Den **rigtige pager-lyd** (syntetiseret klassisk pager-bib-sekvens via `AudioTrack`) samt **vibration** er bygget helt færdige og kan slås til/fra med én kontakt direkte på Pager-skærmen, når man er et sted, hvor det må larme.

---

## 4. Funktioner & Milepæle

### Fase 1: Grundlæggende Tablet Hub ↔ Telefon Pager (2026-12-26)
- [x] Fjern al gammel 112-, SMS-, kontakt- og GPS-kode samt unødvendige tilladelser.
- [x] Automatisk rollevalg (Tablet = **Central Hub**, Telefon = **Pager**) med mulighed for manuelt skift.
- [x] **Tablet Central Hub:**
  - [x] Opret og administrer **Grupper** (helt tomme tekstfelter uden tvungen standardtekst).
  - [x] Administrer **Instanser / Personer** (både live-forbundne telefoner og manuelt oprettede personer) og tilknyt dem til grupper.
  - [x] Vælg modtager: **Hel gruppe**, **enkelt instans i en gruppe** eller **udvalgte enkeltpersoner**.
  - [x] Skriv **Opgave** (titel, beskrivelse, prioritet: `Normal` / `Haster`) og send live.
  - [x] Live **Opgave-oversigt** med status pr. opgave og reaktioner fra modtagere.
- [x] **Telefon Pager:**
  - [x] Automatisk Wi-Fi-opdagelse af Tablet Hub + manuel IP-mulighed.
  - [x] Profilopsætning (eget navn + gruppevalg synkroniseret fra Hub, helt tomme felter fra start).
  - [x] Visuel blinkende pager-alarm (udviklingstilstand lydløs som standard) + toggle for ægte pager-lyd og vibration.
  - [x] Hurtige reaktioner tilbage til Hub: **Modtaget**, **I gang**, **Færdig**, **Kan ikke** + valgfrit kort svar.
- [x] Enhedstests (protokol, lokal TCP Hub↔Client, opgave-routing) + fuld byggetest + live gennemgang på både Galaxy Tab A11 og Galaxy S25 (opgave sendt over Wi-Fi, lydløs visuel alarm + live reaktion tilbage på tabletten).

### Fase 2: Fremtidige udvidelser (efter din test og feedback)
- [ ] Valgfri **Galaxy Watch 8**-udvidelse til håndleds-notifikationer og hurtig "Modtaget"-reaktion.
- [ ] Lydpakker til pageren (klassisk 90'er bip, kort dobbelt-bip, blid klokke).
- [ ] Lokal QR-kode til nem APK-deling med venner og familie på samme Wi-Fi.

---

## 5. Regler for udviklingen (Lucas Guidelines)
1. **Ingen gendannet standardtekst i tekstfelter:** Alle tekstfelter starter tomme (`""`) og forbliver tomme, når de ryddes.
2. **Intet uønsket indhold:** Ingen påtvungne dummy-kontakter eller tilfældige grupper.
3. **Ingen GitHub-push uden godkendelse:** Al kode testes først af Lucas på hans egne enheder før `git commit` / `git push`.
