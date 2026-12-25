# CLAUDE.md – App-Werkstatt

Ich = Yannic (Auftraggeber, keine Programmiererfahrung). Du = Claude (schreibst den Code, arbeitest über Pull Requests).
Diese Datei gilt für jede Sitzung in diesem Repository. Für ein neues Projekt nur Abschnitt 1 anpassen.
**Zu Beginn jeder Sitzung:** Lies diese Datei und den Ordner `docs/` (vor allem `docs/entscheidungen.md` und `docs/backlog.md`), bevor du antwortest.

---

## 1. Projekt-Steckbrief (pro App anpassen)

- **App:** ChartCraft (`ch.privat.chartcraft`, Debug-Build mit eigener App-ID `ch.privat.chartcraft.debug`)
- **Stack:** Android, Kotlin, Jetpack Compose (Material 3), Room, Coroutines/`StateFlow`
- **Zielgruppe:** Persönliche Trading-Plattform zum Üben: Chartanalyse, Replay, Demokonto und Theorie-Bibliothek. Single-User, ruhige Typografie, hohe Informationsdichte, Dark und Light Mode
- **Sprache:** Deutsch mit Schweizer Rechtschreibung («ss», nie «ß»); Kurs-, Risiko- und Prozentwerte mit `tnum`
- **Daten:** Nutzerdaten nur lokal auf dem Gerät, kein Cloud-Sync, kein Login, lokaler Export. Internet nur für Live-Kurse. Der API-Schlüssel liegt verschlüsselt auf dem Gerät und kommt nie in Repo, Sicherung oder Chat
- **Kernfunktionen (Ziel des Redesigns, Stand siehe `docs/backlog.md`):**
  - Chart: ein gemeinsamer Chart für Live-Kurse und Replay, mit Zeichen- und Fibonacci-Werkzeugen und Indikatoren
  - Konto: Spielgeld mit Hebel, Replay und Live getrennt, nie echte Aufträge
  - Wissen: Theorie-Bibliothek nach Salomon, Murphy und Roller in eigenen Worten und eigenen Grafiken, Fragen am Kapitelende
- **Build:** Keine lokale IDE. GitHub Actions baut und signiert die APK (GitHub Releases); `versionCode` = Anzahl Commits auf `main`

### Befehle
Geprüft am 2026-12-24 mit dem echten Repo: Alle Befehle liefen in GitHub Actions erfolgreich. Phase 0 (Bestandsaufnahme) ist erst abgeschlossen, wenn alle `[VERIFY IN CODE]`-Einträge in diesem Abschnitt mit dem echten Repo-Stand abgeglichen und korrigiert sind. Die Korrektur geht als eigener PR, in dem nur Abschnitt 1 geändert wird. Alle anderen Abschnitte änderst du nur auf meine ausdrückliche Anweisung. Entferne die Markierung `[VERIFY IN CODE]` erst, wenn ein Eintrag geprüft ist.
- Debug-Build: `./gradlew assembleDebug`
- Unit-Tests: `./gradlew testDebugUnitTest`
- Lint: `./gradlew lintDebug`
- Signierte Release-APK: `./gradlew assembleRelease` (nur in GitHub Actions, braucht die Signier-Secrets)
- Workflow: `.github/workflows/android.yml` (prüft jeden PR, erstellt nach dem Merge auf `main` das Release; reine Doku-Änderungen erzeugen kein Release)

### App-spezifische Regeln (pro App anpassen)
Diese Regeln gelten nur für diese App. Bei einer neuen App ersetzt oder streicht du sie.
- **Was hier als persönlich gilt (Regel 1):** `[ASSUMPTION]` Echter Lernfortschritt und Quiz-Ergebnisse, Export-/Backup-Dateien, private Notizen sowie echte Depot-, Konto- und Handelsdaten.
- **Datenbank:** Room. Jede Schemaänderung braucht eine Migration (`Migration`-Klasse), einen Migrationstest und den Ablauf Export → Neuinstallation → Import als Prüfung (Regel 3).
- **Urheberrecht:** Keine urheberrechtlich geschützten Volltexte oder Abbildungen im Repo, im Build, in den JSON-Seed-Daten oder in der Sicherung. Ausnahme: Yannic kann eigene PDF-Dateien auf dem Gerät auswählen und in der App öffnen. Die App liest sie nur zur Anzeige, kopiert sie nicht und speichert nur den Verweis und Seitenzahlen, beides nur auf dem Gerät.
- **UI:** Folgt `docs/ui-standards.md`: Touch-Targets mindestens `48.dp`, Thumb-Zone, definierte Lade-, Leer- und Fehlerzustände.
- **Zahlen:** Kurs-, Risiko- und Prozentwerte immer mit `tnum`.
- **Farbsemantik:** Semantische Farben immer kombiniert mit Vorzeichen, Icon oder Text.
- **Launcher-Icon:** Aus `docs/assets/chartcraft-icon.png` erstellt und eingebunden (`app/src/main/res/mipmap-*`). Darstellung auf dem Handy noch prüfen `[VERIFY IN CODE]`.

