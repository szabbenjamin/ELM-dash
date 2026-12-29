# Chevrolet Kalos

**Magyar nyelvű fedélzeti műszerek és útnapló Androidra** · 0.33.0 · Android 8 vagy újabb · Bluetooth Classic ELM327

Mennyi idő alatt melegszik be a motor? Mennyivel fogyaszt többet hidegen? Megváltozott az alapjárat? Az app a saját autód korábbi útjaival veti össze a friss méréseket. A 2005-ös, ötajtós Kalos 1.2 8V profiljával közvetlen üzemanyagáram-adat nélkül is tud fogyasztást becsülni.

[Első csatlakozás](#első-csatlakozás) · [A 75 kezelt OBD-adat](docs/MEASUREMENTS.md#mérhető-jelek) · [Funkciók](#funkciók) · [Android Auto](#android-auto) · [Build](#build-és-telepítés)

## Képernyőképek

<table>
  <tr>
    <td width="33%" align="center"><b>Műszerfal</b><br><br><a href="docs/images/dashboard.png"><img width="260" src="docs/images/dashboard.png" alt="A piros ötajtós Kalos, a hatótáv, a parkolóhely és a 7, 30 és 90 napos összesítés"></a></td>
    <td width="33%" align="center"><b>Bemelegedés</b><br><br><a href="docs/images/warmup.png"><img width="260" src="docs/images/warmup.png" alt="A 60 és 80 °C elérésének ideje, az addig megtett táv és a két fogyasztás"></a></td>
    <td width="33%" align="center"><b>Szokatlan értékek</b><br><br><a href="docs/images/review.png"><img width="260" src="docs/images/review.png" alt="A 100 km utáni ellenőrzés két út eltéréseit jelzi a szokásos értékekkel együtt"></a></td>
  </tr>
</table>

A képek a 0.33.0 médiás változatából, Android 15 emulátoron készültek. Az összes út, tankolás és szervizbejegyzés kitalált, az élő műszerekhez a beépített szimulátor szolgáltatott adatot. A képekre kattintva megnyílik a teljes felbontás.

## Automatikus ellenőrzés

**Hét nap vagy 100 km után** a telefon végignézi az új, lezárt utakat. Amelyik feltétel előbb teljesül, az indítja az ellenőrzést. A kilométerhatár elérését az app az út végén vizsgálja. Ha nem használtad az autót, nincs új jelentés.

- **Bemelegedés.** Mennyi idő alatt érte el a hűtőfolyadék a 60 és a 80 °C-ot? Hány kilométer kellett hozzá? A program a hasonló hőmérsékletről indult utakhoz viszonyít.
- **Fogyasztás.** Az útátlag mellett külön vizsgálja a 80 °C elérése előtti és utáni fogyasztást, valamint az álló helyzetben elhasznált üzemanyagot.
- **Motor és érzékelők.** Figyeli többek között a meleg alapjáratot és annak ingadozását, a terhelést, a szívócsőnyomást, a fojtószelep állását, a hőfokokat és a feszültséget. Ha az autó szolgáltatja, a keverékkorrekciókat, a gyújtást és a lambdaszondák jeleit is értékeli.

Egy összehasonlításhoz legalább öt hasonló korábbi út kell. Értesítés csak eltérésnél érkezik. A jelentésben egymás mellett látod a mért és a szokásos értéket. A jelzés önmagában nem igazol meghibásodást.

A vizsgálat **helyben, a telefonon fut**. A ChatGPT-értékelés külön gombbal kérhető. [Mérési feltételek, érzékenység és adatkezelés](docs/MEASUREMENTS.md)

## Funkciók

<table>
  <tr>
    <td width="33%" align="center"><b>Élő műszerek</b><br><br><a href="docs/images/dashboard-live.png"><img width="260" src="docs/images/dashboard-live.png" alt="Szimulált sebesség, motoradatok, pillanatnyi és napi fogyasztás"></a></td>
    <td width="33%" align="center"><b>Útnapló</b><br><br><a href="docs/images/journal.png"><img width="260" src="docs/images/journal.png" alt="Az utak távja, fogyasztása, költsége és bemelegedési ideje"></a></td>
    <td width="33%" align="center"><b>Mért értékek</b><br><br><a href="docs/images/measurements.png"><img width="260" src="docs/images/measurements.png" alt="Minimum, maximum, átlag, szórás és mintaszám járó motor mellett és meleg alapjáraton"></a></td>
  </tr>
  <tr>
    <td width="33%" align="center"><b>Saját autó</b><br><br><a href="docs/images/appearance.png"><img width="260" src="docs/images/appearance.png" alt="Az ötajtós Kalos hátulról, rendszám, név, szín és sötétített ablakok"></a></td>
    <td width="33%" align="center"><b>Tankolások</b><br><br><a href="docs/images/fuel.png"><img width="260" src="docs/images/fuel.png" alt="A tank becsült töltöttsége, hatótáv és korábbi részleges és teljes tankolások"></a></td>
    <td width="33%" align="center"><b>Szerviz</b><br><br><a href="docs/images/service.png"><img width="260" src="docs/images/service.png" alt="Óraállás, vizsga, szervizköltségek, elvégzett és esedékes munkák"></a></td>
  </tr>
</table>

| Hol találod? | Mit tud? |
|---|---|
| Műszerfal | Forgatható 3D Kalos saját névvel, rendszámmal, fényezéssel és választható sötétítéssel. Egy koppintás a modell világítását, két koppintás az elakadásjelzőjét kapcsolja. |
| Élő kapcsolat | Fordulatszám, sebesség, vízhőfok, terhelés, 10 másodperces és napi átlagfogyasztás, valamint a további elérhető műszerek. Egy közös Bluetooth-kapcsolat szolgálja ki a telefont és a fejegységet. |
| Parkolás | Kapcsolat nélkül az élő műszerek eltűnnek. A térképes parkolóhely alatt az összesített fogyasztás, a 7, 30 és 90 napos táv, az esedékes karbantartás és a korábbi ellenőrzések láthatók. |
| OBD-hibakódok | Álló helyzetben, frissen mért 0 km/h mellett kézzel olvashatók a tárolt és függő szabványos motorkódok. Az app megőrzi az eredményt. Kódtörlés nincs. |
| Közeli események | Útinform-balesetek és akadályok, valamint katasztrófavédelmi események. A telefon az országos listákat a saját GPS-helyed körül szűri, két külön sugárral. [Beállítás](docs/GUIDE.md#közeli-események) |
| Üzemanyag | Kézi tankolás vagy [blokkbeolvasás](docs/RECEIPT_CHATGPT.md), részleges és teletankolások, [literár és útköltség](docs/TRIP_COST.md), kalibrált tankszint- és hatótávbecslés. |
| Napló | Automatikus útlezárás és összesítés, grafikonok, legutóbbi 200 részletes út, CSV-export. Opcionális [GPS- és OBD-napló, térkép, HTML és ZIP](docs/ROUTE_RECORDING.md). |
| Szerviz | Munkák, költségek, periódusok és műszaki vizsga. Az óraállás fotóról is beolvasható. Az emlékeztető egy hónap vagy 1000 naplózott km után szól újra, élő kapcsolatnál, álló helyzetben. |
| Rádió | A médiás változatban 22 beépített állomás, saját adók, kedvencek, keresés és automatikus újracsatlakozás. [Telefonos nézet](docs/images/radio.png) |
| Beállítások | Autós widget, fogyasztási profil, automatikus kapcsolódás, fiókok, útvégi feltöltés és [napi WebDAV-mentés](docs/GUIDE.md#napi-webdav-mentés) három váltott ZIP-fájlba. |

## Első csatlakozás

1. Álló autónál párosíts egy **Bluetooth Classic SPP** ELM327 adaptert a telefon Bluetooth-beállításaiban. Zárd le más OBD-appok kapcsolatát.
2. Nyisd meg a **Műszerfal → Csatlakozás** oldalt. Engedélyezd a közeli eszközöket, válaszd ki az adaptert, majd koppints az **OBD-kapcsolat indítása** gombra. Az értesítésekhez külön Android-engedély kell.
3. Ellenőrizd a **fogaskerék → Autó és fogyasztás** alatt a profilt. A bemelegedéshez érdemes már motorindításkor csatlakozni. A ténylegesen elérhető jelek a motorvezérlőtől és az adaptertől függenek.
4. Az út után nyisd meg a **Napló → utazás → Motor és bemelegedés** részt. A hőmérsékletek mellett a mintaszámot, a minimumot, az átlagot, a maximumot és a szórást is megtalálod.

[Használati útmutató](docs/GUIDE.md) · [Automatikus OBD-indulás](docs/GUIDE.md#automatikus-indulás-az-android-autóval) · [Tank és útnapló](TANK_AND_JOURNAL.md) · [Váltási jelzések](DRIVING_GUIDANCE.md)

## Android Auto

<table>
  <tr>
    <td width="38%"><a href="docs/images/android-auto-cover.png"><img src="docs/images/android-auto-cover.png" width="320" alt="A 0.33.0 Android Auto műszerborítója szimulált adatokkal"></a></td>
    <td valign="middle"><b>A 0.33.0 műszerborítója demóadatokkal</b><br><br>A médiás változat a rádió borítóján mutatja a fordulatot, a terhelést, a vízhőfokot, a fogyasztást, az úttávot és a hatótávot.<br><br>A kép az app által rajzolt borító. A fejegység dönti el, mekkora helyet ad neki, hogyan vágja meg és milyen vezérlőket rajzol fölé. A műszerek ilyen megjelenítése kísérleti.</td>
  </tr>
</table>

<details>
<summary>Korábbi Android Auto-képernyőképek a Desktop Head Unit szimulátorból</summary>

Ezek a korábbi ELM Dash felületet és a lejátszó elrendezését mutatják. A fenti borító már az új változatból származik.

[![Régi Android Auto osztott képernyő térképpel és médiakártyával](docs/images/android-auto-demo-split.png)](docs/images/android-auto-demo-split.png)

[Teljes lejátszó](docs/images/android-auto-demo-dashboard.png) · [Rádiósor](docs/images/android-auto-demo-radio.png) · [Állomások](docs/images/android-auto-stations.png)

</details>

## Adatok és mentés

A normál útnapló és az automatikus ellenőrzés internet nélkül is működik. A GPS-napló, a közeli események és a WebDAV külön kapcsolhatók be. Az útvonalak és a blokkfotók érzékeny adatokat tartalmazhatnak. A napi mentés ZIP-fájljai nincsenek külön titkosítva, ezért használj privát HTTPS-mappát. A WebDAV-, ChatGPT- és NAP-hitelesítést új készüléken újra meg kell adni. A visszaállításhoz jelenleg ADB kell.

## Build és telepítés

JDK 17, Android SDK 36 és Build Tools 35.0.0 szükséges. A repó gyökeréből futtasd a médiás változathoz tartozó parancsot.

```sh
./gradlew :app:assembleMediaDebug
```

A `mediaDebug` csomagja `hu.elmdash.app.media`. A `phoneDebug` és a `phoneRelease` a telefonos változatok. Az `unsupportedDebug` a Car App Library tesztváltozata. Meglévő telepítés frissítéséhez az eredeti csomag és aláírókulcs szükséges. Eltérő aláírás esetén őrizd meg a telepített appot és az adatait.

[Build és telepítés](docs/GUIDE.md#build) · [Automatizált ellenőrzések](docs/GUIDE.md#tesztelés) · [Mérési és tesztjegyzőkönyv](VALIDATION.md) · [Fejlesztői belépési pont](AGENTS.md) · [Projektátadás](docs/PROJECT_HANDOFF.md) · [GitHub](docs/GITHUB.md)
