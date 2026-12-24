# Implementation Brief: ChartCraft v1

Stand: 2026-12-24. Grundlage: Auftrag von Yannic, `CLAUDE.md` Abschnitt 1, `docs/ui-standards.md`, `docs/vorlagen/implementation-brief.md`, Icon `docs/assets/chartcraft-icon.png`.

**So liest du dieses Dokument:** Kapitel 0 und 5 sind für Yannic. Die Kapitel 1 bis 4 sind die technische Vorgabe für die späteren `[BAU]`-Schritte.

**Belegstand**
- **Im Code vorhanden:** `MainActivity` mit einem Startbildschirm, Material-3-Standardfarben, ein Test, Workflow, Icon. Keine Navigation, keine Datenbank, kein ViewModel.
- **Kein Audit:** Die Vorlage verlangt ein freigegebenes Audit. Es gibt noch keine Screens zum Prüfen, darum ersetzt der Auftrag vom 2026-12-24 das Audit.
- **Geprüft:** Der Code in 4.1 wurde kompiliert und mit den Beispielen aus 4.2 ausgeführt. Die Farbkontraste in 2.2 sind berechnet.
- **Nicht geprüft:** Alle Compose-Codeblöcke sind Vorgaben und noch nie gebaut worden `[VERIFY IN CODE]`.

---

## 0. Entscheide, die der Merge freigibt

| Nr. | Thema | Entscheid | Alternativen |
|---|---|---|---|
| E1 | Navigation | Untere Leiste mit 4 Tabs: **Theorie, Quiz, Simulator, Fortschritt** | Startseite mit Kacheln (ein Tap mehr pro Aufgabe); Seitenmenü (oben links, einhändig schlecht erreichbar) |
| E2 | Farben | Dark Slate, Cyan als Bedienfarbe, Grün, Rot und Amber nur mit fester Bedeutung | Farben aus dem Handy-Hintergrund: verworfen, die Bedeutung würde schwanken |
| E3 | Neue Bausteine (Dependencies) | Navigation, ViewModel für Compose, JSON-Leser, Room samt Codegenerator, Testhilfen für Room | Keine Chart-Bibliothek: Der Chart wird selbst gezeichnet, weil Zeichenwerkzeuge und verdeckte Zukunft volle Kontrolle brauchen |
| E4 | Datenmodell | Room speichert nur deine Nutzerdaten. Theorie, Fragen und Übungen liegen als JSON in der App | Alles in Room: jede Textkorrektur bräuchte eine Migration |
| E5 | Sicherung | Unverschlüsselte JSON-Datei. Import ergänzt und löscht nie | Verschlüsselt mit Passwort: Passwort vergessen heisst Daten verloren |
| E6 | Simulator-Kurse | Künstlich erzeugte Übungs-Charts `[ASSUMPTION]`, siehe offene Frage | Echte historische Kurse |

**Offene Frage (nötig vor Schritt 10):** künstliche oder echte Kurse? Empfohlen sind künstliche. Echte Kursdaten haben meist Lizenzbedingungen, und das Repo ist öffentlich (Stand 2026-12-24). Nachteil: Künstliche Charts wirken sauberer als der echte Markt. Darum enthalten sie bewusst Fehlausbrüche und unklare Situationen.

**Nicht in v1:** Live-Kurse, Broker-Anbindung, Positionsgrössen in CHF, Gebühren, eigene Karten, Erinnerungen, Tablet-Layout, automatische Mustererkennung.

---

## 1. Leitplanken

### 1.1 Paket-Struktur

Ein Modul `app`, Pakete unter `ch.privat.chartcraft`:

```text
ui/theme/        ChartCraftTheme, Color, Type, Dimens
ui/components/   NumberText, StateContainer, TopicChip, RuleChecklist …
ui/chart/        CandleChart, ChartViewport, Zeichenebene
ui/navigation/   Routen, untere Leiste
feature/theory/  feature/quiz/  feature/simulator/  feature/progress/
domain/          reine Rechenlogik ohne Android (4.1)
data/content/    liest JSON aus assets/content/
data/user/       Room, Export, Import
```

- `domain/` importiert weder Android noch Compose. So laufen die Tests schnell auf GitHub.
- Dependencies werden von Hand in einem `AppContainer` verbunden. Keine DI-Bibliothek in v1.
- Versionen werden im jeweiligen Schritt aktuell nachgeschlagen und in `gradle/libs.versions.toml` eingetragen.

### 1.2 State-Management

- Unidirektional: `ViewModel` hält `StateFlow<UiState>`, der Screen sendet Aktionen. Sammeln mit `collectAsStateWithLifecycle()`.
- Jeder Screen hat eine zustandslose Variante `XyScreen(state, onAction)` für Previews und Tests.
- Rotation: Zustand liegt im ViewModel. Prozessende: IDs in `SavedStateHandle`, Fortschritt in Room.
- **Verdeckte Zukunft:** Der `UiState` des Simulators enthält nur aufgedeckte Kerzen. Achsen, Zoom und Beschreibungstexte werden nur daraus berechnet. So kann die Oberfläche nichts verraten.
- **Tastatur:** Texteingabe gibt es nur bei SL und TP. `KeyboardType.Decimal`, SL erhält zuerst den Fokus, «Weiter» springt zu TP, «Fertig» schliesst die Tastatur. Komma und Punkt sind erlaubt. Die Leiste mit dem Hauptknopf bleibt über der Tastatur (`imePadding()`).

### 1.3 Zahlen

| Wert | Format | Beispiel |
|---|---|---|
| Kurs | 2 Nachkommastellen, Tausender mit `'` | `1'234.50` |
| Prozent | Vorzeichen, 1 Nachkommastelle, festes Leerzeichen | `+2.4 %`, `−0.8 %` |
| Fibonacci-Niveau | 1 Nachkommastelle, kein Vorzeichen | `61.8 %` |
| Verhältnis R:R | Risiko immer 1 | `1:2.5` |
| Ergebnis in R | Vorzeichen, 1 Nachkommastelle | `+1.8 R` |
| Fehlt | Halbgeviertstrich, vorgelesen als «kein Wert» | `–` |

- **1 R** ist das geplante Risiko, also der Abstand vom Einstieg zum Stop-Loss.
- Alle Werte laufen durch `NumberText`: `tnum`, `maxLines = 1`, `softWrap = false`.
- Zahlen werden nie stillschweigend abgeschnitten: Zuerst schrumpft die Schrift bis `12.sp`, danach rückt der Wert auf eine eigene Zeile.
- Formatierung mit fest eingestellten Symbolen statt Geräte-Sprache, damit sie überall gleich aussieht. Gerundet wird nur in der Anzeige (`HALF_UP`), nie in der Rechnung. Aus `−0.0` wird `0.0`.

