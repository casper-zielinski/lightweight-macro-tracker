# Food & Macro Tracker – Definitionsdokument

**So füllst du es aus:** Ankreuzen mit `[x]`, Freitext nach `>`. Kurz reicht. Wenn du etwas nicht weißt, schreib `?`, dann klären wir es gemeinsam. Abschnitte mit ⭐ sind Pflicht, der Rest ist nice to have.

---

## 1. Warum ⭐

**Was nervt dich an bestehenden Apps (MyFitnessPal, Yazio, FDDB, Cronometer …)?**
> Die ganzen Fragen die die Apps stellen bevor man sie nutzen kann. B. Das es paar mal mehrere Sekunden oder sogar minuten dauert bis man das geloggde sieht, bzw. das die App eine Internetverbindung braucht um sie überhaupt zu nutzen. Sie lange braucht für einfache Sachen (foods adden, meals adden, etc.)

**Was ist dein Ziel?**
- [ ] Muskelaufbau
- [ ] Abnehmen
- [ ] Gewicht halten
- [ ] Performance / Ausdauer
- [ X ] Nur Überblick, was ich esse (und wie viel in Beuzug auf kcal, g Protein, Carbs und Fat)

**Die App in einem Satz** ("Eine App, mit der ich …"):
> Eine App mit der ich einfach und schnell (vordefinierte) meals loggen kann und ich sehen kann wie viele kcal sie haben und g Proteine, Carbs und Fat

**Woran merkst du nach 4 Wochen, dass sie gut ist?** (z. B. "Ich tracke an 6 von 7 Tagen")
> Schnell, einfach zu bedienbar, Favorieten Liste von Foods, vordefinierte Meals bzw. die Fähigkeit Meals zu bauen selbst, bzw. Foods selbst zu adden (mit Namen, g (masse) und die kcal, g Protein, Carbs, Fat) Das Scannen von Foods kann fürs erste ausgelassen werden

---

## 2. Dein Alltag ⭐

**Wann und wo trackst du?**
- [ X ] Direkt beim Essen
- [ X ] Beim Kochen
- [ ] Gesammelt am Abend
- [ X ] Im Voraus (Planung)

**Was isst du typischerweise?**
- [ X ] Selbst gekocht
- [ X ] Verpackte Produkte aus dem Supermarkt
- [ ] Mensa / Restaurant
- [ X ] Immer wieder dieselben Mahlzeiten (sehr ähnliche mahlzeiten)

**Deine 5 häufigsten Lebensmittel oder Mahlzeiten:**
1. Oats
2. Chicken Breast (Roh Abgewogen)
3. Kartofelln
4. Eier
5. Reis

**Beschreib den perfekten Ablauf, um eine Mahlzeit einzutragen** (Schritt für Schritt):
> Ein Plus Button wo eine Liste von den Recent Foods ist. Man kann dann via einer Searchbar nach seinen jeweiligen Foods suchen und sie zu den jetzigen Meal adden oder gleich loggen (Wenn sie zu einem meal geadded worden sind sind sie noch nicht gelogged, das ich damit man zu dem meal andere Foods adden kann und sie dann gemeinsam am Ende gemeinsam loggen kann)

**Wie lange darf das maximal dauern?**
- [ X ] < 5 Sekunden
- [ ] < 15 Sekunden
- [ ] < 1 Minute

---

## 3. Features ⭐

`M` = Muss (Version 1), `S` = Später, `N` = Nie

| Feature | M / S / N |
|---|---|
| Lebensmittel manuell anlegen | M |
| Suche in Online-Datenbank (z. B. Open Food Facts) | S |
| Barcode scannen | S |
| Mahlzeiten / Rezepte speichern | M |
| "Gestern nochmal essen" / Favoriten | M |
| Tagesübersicht (kcal + Macros) | M |
| Wochen- / Monatsstatistik | N |
| Tagesziele setzen | N |
| Ziele automatisch aus Körperdaten berechnen | N |
| Gewicht tracken | N |
| Wasser tracken | N |
| Mikronährstoffe / Ballaststoffe / Zucker / Salz | S |
| Foto → KI schätzt Macros | S |
| Text / Sprache → KI trägt ein | S |
| Homescreen-Widget | M |
| Erinnerungen | S |
| Garmin- / Health-Connect-Daten | S |
| Export / Backup | M |

**Fehlt etwas?**
> 

---

## 4. Nicht-Ziele ⭐

