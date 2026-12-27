# sLock UI/UX Design System (OLED Obsidian · Pixel 10 Flagship)

> [!IMPORTANT]
> Eigene Design-Sprache ausschließlich für **sLock** — keine Übernahme von Estilo/Loro Light-Mode-Guidelines.

---

## 1. Kernprinzipien
- **Stealth & OLED-First:** >95 % reines `#000000` auf dem Sperrbildschirm (OLED-Pixel abgeschaltet, minimaler Akkuverbrauch).
- **Dual-Contrast-Sichtbarkeit:** Der schwebende **Eclipse Orb** und das **Obsidian Command Dock** bleiben sowohl auf tiefschwarzem YouTube (`#000000`) als auch auf weißen Apps (`#FFFFFF`) gestochen scharf sichtbar.
- **Taktile Präzision:** Subtile Haptik (`EFFECT_TICK` / `EFFECT_CLICK`), `tnum`-Ziffern ohne Springen, einhändig fehlerfrei treffbar.

---

## 2. Farbpalette (Tokens)

| Token | Hex | Verwendung |
| :--- | :--- | :--- |
| `OledBlack` | `#000000` | Aktiver Sperrbildschirm, Adaptive Icon Background |
| `ObsidianBg` | `#0A0C12` | Haupt-App-Hintergrund |
| `SurfaceCard` | `#131722` | Cards |
| `SurfaceDock` | `#F00D111B` | Glassmorphic Obsidian Command Dock |
| `SurfaceElevated` | `#1B2030` | Aktive Auswahl / gedrückte Zustände |
| `HairlineBorder` | `#1E2433` | Feine `1dp` Umrandungen |
| `TextPrimary` | `#EDF2FA` | Primäre Überschriften, Uhrzeit |
| `TextSecondary` | `#8C96A8` | Beschreibungen, Hinweise, Datum |
| `AccentCyan` | `#38BDF8` | Primärer Lichtakzent (Eclipse-Ring, CTA) |
| `AccentCyanDeep` | `#0EA5E9` | Gradient-Ende für primäre Aktionen |
| `AccentIndigo` | `#6366F1` | Sekundärer Gradient-Akzent |
| `WarnAmber` | `#F59E0B` | Letzte 10 s der El-Rhino-Satzpause |
| `OvertimeRose` | `#FB7185` | Negative Überzeit nach Ablauf der El-Rhino-Satzpause |
| `DangerRed` | `#EF4444` | Beenden / Schließen |
| `SuccessMint` | `#34D399` | Erteilte Berechtigung / Satzpause beendet |

---

## 3. Floating Eclipse Orb & Obsidian Command Dock
- **Orb (`64dp` Canvas / `52dp` sichtbar):** 5 Schichten (Dual-Kontrast-Halo aus dunklem Schatten + Cyan-Indigo-Korona, `0.75dp` Isolations-Hairline `#D904060A`, `2.6dp` 135° Gradient-Ring `#A5F3FC → #38BDF8 → #6366F1 → #818CF8`, Obsidian-Glass-Kern + Specular-Arc, `22dp` Platin-Keyhole-Emblem `ic_eclipse_keyhole`). Idle-Alpha nie `< 0.90f`.
- **Dock (`196dp` breit, `24dp` Radius):** Vertikale Glass-Card mit Gradient-Hairline, Outside-Tap-to-Dismiss, Fade/Scale/Slide-Animation (`175ms` / `115ms`), 3 klare Einträge (*Sperren*, *Einstellungen*, *Beenden*).

---

## 4. Sperrbildschirm-Zonen & Adaptive Helligkeit
- `13% – 22%`: **El Rhino Satzpause-Kapsel** (`46dp`, Mini-Ring + `21sp tnum` + `PAUSE`/`BEREIT`/`ÜBERZEIT`, zählt nach `00:00` nahtlos negativ weiter z. B. `-00:15` in Coral-Rose `#FB7185`, passiv).
- `26% – 66%`: **Pixel-10-Uhr** (`118sp`, `tnum`, `sans-serif-light` / Weight 250, `10dp` Row-Gap, Burn-In-Drift, Eclipse-Orbit mit Dual-Stroke-Glow).
- `66% – 100%`: Reines `#000000` (Edge-to-Edge inkl. Systemleisten & Display-Cutout).
- **Adaptive Lux-Kurve (`Sensor.TYPE_LIGHT`):**
  - `< 5 lux` (Nacht): Helligkeit `0.05`, Uhr-Alpha `120`
  - `5 – 40 lux` (Gedimmt): Helligkeit `0.14`, Uhr-Alpha `172`
  - `40 – 300 lux` (Fitnessstudio): Helligkeit `0.28`, Uhr-Alpha `224`
  - `> 300 lux` (Hell): Helligkeit `0.52`, Uhr-Alpha `252`
