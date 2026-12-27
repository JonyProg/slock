# sLock UI/UX Design System (OLED Obsidian)

> [!IMPORTANT]
> Eigene Design-Sprache ausschließlich für **sLock** — keine Übernahme von Estilo/Loro Light-Mode-Guidelines.

---

## 1. Kernprinzipien
- **Stealth & OLED-First:** Reines `#000000` für das aktive Sperr-Overlay, damit OLED-Pixel komplett abgeschaltet bleiben (minimaler Akkuverbrauch, maximale Diskretion im Fitnessstudio).
- **Minimalismus & Ruhe:** Keine Überladung, klare Hierarchie, großzügiger Weißraum (bzw. Schwarzraum), einhändig bedienbar.
- **Taktile Präzision:** Subtile Haptik (`EFFECT_TICK` / `EFFECT_CLICK`) und dezente Lichtakzente statt lauter Neon-Effekte.

---

## 2. Farbpalette (Tokens)

| Token | Hex | Verwendung |
| :--- | :--- | :--- |
| `OledBlack` | `#000000` | Aktiver Sperrbildschirm, Adaptive Icon Background |
| `ObsidianBg` | `#0A0C12` | Haupt-App-Hintergrund (Setup & Einstellungen) |
| `SurfaceCard` | `#131722` | Cards, Floating Menu Background |
| `SurfaceElevated` | `#1B2030` | Aktive Auswahl / gedrückte Zustände |
| `HairlineBorder` | `#1E2433` | Feine `1dp` Umrandungen |
| `TextPrimary` | `#EDF2FA` | Primäre Überschriften, Uhrzeit |
| `TextSecondary` | `#8C96A8` | Beschreibungen, Hinweise, Datum |
| `AccentCyan` | `#38BDF8` | Primärer Lichtakzent (Eclipse-Ring, aktiver Lock-Status) |
| `AccentIndigo` | `#6366F1` | Sekundärer Gradient-Akzent |
| `DangerRed` | `#EF4444` | Schließen- / Beenden-Aktion |
| `SuccessMint` | `#34D399` | Erteilte Berechtigung / aktiver Status |

---

## 3. Pixel-10-inspirierte Sperrbildschirm-Uhr
- **Zweizeilig gestapelte Uhrzeit:** Stunden (`HH`) oben, Minuten (`mm`) direkt darunter (`~108sp`, schlankes `sans-serif-light`, leicht enges Line-Spacing, dezentes Platinweiß `#C9D3E3` / abgedunkelt je nach OLED-Dimmung).
- **Dezentes Datum:** Direkt unter den Minuten (`"So., 27. Dez."`, `~16sp`, `55%` Alpha).
- **Burn-In-Schutz:** Sanfte deterministische Minuten-Drift via `BurnInShiftCalculator` (±10dp X, ±14dp Y).

---

## 4. Launcher Icon Style (Geschwister-App-Familie)
- Reiner `#000000` / `#080A0F` Hintergrund
- Zentrale, stark reduzierte Silhouette ohne Text innerhalb der Android Adaptive Icon Safe Zone (`66 / 108`)
- Automatisierte Generierung via `scripts/generate_app_icons.py`