**Was soll die App bewusst NICHT sein oder können?**
- [ X ] Kein Account / Login
- [ Später vielleicht ] Kein eigenes Backend
- [ X ] Keine Social Features
- [ X ] Keine Werbung / kein Tracking
- [ X ] Keine Gamification
> Weitere:

---

## 5. Daten

**Wo liegen deine Daten?**
- [ X ] Nur lokal am Handy (Empfehlung für V1)
- [ ] Lokal + Backup als Datei / Google Drive
- [ ] Cloud-Sync

**Offline nutzbar?**
- [ ] Komplett
- [ X ] Alles außer Online-Suche
- [ ] Egal

**Wie genau müssen die Werte sein?**
- [ ] Grob schätzen reicht
- [ ] Auf ±10 %
- [ X ] Ich wiege alles ab

---

## 6. UI / UX

**Was siehst du als Erstes beim Öffnen?**
>

**Stil:**
- [ X ] Minimalistisch
- [ ] Material You (dynamische Farben)
- [ ] Eigenes Design
- [ ] Dark Mode Pflicht

**Apps, deren Design dir gefällt:**
> SnapCalorie

**Skizze** (ASCII oder Foto einer Zeichnung):

Diese UI gefällt mir sehr

![Home Screen](./WhatsApp%20Image%202026-12-25%20at%2013.11.31%20(1).jpeg)

Das wäre der Home Screen. 

**Was du nicht brauchst ist**: Das Logo, Streak und Chat Bubble Icon. 

Diese Wochenansicht soll angezeigt werden und man kann damit über die Tage Wechseln

Wie im Foto soll dann die Macros gezeigt werden in wie viele kcal gegessen wurden sowie unten wie viel g Protein, Carbs und Fat. Du brauchst keine andere ansicht da.

Das wäre die Obere Hälfte der App


![Untere Hälfte der App. Scrollbare Liste der geloggden Meals/Foods](./WhatsApp%20Image%202026-12-25%20at%2013.20.30.jpeg)

So sollte dann die untere hälfte der App aussehen. Man sollte nach unten scrollen können (wenn der Bedarf dazu ist, also viele meals sind). Die Einzigen Meals sollten dann als Datenfeld haben: Die Liste der Foods und Total Macros (kcal, g Protein & Carbs & Fat) die Uhrzeit und ob es dinner ist ist egal und brauchen wir nicht.

![Das Adden von Foods und Meals](./WhatsApp%20Image%202026-12-25%20at%2013.11.32%20(1).jpeg)

So könnte dann die Ansicht sein um die Foods zu adden. Oben wäre dann die Search bar um die Foods nach ihren namen zu finden bzw. die Meals (da Meals eigentlich einfach eine liste von foods sind würde man einfach nach den food items die drinnen sind suchen bzw. man kann dann meals bearbeiten um ihnen fixe namen zu geben, man muss aber meals kein namen geben)

Die Ansicht wo "Home", "My Favoritest" etc. steht würde man reduzieren auf Home, My Meals und Create. wir brauchen keine Favoriest, Recipes und Foods section (My Foods wäre in dem Fall My Meals). Die Home Ansicht würde wie im Bild die recent meals zeigen, My Meals würde erstelle Meals zeigen die einen namen haben. (Also meals die ich erstellt habe und einen namen gegeben habe) und die create seite würde eine seite sein wo ich foods erstellen kann in dem ich name (muss) kcal und die Macros (Protein, Carbs und Fat in g) eingebe sowie wie viel g von dem es sich bezieht (Also bsp. 100g Kartofelln sind so und so kcal und so viele Macros). 

Man sieht dann im unteren Bereich des Bildes diese Your Meal ansicht mit der nummer an foods die ausgewählt wurden. Das wäre dann in der app auch so. (nur ohne den favorite button) Quik Save würde dann das Meal loggen. Es wäre auch eine gute addition da wo Your Meal steht das man dann wenn man darauf drückt gleich einen Namen den Meal geben kann, sonst wird es ohne namen gesaved. (Dann würde man es in der searchbar suchen mit den namen der foods die gesaved sind)

Die Liste bzw. die Items können so bleiben wie im Bild mit einer kleinen Additon/Änderung. Das Datum kann bleiben, das mit dem Breakfast soll weg und es sollen zwei plus buttons geben. Einen Blauen der es zu den Meal hinzufügt und einen Grünen der es gleich logged. Du siehst auch oben am anfagn der liste ein Recents text und danaben einen button ("Recent Meals"). Tue den Button weg, es soll in dieser liste die recent sachen angezeigt werden die gelogged wurden, also einzelne foods oder meals.