### 1.4 Farbe ist nie allein

| Bedeutung | Farbe | Zweites Signal |
|---|---|---|
| Bullish / Long / Gewinn | Grün | Pfeil nach oben, «Long» oder `+` |
| Bearish / Short / Verlust | Rot | Pfeil nach unten, «Short» oder `−` |
| Steigende Kerze | Grün | Körper **hohl** (nur Umriss) |
| Fallende Kerze | Rot | Körper **gefüllt** |
| Fibonacci | Amber | Linie mit Prozentwert, Cluster als Zone mit Text |
| Richtig / Falsch | Grün / Rot | Häkchen oder Kreuz und Text |
| Technischer Fehler | `error` | Warnsymbol und Text, nie mit «Bearish» gemischt |

### 1.5 Bedienung mit einer Hand

- Jedes Bedienelement mindestens `48.dp x 48.dp`. Anker von Zeichnungen sind sichtbar kleiner, ihre Tippfläche ist trotzdem `48.dp`.
- Hauptaktionen liegen im unteren Drittel. Oben stehen nur Titel, Zurück und seltene Aktionen.
- Listen mit FAB: unten `88.dp` Abstand (FAB `56.dp` plus zweimal `16.dp`), zusätzlich zu den System-Rändern.

### 1.6 Inhalte und Urheberrecht

- Alle Texte in eigenen Worten, auf Basis von branchenüblichem Wissen. Keine Zitate, keine nachgezeichneten Buchgrafiken.
- Themen heissen nach dem Inhalt. Autorennamen erscheinen nicht in der App `[ASSUMPTION]`.
- Muster werden als Wahrscheinlichkeiten beschrieben, nie als Garantie. Trefferquoten nur mit belegter Quelle, sonst gar nicht.
- Unter «Fortschritt» steht: «Lern-App, keine Anlageberatung.»

---

## 2. Design-System-Tokens

### 2.1 Farben

```kotlin
// ui/theme/Color.kt
internal val DarkScheme = darkColorScheme(
    primary = Color(0xFF22D3EE), onPrimary = Color(0xFF06252C),
    primaryContainer = Color(0xFF164E63), onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = Color(0xFFCBD5E1), onSecondary = Color(0xFF1E293B),
    secondaryContainer = Color(0xFF334155), onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFFCBD5E1), onTertiary = Color(0xFF1E293B),
    tertiaryContainer = Color(0xFF334155), onTertiaryContainer = Color(0xFFE2E8F0),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF8C1D18), onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0B1222), onBackground = Color(0xFFE2E8F0),
    surface = Color(0xFF0F172A), onSurface = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFF1E293B), onSurfaceVariant = Color(0xFFA9B6C8),
    surfaceDim = Color(0xFF0B1222), surfaceBright = Color(0xFF2A3850),
    surfaceContainerLowest = Color(0xFF0B1222), surfaceContainerLow = Color(0xFF131C32),
    surfaceContainer = Color(0xFF16203A), surfaceContainerHigh = Color(0xFF1E293B),
    surfaceContainerHighest = Color(0xFF2A3850),
    outline = Color(0xFF74849B), outlineVariant = Color(0xFF334155),
    inverseSurface = Color(0xFFE2E8F0), inverseOnSurface = Color(0xFF0F172A),
    inversePrimary = Color(0xFF0B6680), surfaceTint = Color(0xFF22D3EE),
    scrim = Color(0xFF000000),
)

internal val LightScheme = lightColorScheme(
    primary = Color(0xFF0B6680), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCFFAFE), onPrimaryContainer = Color(0xFF164E63),
    secondary = Color(0xFF475569), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E8F0), onSecondaryContainer = Color(0xFF1E293B),
    tertiary = Color(0xFF475569), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE2E8F0), onTertiaryContainer = Color(0xFF1E293B),
    error = Color(0xFFB3261E), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFF8FAFC), onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE8EEF5), onSurfaceVariant = Color(0xFF475569),
    surfaceDim = Color(0xFFDDE5EE), surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF1F5F9), surfaceContainerHigh = Color(0xFFE8EEF5),
    surfaceContainerHighest = Color(0xFFDDE5EE),
    outline = Color(0xFF64748B), outlineVariant = Color(0xFFCBD5E1),
    inverseSurface = Color(0xFF1E293B), inverseOnSurface = Color(0xFFF8FAFC),
    inversePrimary = Color(0xFF22D3EE), surfaceTint = Color(0xFF0B6680),
    scrim = Color(0xFF000000),
)

/** Farben mit fester Bedeutung. Verwendung nur gemäss 1.4. */
@Immutable
data class TradingColors(
    val bullish: Color, val bullishContainer: Color, val onBullishContainer: Color,
    val bearish: Color, val bearishContainer: Color, val onBearishContainer: Color,
    val fibonacci: Color, val fibonacciContainer: Color, val onFibonacciContainer: Color,
    val chartGrid: Color,
)

internal val DarkTradingColors = TradingColors(
    bullish = Color(0xFF34D399), bullishContainer = Color(0xFF064E3B), onBullishContainer = Color(0xFFA7F3D0),
    bearish = Color(0xFFFD8496), bearishContainer = Color(0xFF881337), onBearishContainer = Color(0xFFFECDD3),
    fibonacci = Color(0xFFFBBF24), fibonacciContainer = Color(0xFF78350F), onFibonacciContainer = Color(0xFFFDE68A),
    chartGrid = Color(0xFF26334A),
)

internal val LightTradingColors = TradingColors(
    bullish = Color(0xFF046C4E), bullishContainer = Color(0xFFD1FAE5), onBullishContainer = Color(0xFF064E3B),
    bearish = Color(0xFFBE123C), bearishContainer = Color(0xFFFFE4E6), onBearishContainer = Color(0xFF881337),
    fibonacci = Color(0xFF92400E), fibonacciContainer = Color(0xFFFEF3C7), onFibonacciContainer = Color(0xFF78350F),
    chartGrid = Color(0xFFE2E8F0),
)
```

### 2.2 Berechnete Kontraste

Ziel nach WCAG AA: Text mindestens 4.5, grafische Elemente mindestens 3.0. Niedrigster Wert über alle fünf Flächen (`background`, `surface`, `surfaceContainer`, `surfaceContainerHigh`, `surfaceContainerHighest`):

| Farbe | Dark | Light |
|---|---|---|
| `onSurface` | 9.6 | 14.0 |
| `onSurfaceVariant` | 5.7 | 6.0 |
| `primary` | 6.5 | 5.1 |
| `bullish` | 6.1 | 5.1 |
| `bearish` | 5.0 | 4.9 |
| `fibonacci` | 7.1 | 5.6 |
| `error` | 6.9 | 5.1 |
| `outline` (nur grafisch) | 3.1 | 3.7 |

