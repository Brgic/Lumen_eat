# Lumen Eat

Menüplaner für Android: Budget, Personen, Ernährung und Läden einstellen, Plan und Einkaufsliste entstehen von selbst.

<img src="https://raw.githubusercontent.com/Brgic/Lumen_eat/bilder/1-plan.png" width="24%" alt="Menüplan"> <img src="https://raw.githubusercontent.com/Brgic/Lumen_eat/bilder/2-rezept.png" width="24%" alt="Rezept"> <img src="https://raw.githubusercontent.com/Brgic/Lumen_eat/bilder/3-einkauf.png" width="24%" alt="Einkaufsliste"> <img src="https://raw.githubusercontent.com/Brgic/Lumen_eat/bilder/8-dunkel.png" width="24%" alt="Dunkler Modus"> 

- **Menüplan** für 1 bis 7 Tage mit Rezepten, Mengen und Anleitung. Gerichte behalten, tauschen oder selbst wählen.
- **Budget** gerechnet mit ganzen Packungen, also dem, was an der Kasse anfällt.
- **Ernährung**: Low Carb, Keto, High Protein, Vegetarisch, Vegan. Dazu Gruppen oder einzelne Zutaten ausschliessen.
- **Läden**: Aldi, Lidl, Migros, Coop. Alles im günstigsten Laden oder verteilt.
- **Einkaufsliste** nach Abteilung, mit Vorrat, eigenen Artikeln und Teilen-Knopf.

Läuft ohne Internet und ohne Berechtigungen, alles bleibt auf dem Gerät. Ab Android 8.

Preise und Nährwerte sind Richtwerte. Preise lassen sich in der Liste antippen und korrigieren.

## Installieren

Die neueste APK: **https://github.com/Brgic/Lumen_eat/releases/latest/download/LumenEat.apk**

## Bauen

GitHub Actions testet, baut und veröffentlicht bei jedem Push auf `main`. Lokal: `./gradlew assembleRelease`.

Rezepte, Zutaten, Preise und Nährwerte stehen in `app/src/main/java/ch/lumen/eat/Data.kt`.
Schrift: Roboto Flex (SIL Open Font License, siehe `RobotoFlex-OFL.txt`).
