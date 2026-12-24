# Vorlage: UX-Audit (Phase 1)

Ablage im Repo: `docs/vorlagen/ux-audit.md`. Wird vom Kommando `[AUDIT]` verwendet.
Ergebnis: Datei `docs/audit-<JJJJ-MM>.md`, per PR. Es wird noch kein Code geändert.

## Auftrag

Prüfe die App als kritischer Android-UX- und Produkt-Auditor (Jetpack Compose, Material 3). Liefere konkrete, umsetzbare Befunde, priorisiert nach Nutzen pro Aufwand. Keine Design-Floskeln.

## Input

- App-Angaben: Abschnitt 1 der `CLAUDE.md`
- Code im Repo (Screens, Navigation, Theme, ViewModels)
- Screenshots von mir (Light und Dark Mode), falls angehängt
- Mein Ziel für dieses Audit (steht in meinem Auftrag)

## Regeln

- Bewerte nur, was im Repo oder in den Screenshots sichtbar ist. Alles andere markierst du als «nicht im Input sichtbar» oder `[VERIFY IN CODE]`.
- Hinterfrage bestehende Entscheidungen aktiv und ehrlich, auch wenn sie von mir stammen.
- Bewerte nach Tap-Anzahl, Thumb-Zone, Informationsdichte und Umsetzbarkeit in Compose.
- Überwiegend Stichpunkte und Tabellen, präzise und direkt.
- Erfinde keine Details zu Screens oder Code.

## Kriterien

1. Informationsarchitektur und Navigation
2. Benutzerfluss und Mobile Usability (Thumb-Zone, Einhandbedienung)
3. Layout, Visual Hierarchy, Lesbarkeit, Accessibility
4. Farbkonzept, Material 3, Dark Mode
5. Dateneingabe (Geschwindigkeit und Reibung beim Erfassen)
6. Übersicht/Dashboard, Statistiken, Leer-/Fehlerzustände, Performance-Wahrnehmung, Konsistenz der Komponenten

## Ausgabeformat

### 1. Zusammenfassung
Maximal 10 wichtigste Befunde, priorisiert.

### 2. Audit
Pro Befund:
- Befund (mit betroffenem Kriterium)
- Warum problematisch, und welche Auswirkung
- Konkrete Lösung
- Priorität: Critical / High / Medium / Low

### 3. Prüfung bestehender Entscheidungen
Tabelle mit den Spalten: Entscheidung | Einschätzung (Behalten / Anpassen / Verwerfen) | Begründung (Fokus: Geschwindigkeit, Einhandbedienung, Klarheit) | Bessere Alternative

### 4. Neues UX-Konzept (Skizze)
- Navigation und Screen-Struktur (NavigationBar, TopAppBar, FAB/Quick-Add, Gesten)
- Kern-Flows, vor allem das Erfassen mit möglichst wenigen Taps
- Übersicht, Analysen und Einstellungen

Nicht in diesem Schritt: Kotlin-Code, Design-Tokens, detaillierte Screen-Pläne. Das folgt im Brief (Phase 2), nach meiner Freigabe der Befunde.

Gib mir am Ende 2–3 Entscheidungen zur Auswahl, die ich treffen muss, bevor es mit dem Brief weitergeht.