![Wenn man ein Food/Meal anklickt. Also die View des jeweiligen Meals](./WhatsApp%20Image%202026-12-25%20at%2013.11.32.jpeg)

Das Bild zeigt ein Bsp. Meal wo alles Foods angezeigt werden. In unserer App will ich das noch zu allen diesen Foods die kcal und Macros angezeigt werden. Ich will das man aber mit den einzelnen Foods dann paar sachen machen kann
      1. Man kann die Menge ändern des jeweiligen Foods (also zb. man hat 1 Serving = 100g das man auf 2 Servings tut oder die einzelnen g ändert und damit dann auch automatisch die anderen werte (kcal und macros), deafault sollte aber sein das man die g ändert)
      2. Das Food ansich editieren (also wie viel g von diesen Food wie viele kcal hat und Macros, also wie in der Ansicht wo man ein neues Food erstellt nur das halt schon die sachen vordefiniert sind und man dann jeweilige daten ändert)
      3. Eine Swap Funktion, wo man wenn man  drauf drückt auf eine Liste von den recent meals wieder kommt nur diesmal ein button hat der das eine food mit dem einen swapped (statt den zwei + buttons)

Das mit der See full nutrioninal info ist unnötig, Add missing food item sollte dazu geben sowie der button mit save meal (Also changes die gemacht werden und nicht gesaved werden sind by deafault verworfen, aber tut man die ansicht verlassen kommt natürlcih ein modal der fragt ob gesaved werden soll oder die ansicht verlassen werden sollte ohne zu saven bzw. ein cancel button der das modal schließt aber immer noch in der edit meal ansicht ist)


---

## 7. Qualitätsanforderungen

Vorschläge, streich oder ändere, was nicht passt.

| Kriterium | Vorschlag | Deine Vorgabe |
|---|---|---|
| App-Start bis bedienbar | < 1 s | Ja so circe |
| Häufige Mahlzeit eintragen | max. 3 Taps | Ja so circa |
| APK-Größe | < 20 MB | Egal |
| Offline | Tracken geht immer | Ja |
| Datenverlust | Updates löschen nie Daten (DB-Migrationen) | Auch fürs erste nicht nötig |
| Permissions | nur Kamera (Scanner) und Internet | Fürs erste keine Nötig |
| Wartbarkeit | nach 6 Monaten Pause noch verständlich | Ja |
| Tests | Unit Tests für Macro-Berechnung und DB | Ja |

**Priorisiere (1 = am wichtigsten):**
- [ X ] Schnelles Eintragen
- [ ] Schönes Design
- [ X ] Genaue Daten
- [ ] Wenig Code / leicht wartbar
- [ ] Viel dabei lernen

---

## 8. Technik

**Mein Vorschlag:**

| Bereich | Wahl |
|---|---|
| UI | Jetpack Compose + Material 3 |
| Sprache | Kotlin, Coroutines / Flow |
| Architektur | MVVM, ein Modul, Repository Pattern |
| Datenbank | Room (lokale Datenbank, also SQLLite glaub ich) |
| Settings | DataStore |
| DI | manuell, Hilt erst wenn es nervt |
| Barcode | CameraX + ML Kit (oder Google Code Scanner) |
| Lebensmitteldaten | Open Food Facts API + eigene Einträge |

**Dein Handy + Android-Version:**
> Galaxy A22 5G Android 13

**Willst du dabei etwas Bestimmtes lernen?** (z. B. Clean Architecture, KMP, KI-Integration)
> Nicht wirklich um ehrlich zu sein, vielleicht das cleane coden mit AI 

---

## 9. Rahmen

**Zeit pro Woche:**
> Schwer zu sagen

**Wann willst du die App das erste Mal selbst benutzen?**
> So schnell wie möglich

**Wer schreibt den Code?**
- [ ] Ich, du hilfst und reviewst
- [ ] Gemeinsam, Feature für Feature
- [ X ] Du (bzw. Claude Code), ich reviewe

**Veröffentlichen?**
- [ ] Nein
- [ X ] Vielleicht GitHub (Open Source)
- [ ] Vielleicht Play Store

---

## 10. Offene Gedanken

Alles, was nirgends reingepasst hat:
> Ich an sich kenne mich auch mit Macros und dem ganzen, Ich will halt eigentlich wirklich ein Easy-To-Use und Fast-to-Use App haben die wirklich das minimum macht. Für jetzt will ich damit nichts lernen, nichts verdienen oder jegliches. Vielleicht auf Github stellen für Commits und damit Leute es herunterladen wollen aber sonst war es das