Alle Container-Paare (`on…Container` auf `…Container`) liegen bei mindestens 6.8. `chartGrid` und `outlineVariant` sind reine Zierde und tragen nie allein Information.

### 2.3 Typografie, Abstände, Theme

```kotlin
// ui/theme/Type.kt – Systemschrift, ruhige Abstufung
internal val AppTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

@Immutable
data class NumberStyles(
    val large: TextStyle = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    val medium: TextStyle = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
    val small: TextStyle = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
)

// ui/theme/Dimens.kt – Raster 4dp/8dp
object Spacing { val xs = 4.dp; val s = 8.dp; val m = 12.dp; val l = 16.dp; val xl = 24.dp; val xxl = 32.dp }
object Sizes { val touchTarget = 48.dp; val primaryButton = 56.dp; val fabListPadding = 88.dp }
object Elevations { val flat = 0.dp; val raised = 1.dp; val overlay = 3.dp }
internal val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(16.dp),
)

// ui/theme/ChartCraftTheme.kt
private val LocalTradingColors = staticCompositionLocalOf { LightTradingColors }
private val LocalNumberStyles = staticCompositionLocalOf { NumberStyles() }

@Composable
fun ChartCraftTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalTradingColors provides if (darkTheme) DarkTradingColors else LightTradingColors,
        LocalNumberStyles provides NumberStyles(),
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = AppTypography, shapes = AppShapes, content = content,
        )
    }
}

object ChartCraftTheme {
    val trading: TradingColors @Composable @ReadOnlyComposable get() = LocalTradingColors.current
    val numbers: NumberStyles @Composable @ReadOnlyComposable get() = LocalNumberStyles.current
}
```

### 2.4 Komponenten

| Element | Vorgabe |
|---|---|
| Card | `surfaceContainer`, `shapes.medium`, innen `16.dp`, flach. Trennung über Fläche statt Schatten |
| Hauptknopf | `Button`, volle Breite, Höhe `56.dp`, höchstens einer pro Screen |
| Long / Short | Zwei gleich breite Knöpfe, Container-Farben gemäss 1.4, immer Pfeil und Text |
| FAB | `ExtendedFloatingActionButton` mit Text. Nur auf «Theorie» und auf der Übungsliste des Simulators |
| Eingabefeld | `OutlinedTextField`, Fehlertext darunter, Schrittknöpfe `−` und `+` daneben |
| `ModalBottomSheet` | Filter, Zeichenwerkzeuge, Trade-Eingabe. Hauptaktion unten, immer auch per Knopf schliessbar |
| Navigation | `NavigationBar` mit 4 Tabs, Icon **und** Text. In einem laufenden Quiz oder Simulator ausgeblendet |

---

## 3. Screen-Spezifikationen

**Gemeinsame Regeln für alle Screens**

| Zustand | Verhalten |
|---|---|
| Loading | Erst nach 150 ms ein Skeleton in der Form des Inhalts, damit nichts flackert |
| Empty | Ein Satz, was fehlt, und ein Knopf zur Lösung |
| Error | Was ist passiert, was bleibt sicher, Knopf «Nochmals versuchen». Technische Details aufklappbar und kopierbar |

Edge Cases für alle: Schriftgrösse 200 %, Rotation, Light und Dark, TalkBack (Vorlesefunktion), lange deutsche Wörter, System-Navigation mit Gesten und mit Knöpfen.

### 3.1 Theorie und Regelkarten

**Ziel:** Eine Regel in höchstens 3 Taps finden und als Checkliste durchgehen.

```text
┌──────────────────────────────┐  ┌──────────────────────────────┐
│ Theorie                      │  │ ←  Doppeltop                 │
│ (Alle)(Formationen)(Trend)…→ │  │ Formationen · ▼ Bearish      │
│                              │  │ [ Schema-Chart             ] │
│ FORMATIONEN          3 von 8 │  │ Worum geht es?               │
│ ┌──────────────────────────┐ │  │ Zwei Hochs auf ähnlicher …   │
│ │ ▼ Doppeltop            ✓ │ │  │ Checkliste            2 / 5  │
│ │ Umkehr am Hoch           │ │  │ ☑ Vorher ein Aufwärtstrend   │
│ └──────────────────────────┘ │  │ ☑ Zwei ähnliche Hochs        │
│ ┌──────────────────────────┐ │  │ ☐ Bruch der Nackenlinie      │
│ │ ↔ Fakeout                │ │  │ Ungültig, wenn …             │
│ └──────────────────────────┘ │  │ Häufiger Fehler …            │
│            [▶ Weiterlernen]  │  │ [Dazu üben] [✓ Verstanden  ] │
│ Theorie  Quiz  Simulator  F… │  └──────────────────────────────┘
└──────────────────────────────┘
```

**Themen und Karten (Startumfang, 24 Karten `[ASSUMPTION]`)**

| Thema | Karten |
|---|---|
| Formationen, Fakeouts, Gaps (8) | Doppeltop, Doppelboden, Schulter-Kopf-Schulter, Dreiecke, Flagge und Wimpel, Rechteck, Fakeout, Gap-Arten |
| Trend, Volumen, Indikatoren, S&R (7) | Trendstruktur (Hochs und Tiefs), Trendlinie, Unterstützung und Widerstand, Rollentausch, Volumen-Bestätigung, gleitende Durchschnitte, RSI und Divergenz |
| Fibonacci (4) | Swing richtig wählen, Retracement, Extension, Cluster |
| Elliott-Wellen (5) | 5-Wellen-Impuls, A-B-C-Korrektur, Regel 1, Regel 2, Regel 3 |

**Die drei Elliott-Regeln (fachliche Vorgabe)**
1. Welle 2 läuft nie über den Startpunkt von Welle 1 hinaus.
2. Welle 3 ist nie die kürzeste der Wellen 1, 3 und 5.
3. Welle 4 dringt nicht in den Preisbereich von Welle 1 ein. Ausnahme: Diagonalen. Die Ausnahme steht auf der Karte.

**Interaktionen und Tap-Budget**
- Karte öffnen: 1 Tap. Mit Filter: 2 Taps. Filter sind waagrecht scrollbare Chips, Mehrfachauswahl, «Alle» setzt zurück.
- «Weiterlernen» öffnet die erste noch nicht verstandene Karte. Sind alle verstanden, startet der Knopf ein gemischtes Quiz.
- «Verstanden» lässt sich zurücknehmen. Häkchen in der Checkliste gelten nur, solange die Karte offen ist `[ASSUMPTION]`.
- «Dazu üben» startet ein Quiz zum Thema der Karte.

