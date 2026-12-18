<div align="center">

<h1>SingCraft</h1>
<p><strong>Deine Songs. Dein Minecraft-Himmel.</strong></p>
<p>Synchronisierte Spotify-Songtexte als schwebender 3D-Text in Minecraft.</p>

<p>
  <a href="https://github.com/uyou7277-cloud/SingCraft/releases/latest"><img alt="SingCraft v0.10.0 herunterladen" src="https://img.shields.io/badge/Download-v0.10.0-A987EF?style=for-the-badge"></a>
  <img alt="Minecraft Java Edition 26.3" src="https://img.shields.io/badge/Minecraft-26.3-3C8527?style=for-the-badge">
  <img alt="Fabric Client-Mod" src="https://img.shields.io/badge/Fabric-Client--Mod-DBCAAB?style=for-the-badge">
  <img alt="Spotify Desktop unter Windows" src="https://img.shields.io/badge/Spotify-Windows-1DB954?style=for-the-badge">
</p>

<img src="docs/images/singcraft-sternennebel.png" width="1000" alt="SingCraft zeigt eine goldene Wortmarkierung am Sternennebel-Himmel und das Musik-HUD über einer Minecraft-Welt.">

<p><a href="#installation">Installation</a> · <a href="#das-steckt-drin">Features</a> · <a href="#selbst-bauen">Build</a></p>

</div>

## Das steckt drin

- **Songtexte mitten in der Welt.** Neue Zeilen erscheinen in deiner Blickrichtung und bleiben an ihrem Platz, wenn du weiterläufst. Im Himmelsmodus verankert SingCraft den Text stattdessen am Horizont.
- **Karaoke-Timing.** Wenn Wort- oder Silbenzeitmarken verfügbar sind, wandert die Hervorhebung durch die gesungene Stelle. Mit Zeilen-Timing wechselt der Text im Takt der Zeilen. Du kannst ganze Zeilen oder Gruppen von bis zu zwölf Wörtern anzeigen.
- **Acht animierte Himmel.** Im Reiter **Himmel** kannst du auch ohne laufenden Song zuschauen, wie Wolken vor der Abendsonne vorbeiziehen, Sternschnuppen aufleuchten oder sich die Ringe eines Planeten neigen.
- **Dein Musik-HUD.** Titel, Interpret, Liedtext und Fortschritt auf einen Blick. Position, Größe, Farben und Deckkraft lassen sich im Menü einstellen. Liedtext, Fortschritt und Pegelanimation sind einzeln abschaltbar.
- **Feinschliff im Spiel.** Passe Schriftgröße, Position, Farben, Leuchtrand und Animation mit einer Live-Vorschau an. Mit [LambDynamicLights](https://modrinth.com/mod/lambdynamiclights) kann der Text zusätzlich Blöcke in seiner Nähe beleuchten.

| Goldene Stunde | Mondaufgang | Orbit | Polarlicht |
| :---: | :---: | :---: | :---: |
| ![Abendsonne zwischen rosa Wolken](src/main/resources/assets/singcraft/textures/gui/skies/golden.png) | ![Mond über blauen Wolken](src/main/resources/assets/singcraft/textures/gui/skies/moonrise.png) | ![Ringplanet vor einem türkisfarbenen Sternenhimmel](src/main/resources/assets/singcraft/textures/gui/skies/orbit.png) | ![Türkisfarbenes Polarlicht](src/main/resources/assets/singcraft/textures/gui/skies/aurora.png) |
| **Feuerfinsternis** | **Sturmwirbel** | **Sternennebel** | **Glutrisse** |
| ![Sonnenfinsternis vor glühenden Wolken](src/main/resources/assets/singcraft/textures/gui/skies/eclipse.png) | ![Blauer Sturmwirbel](src/main/resources/assets/singcraft/textures/gui/skies/tempest.png) | ![Violetter Sternennebel](src/main/resources/assets/singcraft/textures/gui/skies/nebula.png) | ![Leuchtende Risse am Nachthimmel](src/main/resources/assets/singcraft/textures/gui/skies/rift.png) |

## Installation

1. Erstelle ein Profil für **Minecraft Java Edition 26.3** mit **Fabric Loader 0.19.5 oder neuer**. [Fabric Installer](https://fabricmc.net/use/installer/)
2. Lege **SingCraft** und die passende **Fabric API** in den `mods`-Ordner des Profils. Ersetze bei einem Update die bisherige SingCraft-JAR. [SingCraft herunterladen](https://github.com/uyou7277-cloud/SingCraft/releases/latest) · [Fabric API 0.166.0 für Minecraft 26.3](https://github.com/FabricMC/fabric-api/releases/tag/0.166.0%2B26.3)
3. Spiele einen Song in der **Spotify-Desktop-App unter Windows** ab, öffne eine Minecraft-Welt und drücke <kbd>K</kbd> für das SingCraft-Menü.

> **Direkt ausprobieren:** Wähle im Menü **In der Welt testen**, um die Animation mit Beispieltexten auch ohne Spotify zu sehen.

SingCraft läuft als Client-Mod und benötigt **Java 25 oder neuer**. Die Tastenbelegung findest du unter **Optionen → Steuerung → Tastenbelegung → SingCraft**.

## Wenn der Text fehlt oder zu spät kommt

Der Status im Menü zeigt, ob Windows die Spotify-Wiedergabe samt Zeitposition meldet und ob für den Song synchronisierte Texte verfügbar sind. Mit einem positiven **Zeitversatz** erscheinen die Wörter früher.

SingCraft liest die Wiedergabe über die Windows-Mediensitzung. Für synchronisierte Songtexte fragt es zuerst lrc.red ab und sucht bei Bedarf bei LRCLIB und AMLL weiter. Für die Textsuche sind weder ein Konto noch ein API-Key nötig. [lrc.red](https://lrc.red/) · [LRCLIB](https://lrclib.net/) · [AMLL](https://amll.dev/reference/http-api/overview)

## Selbst bauen

Mit **JDK 25** im Projektordner unter Windows ausführen:

```powershell
.\gradlew.bat build
```

Die installierbare Mod liegt danach unter `build/libs/singcraft-0.10.0.jar`. Mit `.\gradlew.bat runClient` startest du den Fabric-Testclient.

Die Schrift Barlow wird unter der [SIL Open Font License](src/main/resources/META-INF/OFL-Barlow.txt) mitgeliefert.
