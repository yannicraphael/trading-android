# UI- und Compose-Standards

Ablage im Repo: `docs/ui-standards.md`. Wird aus `CLAUDE.md` referenziert.

## Allgemein (für alle Apps)

- **Light und Dark Mode:** Farbrollen zentral im Theme definieren. Farbe ist nie das einzige Signal, sondern wird mit Vorzeichen, Icon oder Text kombiniert.
- **Thumb-Zone:** Häufige Aktionen (z. B. Erfassen, Filtern, Speichern) liegen im unteren Bildschirmbereich und sind mit einer Hand erreichbar.
- **Touch-Targets:** Jedes interaktive Element ist mindestens `48.dp x 48.dp` gross.
- **Listen und FAB:** Listen haben unten genug Abstand, damit der schwebende Button keine Inhalte verdeckt.
- **Schnelle Erfassung:** Neue Einträge brauchen möglichst wenige Taps: Fokus direkt im ersten Feld, passende Tastatur, sinnvolle Standardwerte, klare Fehlerhinweise.
- **Zustände:** Jeder Screen hat definierte Lade-, Leer- und Fehlerzustände.
- **Zahlen in Tabellen und Listen:** Verwende `fontFeatureSettings = "tnum"`, `maxLines = 1`, `softWrap = false`, damit Ziffern bündig untereinander stehen.

## Finanz-Apps (nur wenn die App mit Geld arbeitet)

- **Beträge:** Immer mit `tnum`, im Format `CHF 1'234.50`. Auch Prozentwerte und Krypto-Werte.
- **Semantische Farben:** Einnahmen, Ausgaben und Budget-Status bekommen feste Farben aus dem Theme, jeweils kombiniert mit Vorzeichen, Icon oder Text.
- **Schnelle Buchung:** Der Betrag hat direkt den Fokus, mit Zahlen-Keypad.