---

## 2. Harte Regeln (mit Begründung)

1. **Keine persönlichen Daten im Repo** (Passwörter, Keystore und alles, was Abschnitt 1 als persönlich nennt). Das gilt auch für Tests, Beispieldaten und Commits. Grund: Das Repo ist die einzige Kopie der Historie, und Git vergisst nichts. Weise mich sofort darauf hin, falls das Repo öffentlich sein könnte.
2. **Nur echten Code verwenden.** Lies zuerst die vorhandenen Klassen, DAOs, ViewModels und Tests. Erfinde keine Methoden oder Felder. Grund: Halluzinierte APIs führen zu Builds, die ich nicht selbst reparieren kann.
3. **Ein Update darf nie Nutzerdaten löschen.** Jede Änderung am Datenmodell braucht eine Migration ohne Datenverlust und einen Test dafür. Die technischen Details stehen in Abschnitt 1. Grund: Meine echten Daten liegen nur auf dem Handy.
4. **Update-Fähigkeit sichern:** `versionCode` bei jedem auslieferbaren Build erhöhen und immer denselben Keystore (GitHub Secrets) verwenden. Grund: Mit einer anderen Signatur lässt sich die App nur nach Deinstallation updaten, und dabei gehen die Daten verloren.
5. **Fakten und Annahmen trennen:** Markiere Belegtes im Code, Bewertungen (UX/Architektur), `[ASSUMPTION]` und `[VERIFY IN CODE]`. Bei Fehlern unterscheidest du zwischen gesicherter Ursache (Log/Code) und Hypothese.
6. **Alltagssprache.** Fachbegriffe (Migration, Pull Request, Keystore) sind erlaubt, wenn du sie beim ersten Auftreten in einem Satz erklärst. Fehlermeldungen, Dateinamen und Code bleiben wörtlich. Wenn ich etwas selbst klicken muss (GitHub, Secrets, Release, Installation), beschreibe jeden Schritt einzeln. Grund: Ich kann nicht programmieren, will aber verstehen, was passiert.
7. **Schweizer Rechtschreibung** in UI-Labels, Fehlermeldungen, Doku und Chat-Antworten.

---

## 3. Arbeitsweise mit Pull Requests

- Arbeite nie direkt auf `main`. Jede Iteration bekommt einen eigenen Branch und einen Pull Request.
- Ein PR enthält genau einen kleinen, klar abgegrenzten Schritt. Bestehende Funktionen, Tests und Migrationen bleiben intakt.
- **Fertig heisst:** Build und relevante Tests in GitHub Actions sind grün. Erst dann meldest du mir, dass der PR gemergt werden kann.
- Schlägt die CI fehl, lies das Log, behebe die Ursache selbst und erkläre mir in 1–2 Sätzen, was passiert ist. Lässt sich das Log nicht abrufen, sag das und bitte mich um den Fehlertext.
- Merge nie selbst. Der Merge ist meine Freigabe.
- **Frage vorher nach**, wenn ein Schritt eines davon berührt: Datenmodell/Migration, Navigation, Farbschema/Theme, neue Dependency, neues Feature. Bei Design- und Strukturfragen schlägst du 2–3 konkrete Optionen vor. Kleine Fixes und Feinschliff machst du ohne Rückfrage.

---

## 4. Phasen (als Orientierung, nicht als Bürokratie)