| Zustand | Inhalt |
|---|---|
| Loading | 6 Skeleton-Karten |
| Empty | Filter ohne Treffer: «Keine Karte passt zu diesem Filter.» und «Filter zurücksetzen» |
| Populated | Gruppiert nach Thema, mit Zähler «3 von 8 verstanden» |
| Error | JSON nicht lesbar: «Die Lerninhalte konnten nicht geladen werden. Dein Fortschritt ist nicht betroffen.» |

**Edge Cases:** Titel höchstens 2 Zeilen. Fehlt eine Karte nach einem App-Update, bleibt ihr Fortschritt gespeichert und wird nicht angezeigt. Eine unbekannte Karten-ID im Link führt zur Liste mit einem Hinweis.

### 3.2 Pattern- und Fibonacci-Quiz

**Ziel:** 10 Fragen in rund 5 Minuten, sofortige Auflösung mit Regel.

```text
┌──────────────────────────────┐  ┌──────────────────────────────┐
│ ✕   Frage 3 / 10     ▓▓▓░░░░ │  │ ✕   Frage 3 / 10     ▓▓▓░░░░ │
│ ┌──────────────────────────┐ │  │ [ Chart mit Fortsetzung und  │
│ │   ▯ ▮   ▯                │ │  │   markierter Nackenlinie   ] │
│ │  ▯   ▮ ▯ ▮      Chart    │ │  │ ✕ Nicht richtig              │
│ └──────────────────────────┘ │  │ Richtig: Doppeltop           │
│ Welche Formation siehst du?  │  │ Regel: Der Bruch der         │
│ [ Doppeltop                ] │  │ Nackenlinie bestätigt …      │
│ [ Dreieck                  ] │  │ Warum nicht Dreieck? …       │
│ [ Rechteck                 ] │  │ Regelkarte öffnen ›          │
│ [ Flagge                   ] │  │                              │
│ Weiss ich nicht              │  │ [ Weiter                   ] │
└──────────────────────────────┘  └──────────────────────────────┘
```

**Fragetypen**

| Typ | Aufgabe | Antwort |
|---|---|---|
| `PATTERN` | Formation im Chart erkennen | 4 Auswahlknöpfe |
| `BREAKOUT` | Echter Ausbruch oder Fakeout? Mit Hinweis auf Volumen und Schlusskurs | 2 Auswahlknöpfe |
| `FIB_LEVEL` | Welches Retracement oder welche Extension wurde erreicht? | 4 Auswahlknöpfe |
| `FIB_CLUSTER` | Wo liegt die Zone mit mehreren Niveaus? | 1 von 3 markierten Zonen |
| `ELLIOTT_RULE` | Welche Regel ist verletzt, oder ist die Zählung gültig? | 4 Auswahlknöpfe |

**Interaktionen und Tap-Budget**
- Start: höchstens 2 Taps (Thema wählen, «Quiz starten»). Letzte Auswahl ist vorgewählt.
- Pro Frage 2 Taps: Antwort und «Weiter». Die Antwort zählt sofort.
- Reihenfolge der Antworten ist gemischt und bleibt bei Rotation gleich.
- «Weiss ich nicht» zählt als falsch und wird separat ausgewiesen.
- Auswahl: zuerst nie gesehene, dann zuletzt falsche, dann älteste Fragen.
- Jede falsche Antwort hat eine eigene Begründung, nicht nur die richtige.
- **Ende:** Treffer (`7 / 10`), Quote pro Thema, Liste der Fehler, Knöpfe «Fehler wiederholen» und «Fertig».

| Zustand | Inhalt |
|---|---|
| Loading | Chart-Fläche und 4 Knöpfe als Skeleton |
| Empty | Noch keine Antworten: Startansicht statt leerer Statistik. Zu wenig Fragen im Filter: Quiz läuft kürzer, die Anzahl steht vorher da |
| Populated | Frage, Auflösung oder Ergebnis |
| Error | Defekte Frage wird übersprungen und nicht gewertet, mit kurzem Hinweis |

**Edge Cases:** Abbruch mit ✕ fragt nach, gegebene Antworten bleiben gespeichert. Doppeltipp zählt nur einmal. App-Ende mitten im Quiz: Weiterführen beim nächsten Start. Die Chart-Beschreibung für TalkBack nennt den Verlauf, nicht die Lösung. Querformat: Chart links, Antworten rechts.

### 3.3 Bar-by-Bar Chart-Simulator

**Ziel:** Entscheiden, ohne die Zukunft zu kennen, und danach die Entscheidung statt nur das Ergebnis beurteilen.

```text
┌──────────────────────────────┐  ┌──────────────────────────────┐
│ ✕  Übung 04      Kerze 62/140│  │ Long-Trade planen            │
│ O 101.20 H 102.90 L 100.80 … │  │ Letzter Schluss       102.40 │
│ ┌──────────────────────────┐ │  │ Stop-Loss   [−] 99.80   [+]  │
│ │ ── 61.8 %  98.40 ─────── │ │  │ Take-Profit [−] 108.90  [+]  │
│ │  ▯▮▯  ▯▮      ┊          │ │  │ Risiko −2.5 %  Chance +6.3 % │
│ │     ▮▯  ▯▯▮▯  ┊ verdeckt │ │  │ R:R   1:2.5                  │
│ └──────────────────────────┘ │  │ Checkliste            3 / 5  │
│ Volumen ▂▃▂▅▃▂               │  │ ☑ Trend  ☑ S&R  ☐ Volumen    │
│ [✎ Zeichnen]    [↶]  [⤢]     │  │ ☑ Fibonacci  ☐ Gegenszenario │
│ [▲ Long ]      [▼ Short ]    │  │ Ausführung: nächste Eröffnung│
│ [ Nächste Kerze           ›] │  │ [▲ Long eröffnen           ] │
└──────────────────────────────┘  └──────────────────────────────┘
```

**Ablauf**
1. Liste der Übungen mit neutralem Namen («Übung 04»). Der Name verrät nie das Muster. FAB «Neue Übung» startet die nächste offene.
2. Start mit 60 sichtbaren Kerzen, danach aufdecken: 1 Tap = 1 Kerze. Kein Zurück, sonst wäre die Zukunft bekannt.
3. Zeichnen: Trendlinie, waagrechte Linie, Fib-Retracement (2 Punkte), Fib-Extension (3 Punkte). Punkte rasten auf Hoch oder Tief der nächsten Kerze ein, abschaltbar. ↶ macht die letzte Zeichnung rückgängig.
4. Trade: Long oder Short, SL und TP als Pflicht. SL und TP bleiben danach fest `[ASSUMPTION]`. Immer nur ein offener Trade, mehrere nacheinander sind möglich.
5. Bei offenem Trade ersetzt «Trade schliessen» die Knöpfe Long und Short.
6. Auswertung nach dem Ende der Übung.

