# Lumen Eat

Menüplaner für Android: Budget, Personen, Ernährung und Läden einstellen, Plan und Einkaufsliste entstehen von selbst.

<img src="https://raw.githubusercontent.com/Brgic/Lumen_eat/bilder/1-plan.png" width="24%" alt="Menüplan"> <img src="https://raw.githubusercontent.com/Brgic/Lumen_eat/bilder/2-rezept.png" width="24%" alt="Rezept"> <img src="https://raw.githubusercontent.com/Brgic/Lumen_eat/bilder/3-einkauf.png" width="24%" alt="Einkaufsliste"> <img src="https://raw.githubusercontent.com/Brgic/Lumen_eat/bilder/5-keto.png" width="24%" alt="Einstellungen"> 

- **Menüplan** für 1 bis 7 Tage mit Rezepten, Mengen und Anleitung. Gerichte behalten, tauschen oder selbst wählen.
- **Budget** gerechnet mit ganzen Packungen, also dem, was an der Kasse anfällt.
- **Ernährung**: Low Carb, Keto, High Protein, Vegetarisch, Vegan. Dazu Gruppen oder einzelne Zutaten ausschliessen.
- **Läden**: Aldi, Lidl, Migros, Coop. Alles im günstigsten Laden oder verteilt.
- **Einkaufsliste** nach Abteilung, mit Vorrat, eigenen Artikeln und Teilen-Knopf.

- **Aussehen** wie Lumen Drive: Palette aus einer Akzentfarbe berechnet, dunkel oder hell.

Läuft ohne Internet, alles bleibt auf dem Gerät. Ab Android 8.

## Home Assistant

Die Einkaufsliste lässt sich mit einer To-do-Liste in Home Assistant abgleichen, in beide Richtungen.
Einstellen → Home Assistant: Adresse und langlebigen Zugriffstoken eintragen (Profil → Sicherheit).

- Im Heimnetz geht `http`, von ausserhalb nur `https`.
- Ohne Verbindung läuft die App normal weiter und holt den Abgleich nach.
- Die App ändert nur eigene Einträge. Was der Plan nicht mehr braucht, entfernt sie; fremde Einträge zeigt sie unter „Auch auf der Liste“.
- Wird ein Eintrag in Home Assistant gelöscht, gilt er in der App als erledigt.

Preise und Nährwerte sind Richtwerte. Preise lassen sich in der Liste antippen und korrigieren.

## Installieren

Die neueste APK: **https://github.com/Brgic/Lumen_eat/releases/latest/download/LumenEat.apk**

## Bauen

GitHub Actions testet, baut und veröffentlicht bei jedem Push auf `main`. Lokal: `./gradlew assembleRelease`.

Rezepte, Zutaten, Preise und Nährwerte stehen in `app/src/main/java/ch/lumen/eat/Data.kt`.
Schrift: Roboto Flex (SIL Open Font License, siehe `RobotoFlex-OFL.txt`).
