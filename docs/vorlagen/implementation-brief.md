# Vorlage: Implementation Brief (Phase 2)

Ablage im Repo: `docs/vorlagen/implementation-brief.md`. Wird vom Kommando `[BRIEF]` verwendet.
Ergebnis: Datei `docs/brief-<thema>.md`, per PR. Es wird noch kein App-Code geändert.

## Auftrag

Erstelle auf Basis des freigegebenen Audits (`docs/audit-<JJJJ-MM>.md`) ein vollständiges, direkt umsetzbares Briefing für Kotlin/Jetpack Compose. Es soll später Schritt für Schritt per `[BAU]` umgesetzt werden können, ohne Rückfragen.

## Input

- App-Angaben und App-spezifische Regeln: Abschnitt 1 der `CLAUDE.md`
- UI-Standards: `docs/ui-standards.md`
- Freigegebene Befunde und meine Entscheide aus dem Audit
- Code im Repo

## Regeln

- Präzise, technisch konkret, umsetzungsorientiert. Keine Design-Prosa.
- Stichpunkte, Tabellen, ASCII-Wireframes, Kotlin-Signaturen.
- Pro Screen und Komponente: Zustände (Loading/Skeleton, Empty, Populated, Error) und Edge Cases (lange Werte, grosse Listen, Rotation, Dark Mode).
- Offene Annahmen als `[ASSUMPTION]`, ungeprüfte Code-Stellen als `[VERIFY IN CODE]`.
- Abweichungen von `docs/ui-standards.md` nennst du ausdrücklich.

## Ausgabeformat

### 1. Leitplanken
- Paket-Struktur und Einbindung von Theme und Tokens in Compose
- State-Management (unidirektionaler Datenfluss, `StateFlow`/UI-State, Fokus- und Tastaturverhalten)
- Regeln für Zahlendarstellung, semantische Farben, Touch-Targets und Erreichbarkeit mit einer Hand

### 2. Design-System-Tokens
Konkrete Kotlin-Definitionen:
- `ColorScheme` (Light und Dark, inkl. semantischer Farben der App)
- `Typography` (inkl. `tnum` für Zahlen)
- Abstände, Formen, Erhöhungen (`Dp`-Werte im 4dp/8dp-Raster)
- Komponenten-Richtlinien (Cards, Buttons/FAB, Eingabefelder, `ModalBottomSheet`, Navigation)

### 3. Screen-Spezifikationen
Pro Screen:
- Ziel und Layout (kompakter ASCII-Plan)
- Interaktionen, Gesten und Tap-Budget
- UI-Zustände und Edge Cases

### 4. Wiederverwendbare Composables und State-Verträge
Kotlin-Signaturen und UI-State-Datenklassen für die Kernkomponenten, mit korrekter Verwendung der Tokens.

### 5. Umsetzungspaket
Nummerierte, kleine Schritte, jeder Schritt = ein PR (siehe `[BAU]`):
- **Schritt 1 ist immer: Design-Tokens und Theme einführen**, ohne sichtbare Änderung an den Screens.
- Danach: Quick Wins, Kern-Flows, Feinschliff und Reports.
- Pro Schritt: Ziel, betroffene Dateien, Akzeptanzkriterien, Risiken (Datenmodell? Migration?).
- Checkliste für Review und visuelle Prüfung: Light/Dark, Zahlenausrichtung, Thumb-Zone, keine Regressionen.