**Handelsregeln (verbindlich, umgesetzt in 4.1)**
- Einstieg und manueller Ausstieg zur **Eröffnung der nächsten Kerze**, nie zum bereits bekannten Schlusskurs.
- R:R wird vorher mit dem letzten Schluss geschätzt und nach dem Einstieg mit dem echten Einstiegskurs neu berechnet.
- Liegt die Eröffnung bereits jenseits von SL oder TP, verfällt der Auftrag mit Hinweis.
- Werden SL und TP in derselben Kerze berührt, zählt der SL. Die Reihenfolge ist unbekannt, darum die vorsichtige Annahme. Die Auswertung weist darauf hin.
- Bei einer Kurslücke gilt der Eröffnungskurs. Ein Verlust kann dadurch grösser als `−1.0 R` sein.
- Am Datenende schliesst ein offener Trade zum letzten Schlusskurs. Gebühren gibt es keine.

**Auswertung**

| Bereich | Quelle |
|---|---|
| Ergebnis | Summe und Einzelwerte in R, Grund des Ausstiegs, SL- und TP-Linien im Chart |
| Automatisch geprüft | R:R mindestens `1:1.5` `[ASSUMPTION]`; Richtung passt zum hinterlegten Trend der Übung |
| Selbst beurteilt | Trend, S&R, Volumen, Fibonacci, Gegenszenario (vor dem Trade angehakt) |
| Einordnung | Getrennt nach Entscheid und Ergebnis, z. B. «Sauberer Plan, trotzdem Verlust». Sauber heisst: beide automatischen Prüfungen erfüllt und mindestens 4 von 5 Punkten angehakt `[ASSUMPTION]` |

**Gesten:** Ziehen verschiebt, zwei Finger zoomen, langes Drücken zeigt ein Fadenkreuz. Die Werte erscheinen oben, damit der Finger sie nicht verdeckt. Alles Wichtige geht auch ohne Geste: SL und TP über Felder und Schrittknöpfe, ⤢ setzt den Ausschnitt zurück.

**Tap-Budget:** Kerze 1, Trade mit vorgeschlagenem SL und TP 2 (Long, eröffnen). Der Vorschlag nimmt das letzte Tief oder Hoch der letzten 10 Kerzen als SL und `1:2` als TP `[ASSUMPTION]`.

| Zustand | Inhalt |
|---|---|
| Loading | Skeleton der Chart-Fläche, Knöpfe gesperrt |
| Empty | Alle Übungen erledigt: «Du hast alle Übungen gemacht.» und «Übung wiederholen» |
| Populated | Ohne Trade, Auftrag wartet, Trade offen, Übung beendet |
| Error | Übung nicht lesbar: zurück zur Liste. Speichern fehlgeschlagen: Meldung bleibt stehen, die nächste Kerze ist gesperrt, bis das Speichern klappt |

**Edge Cases:** SL auf der falschen Seite: Fehler am Feld, z. B. «Bei Long muss der Stop-Loss unter dem Kurs liegen.», Knopf gesperrt. Abstand null ergibt kein R:R statt einer Division durch null. Schnelles Tippen deckt pro Tap genau eine Kerze auf. App-Ende: Stand wird nach jeder Kerze gespeichert. Mindestens 30 und höchstens 200 Kerzen sichtbar. Querformat: Chart links, Bedienung rechts. Nach einer Wiederholung zeigt die Liste, dass die Übung bekannt war, und sie zählt nicht in die Statistik.

### 3.4 Kurz-Referenz und Fortschritt

**Ziel:** Nachschlagen in 2 Taps, Lernstand auf einen Blick, Daten sichern.

```text
┌──────────────────────────────┐  ┌──────────────────────────────┐
│ Fortschritt               ⋮  │  │ Fortschritt               ⋮  │
│ [ Lernstand ][ Kurz-Referenz]│  │ [ Lernstand ][ Kurz-Referenz]│
│ FORMATIONEN    Solide   75 % │  │ FIBONACCI                    │
│ ▓▓▓▓▓▓▓▓░░░      20 Antworten│  │ 23.6  38.2  50.0  61.8  78.6 │
│ FIBONACCI      Im Aufbau 50 %│  │ Retracement: gegen die       │
│ ▓▓▓▓▓░░░░░░      10 Antworten│  │ Bewegung, Extension: Ziel …  │
│ ELLIOTT        Noch offen  – │  │ ELLIOTT: DIE 3 REGELN        │
│ Simulator  8 Trades   +3.2 R │  │ 1. Welle 2 …                 │
│ Letzte Sicherung: 12.01.2027 │  │ R:R UND TREFFERQUOTE         │
│ [ Sicherung erstellen      ] │  │ 1:1 → 50.0 %   1:2 → 33.3 %  │
└──────────────────────────────┘  └──────────────────────────────┘
```

**Lernstand pro Thema:** Es zählen die letzten 20 Quiz-Antworten eines Themas.

| Stufe | Bedingung |
|---|---|
| Noch offen | weniger als 10 Antworten, es erscheint `–` statt einer Prozentzahl |
| Im Aufbau | unter 60 % |
| Solide | 60 % bis unter 85 % |
| Sicher | ab 85 % |

Die Grenzwerte sind `[ASSUMPTION]`. Simulator-Ergebnisse stehen separat, weil Glück das Ergebnis eines einzelnen Trades stark beeinflusst.

**Kurz-Referenz:** Fib-Niveaus (Hinweis: 50 % ist kein Fibonacci-Verhältnis, wird aber üblicherweise mitverwendet), Elliott-Regeln, Erkennungsmerkmale der Formationen, nötige Trefferquote je R:R ohne Gebühren (`1 / (1 + R:R)`). Quelle sind dieselben JSON-Dateien wie bei der Theorie. Jeder Eintrag führt zur Regelkarte.

**Sicherung**
- **Export:** 2 Taps. Android fragt nach dem Speicherort. Name: `chartcraft-sicherung-2027-01-12.json`. Danach wird die Datei zur Kontrolle wieder gelesen, erst dann erscheint «Gesichert».
- **Import (Menü ⋮):** Datei wählen, prüfen, Vorschau («120 Antworten, davon 30 neu»), bestätigen. Der Import läuft ganz oder gar nicht.
- Import **ergänzt** anhand eindeutiger IDs. Bei gleichem Eintrag gewinnt der neuere Stand. Nichts wird gelöscht, doppelter Import ändert nichts.
- Hinweis beim Export: Die Datei ist unverschlüsselt. Sie gehört nie ins Repo.

| Zustand | Inhalt |
|---|---|
| Loading | Skeleton für 4 Themen |
| Empty | «Noch kein Lernstand.» und «Erstes Quiz starten». Import bleibt erreichbar, für den Fall nach einer Neuinstallation |
| Populated | wie oben |
| Error | Datei beschädigt, falsche Datei oder aus neuerer App-Version: klare Meldung, bestehende Daten unverändert |

