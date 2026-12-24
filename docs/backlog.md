# Backlog

1. Umsetzung gemäss `docs/brief-chartcraft-v1.md`, Kapitel 5. Erledigt: Schritte 1 bis 8. Der Rest kommt in drei weiteren Paketen, je ein PR: Chart, Quiz und Lernstand (Schritte 9 bis 11), Simulator (12 bis 16), Feinschliff (17). Nach jedem Merge baut Claude ohne neues `[BAU]` weiter. Auf den Theorie-Screens fehlen noch: der Schema-Chart (nach Schritt 9), «Dazu üben» und das gemischte Quiz, wenn alle Karten verstanden sind (Schritt 10).
2. Nach v1: echte historische Kurse für Quiz und Simulator. Zuerst eine Quelle finden, deren Lizenz das Repo erlaubt.
3. Launcher-Icon auf dem Handy prüfen: Zuschnitt, Lesbarkeit in kleiner Grösse, einfarbige Variante für Themen-Icons (Android 13+). `[VERIFY IN CODE]`
4. Bekannt: Jeder Debug-Build aus GitHub Actions hat eine andere Signatur. Vor einer neuen Debug-Version muss die alte Debug-App deinstalliert werden. Die echte App ist davon nicht betroffen.
5. `CLAUDE.md`, Abschnitt 1: Der Hinweis «Room und `StateFlow` sind noch nicht eingebunden» ist seit Schritt 7 überholt. In einem eigenen PR anpassen.
