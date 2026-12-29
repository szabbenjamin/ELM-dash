# Mitől szokatlan egy mérés?

A Chevrolet Kalos a saját korábbi útjaidból indul ki. Ha hasonló utakon a hűtőfolyadék eddig jellemzően **8 perc** alatt érte el a 80 °C-ot, most pedig **13 és fél perc** kellett hozzá, az app jelezheti a különbséget. Az eltérés önmagában nem igazol hibát. Az eltérő forgalom, az időjárás és a terhelés is számít.

- **Műszerfal → Szokatlan értékek** mutatja az ellenőrzés állapotát és az eredményt. Az értesítésre koppintva a mentett jelentés nyílik meg.
- **Napló → válassz egy utat → Motor és bemelegedés** mutatja a részleteket. Nyisd le a **Járó motor** és a **Meleg alapjárat** sort a mért jelekhez.
- [A 75 kezelt OBD-adat és a mintavétel](#mérhető-jelek) alatt megnézheted, mit tud értelmezni az app. A tényleges lista az autótól és az adaptertől függ.

## Mikor jön értesítés?

Ha új, pozitív távú út zárult le, a telefon összesíti az előző ellenőrzés óta megtett kilométereket. Az alábbi két feltétel közül az első indítja a vizsgálatot.

1. Összegyűlt **legalább 100 km**. Az app a határt átlépő út végén ellenőriz, menet közben nem szakítja meg a rögzítést.
2. **Hét nap** telt el a legutóbbi ellenőrzés óta. Első alkalommal a legkorábbi új út végétől számít a hét. Az Android a háttérfeladatot késleltetheti.

Frissítéskor az első időszakba legfeljebb az előző hét lezárt útjai kerülnek. Korábbi utak összehasonlítási alapként használhatók. Minden vizsgálat után új időszak kezdődik. Új út nélkül nincs ismétlés.

A telefon az időszak minden értékelhető útját átnézi. Egy mutatóból a legnagyobb eltérés marad a jelentésben az érintett út idejével, a mért és a szokásos értékkel. Csak eltérésről küld értesítést, ha az Androidban engedélyezted. Az eredmény értesítés nélkül is megmarad.

## Hogyan választ hasonló utakat?

Az útnak legalább 1 km hosszúnak kell lennie, legalább 60 másodpercnyi sebességméréssel. Azonos autóprofilú, korábban indult utak közül a táv, az átlagsebesség és az álló helyzetben töltött idő aránya alapján választ legfeljebb 15 hasonlót. Egy mutatóhoz legalább **öt** megfelelő előzmény kell, amelyen az adott érték is rendelkezésre áll.

A szokásos érték a korábbi mérések mediánja. Az eltérés akkor elég nagy, ha eléri mind a táblázat szerinti minimumot, mind az előzmények szóródásához igazított küszöböt. Utóbbi a mediántól vett abszolút eltérések mediánjának (MAD) `3,5 × 1,4826`-szorosa. A határok az alkalmazás érzékenységét szabályozzák. Gyári határértékekért az autó műszaki dokumentációját kell nézni.

| Összehasonlított érték | Legkisebb különbség |
|---|---:|
| 60 / 80 °C elérésének ideje | 2 / 3 perc |
| Megtett táv 80 °C-ig | 2 km |
| Átlagfogyasztás a teljes úton | 1,8 l/100 km |
| Fogyasztás a 80 °C elérése előtt / után | 2,5 / 1,8 l/100 km |
| Álló helyzeti fogyasztás | 4 ml/perc |
| Legmagasabb hűtőfolyadék-hőmérséklet | 10 °C |
| A beszívott levegő legmagasabb és legalacsonyabb hőfokának különbsége | 12 °C |
| Mért feszültség minimuma / maximuma | 0,9 / 0,8 V |
| Átlagos motorterhelés | 14 százalékpont |
| Legnagyobb fordulatszám | 950 ford./perc |
| Átlagos fordulatszám menet közbeni megállásokkal együtt / meleg alapjáraton | 450 / 150 ford./perc |
| Fordulatszám szórásának növekedése meleg alapjáraton | 80 ford./perc |
| Átlagos szívócsőnyomás járó motornál / meleg alapjáraton | 10 / 7 kPa |
| Rövid és hosszú keverékkorrekció, ha elérhető | 7 százalékpont |

További összehasonlítások érhetők el többek között a fojtószelep, a légtömegáram, az előgyújtás, a lambdaértékek, a befecskendezés, az üzemanyagnyomás, az EGR, az olaj és a katalizátor hőmérsékletének adataiból. A tankszint, a külső hőmérséklet és a növekvő számlálók természetes változása önmagában nem vált ki értesítést. Az összes feltétel a [TripPatterns kódjában](../trip/src/main/kotlin/hu/elmdash/trip/VehicleOverview.kt) található.

## Mit jelent a bemelegedés és a fogyasztás?

- **Kezdőpont.** Az idő az első megfigyelt motorjárástól indul. Ha az autó nem ad üzemidőt, az app nem tudja megállapítani, mennyivel korábban indult a motor. A pontosabb méréshez az OBD-kapcsolat már indításkor legyen aktív.
- **Hidegindítás.** Az első 30 másodpercben legfeljebb 50 °C-os első vízhőfok kell. Az első 60 és 80 °C-os vagy melegebb mintához tartozó időt rögzíti az app. A leállás, a 10 másodpercnél hosszabb mérési rés és az igazoltan késői csatlakozás megszakítja a mérést. Ha a 80 °C elérése még várat magára, az addig megfigyelt idő már jelezhet lassulást.
- **Indulási körülmények.** A bemelegedés összevetésénél az induló vízhőfokok között legfeljebb 10 °C lehet a különbség. Ha mindkét úton mértünk induló szívólevegő-hőfokot, ott 12 °C a megengedett eltérés.
- **Fogyasztás.** Az app a mért üzemanyagáramot, ennek hiányában az engedélyezett MAF- vagy MAP-alapú becslést használja. Az útátlaghoz a táv legalább 90%-án kell közös üzemanyag- és távolságmérés. A 80 °C előtti és utáni szakaszokhoz külön-külön legalább 1 km közös mérés és legalább 90% lefedettség kell. Ezeket a szakaszokat azonos fogyasztási forrásokkal hasonlítja össze. Az álló helyzeti fogyasztáshoz 60 másodperc állás és 95% mérési lefedettség kell. [Számítás és beállítások](GUIDE.md#fogyasztás-és-az-indítás-óta-jelentése)
- **Alapjárat.** A külön csoportba járó motor mellett mért, 1 km/h alatti sebesség és legalább 80 °C-os vízhőfok tartozik. Ez álló helyzet alapján közelíti az alapjáratot. Az érzékelőátlagok összehasonlításához érzékelőnként legalább nyolc minta kell járó motornál, öt meleg alapjáraton. Az alapjárati fordulat ingadozásához legalább tizenöt minta kell.

## Mi marad meg?

Minden friss, sikeres mérés időbélyegenként egyszer számít. Az útnapló érzékelőnként tárolja a mintaszámot, a minimumot, az átlagot, a maximumot és a szórást, a meleg alapjáratra külön is. A hiányzó mérés kimarad. A külön bekapcsolható [részletes napló](ROUTE_RECORDING.md) másodpercenkénti OBD-pillanatképeket és az elérhető nyers válaszbájtokat is tartalmazza. A másodpercenkénti pillanatképben egy gyors jel két mintája közül csak a legutóbbi látszik.

A legutóbbi 200 részletes út régi, helyben elérhető JSONL-fájljaiból az app fel tudja dolgozni az első rögzített szakasz méréseit. Az eredeti fájlok érintetlenek maradnak. Hiányzó hideg és meleg fogyasztást utólag nem talál ki.

Az automatikus ellenőrzés a telefonon fut. Az **Elemzés ChatGPT-vel** gomb külön kérésre legfeljebb 12 lezárt út műszaki összesítését és az ellenőrzött hibakódokat küldi el. Az elemzésből kimarad az autó saját neve, a rendszám, az útvonal, a hely, az időbélyeg és a szabad szöveg.

## Mérhető jelek

Az alábbiak a [PID-listában](../obd/src/main/kotlin/hu/elmdash/obd/Pid.kt) szereplő szabványos Mode 01 értékek. Az időköz a kért lekérdezési szünet. A tényleges mintasűrűséget a soros kapcsolat sebessége, az adapter válaszideje és az elérhető jelek száma is befolyásolja. A feszültség forrása a `0142` hiányában az adapter `ATRV` válasza lehet.

A 64 kiegészítő jelet csak a kiválasztott motorvezérlő kifejezett támogatása mellett kérdezi le az app. A gyors alapjelek elsőbbséget kapnak. Folyamatos terhelés mellett tíz alaplekérdezés után juthat sorra egy kiegészítő. A többmezős válaszokból a táblázatban jelölt érték kerül a statisztikába. Az átváltásokhoz lásd a [CSS Electronics J1979-táblázatát](https://www.csselectronics.com/pages/obd2-pid-table-on-board-diagnostics-j1979) és a [Mode 01 képleteit](https://en.wikipedia.org/wiki/OBD-II_PIDs#Service_01).

### 11 alapjel

| Kérés | Mért érték | Egység | Kért időköz |
|---|---|---|---:|
| `0104` | Motorterhelés | % | 1 s |
| `0105` | Hűtőfolyadék | °C | 3 s |
| `010B` | Szívócsőnyomás | kPa | 1,5 s |
| `010C` | Fordulatszám | rpm | 0,5 s |
| `010D` | Sebesség | km/h | 0,5 s |
| `010F` | Beszívott levegő | °C | 2 s |
| `0110` | Légtömegáram | g/s | 0,7 s |
| `0111` | Fojtószelep | % | 1,5 s |
| `011F` | Motor üzemideje | s | 2 s |
| `0142` | Feszültség | V | 3 s |
| `015E` | ECU üzemanyagáram | l/h | 0,7 s |

### 64 kiegészítő jel

| Kérés | Mért érték | Egység | Kért időköz |
|---|---|---|---:|
| `0106` | Rövid keverékkorrekció · 1 | % | 2,2 s |
| `0107` | Hosszú keverékkorrekció · 1 | % | 5,5 s |
| `0108` | Rövid keverékkorrekció · 2 | % | 2,2 s |
| `0109` | Hosszú keverékkorrekció · 2 | % | 5,5 s |
| `010A` | Üzemanyagnyomás | kPa | 5,5 s |
| `010E` | Előgyújtás | ° | 2,2 s |
| `0114` | Lambdaszonda 1 | V | 1,7 s |
| `0115` | Lambdaszonda 2 | V | 1,7 s |
| `0116` | Lambdaszonda 3 | V | 1,7 s |
| `0117` | Lambdaszonda 4 | V | 1,7 s |
| `0118` | Lambdaszonda 5 | V | 1,7 s |
| `0119` | Lambdaszonda 6 | V | 1,7 s |
| `011A` | Lambdaszonda 7 | V | 1,7 s |
| `011B` | Lambdaszonda 8 | V | 1,7 s |
| `0121` | Táv világító hibajelzővel | km | 30 s |
| `0122` | Üzemanyagnyomás a szívócsőhöz képest | kPa | 5,5 s |
| `0123` | Befecskendezési nyomás | kPa | 5,5 s |
| `0124` | Lambda 1 · feszültségalapú | λ | 3 s |
| `0125` | Lambda 2 · feszültségalapú | λ | 3 s |
| `0126` | Lambda 3 · feszültségalapú | λ | 3 s |
| `0127` | Lambda 4 · feszültségalapú | λ | 3 s |
| `0128` | Lambda 5 · feszültségalapú | λ | 3 s |
| `0129` | Lambda 6 · feszültségalapú | λ | 3 s |
| `012A` | Lambda 7 · feszültségalapú | λ | 3 s |
| `012B` | Lambda 8 · feszültségalapú | λ | 3 s |
| `012C` | Kért EGR | % | 5 s |
| `012D` | EGR-eltérés | % | 5 s |
| `012E` | Aktívszénszűrő öblítése | % | 5 s |
| `012F` | Mért tankszint | % | 15 s |
| `0130` | Bemelegedések kódtörlés óta | db | 15 s |
| `0131` | Távolság kódtörlés óta | km | 30 s |
| `0132` | Tankgőznyomás | Pa | 5,5 s |
| `0133` | Légköri nyomás | kPa | 15 s |
| `0134` | Lambda 1 · áramalapú | λ | 3 s |
| `0135` | Lambda 2 · áramalapú | λ | 3 s |
| `0136` | Lambda 3 · áramalapú | λ | 3 s |
| `0137` | Lambda 4 · áramalapú | λ | 3 s |
| `0138` | Lambda 5 · áramalapú | λ | 3 s |
| `0139` | Lambda 6 · áramalapú | λ | 3 s |
| `013A` | Lambda 7 · áramalapú | λ | 3 s |
| `013B` | Lambda 8 · áramalapú | λ | 3 s |
| `013C` | Katalizátor · 1. hengersor, 1. szonda | °C | 5,5 s |
| `013D` | Katalizátor · 2. hengersor, 1. szonda | °C | 5,5 s |
| `013E` | Katalizátor · 1. hengersor, 2. szonda | °C | 5,5 s |
| `013F` | Katalizátor · 2. hengersor, 2. szonda | °C | 5,5 s |
| `0143` | Abszolút terhelés | % | 5,5 s |
| `0144` | Kért keverékarány | λ | 5,5 s |
| `0145` | Relatív fojtószelepállás | % | 5,5 s |
| `0146` | Külső hőmérséklet | °C | 10 s |
| `0147` | Fojtószelep B | % | 5,5 s |
| `0148` | Fojtószelep C | % | 5,5 s |
| `0149` | Gázpedál D | % | 5,5 s |
| `014A` | Gázpedál E | % | 5,5 s |
| `014B` | Gázpedál F | % | 5,5 s |
| `014C` | Kért fojtószelepállás | % | 5,5 s |
| `014D` | Üzemidő világító hibajelzővel | perc | 30 s |
| `014E` | Üzemidő kódtörlés óta | perc | 30 s |
| `0152` | Etanoltartalom | % | 30 s |
| `0153` | Abszolút tankgőznyomás | kPa | 5,5 s |
| `0154` | Tankgőznyomás · 54 | Pa | 5,5 s |
| `0159` | Abszolút üzemanyagnyomás | kPa | 5,5 s |
| `015A` | Relatív gázpedálállás | % | 5,5 s |
| `015C` | Olajhőmérséklet | °C | 5,5 s |
| `015D` | Befecskendezés időzítése | ° | 5,5 s |