**Edge Cases:** Export abgebrochen: keine Fehlermeldung. Speicher voll: Meldung, «Letzte Sicherung» bleibt alt. 10'000 Antworten: Berechnung in der Datenbank, nicht im UI-Thread. Datum immer `TT.MM.JJJJ`.

---

## 4. Composables, Logik und State-Verträge

### 4.1 Rechenlogik (`domain/`, geprüft)

```kotlin
import kotlin.math.abs

data class Candle(val open: Double, val high: Double, val low: Double, val close: Double, val volume: Long)

enum class Direction(val sign: Int) { LONG(1), SHORT(-1) }

data class TradePlan(val direction: Direction, val stopLoss: Double, val takeProfit: Double)

/** Long: SL < Kurs < TP. Short: TP < Kurs < SL. */
fun TradePlan.isValidAt(price: Double): Boolean =
    (price - stopLoss) * direction.sign > 0 && (takeProfit - price) * direction.sign > 0

/** Chance geteilt durch Risiko; null, wenn der Plan bei diesem Einstieg ungültig ist. */
fun TradePlan.riskReward(entry: Double): Double? =
    if (isValidAt(entry)) abs(takeProfit - entry) / abs(entry - stopLoss) else null

/** Ergebnis in R: 1 R = geplantes Risiko (Abstand Einstieg zu SL). */
fun TradePlan.resultInR(entry: Double, exit: Double): Double =
    (exit - entry) * direction.sign / abs(entry - stopLoss)

enum class ExitReason { STOP_LOSS, TAKE_PROFIT, MANUAL, END_OF_DATA }

data class Exit(val price: Double, val reason: ExitReason, val ambiguous: Boolean = false)

/** Prüft genau eine neu aufgedeckte Kerze. null = Trade bleibt offen. */
fun TradePlan.checkExit(candle: Candle): Exit? {
    val s = direction.sign
    val worst = if (direction == Direction.LONG) candle.low else candle.high
    val best = if (direction == Direction.LONG) candle.high else candle.low
    val hitsStop = (worst - stopLoss) * s <= 0
    val hitsTarget = (best - takeProfit) * s >= 0
    return when {
        // Eröffnungslücke: ausgeführt wird zum Eröffnungskurs, nicht zum gewünschten Kurs.
        (candle.open - stopLoss) * s <= 0 -> Exit(candle.open, ExitReason.STOP_LOSS)
        (candle.open - takeProfit) * s >= 0 -> Exit(candle.open, ExitReason.TAKE_PROFIT)
        // Beide Marken in einer Kerze: Reihenfolge unbekannt, darum gilt der SL.
        hitsStop -> Exit(stopLoss, ExitReason.STOP_LOSS, ambiguous = hitsTarget)
        hitsTarget -> Exit(takeProfit, ExitReason.TAKE_PROFIT)
        else -> null
    }
}

val RETRACEMENT_RATIOS = listOf(0.236, 0.382, 0.5, 0.618, 0.786)
val EXTENSION_RATIOS = listOf(0.618, 1.0, 1.272, 1.618, 2.618)

/** Bewegung von start nach end; gilt für Auf- und Abwärtsbewegungen. */
fun retracement(start: Double, end: Double, ratio: Double): Double = end - ratio * (end - start)

/** Drei Punkte: Bewegung a → b, Korrektur bis c, Ziel in Richtung a → b. */
fun extension(a: Double, b: Double, c: Double, ratio: Double): Double = c + ratio * (b - a)

data class FibLevel(val sourceId: String, val ratio: Double, val price: Double)

data class FibCluster(val low: Double, val high: Double, val levels: List<FibLevel>)

/** Zone von höchstens [tolerance] Breite mit Niveaus aus mindestens zwei verschiedenen Zeichnungen. */
fun findClusters(levels: List<FibLevel>, tolerance: Double): List<FibCluster> {
    val sorted = levels.sortedBy { it.price }
    val result = mutableListOf<FibCluster>()
    var i = 0
    while (i < sorted.size) {
        val group = sorted.drop(i).takeWhile { it.price - sorted[i].price <= tolerance }
        if (group.map { it.sourceId }.distinct().size >= 2) {
            result += FibCluster(group.first().price, group.last().price, group)
            i += group.size
        } else {
            i++
        }
    }
    return result
}

enum class MasteryLevel { NEW, BUILDING, SOLID, SECURE }

/** [recent]: die letzten höchstens 20 Antworten eines Themas, true = richtig. */
fun masteryOf(recent: List<Boolean>): MasteryLevel {
    if (recent.size < 10) return MasteryLevel.NEW
    val percent = recent.count { it } * 100 / recent.size
    return when {
        percent < 60 -> MasteryLevel.BUILDING
        percent < 85 -> MasteryLevel.SOLID
        else -> MasteryLevel.SECURE
    }
}
```

### 4.2 Testfälle mit geprüften Werten

Long: Einstieg 100, SL 95, TP 110. Short: Einstieg 100, SL 105, TP 90. Beide R:R `1:2`.

| Fall | Kerze (O/H/L/C) | Erwartung |
|---|---|---|
| Long, nichts berührt | 100/104/96/101 | bleibt offen |
| Long, SL genau berührt | 100/104/95/101 | 95, `−1.0 R` |
| Long, beide berührt | 100/111/94/101 | 95, `−1.0 R`, `ambiguous` |
| Long, Lücke unter SL | 93/94/92/93 | 93, `−1.4 R` |
| Long, Lücke über TP | 112/113/111/112 | 112, `+2.4 R` |
| Short, TP erreicht | 100/101/89/95 | 90, `+2.0 R` |
| Short, Lücke über SL | 107/108/106/107 | 107, `−1.4 R` |

- Retracement 100 → 150: 138.2, 130.9, 125.0, 119.1, 110.7. Abwärts 150 → 100: 111.8, 119.1, 125.0, 130.9, 139.3.
- Extension A 100, B 150, C 130: 160.9, 180.0, 193.6, 210.9, 260.9.
- Cluster aus 100 → 150 und 110 → 150 mit Toleranz 1.0: drei Zonen, bei 118.56–119.10, 125.00–125.28 und 130.00–130.90. Eine einzelne Zeichnung ergibt nie einen Cluster.
- Toleranz in der App: `0.25 × ATR(14)` der sichtbaren Kerzen `[ASSUMPTION]`. ATR ist die durchschnittliche Schwankungsbreite pro Kerze.
- Lernstand: 9 von 9 → Noch offen, 5 von 10 → Im Aufbau, 6 von 10 und 16 von 20 → Solide, 17 von 20 → Sicher.
- Kommazahlen werden in Tests immer mit einer kleinen Toleranz verglichen (110.7 ist intern 110.69999…).

