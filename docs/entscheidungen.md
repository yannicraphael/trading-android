# Entscheidungen

## 2026-12-24: Phase 0, Grundgerüst

- **Versionsnummer:** GitHub Actions setzt den `versionCode` auf die Anzahl Commits auf `main`. So steigt er bei jedem Release von selbst (harte Regel 4). Die Historie von `main` darf deshalb nie gekürzt werden.
- **Signierung:** Der Keystore liegt nur in den GitHub Secrets und bei Yannic, nie im Repo. Fehlen alle vier Secrets, wird kein Release erstellt.
- **Kein Cloud-Backup:** Das automatische Android-Backup ist ausgeschaltet, weil die Daten nur lokal auf dem Gerät liegen sollen.
- **Mindestversion:** Android 8.0 (`minSdk 26`), weil es ab dort Adaptive Icons gibt und keine zweite Icon-Variante nötig ist. `[ASSUMPTION]`
- **Launcher-Icon:** Rahmen und dunkler Rand der Vorlage sind entfernt, weil Android die Form selbst zuschneidet. Der Chart ist unverändert und liegt im sichtbaren Bereich. `docs/assets/chartcraft-icon.png` bleibt das Original.

## 2026-12-24: Implementation Brief v1

- **Brief ohne Audit:** Es gibt noch keine Screens zum Prüfen. Yannics Auftrag ersetzt deshalb das Audit aus Phase 1.
- **Gültig mit dem Merge des Briefs:** Navigation, Farben, neue Dependencies, Datenmodell und Sicherung gemäss Tabelle E1 bis E5 in `docs/brief-chartcraft-v1.md`. Die Kursdaten für Quiz und Simulator (E6) sind noch offen.
- **Reihenfolge:** Datenbank und Sicherung kommen vor Quiz und Simulator, damit der Lernstand von Anfang an geschützt ist.
