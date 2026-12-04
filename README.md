# Larptok

Lokale TikTok-Mods („Larp“) als Patch-Bundle für Morphe.
Alle Änderungen sind nur auf dem eigenen Gerät sichtbar. Larptok verändert keine Netzwerk-Requests
und sendet nichts an TikTok, was TikTok sonst nicht senden würde.

This app uses code from Morphe. Larptok ist kein Projekt von Morphe.

Ziel: TikTok `com.zhiliaoapp.musically` 47.4.3. Larptok wird zusammen mit dem
Referenz-Bundle angewendet.

## Patches

| Patch | Was er tut |
|---|---|
| Larptok Hub | Eintrag „Larptok Hub“ unten in „Settings and privacy“, mit den Seiten Logs, Info und Mods |
| Video Larp | Button „Larp“ im Teilen-Menü: Likes, Kommentare, Speicherungen, Shares und Caption für jedes Video ändern |
| Fake verified badge | Blaues Verified-Badge auf dem eigenen Profil, in der Titelleiste und (per „Larp Verified“) für andere Accounts überall |
| Customization | Effekte über der App (Schnee, Regen, Konfetti …), Feed-Knöpfe umsortieren, Schriftart (auch eigene Dateien), 15 App-Icons (einfarbig und Bild-Icons), Profil-Animation (Rahmen + Effekt), Hintergründe (Farbe, Muster, Bild/GIF, Video) |
| Ad skipper | Nimmt Werbung aus dem „Für dich“- und „Folge ich“-Feed (auch eingeschobene Mid-Roll-Werbung), bevor sie gezeigt wird |
| Auto-clear search history | Löscht den Suchverlauf auf dem Handy automatisch (bei jedem App-Start oder nach 15 Min / 1 Std / 1 Tag / 7 Tagen) oder sofort |

## Bauen und patchen

```
cd patches && gradlew.bat build
"%JAVA_HOME%\bin\java.exe" -Xmx8g -jar tools\morphe-desktop-2.4.0-dev.3-all.jar patch ^
  -p tools\patches-0.11.0-dev.7.mpp -d "Show follow status" -d "Use system font" ^
  -p patches\patches\build\libs\patches-1.0.0.mpp apks\tiktok-47.4.3.apk
```

`-d "Show follow status"` ist nötig, weil dieser Referenz-Patch dieselben Profil-Methoden
verändert wie „Fake verified badge“. `-d "Use system font"` ist nötig, weil dieser Referenz-Patch
TikToks Schrift-Engine verändert, die „Customization“ für die Schriftart-Wahl hookt.

## Lizenz

GPLv3 mit den Zusatzbedingungen aus [NOTICE](NOTICE) (Morphe, §7).