### 4.3 State-Verträge

```kotlin
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Error(val message: UiMessage, val details: String?) : LoadState<Nothing>
    data class Ready<T>(val data: T) : LoadState<T>
}

/** Text aus strings.xml statt fester Texte im ViewModel. */
data class UiMessage(@StringRes val textRes: Int, val args: List<Any> = emptyList())

enum class Topic { FORMATIONS, TREND_VOLUME, FIBONACCI, ELLIOTT }

data class TheoryUiState(val selected: Set<Topic>, val groups: List<TopicGroup>, val nextCardId: String?)
data class TopicGroup(val topic: Topic, val understood: Int, val total: Int, val cards: List<CardItem>)
data class CardItem(val id: String, val title: String, val summary: String, val bias: Direction?, val understood: Boolean)

sealed interface QuizUiState {
    data class Setup(val selected: Set<Topic>, val available: Int) : QuizUiState
    /** [result] ist null, bis geantwortet wurde. */
    data class Question(val index: Int, val total: Int, val prompt: String, val chart: ChartData,
        val choices: List<Choice>, val result: AnswerResult?) : QuizUiState
    data class Summary(val correct: Int, val unknown: Int, val total: Int, val byTopic: Map<Topic, Score>,
        val mistakes: List<String>) : QuizUiState
}
data class Choice(val id: String, val label: String)
data class AnswerResult(val chosenId: String?, val correctId: String, val rule: String, val whyNot: String?, val cardId: String)
data class Score(val correct: Int, val total: Int)

/** Enthält nur aufgedeckte Kerzen, nie die Zukunft. */
data class SimulatorUiState(val title: String, val visible: List<Candle>, val total: Int,
    val drawings: List<Drawing>, val trade: TradeState, val saveFailed: Boolean)
sealed interface TradeState {
    data object None : TradeState
    data class Pending(val plan: TradePlan) : TradeState
    data class Open(val plan: TradePlan, val entry: Double, val currentR: Double) : TradeState
    data object Finished : TradeState
}

data class ChartData(val candles: List<Candle>, val drawings: List<Drawing> = emptyList())
data class Anchor(val index: Int, val price: Double)
sealed interface Drawing {
    val id: String
    data class TrendLine(override val id: String, val a: Anchor, val b: Anchor) : Drawing
    data class HorizontalLine(override val id: String, val price: Double) : Drawing
    data class FibRetracement(override val id: String, val start: Anchor, val end: Anchor) : Drawing
    data class FibExtension(override val id: String, val a: Anchor, val b: Anchor, val c: Anchor) : Drawing
}

data class ProgressUiState(val topics: List<TopicMastery>, val trades: Int, val sumR: Double?, val lastBackup: LocalDate?)
data class TopicMastery(val topic: Topic, val level: MasteryLevel, val percent: Int?, val answers: Int)
```

### 4.4 Wiederverwendbare Composables

```kotlin
@Composable fun NumberText(text: String, modifier: Modifier = Modifier,
    style: TextStyle = ChartCraftTheme.numbers.medium, color: Color = LocalContentColor.current,
    contentDescription: String? = null)

/** Zeigt Pfeil oder Vorzeichen immer zusammen mit der Farbe. */
@Composable fun SignedValue(value: Double, format: (Double) -> String, modifier: Modifier = Modifier)
@Composable fun DirectionLabel(direction: Direction, modifier: Modifier = Modifier)

@Composable fun <T> StateContainer(state: LoadState<T>, onRetry: () -> Unit, skeleton: @Composable () -> Unit,
    modifier: Modifier = Modifier, content: @Composable (T) -> Unit)
@Composable fun EmptyState(text: String, actionLabel: String, onAction: () -> Unit, modifier: Modifier = Modifier)

@Composable fun RuleChecklist(items: List<ChecklistItem>, onToggle: (String) -> Unit, modifier: Modifier = Modifier)
data class ChecklistItem(val id: String, val text: String, val checked: Boolean)

@Composable fun CandleChart(data: ChartData, viewport: ChartViewport, onViewportChange: (ChartViewport) -> Unit,
    description: String, modifier: Modifier = Modifier, onAnchorTap: ((Anchor) -> Unit)? = null)
data class ChartViewport(val firstIndex: Float, val visibleCount: Float)

@Composable fun PriceField(label: String, value: String, onValueChange: (String) -> Unit, onStep: (Int) -> Unit,
    error: String?, modifier: Modifier = Modifier)
```

`NumberText` setzt `maxLines = 1` und `softWrap = false` selbst. Der Chart wird in einem Compose-`Canvas` gezeichnet, nur der sichtbare Ausschnitt.

### 4.5 JSON-Inhalte (`app/src/main/assets/content/`)

```json
{
  "formatVersion": 1,
  "cards": [
    {
      "id": "double-top",
      "topic": "FORMATIONS",
      "title": "Doppeltop",
      "summary": "Mögliche Umkehr nach einem Aufwärtstrend",
      "bias": "SHORT",
      "explanation": "Der Kurs scheitert zweimal in einem ähnlichen Bereich …",
      "checklist": [{ "id": "prior-uptrend", "text": "Vorher besteht ein Aufwärtstrend" }],
      "invalidation": "Der Kurs schliesst klar über den beiden Hochs.",
      "commonMistake": "Einstieg vor dem Bruch der Nackenlinie.",
      "reference": "Zwei ähnliche Hochs, Bestätigung erst beim Bruch der Nackenlinie"
    }
  ]
}
```

- `cards.json`, `questions.json` und eine Datei pro Übung unter `scenarios/`. IDs ändern nie, weil der Fortschritt daran hängt.
- Eine veröffentlichte Übung wird nie geändert, sonst stimmen gespeicherte Trades nicht mehr. Korrekturen erhalten eine neue ID.
- Umfang v1 `[ASSUMPTION]`: 24 Karten, 40 Fragen (mindestens 10 pro Thema), 12 Übungen mit je 140 Kerzen.
- Ein Test prüft bei jedem PR: eindeutige IDs, gültige Verweise, genau eine richtige Antwort, Begründung zu jeder Antwort, Hoch und Tief jeder Kerze stimmig, kein «ß».

### 4.6 Datenbank (Room, Version 1)

| Tabelle | Felder |
|---|---|
| `card_progress` | `cardId` (Schlüssel), `understood`, `updatedAt` |
| `quiz_session` | `id` (UUID), `questionIds`, `startedAt`, `finishedAt?`, `updatedAt` |
| `quiz_answer` | `id` (UUID), `sessionId`, `questionId`, `topic`, `choiceId?`, `correct`, `answeredAt` |
| `sim_session` | `id` (UUID), `scenarioId`, `visibleCount`, `isRepeat`, `startedAt`, `finishedAt?`, `updatedAt` |
| `sim_trade` | `id` (UUID), `sessionId`, `direction`, `stopLoss`, `takeProfit`, `decisionIndex`, `entry?`, `exit?`, `exitReason?`, `ambiguous`, `checkedItems`, `updatedAt` |
| `sim_drawing` | `id` (UUID), `sessionId`, `kind`, `anchorsJson`, `updatedAt` |