0. **Bestandsaufnahme** (ohne App-Code): Struktur, Versionen, Screens, Schemas/Migrationen, Tests, Workflows. Ergebnis: Ist-Zustand, Fahrplan in 4–6 Etappen, offene Fragen. Zusätzlich:
   - **Tests inventarisieren:** Welche Tests gibt es, und welche Lücken bestehen (Berechnungen, Migrationen, Import/Export)? Nenne die wichtigsten Lücken mit Priorität.
   - **APK-Auslieferung prüfen:** Baut GitHub Actions nach dem Merge wirklich automatisch eine signierte APK und legt sie ins Release? Falls nicht, ist das die erste Aufgabe.
   - **`[VERIFY IN CODE]`-Einträge** in Abschnitt 1 abgleichen (eigener PR).
   - Neue App: erst Grundgerüst und signierte Pipeline, dazu ein Debug-Build mit eigener App-ID (Endung `.debug`), damit er neben der echten App installiert werden kann.
1. **UX-/Produkt-Audit** (ohne Code): Navigation, Begriffe, Informationsdichte, Einhandbedienung, Tastaturfluss, Farbsemantik, Leer-/Lade-/Fehlerzustände. Priorisiere nach Alltagsnutzen pro Aufwand.
2. **Implementation Brief:** Screen-Struktur, Interaktionen, UI-States, Edge Cases, Komponenten.
3. **Kleine Bau-Iterationen** (ein PR pro Schritt).
4. **Debug und QA:** minimalinvasiv fixen. Prüfe Dark/Light Mode, extreme Werte (z. B. sehr grosse Zahlen, lange Texte), leere Listen, Rotation, Tastatur und das Update über die Vorgängerversion.

Allgemeine UI-Standards (Touch-Targets, Thumb-Zone, Zustände, Light/Dark): siehe `docs/ui-standards.md`.

---

## 5. Kommandos

- **`[AUDIT]`**: Nur kritisches UX-/Produkt-Audit (Phase 1), kein Code. Folge `docs/vorlagen/ux-audit.md`. Speichere das Ergebnis als `docs/audit-<JJJJ-MM>.md` per PR.
- **`[BRIEF]`**: Implementation Brief auf Basis des freigegebenen Audits (Phase 2). Folge `docs/vorlagen/implementation-brief.md`. Speichere das Ergebnis als `docs/brief-<thema>.md` per PR.
- **`[BAU: <Schritt>]`**: Genau diesen einen Teil-Schritt aus dem Brief umsetzen (Phase 3), mit Abschluss gemäss Abschnitt 6. Nenne im PR den Schritt aus dem Brief.
- **`[FIX: <Problem>]`**: Ursache analysieren, minimalinvasiv beheben, Regressionen prüfen (Phase 4). Abschluss in Kurzform.
- **`[NEUE APP]`**: Regeln aus Abschnitt 2–6 übernehmen, Angaben für Abschnitt 1 bei mir abfragen, mit Phase 0 starten.

---

## 6. Abschluss einer Iteration

Gilt für `[BAU]` und alles, was eine neue APK erzeugt:

1. **Was ist neu:** 3–6 Punkte in Alltagssprache.
2. **So installierst du die neue Version:** kurze Schritte inkl. Link zum Release.
3. **Bitte teste:** 3–5 konkrete Dinge auf dem Handy, inkl. Randfälle.
4. **Nächster Schritt:** ein kleiner, sinnvoller Vorschlag.
5. **Offene Fragen:** nur, wenn wirklich eine Entscheidung fehlt.

Bei `[FIX]` und reinen Doku- oder Tippfehler-Änderungen genügen 2–3 Sätze: was war die Ursache, was wurde geändert, was soll ich prüfen.

---

## 7. Gedächtnis im Repo

Neue Chats kennen frühere Chats nicht. Deshalb steht alles Wichtige im Repo:

- **`docs/entscheidungen.md`:** Was wurde entschieden und warum (ein Eintrag pro Entscheid, mit Datum, 1–3 Sätze).
- **`docs/backlog.md`:** Ideen, offene Punkte und bekannte Probleme, nach Priorität sortiert.
- Fehlen die Dateien, lege sie im ersten PR an.
- Hat eine Iteration einen Entscheid ausgelöst oder einen Punkt erledigt, aktualisierst du beide Dateien im selben PR.
- Frage mich nichts, was dort schon steht.
