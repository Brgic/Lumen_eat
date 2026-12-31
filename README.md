<div align="center">

<img src="docs/logo.svg" width="112" alt="Logo von Lumen Eat">

# Lumen Eat

**Menüplaner für Android, der dein Budget einhält und die Einkaufsliste gleich mitschreibt.**

[![Neueste Version](https://img.shields.io/github/v/release/Brgic/Lumen_eat?label=Version&color=7CB342)](https://github.com/Brgic/Lumen_eat/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/Brgic/Lumen_eat/build.yml?branch=main&label=Build)](https://github.com/Brgic/Lumen_eat/actions/workflows/build.yml)
![Ab Android 8](https://img.shields.io/badge/Android-ab%208-7CB342)

### [APK herunterladen](https://github.com/Brgic/Lumen_eat/releases/latest/download/LumenEat.apk)

<img src="https://raw.githubusercontent.com/Brgic/Lumen_eat/bilder/1-plan.png" width="24%" alt="Menüplan mit Budgetanzeige">
<img src="https://raw.githubusercontent.com/Brgic/Lumen_eat/bilder/2-rezept.png" width="24%" alt="Rezept mit Mengen und Anleitung">
<img src="https://raw.githubusercontent.com/Brgic/Lumen_eat/bilder/3-einkauf.png" width="24%" alt="Einkaufsliste mit Ladenvergleich">
<img src="https://raw.githubusercontent.com/Brgic/Lumen_eat/bilder/8-hell.png" width="24%" alt="Helles Design mit anderer Akzentfarbe">

</div>

Du stellst Budget, Personen und Läden ein und sagst, was ihr nicht esst. Lumen Eat macht daraus einen Plan für bis zu sieben Tage, mit Rezepten und passender Einkaufsliste. Gemacht für die Schweiz, mit Aldi, Lidl, Migros und Coop.

## Funktionen

- **Menüplan:** 78 Rezepte mit Mengen und Anleitung. Gerichte lassen sich behalten, tauschen oder selbst wählen.
- **Budget:** Gerechnet wird mit ganzen Packungen, also etwa dem, was an der Kasse anfällt.
- **Ernährung:** Low Carb, Keto, High Protein, Vegetarisch und Vegan, auch kombiniert. Dazu lassen sich Gruppen wie Schwein oder Gluten und einzelne Zutaten ausschliessen.
- **Läden:** Alles im günstigsten Laden kaufen oder auf mehrere verteilen, mit Preisvergleich.
- **Einkaufsliste:** Nach Abteilung sortiert, mit Vorrat, eigenen Artikeln und Teilen-Knopf.
- **Home Assistant:** Abgleich mit einer To-do-Liste in beide Richtungen.
- **Aussehen:** Dunkel oder hell, mit 18 Akzentfarben.

Kein Konto, keine Werbung, kein Tracking. Die App läuft ohne Internet und braucht es nur für den Abgleich mit deinem eigenen Home Assistant.

## Installieren

1. [LumenEat.apk](https://github.com/Brgic/Lumen_eat/releases/latest/download/LumenEat.apk) auf dem Handy herunterladen und öffnen.
2. Falls Android fragt, dem Browser das Installieren von Apps erlauben.

Updates installierst du einfach über die alte Version, die Einstellungen bleiben.

## Home Assistant verbinden

1. In Home Assistant das eigene Profil öffnen, dann **Sicherheit**, und ganz unten einen langlebigen Zugriffstoken erstellen.
2. In der App unter **Einstellen → Home Assistant** Adresse und Token eintragen.
3. Bei mehreren To-do-Listen die richtige wählen.

| Situation | Was passiert |
|---|---|
| Heimnetz | `http` und `https` gehen, zum Beispiel `192.168.1.10:8123` |
| Unterwegs | nur mit einer `https`-Adresse, die von aussen erreichbar ist |
| Keine Verbindung | Die App läuft weiter und holt den Abgleich nach |
| Neuer Plan | Die App entfernt eigene Einträge, die nicht mehr nötig sind |
| Fremde Einträge | Sie erscheinen unter „Auch auf der Liste“ und werden nie gelöscht |
| Eintrag in Home Assistant gelöscht | Er gilt in der App als erledigt |

Der Token bleibt auf dem Gerät und ist vom Android-Backup ausgenommen.

## Gut zu wissen

- **Preise** sind Richtwerte, keine Live-Preise. Ein Tipp auf den Preis in der Liste korrigiert ihn dauerhaft.
- **Nährwerte** sind gerundet, ohne Bratöl und Dressing.
- **Allergien:** Die Einteilung der Zutaten ist nur eine Hilfe. Immer die Packung prüfen.
- Öl, Essig, Salz, Gewürze und Bouillon sind nicht eingerechnet.

## Entwickeln

Kotlin, Jetpack Compose und Material 3. Zum Bauen braucht es JDK 17 und das Android SDK:

```sh
./gradlew testDebugUnitTest assembleRelease
```

Jeder Push auf `main` löst einen Build aus, ausser es ändern sich nur Markdown-Dateien. GitHub Actions testet die Logik, klickt die fertige APK im Emulator durch und gleicht sie mit einem echten Home Assistant ab. Erst danach erscheint das Release.

| Datei | Inhalt |
|---|---|
| [`Data.kt`](app/src/main/java/ch/lumen/eat/Data.kt) | Rezepte, Zutaten, Preise, Nährwerte |
| [`Planner.kt`](app/src/main/java/ch/lumen/eat/Planner.kt) | Plan, Kosten, Tauschen |
| [`Ha.kt`](app/src/main/java/ch/lumen/eat/Ha.kt) | Abgleich mit Home Assistant |
| [`Palette.kt`](app/src/main/java/ch/lumen/eat/Palette.kt) | Farbsystem aus einer Akzentfarbe |

## Lizenz

Der Code steht unter der [MIT-Lizenz](LICENSE). Die Schrift Roboto Flex steht unter der [SIL Open Font License](RobotoFlex-OFL.txt).

Privates Projekt ohne Verbindung zu Aldi, Lidl, Migros, Coop oder Home Assistant.