- «Letzte Sicherung» ist eine Geräte-Einstellung und nicht Teil des Exports.
- `exportSchema = true`, die Schema-Dateien liegen im Repo. `fallbackToDestructiveMigration` ist verboten, weil es Nutzerdaten löscht.
- Alle sechs Tabellen entstehen in Schritt 7 gemeinsam. Das spart Migrationen während v1. Jede spätere Änderung braucht Migration und Test.
- Zeitpunkte als UTC-Millisekunden, Anzeige in Ortszeit.

---

## 5. Umsetzungspaket

Jeder Schritt ist ein PR und startet mit `[BAU: Schritt n]`. Nach jedem Merge gibt es eine installierbare Version.

| Nr. | Ziel | Betroffene Dateien | Fertig, wenn | Risiko |
|---|---|---|---|---|
| **1** | **Design-Tokens und Theme** | `ui/theme/*`, `MainActivity.kt` | Startbildschirm nutzt `ChartCraftTheme` in Light und Dark; Test berechnet die Kontraste aus 2.2 | Kein Datenmodell |
| 2 | Untere Leiste mit 4 leeren Tabs | `ui/navigation/*`, `MainActivity.kt` | Tab bleibt nach Rotation; Zurück-Taste führt zu Theorie, dann aus der App | Neue Dependencies: Navigation, ViewModel |
| 3 | Zahlen und Grundbausteine | `ui/components/*`, `domain/NumberFormat.kt` | Formate aus 1.3 getestet, auch negative, sehr grosse Werte und null | Gering |
| 4 | Theorie-Liste mit Filter | `data/content/*`, `assets/content/cards.json`, `feature/theory/*` | Erste 8 Karten (Formationen), Inhalts-Test, alle 4 Zustände | Neue Dependency: JSON-Leser |
| 5 | Karten-Detail mit Checkliste | `feature/theory/*` | Karte in höchstens 3 Taps offen | Gering |
| 6 | Übrige 16 Karten und Kurz-Referenz | `cards.json`, `feature/progress/*` | 24 Karten; Yannic hat die Texte gelesen | Fachliche Richtigkeit, Urheberrecht |
| 7 | Datenbank und «Verstanden» | `data/user/*`, `feature/theory/*` | Fortschritt übersteht Neustart und Update; Schema-Datei im Repo | **Datenmodell Version 1**, neue Dependency: Room |
| 8 | Export und Import | `data/user/backup/*`, `feature/progress/*` | Export → Neuinstallation → Import geprüft; defekte Datei ändert nichts | **Datenverlust**, deshalb vor Quiz und Simulator |
| 9 | Kerzen-Chart | `ui/chart/*` | Hohle und gefüllte Kerzen, Zoom, Verschieben, Fadenkreuz; 200 Kerzen flüssig | Leistung auf dem Handy |
| 10 | Quiz mit Formationen und Fakeouts | `feature/quiz/*`, `questions.json` | 20 Fragen (10 Formationen, 10 Trend), Auflösung mit Regel, Weiterführen nach App-Ende | Kursdaten-Frage muss geklärt sein; Inhalt der Fragen |
| 11 | Fibonacci- und Elliott-Fragen, Lernstand | `domain/Fibonacci.kt`, `domain/Mastery.kt`, `feature/quiz/*`, `feature/progress/*` | Werte aus 4.2 getestet; 40 Fragen; Stufen pro Thema | Fachliche Richtigkeit |
| 12 | Handelslogik ohne Oberfläche | `domain/Trade.kt` | Alle Fälle aus 4.2 grün | Rechenfehler, darum separat |
| 13 | Simulator: Kerze für Kerze | `feature/simulator/*`, `assets/content/scenarios/*` | Test belegt: Zustand enthält nie verdeckte Kerzen; Stand übersteht App-Ende | Verdeckte Zukunft |
| 14 | Simulator: Long und Short mit SL und TP | `feature/simulator/*` | Eingabe mit Fehlern am Feld, R:R live, Regeln aus 3.3 | Gering dank Schritt 12 |
| 15 | Zeichen- und Fib-Werkzeuge | `ui/chart/*`, `feature/simulator/*` | 4 Werkzeuge, Rückgängig, Cluster-Zone; Zeichnungen gespeichert | Bedienung mit dem Finger |
| 16 | Auswertung | `feature/simulator/*`, `feature/progress/*` | Entscheid und Ergebnis getrennt, Summe in R | Gering |
| 17 | Feinschliff und Gesamtprüfung | nach Befund | Checkliste unten vollständig | Gering |

**Hinweise**
- **Schritt 1** ist nicht ganz unsichtbar: Der Startbildschirm wechselt von den Standardfarben auf Slate. Aufbau und Text bleiben gleich. Das ist eine bewusste Abweichung von der Vorlage.
- **Schritte 7 und 8** liegen vor Quiz und Simulator, damit dein Lernstand von Anfang an gesichert werden kann.
- **Migrationstest:** Ab Version 2 Pflicht. GitHub Actions hat zurzeit keinen Emulator. In Schritt 7 wird geklärt, ob der Test ohne Emulator läuft `[VERIFY IN CODE]`.
- **Codegenerator für Room (KSP):** Verträglichkeit mit den Versionen im Repo in Schritt 7 prüfen `[VERIFY IN CODE]`.

### Prüfliste pro PR

- [ ] Light und Dark geprüft, Bedeutung auch ohne Farbe erkennbar
- [ ] Zahlen stehen bündig, nichts ist abgeschnitten, auch bei Schriftgrösse 200 %
- [ ] Hauptaktion unten erreichbar, alle Ziele mindestens `48.dp`, FAB verdeckt nichts
- [ ] Loading, Empty, Populated und Error vorhanden
- [ ] Rotation und App-Neustart ohne Verlust
- [ ] Update über die Vorgängerversion behält alle Daten
- [ ] Keine persönlichen Daten, keine fremden Texte, kein «ß»
- [ ] `docs/entscheidungen.md` und `docs/backlog.md` nachgeführt

### Abweichungen von `docs/ui-standards.md`

- **Beträge in CHF:** nicht verwendet. ChartCraft zeigt Kurse ohne Währung und Ergebnisse in R.
- **Fokus direkt im ersten Feld:** Bei der Trade-Eingabe sind SL und TP vorgeschlagen. Die Tastatur öffnet sich erst beim Tippen ins Feld, damit der Chart sichtbar bleibt.
- Sonst keine.
