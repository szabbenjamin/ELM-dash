# MVP ellenőrzési jegyzőkönyv

Dátum: **2026-09-15**, indítódiagnosztika és AA Média frissítve: **2026-09-16**. Csomagolt verzió: **0.13.0 / 0.13.0-auto-lab / 0.13.0-aa-media**.

## 0.13.0: saját tankolási ár

- Teletankoláskor opcionális betöltött liter és teljes fizetett Ft; számított literár előnézet. A következő utak a legutóbbi áras saját tankolást használják. Összeg nélküli tankolás megőrzi az előző saját árat, előzmény nélkül a költség ismeretlen. Aktív/korábbi utak ára változatlan.
- Internetes árletöltés és automatikus árkitöltés kivéve a controllerből; a forrásjelzés saját tankolásra és dátumára vált új árnál. Régi JSON/árak megmaradnak. Az INTERNET ismét csak a media változatban van.
- 138 teszt sikeres; teljes build, három debug lint és izoláció sikeres. Új tesztek: fizetett összeg/liter, invalid összegek, következő út és változatlan régi ár, összeg nélküli tankolás, controller számítás és JSON-visszatöltés. A korábbi automatikus webes controller-tesztek az eltávolított viselkedéssel együtt megszűntek.
- Samsungon 0.13.0-aa-media telepítve. Tankolási ablak mezői és elrendezése ellenőrizve, mentés nélkül bezárva. A meglévő napló és tankolások megmaradtak. A következő valódi, összeggel rögzített tankolás/út próba még hátravan.

## 0.12.1: hiányzó korábbi árak egyszeri rögzítése

- Kifejezett felhasználói pontosítás: az ár nélküli régi utak friss mai árat kapnak, utólagos jelzéssel. Meglévő ár nem változik, üzemanyag nélküli rekordhoz is menthető ár, de költség nem koholt.
- Új regressziók: csak hiányzó ár kitöltése, cache elutasítása, rögzített ár újrahíváskor változatlan, ár mentése és ismételt controllerindítás duplikált lekérés nélkül. A kapcsolódó trip/controller tesztek, az Auto tesztek, minden build és három debug lint sikeres. Összesen 139 teszt eredménye sikeres (elm/obd az előző változat eredménye).
- Telefonon tényleges HTTPS-lekérés sikeres: 635,5 Ft/l. A korábbi ár nélküli utak egyszer megkapták az árat, `afterStart=true`; a tankolási rekord megmaradt. Nem generáltunk új mesterséges utat vagy új értesítést.

## 0.12.0: induláskori benzinátlagár és útköltség (2026-09-18)

- Holtankoljak.hu aktuális 95 E10 átlagárkártya: helyi HTTPS-letöltés sikeres; az élő oldalból rögzített minimális kártyarészleten a Kotlin-parser 635,5 Ft/l-t választott ki. Ez tesztfixture, nem beégetett alkalmazásár.
- Útazonosítóhoz kötött egyszeri aszinkron lekérés; legfeljebb 7 napos cache hiba esetén; régi utak változatlanok. Becsült költség a Naplóban, út végi értesítésben és CSV-ben, ár/forrás/dátum/cache-jelző mentésével. Régi JSON mezőhiánnyal is betölthető.
- **137 teszt sikeres:** elm 7, obd 6, trip 50, connection 30, auto 6, auto-media 38. Tesztelt parser-szelekció/hibás HTML/valós forrásrészlet, költség, immutábilis útár, cache lejárat, demó, késői válasz, mentés, CSV, értesítés és teljes controllerút. Mindhárom debug lint 0 hiba; négy build és változatizoláció sikeres. A phone INTERNET-engedély most szándékos az árlekéréshez.
- Samsungra 0.12.0-aa-media telepítve. Meglévő utak/tankolás megőrzése és a korábbi utak ár nélküli megjelenítése az alkalmazás saját UI-ján ellenőrizve. Nem hoztunk létre mesterséges valódi utat vagy tankolást. A következő valódi autós indulás mobilhálózatos árlekérése és az abból következő költségértesítés még nincs visszaigazolva.
- Részletes működés: [docs/TRIP_COST.md](docs/TRIP_COST.md).

## 0.11.1: demógomb eltávolítása

- A telefonos Műszerfal és Kapcsolat felületéről eltávolítva a Demó indítása gomb. A műszerfal Csatlakozás gombja teljes szélességű. A tesztszimulátor megmaradt.
- Build (négy változat), media lint és izolációellenőrzés sikeres. Samsungra frissítve; UI-hierarchia igazolja a Csatlakozás gombot és a demógomb hiányát a Műszerfalon. Számítási/adatkezelési változás nem történt.

## 0.11.0: egyszerűbb telefonos navigáció

- Három alsó pont: Műszerfal, Napló, Rádió. Kapcsolat jobb felső, akadálymentes címkével ellátott fogaskerékről; fogyasztási és autóbeállítások innen külön elérhetők. Vissza nyíl és Android Back kezeli a visszalépést.
- Napi összesítés, aktív út, tankolás és mentett utak egy Napló felületen. Napi részletek lenyithatók, a valódi aktív út ugyanaz a rekord, mint amit lezáráskor a napló ment. Demó külön jelzett. Útnullázás megerősítéssel maradt elérhető aktív mérésnél.
- Samsungra telepítve, a tényleges képernyőképen a három alsó pont, a napi adatok és a fogaskerék ellenőrizve. Fogaskerék → Kapcsolat → Autó és fogyasztás → Android Back → Kapcsolat → Back → Napló útvonal sikeres. A napi adatok megmaradtak; nem indult demó vagy mérés, nem módosult tankolás.
- Mindhárom debug APK és phone release build sikeres; debug lint ellenőrzések és változatizoláció sikeres. E kizárólagos UI-átrendezéshez új egységteszt nem készült; a telefonos navigációt közvetlenül ellenőriztük.

## 0.10.0: út végi értesítés

- Külön, normál fontosságú „Út végi összesítés” csatorna: km, liter benzin, átlag l/100 km; részleges/becsült/hiányzó adatok jelölve. Stabil útazonosítóval egyszer küld, a szolgáltatás leállítása nem törli. Kézi útnullázás és demó nem küld ilyen értesítést.
- Kapcsolatvesztés határa 180 s friss RPM nélkül; a controller a véges újrapróbálkozás hibás befejezése után is kivárja. A háttérszolgáltatás megvárja az aktív út lezárását. AA-bontás után az automatikus OBD szolgáltatás 182 s türelmet ad, visszatérő AA megszakítja az időzítőt. Motorleállítás továbbra is 8 s folyamatos 0 RPM, kézi leállítás azonnali.
- Új regressziók: 180 s határ, rövid újracsatlakozás, duplikációmentes értesítés új értesítőpéldánnyal és értesítés törlése után, lokalizált és hiányzó adatok, teljes controller út a hibás kapcsolattól a késleltetett lezárásig. Az AA-élettartam tesztje az új türelmi időt ellenőrzi.
- **128 teszt sikeres**, a három debug változat lintje 0 hiba; három debug APK és phone release build sikeres, négyváltozatos izoláció ellenőrizve.
- Samsungra frissítve: `versionCode=10`, `versionName=0.10.0-aa-media`, POST_NOTIFICATIONS engedély megadva. Az út végi értesítés automatizált Android/Robolectric tesztben ellenőrzött; új valódi autós útlezárást ezen a verzión még nem teszteltünk. Nem hoztunk létre próbaút- vagy tankolási rekordot a telefonon.

## 0.9.0: teletankolás és automatikus útnapló

- A kezelési kézikönyv szerint 45 l névleges tank. Első teletankolási jelzésig ismeretlen szint, utána a valós OBD-ből számított fogyasztás csökkenti a becsült maradékot. Tankolás, út, napi összesítés és kijelzési simítás külön számlálás. A demó nem írja a valódi tankot vagy naplót.
- Egységtesztek: alaphelyzeti ismeretlen tank, 45 l indulás, pontos literlevonás, duplikált időpont, tankolás és opcionális kúti mennyiség, 0–100% határ, adathiány és rövid újracsatlakozás, motorleállítás, motor-újraindítás és runtime wrap, 120 s kapcsolatvesztés, egyszeri folyamat-helyreállítás, duplikációmentes lezárás, kézi útnullázás melletti folyamatos tankkövetés, 200 rekordos korlát és CSV.
- A teljes controller tesztje igazolja a valódi adatúton létrejövő naplót, tankfogyást, visszatöltést, napi adatok megőrzését és demó elkülönítését. A JSON-tár körbejárási tesztje lefedi az aktív vázlatot, nullable adatokat, tankolásokat és lezárt rekordokat. Az AA teszt ellenőrzi az ismeretlen és becsült tankoldalt.
- A fogyasztási modell korábbi, valódi autós ellenőrzése nem jelenti a tank becslésének tankolással végzett kalibrálását. A szint és az út fogyasztása továbbra is becslés, a kimaradás külön jelölt.

- **Samsungon ellenőrizve:** sikeres frissítés `versionCode=9`, `versionName=0.9.0-aa-media`; csak a média változat van telepítve. A Napló lap és a teletankolási űrlap vizuálisan ellenőrizve. Az űrlapot mentés nélkül bezártuk: a tank kiinduló szintje továbbra is ismeretlen, nincs próbából rögzített tankolás vagy út. A korábbi napi adatok megmaradtak. A 0.9 ellenőrzésekor nem volt aktív autós OBD/AA-kapcsolat; a tényleges új út és tankfogyás autós próbája még hátravan.

## 0.8.0: fix fogyasztási egység, rádiónév és magasabb műszerblokk

- A 10 másodperces fogyasztás egysége minden fogyasztási kártyán **l/100 km**. 5 km/h alatt „—” látszik, nincs l/h-ra váltás. Adathiánynál továbbra is szürke marad az utolsó ismert szám. A belső üzemanyagáram és a napi integrálás változatlan.
- A médiafőcím például „≈5,8 • Ma 7,0 l/100 km”; a „Most” előtag megszűnt. Az alsó sor 8 másodpercenként vált az aktuális műszerlap és a rádió neve között. A szüneteltetett vagy kapcsolódó állomást nem jelöli szóló adásnak. A váltás változatlan OBD-adatok mellett is publikálódik; a borítót önmagában a sorváltás nem generálja újra.
- A borító adatblokkja y=44..277, tehát **233 px magas a korábbi 202 helyett (+15,3%)**. A számok is nagyobbak. A y=288..511 terület teljesen adatmentes, natív pixelellenőrzéssel igazolva.
- Új regressziók: álló/lassú jármű és elindulás fix egysége; a 8 s sorváltás határai, rádióállapotok és a médiaszolgáltatás változatlan adatok melletti metaadat-frissítése.
- **Telepítve a Samsungra:** újracsatlakoztatás után sikeres frissítés, `versionCode=8`, `versionName=0.8.0-aa-media`. A telefonos felületen a fix l/100 km egység és a megmaradt napi összesítés ellenőrizve. Ekkor nem volt aktív OBD/AA-kapcsolat; a 0.8 fizikai Carpuride-olvashatósága és a sorváltás fejegységes próbája még nincs visszaigazolva. A sorváltást Robolectricben a szolgáltatás szintjén is ellenőriztük.

## 0.7.0: valódi Kalos fogyasztás és kis AA-kártya

- **Hiba igazolva valódi autóban:** az élő OBD-kapcsolat RPM/MAP/sebesség/hűtőfolyadék adatot adott, de MAF (`0110`) és ECU üzemanyagáram (`015E`) nem támogatott. Korábban nem volt kiválasztott benzines profil, így az ECU_ONLY alapérték lépett életbe. A korábbi mentés fogyasztással párosított szakasz nélkül nem adott értelmezhető átlagot.
- **Javítás utáni élő próba:** friss IAT-adattal a MAP-becslés működött, a telefon és az AA média-session fogyasztást jelzett. Ez működési ellenőrzés, nem tankolással hitelesített pontosságmérés. A konkrét személyes telemetriaminták nem részei a nyilvános dokumentációnak.
- A felhasználó ezután **10 másodperces simítást** kért a Most értékre. A `FuelWindow` csak a megjelenítést simítja, azonos időablakból származó liter/távolság aránnyal; a napi integrálás nyers mintái változatlanok. Tesztelve a hirtelen ugrás, régi minták kiesése, sebességváltás, alapjárat/elindulás, ablakhatár, duplikált időpont és adathiány.
- **10 s simítás:** telefonon és élő AA-sessionben ellenőrizve; a rádió és OBD-adatfolyam megmaradt. A konkrét személyes mérési sor helyett a működési eredményt dokumentáljuk.
- A forrásválasztást és a MAP/IAT-képletet külön egységteszt és MAF/015E nélküli ELM-válaszfixture ellenőrzi a teljes parser → repository → controller → fogyasztás → mentett nap útvonalon. A korábban explicit kiválasztott profil nem íródik felül. A korábbi adathiányos napi szakasz nem kap visszamenőleg kitalált fogyasztást.
- A felhasználó fotói igazolják, hogy a rádió **már megjelent a kis AA-kártyán**, de a host a borító alsó részére rajzolja a feliratot és vezérlőket. Az új 512 px-es kép minden adatot a középső felső félbe tesz. Natív Canvas-teszt ellenőrzi a színeket, a szürke értékmegőrzést és az alsó fél teljes adatmentességét. A módosított kártya végső Carpuride-olvashatóságához felhasználói visszajelzés szükséges.

## 0.6.0: rádió-helyreállítás és AA-indítás (korábbi próba)

- Az utoljára kiválasztott rádió automatikusan indul visszaigazolt AA-projekciós kapcsolatnál; a Rádió lapon ez kikapcsolható. A puszta Bluetooth-kapcsolat vagy az AA nélküli alkalmazásmegnyitás nem indít adást.
- Új automatizált esetek: internet nélküli várakozás, visszatérő hálózat, növekvő retry és 30 s felső határ, beragadt puffer, streamváltás, váratlan streamvég, hangfókusz, végleges hibák, kézi szünet és megsemmisítés utáni retry-tiltás. Az AA-politika külön teszteli az egyszeri indítást, dupla eseményt, kikapcsolt automatikát, megőrzött kézi szünetet, rövid AA-kimaradást és új munkamenetet. A médiaszolgáltatás offline is életben tartja a lejátszási szándékot; az AA bontása nem állítja le a telefonról indított rádiót.
- **Valódi telefonos megszakítási próba:** a Samsungra telepített 0.6.0 Oxygen-adást játszott egy ideiglenes, USB/ADB-alagúton elért helyi relayen keresztül. A relay megszakította a streamet, majd HTTP 503 válaszokat adott. A puffer kifogyása után a session `BUFFERING`, a felirat „Megszakadt az adás • automatikus újracsatlakozás…” lett. A relay visszaállítása után **új lejátszásparancs nélkül `PLAYING / speed=1.0`** állapotba jutott. Az ezt megelőző külön leállítást a felhasználó saját kézi szüneteltetésként igazolta vissza.
- **Kézi szünet elsőbbsége a telefonon:** újabb streammegszakítás után Szünet, majd a relay helyreállítása; több mint 60 másodperc után sem jött létre új média-session. A próbaállomást és az ADB-alagutat eltávolítottuk, a kiválasztott állomás ismét Oxygen; rádió nem maradt bekapcsolva.
- A relayteszt a valódi ExoPlayer és szolgáltatás streamhiba utáni helyreállítását igazolja. **Nem mobilhálózati térerőteszt:** a telefon teljes internetkapcsolatát nem kapcsoltuk ki; a hálózati események logikáját automatizált tesztek fedik. Nem volt jelen AA-fejegység, ezért a 0.6 automatikus rádióindítása és a rádióval aktív kis AA-kártya továbbra is valódi Carpuride-próbára vár.
- Következő autós próba: telefonos app bezárva, AA csatlakozik → utolsó rádió és automatikus OBD; hosszabb térerőkimaradás → várakozás, internet visszatér → élő adás; kézi Szünet → csend marad; AA bontása → csak az AA által indított rádió áll le 5 másodperc után.

## 0.5.0: automatikus OBD-kapcsolat (korábbi változat)

- A hivatalos CarConnection API projekciós állapota és a kiválasztott Bluetooth-fejegység ACL-eseménye indítja az automatikát. Csak a mentett OBD-adapterhez kapcsolódik. Az ébresztő fejegység külön mentett beállítás.
- Automatizált tesztek: egyszeri indítás/dupla esemény, kikapcsolt automatika, hiányzó adapterbeállítás, kézi megállítás elsőbbsége, idegen Bluetooth-eszköz kizárása, később (a szokásos 5 próbán túl) elérhető adapter, megállítás utáni retry-tiltás, rövid AA-kimaradás áthidalása, tartós AA-bontás és kézzel indított mérés védelme. Az autótól távoli kézi leállítás nem tiltja a következő AA-kapcsolatot.
- **Telefonos beállítás:** Samsung Galaxy Z Fold4 / Android 16; megmaradt a korábbi OBDII-adapter és a mérési előzmény. A megfigyelt `W113-01e20b` eszköz lett a fejegység-ébresztő, automatika bekapcsolva. Az Android akkumulátor-optimalizálás alóli kivétel a rendszer engedélyező felületén megadva, a kivétellistában ellenőrizve.
- **Telefonos futáspróba:** fejlesztői paranccsal, az app saját UID-jával és saját Android-felhasználóján indított automatikus ObdService. A telefonos Activity háttérbe küldése után is sikeres connectedDevice foreground indítás. A külön végső próbán a folyamat indulás előtt `19 (CACHED_EMPTY)` állapotú; a rendszer naplója `uidState: CEM`, `code:SYSTEM_ALLOW_LISTED`, majd `isForeground=true`, `types=connectedDevice` állapotot rögzített. Így ezt a próbát már nem az Activity előtéri állapota engedte. Távol lévő OBD-adapternél RETRY állapot és folyamatos újrapróbálkozás. A 329-es saját értesítés címe „Nincs kapcsolat az autóval”, a 327-es foreground értesítés szövege ugyanezt és az automatikus újrapróbálkozást mutatta. A végén a tesztszolgáltatást leállítottuk.
- Ez **nem valódi AA-csatlakozási esemény és nem igazolt autós hidegindítás**. A Carpuride és az autó nem volt jelen; az AA/ACL indítási politika Robolectric tesztben ellenőrzött. A következő autós próba: telefon zárolva, W113 vezeték nélküli AA csatlakozik, OBD bekapcsolva → automatikus élő adatok; majd gyújtás/adapter megszakítása → figyelmeztetés és újrapróbálkozás.
- Nincs demó vagy rádió automatikus indítása, nincs képernyő előtérbe kényszerítése, nincs bootkori folyamatos keresés. Kézi Leállítás szünetelteti az automatikát; az AA-bontás csak az automatika saját mérését állítja le.

## 0.4.0: rádió és naptári napi fogyasztás

- 14 állomás streamjének HTTP 200 / audio Content-Type / 2048 bájt ellenőrzése sikeres; a megadott Oxygen URL AAC-adást szolgáltat. A forráslista: [RADIO_STATIONS.md](RADIO_STATIONS.md).
- Media3 ExoPlayerrel tényleges rádiólejátszás, mentett állomásválasztás, kedvencek, keresés és saját streamlista készült. A média-session állapota a valódi lejátszót követi.
- A napi liter/km és súlyozott fogyasztási átlag a helyi naptári naphoz kötött. Az éjféli váltás, motor-újraindítás, kézi útnullázás, újranyitás, adathiány és a demó valódi mentéstől való elkülönítése automatizált teszttel ellenőrzött.
- A négyrészes 320 × 320 pixeles AA műszerkép natív Canvas renderrel ellenőrizve: RPM, vízhőfok, MOST l/100 km, MAI ÁTLAG l/100 km, színes jelzés és nyíl.
- **Samsungon telepítve és ellenőrizve:** Oxygen (AAC) és Retro (MP3) sikeresen jutott tényleges `PLAYING / speed=1.0` állapotba. A következő gomb Oxygenről Retróra, az előző vissza Oxygenre váltott. Szünet után a rádiólejátszó felszabadult, a demó tovább gyűjtötte a napi liter/km adatot. Fordítva is ellenőrizve: az adatfolyam leállítása után az Oxygen `PLAYING` maradt, a műszeradatok „utolsó” jelzést kaptak. A telefonos rádiólap és a négyértékes grafika vizuálisan ellenőrizve. A rádió az Activity háttérbe küldése után is PLAYING maradt. A próba végén mind a rádiót, mind a demót leállítottuk; a kiválasztott állomás Oxygen maradt.
- **A 0.4.0 jobb oldali kis AA médiakártyáját még nem teszteltük tényleges fejegységen:** a felhasználó időközben eljött az autótól. A 0.3.0 alábbi autós visszaigazolása nem bizonyítja ezt az új elrendezést.

## Korábbi autós eredmény

**Valódi autós megjelenítés visszaigazolva:** a felhasználó a vezeték nélkül kapcsolódó Carpuride-on előbb a statikus médiafelületet, majd az új **ELM Dash • AA Média 0.3.0** változó demóadatait is látta. Az Android Auto ténylegesen a `hu.elmdash.app.media/hu.elmdash.media.DashboardMediaService` szolgáltatáshoz kötődik. Ez a médiafelület kísérleti használata; az alábbi korábbi Car App Library / DHU eredményektől külön kezelendő. A valódi ELM-adatkapcsolat a fenti 0.7-es autós próbában már igazolt.

**Megmaradó korlát:** az eredeti Car App Library / Auto Lab csomagot a telefon normál AA-indítója elutasítja. Ez nem akadályozta az új, külön média változat indítását.

Az Auto Lab **0.2.0** telepítve és futtatva a Samsung Galaxy Z Fold4 (SM-F936B) telefonon, Android 16 / API 36 rendszerrel. A telefon Android Auto **17.6.663454-release** verziója a Google **Desktop Head Unit 2.0 macOS ARM64** szoftveres fejegységével ténylegesen megjelenítette és frissítette az alkalmazás adatait. A képernyőképek erről a futásról készültek; az OBD-adatok demó adatok.

**A nagy fordulatszám–vízhőfok grafika telefonos/DHU-ellenőrzése sikeres.** A színes háttér, a becsült fokozat, a fel- és visszaváltási nyíl, valamint a leállítás utáni szürke értékmegőrzés látható a valódi Auto hoston. A számértékek a grafika mellett a négy stabil adatsorban is olvashatók.

## Build és automatizált ellenőrzés

JDK 17, Gradle Wrapper 8.13, AGP 8.13.2, Kotlin 2.2.21, compile/target SDK 36.

| Ellenőrzés | Eredmény |
|---|---|
| `:elm:test` | 7 sikeres teszt |
| `:obd:test` | 6 sikeres teszt |
| `:trip:test` | 43 sikeres teszt: fogyasztás/út, tank és napló, MAP-becslés, 10 s simítás, vezetési jelzés, napi összesítés |
| `:connection:testDebugUnitTest` | 23 sikeres teszt |
| `:auto:testDebugUnitTest` | 6 sikeres Robolectric teszt |
| `:auto-media:testDebugUnitTest` | 38 sikeres teszt, rádió-helyreállítással, AA-munkamenettel, állomástárral és natív grafikai ellenőrzéssel |
| Összesen | **123 teszt, 0 hiba, 0 sikertelen teszt** |
| `:app:lintPhoneDebug`, `:app:lintUnsupportedDebug`, `:app:lintMediaDebug` | 0 hiba; változatonként 17, újabb függőségverziót jelző figyelmeztetés |
| `assemblePhoneDebug`, `assembleUnsupportedDebug`, `assembleMediaDebug` | Sikeres, aláírt debug APK-k |
| `assemblePhoneRelease` | Sikeres, aláíratlan telefonos release APK |
| `scripts/verify_variants.py` | Mind a négy változat manifest-ellenőrzése sikeres |
| `unsupportedRelease`, `mediaRelease` | Letiltva; nincs ilyen assemble task |

A régebbi Car App Library fejléc-setterek fordítási deprecation figyelmeztetést adnak; a minimum Car API 1 kompatibilitást szolgálják. Nem építési hibák. A GitHub Actions munkafolyamat ugyanezekre az ellenőrzésekre van beállítva; távoli CI-futást ebben a munkában nem indítottunk.

### Lényeges regressziós esetek

- AA Média: adathiánykor nincsenek kitalált számok, minden kért PID megjelenik, a demó eredete leállítás után is látható; a korábbi értékek szürkék és a nyíl megszűnik. Az öreg vízhőfok képpontszíne natív Canvas tesztben is szürke.
- AA Média: változatlan számértékeknél az időbélyeg önmagában nem vált ki új médiafrissítést; hamis csomag/UID pár és idegen kliens elutasítva. A session csak tényleges hanglejátszáskor jelez PLAYING állapotot; a médiaböngésző megnyitása önmagában nem indít rádiót vagy adatgyűjtést; a visszaigazolt AA-esemény külön indítja az engedélyezett automatikát.

- CAN 11/29 bit, tömör és szóközös ELM-válaszok, legacy fejléc, echo, hibás és hiányzó adatok.
- ECU-választás, PID-dekódolás, támogatási maszk, soros hozzáférés és feszültséghelyettesítés.
- Friss adat időbélyege és állapotideje együtt publikálódik: nincs két frissítés közötti hamis adatkimaradás.
- Megszakadás és újracsatlakozás közben a kijelzett utolsó számérték megmarad; a számítás továbbra is csak friss adatot fogad el.
- Hiányzó fogyasztás vagy sebesség nem változtatja meg a megtartott fogyasztási értéket és mértékegységet.
- Fogyasztási átlag azonos lefedettségű szakaszokból, alapjárati fogyasztás, MAF-becslés csak választott benzines profilnál, adatrések, motor-újraindulás és futásidő-túlcsordulás.
- A főlap és a három részletes Auto sablon négy sorral érvényes. Car API 4+ nagy kép és Car API 3 soronkénti képes fallback, állandó sorcímek, demójelzés és stale színszakasz ellenőrzött.
- Kalos váltási jelzés: stabil fokozatbecslés, nagy terhelés miatti felváltás-tiltás, ötödikben nincs felváltás, elsőben nincs visszaváltás, hideg/melegedő vagy túl magas vízhőfoknál nincs nyíl. Hiányzó/öreg adat és kuplungolásra utaló arányváltozás visszavonja a nyilat; rövid zaj nem vált ki javaslatot.

## Készüléken és emulátorban végzett próba

Az Auto főlapra vonatkozó megfigyelések a 0.2.0 grafikus változat tényleges telefonos futásából származnak. A telefonos/emulátoros kísérőfelület és az alap részletes adatlapok a korábbi MVP-ellenőrzésen is átmentek.

| Felület / helyzet | Megfigyelés |
|---|---|
| Samsung telefon, Compose dashboard | A telepítés és a demó adatfolyama működik |
| Android 35 emulátor | Demó, leállítás, útadatok és üzemanyagprofil felület működik |
| Széles emulátorkijelző | A dashboard rácsa a szélességhez alkalmazkodik |
| Telefonos adatfolyam leállítása | Számok megmaradnak szürkén, „Utolsó ismert adat” jelzéssel |
| Android Auto indító, tényleges telefon + DHU | Az ELM Dash Auto Lab ikon látható és elindítható |
| Auto főlap | Nagy színes RPM/vízhőfok grafika; RPM/terhelés, vízhőfok, fogyasztás/útátlag és sebesség/kapcsolat sorok |
| Auto melegedés | Kék háttér, nincs váltási nyíl |
| Auto visszaváltás | 1691 rpm, 82% terhelés, becsült 4. fokozat mellett sárga háttér és ↓ |
| Auto felváltás | 3209 rpm, 35% terhelés, becsült 4. fokozat mellett sárga háttér és ↑ |
| Auto leállított grafika | Megmaradó RPM és vízhőfok szürkén, váltási nyíl nélkül |
| Auto Motor lap | RPM, sebesség, terhelés és hűtőfolyadék frissül |
| Auto Szenzorok lap | MAP, TPS, feszültség és MAF megjelenik |
| Auto fejléc Demó gomb | A szimuláció közvetlenül az autós felületről elindul |
| Auto fejléc Leállítás gomb | Az adatfolyam leáll; az RPM/sebesség/hőmérséklet utolsó értéke szürkére vált, megmarad |
| Auto újraindított demó | A mért értékek ismét frissülnek |

A DHU 1280 × 720, 160 dpi, érintéses konfigurációban futott. Az Android Auto a jobb oldali térképet és a többablakos elrendezést maga kezelte. Az alkalmazás a host által rajzolt PaneTemplate felületen futott.

**Kapcsolat:** Android Auto fejlesztői mód → head unit server → `adb forward tcp:5277 tcp:5277` → `desktop-head-unit --headless --adb=5277`. A közvetlen USB accessory mód szinkronizációs hibával (`-251`) leállt; az ADB-s út működött. Az Unknown sources kapcsoló nem kellett ehhez a sikeres futáshoz.

## Android Auto indító-elutasítás (2026-09-16)

Készülék: Samsung Galaxy Z Fold4, Android 16; Android Auto 17.6.663454-release. A head unit server nem futott a vizsgálat alatt.

- Az `hu.elmdash.app.unsupported` 0.2.0-auto-lab csomag telepítve, engedélyezve és megnyitva volt. Az Android csomagkezelő megtalálta az exportált `hu.elmdash.auto.DashboardCarService` szolgáltatást és az IOT kategóriát.
- A normál AA alkalmazásindító látható és rejtett alkalmazásai között sem szerepelt az ELM Dash.
- Az AA naplójának ismétlődő, csak a saját csomagra szűrt üzenete: `CAR.VALIDATOR: Package DENIED; failed all other checks [hu.elmdash.app.unsupported]`.
- A változatlan APK újratelepítése `com.android.vending` telepítő-metaadattal, majd az Android Auto újraindítása után is fennmaradt az elutasítás. Ez nem valódi Play-telepítés. A próbát visszaállítottuk: a telepítő ismét `com.android.shell`.
- Az AA fejlesztői menüjében a „Fejlesztői” alkalmazási mód próbája és az AA újraindítása sem jelenítette meg az alkalmazást; az új folyamat naplója is elutasítást jelzett.

**Következtetés:** a napló az Android Auto csomagelfogadási ellenőrzésének elutasítását bizonyítja, annak pontos belső feltételét nem nevezi meg. A manifest szolgáltatása felderíthető; az OBD-kapcsolat vagy a dashboard rajzolása ennél a hibánál még el sem indul. A Google [valódi járműves tesztelési dokumentációja](https://developer.android.com/training/cars/testing#test-in-real-vehicles) megbízható telepítési forrást ír elő. Az „Unknown sources” kivétel a Car App Library alkalmazásaira nem vonatkozik.

**A Car App Library ág lehetséges terjesztési próbája:** a meglévő Auto Lab APK tényleges telepítése saját Play Console Internal App Sharing linkről. Ehhez fejlesztői fiók és feltöltés szükséges; ilyen feltöltés vagy telepítési próba még nem történt. Ez a terjesztési út önmagában nem teszi az OBD-dashboardot hivatalosan támogatott kategóriává, és nem garantálja a fizikai fejegységes sikert.

### Külön, régi projection API kompatibilitási próba

A Play-fiók nélküli lehetőség vizsgálatához a fő projekten kívül készült egy kisméretű `hu.elmdash.legacyprobe` tesztalkalmazás. Az [AA Torque forrásában](https://github.com/agronick/aa-torque/blob/master/app/src/main/AndroidManifest.xml) látható `CarActivityService`, `CATEGORY_PROJECTION` / `CATEGORY_PROJECTION_OEM`, valamint `service` / `projection` descriptor útját használta. A próba nem olvasott OBD-adatot, és nem helyettesítette az Auto Lab alkalmazást.

- A külön debug build sikeresen lefordult és települt a Samsungra; a telefonos indítóképernyője elindult.
- Az AA „Ismeretlen források” kapcsolóját a próba idejére bekapcsoltuk, majd újraindítottuk az AA-t. A tesztapp a látható/rejtett indítólistában sem jelent meg.
- A napló: `Package DENIED; failed all other checks [hu.elmdash.legacyprobe]`.
- A próbacsomag `com.android.vending` telepítő-metaadattal történő újratelepítése után az új AA-folyamat ugyanígy elutasította. Ez sem volt valódi Play-telepítés.
- A sikertelen próbacsomagot eltávolítottuk, az „Ismeretlen források” kapcsolót visszaállítottuk kikapcsoltra. Az Auto Lab telepítője továbbra is `com.android.shell`. A külön teszt nem módosította a kiadott APK-kat vagy a projekt moduljait.

Ez a vizsgálat kizárólag ennek a helyi telepítési módszernek és SDK-nak az eredményét igazolja a teszttelefonon. Nem bizonyítja, hogy minden nem hivatalos út lehetetlen, és nem igazolja a projection API autós felületének elindulását. A felhasználó azóta Carpuride fejegységet és vezeték nélküli kapcsolatot jelzett. A felhasználó később W113 jelölést adott meg; ehhez egyértelmű gyártói adatlapot nem sikerült azonosítani. A W103/W103 Pro műszaki adatait ezért nem vetítjük automatikusan erre a készülékre. A [gyártó szerint](https://carpuride.com/blogs/guide/carpuride-device-android-phone-compatibility-statement) a vezetékes Android Auto támogatása modellenként eltér; USB-s köztes adapter ezért a pontos típus ellenőrzése nélkül nem javasolható. A telefonon megfigyelt csomagelutasítás továbbra is fennáll.

### Médiafelület: sikeres valódi Carpuride megjelenítés

A Car App Library és a régi projection út elutasítása után külön `hu.elmdash.mediaprobe` tesztapp készült a hagyományos `android.media.browse.MediaBrowserService` felületre. Statikus, „TESZTADAT” feliratú 2400 rpm / 89 °C adatot mutatott. A felhasználó ezt a **valódi Carpuride médialejátszójában** visszaigazolta; ez már nem DHU-s megfigyelés.

- A telefonon ellenőrzött AA beállítások: **Fejlesztői alkalmazásmód**, **Ismeretlen források bekapcsolva**. A vezeték nélküli AA aktív maradt, a head unit server nem futott.
- A statikus próba normál ADB-telepítéssel jelent meg, hamis Play-telepítőazonosító nélkül. Az Auto Lab ugyanebben az állapotban továbbra is `Package DENIED` választ kapott.
- Ezután a fő projektbe külön `auto-media` és közös `dashboard-graphics` modul, valamint `mediaDebug` változat került. A Canvas műszerkép és a Kalos tanácsadó közös a két autós UI-val.
- A **0.3.0-aa-media** APK a Samsungra települt; az Auto Lab helyi beállításait átmásoltuk, az eredeti app adatait meghagytuk. Az új csomag Bluetooth- és értesítési engedélyt kapott; a korábbi alkalmazást leállítottuk, hogy ne foglalhassa ugyanazt az adaptert.
- Az új telefonos UI-n a demó működött: például 1694 rpm, 89 °C, 82% terhelés, 46 km/h; a számok a transport–parser–PID–számítás adatútból származtak.
- A felhasználó visszajelzése: **„látszódnak mocorgó adatok … az AA képernyőn”**. A teljes alkalmazás változó demóadatainak megjelenése fizikai fejegységen ezzel visszaigazolt.
- A saját média-session állapota a telefonon `active=true`, `PAUSED`, `speed=0.0`. A metadata például **3623 rpm • 92 °C**, **DEMÓ • 35% terhelés • 126 km/h • ≈5. fokozat**. A kliens a valódi `com.google.android.projection.gearhead:projection` folyamat.
- Leállításkor a valódi telefonon az AA-nak küldött metadata **1712 rpm • 92 °C** maradt, a terhelés és sebesség „utolsó” jelölést kapott. Egy későbbi kiolvasás ugyanezeket az értékeket adta vissza; a telefonos UI is „Utolsó ismert adat” állapotot mutatott. Ezután a demót újraindítottuk.
- A színes műszerkép autós olvashatóságának és a szürkülés láthatóságának felhasználói visszajelzése még hiányzik. Az automatizált tesztek az értékmegtartást, nyílelvételt és a bitmap szürke színét ellenőrzik.
- A külön statikus `hu.elmdash.mediaprobe` csomagot az új változat sikeres megjelenése után eltávolítottuk. A régi Auto Lab app és annak saját beállításai megmaradtak.

Az AA Média nem játszik hangot, nem kér hangfókuszt és nem állít `PLAYING` állapotot. A médiafelület dashboardként használata továbbra is nem hivatalos kísérlet, nem Play-kompatibilitási állítás. Az Android Auto médianézetének elrendezése és frissítési korlátja a host döntése.

## Még szükséges valódi autós próba

A fizikai Carpuride-on a médiaút és a változó demóadatok megjelenése már visszaigazolt. A következők **még nincsenek hardveren igazolva**:

- Bluetooth SPP kapcsolat és újracsatlakozás konkrét adapterrel; K-line / CAN busz időzítések és klónkompatibilitás.
- Az autó tényleges PID-támogatása, ECU-választása, fogyasztási adatainak pontossága és észlelt úthatárai.
- Hosszú háttérmérés Samsung akkukezelés mellett és tényleges kapcsolatkimaradásból helyreállás.
- Színes műszerkép olvashatósága, tartós frissítési viselkedés és együttműködés zenével / navigációval a médiafelületen; más telefonok / fejegységek elfogadása.

Az `unsupportedDebug` IOT kategóriát használó fejlesztői kísérlet. A sikeres DHU-próba nem jelent Play-jóváhagyást vagy minden fejegységre érvényes kompatibilitást. A pontos párosítási, számítási és Android Auto korlátok a [README-ben](README.md) szerepelnek.

## 2026-10-09 – 0.14 GPS / részletes menetnapló / WebDAV

- Teljes CI-parancs helyben sikeres: elm/obd/trip/connection/auto/auto-media tesztek, három debug lint, phone/unsupported/media debug build és phone release build. **143 teszt, 0 hiba**; `BUILD SUCCESSFUL`.
- `python3 scripts/verify_variants.py`: mind a négy változat elkülönítése rendben. A hálózati engedély immár minden változatban szükséges a WebDAV-hoz; média- és Car App szolgáltatás csak a megfelelő változatban van.
- Új automatizált esetek: HTTPS/célútvonal-validáció; célhoz kötés és jelszócsere; MKCOL/PUT, hitelesítés, átirányítás tiltása és HTTP hibabesorolás; GPS elévülése és hiányzó PID null; demó kizárása; valódi út fejléc/minta/lezárás sorrendje; félbehagyott JSONL-sor helyreállítása.
- A csatlakoztatott telefon meglévő `hu.elmdash.app.media` csomagja sikeresen frissült `adb install -r` útján. Megnyitás után az UI-hierarchia a **0.14** verziót mutatta. Appadatot nem töröltünk, demóutat/tankolást nem rögzítettünk.
- Az új beállítási oldal teljes telefonos vizuális ellenőrzése **függőben**: a felhasználó használja a telefont, és kérésére a próbát későbbre hagytuk. GPS-engedélyt nem állítottunk át és valós helyadatot nem gyűjtöttünk.
- Saját WebDAV-fiók nincs konfigurálva; a szerverrel, tényleges GPS-mozgással és Android Auto háttérindítással végzett végpontok közötti teszt **nem történt meg**. A helyettesített szerverteszt nem bizonyítja a felhasználó szerverének kompatibilitását.
- Részletek és bekapcsolás: [docs/ROUTE_RECORDING.md](docs/ROUTE_RECORDING.md).

## 2026-10-09 – 0.15 útrészletek / OSM / HTML

- Új RouteReport-tesztek: ismételt GPS-fixek kiszűrése, hosszú kimaradás szakaszolása, érvénytelen koordináta eldobása, GPS nélküli út, célazonosító kihagyása a HTML-adatokból, HTML/script törőszöveg biztonságos beágyazása. 145 teszt, 0 hiba a teljes modulteszt-készletben.
- Böngészős próba kizárólag szintetikus GPS-pontokkal: Leaflet útvonal és kezdő/végpont; zoom és teljesút-gomb; OSM betöltés után 6/6 látható csempe betöltött; attribution jelen van. 420 px-es nézetben document.scrollWidth = innerWidth = 420, nincs vízszintes kilógás. A HTML kártyái és térképe vizuálisan ellenőrizve.
- A telefonhoz nem nyúltunk: a felhasználó korábban jelezte, hogy használja. A Compose teljes képernyős ablak és az Android WebView tényleges telefonos próbája, illetve a 0.15 telepítése még hátravan. A telefonon utoljára igazolt telepítés 0.14.
- A JSONL és HTML éles WebDAV-feltöltése nincs felhasználói szerveren igazolva. Az OSM interaktív nézet hálózati tesztje nem WebDAV-teszt.
- Végső ellenőrzés: minden modulteszt, `lintMediaDebug`, mindhárom debug APK és `phoneRelease` build sikeres (`BUILD SUCCESSFUL`, 2m 13s). `verify_variants.py`: mind a négy változat elkülönítése rendben. `git diff --check`: rendben.

### 0.15 telepítés és éles WebDAV-próba előkészítése

- A felhasználó későbbi engedélyével a meglévő `media` csomag ADB-frissítése sikeres; az UI-hierarchia 0.15 verziót igazolt. Meglévő adat nem törlődött.
- A telefon ismét használatban volt; a felhasználó visszajelzése után a vezérlést leállítottuk. A WebDAV-hitelesítést az appba még nem mentettük, mobilos feltöltés nem indult.
- A laptopról indított HTTPS-elérési próba TCP-kapcsolat-elutasítás miatt meghiúsult, még HTTP-hitelesítés előtt. Ez nem bizonyít hibás jelszót vagy a mobilról való elérhetetlenséget. Éles feltöltési siker továbbra sincs igazolva. Szervercímet és hitelesítő adatot nem rögzítünk a projektben.

### Éles telefonos WebDAV-próba és GPS-beállítás – sikeres (2026-10-09)

- A felhasználó új engedélyével a 0.15 telefonos beállítási oldalán saját WebDAV-célhelyét és alkalmazásjelszavát mentettük. A hitelesítés titkosított `secret` mezőben tárolódik; a repó nem tartalmaz címet vagy jelszót.
- Elkülönített, egyértelműen tesztnek jelölt, szintetikus GPS-adatokból álló JSONL-t helyeztünk a részletesnapló-tárolóba. A valódi összesítő útnapló/tank/nap nem módosult. A Feltöltés újrapróbálása a tényleges WorkManager-folyamatot indította; a telefon legenerálta a HTML-t és feltöltötte mindkét fájlt. `jsonl+html-v1` sikerjelölő és sikeres UI-státusz igazolva.
- A telefonról külön HTTPS GET-tel visszaolvastuk a távoli fájlokat. JSONL pontos tartalmi egyezés; HTML CRLF/LF normalizálás után azonos. A HTML letöltött példánya 169403 byte, az eredeti 170090 byte; a különbség kizárólag sortörés.
- A konkrét szerver HTML-válasza `Content-Type: text/plain`, `Content-Disposition: attachment`, `Content-Security-Policy: default-src 'none'`. A WebDAV-link emiatt nem interaktív HTML-hosting. Feltöltés rendben; közvetlen webes térképmegjelenítés ezen a végponton korlátozott. Szerverkonfigurációt nem változtattunk.
- Pontos és háttérbeli helyengedély a rendszer felületén engedélyezve; `ACCESS_FINE_LOCATION` és `ACCESS_BACKGROUND_LOCATION` granted=true. Rögzítés és automatikus feltöltés bekapcsolva. Valós autós/GPS-útpróba továbbra sem történt.
- Régi, GPS nélküli út teljes képernyős Compose/WebView-részletezője telefonon megnyitva és képernyőképpel vizuálisan ellenőrizve: összesítő kártyák, hiányzó GPS magyarázata, bezárás működik. A felhasználói képernyőkép nem került a repóba.

## 2026-10-09 – 0.15.1 keresztény rádiók

- Hat új, hivatalos oldalról származó HTTPS MP3 stream; mindegyik HTTP 200 + audio/mpeg + 4096 bájt GET-próba és ffprobe MP3/44,1 kHz azonosítás sikeres. Részletek: RADIO_STATIONS.md.
- `:auto-media:testDebugUnitTest`, `:app:lintMediaDebug`, `:app:assembleMediaDebug`: BUILD SUCCESSFUL. A meglévő katalógusteszt állomásszáma 20-ra frissült.
- `verify_variants.py`: izoláció rendben; ebben a módosításban csak a mediaDebug APK épült újra, a többi változat korábbi buildjének manifestjét ellenőrizte.
- Telefonos telepítés és új állomások tényleges Android/AA-lejátszási próbája még függőben: az ADB jelenleg nem lát csatlakoztatott készüléket.


## 2026-10-19 – 0.16.0 Útinform első változat

- `:traffic:test`, `:connection:testDebugUnitTest`, `:auto-media:testDebugUnitTest`: **97 teszt, 0 hiba** (19 + 39 + 39). Irány, távolság, elavult GPS/feed, időbeli érvényesség, bizonytalan hely, kijelzési idő és ismétlés; DATEX koordináták/hiányzó hely/hibás dátum/DTD/nem valós publikáció; HTTPS konfiguráció; AA alsó sor és demószeparáció.
- `:app:assembleMediaDebug`, `:app:lintMediaDebug`: sikeres, lint 0 hiba. `assemblePhoneDebug`, `assembleUnsupportedDebug`, `assemblePhoneRelease`: sikeres. `python3 scripts/verify_variants.py`: mind a négy változat izolációja rendben. Végleges APK: 0.16.0-aa-media, versionCode 19.
- Külön Android 35 emulátoron a fejlesztési APK Útinform oldala megnyitva és vizuálisan ellenőrizve; kikapcsolt, üres konfiguráció mentése sikeres (Keystore-tárolás). A próbához nem használtunk valódi helyet, előfizetést vagy útnaplót. Az emulátor a próba után leállítva és eltávolítva.
- Nem igazolt: éles NAP letöltés/hitelesítés/koordináták; tényleges mozgás melletti GPS és AA háttérindítás; Carpuride 1/3 nézet, feliratvágás és metadata-értesítések. NAP-hozzáférés nem áll rendelkezésre. A fizikai telefon ADB-n nem volt elérhető; telepítés arra nem történt.
- Nem történt GitHub push vagy kiadás. A beállítás és az első éles próba menete: `docs/TRAFFIC.md`.


## 2026-10-19 – 0.16.1 hatótáv

- `:trip:test` (58), `:auto-media:testDebugUnitTest` (40): 98 sikeres teszt. Új esetek: tank/átlag hiánya, nulla fogyasztás, üres tank, párosított adatok, súlyozott történeti átlag, mai átlag elsőbbsége, bizonytalanság, AA Tank oldal és harmadik váltakozó sor.
- `:app:assembleMediaDebug`, `:app:lintMediaDebug`: sikeres. Változatizoláció ellenőrzése sikeres; a másik három APK-t ehhez a tiszta számítási/kijelzési módosításhoz nem építettük újra.
- Samsung telefonra `adb install -r`: Success; visszaolvasott verzió 0.16.1-aa-media / 20. Műszerfal megnyitva, a tankkártyán a becsült hatótáv, az átlag forrása és a bizonytalansági jelzés képernyőképen ellenőrizve. A személyes képernyőkép nem került a repóba.
- A Carpuride-on az új harmadik médiasor olvashatósága külön visszaigazolást igényel.

## 2026-10-19 – 0.16.2 AA-borító

- Média egységtesztek, mediaDebug build és lint sikeres. A natív Canvas tesztből generált kilencmezős borító vizuálisan ellenőrizve; az alsó takart terület továbbra is üres, a feliratok nem fedik egymást.
- Samsung telefonra adatmegőrző APK-frissítés sikeres; telepített verzió 0.16.2-aa-media / 21.
- A valódi Carpuride kis kártyájának olvashatóságát ez a generált előnézet nem bizonyítja; helyszíni visszaigazolás szükséges.

## 2026-10-19 – 0.16.3 magasabb borító

- Kilencmezős adatblokk +15,5% magasság, kissé nagyobb betűk. Natív előnézet vizuálisan ellenőrizve; alsó üres terület teszthatára az új geometriához igazítva. Média tesztek, mediaDebug build és lint sikeres.
- Adatmegőrző telepítés a Samsung telefonra sikeres; visszaellenőrzött verzió 0.16.3-aa-media / 22. A méret módosítása a felhasználó valós AA-visszajelzésén alapul; az új méret hoston való takarásmentessége még visszaigazolandó.

## 2026-10-19 – 0.16.4 hatmezős borító

Média tesztek, mediaDebug build és lint sikeres. Natív Canvas előnézet vizuálisan ellenőrizve: két oszlop, három sor, nagyobb számok; sebesség/feszültség/tank% nincs a borítón. A váltakozó hatótávsor sem tartalmaz tank%-ot. Adatmegőrző telepítés sikeres; visszaellenőrzött telefonos verzió 0.16.4-aa-media / 23. A tényleges fejegységes olvashatóság visszaigazolása hátravan.

## 2026-10-19 – 0.16.5 csempesorrend

RPM mellé került a terhelés, vízhőfok alul a hatótáv mellett. Média tesztek, mediaDebug build/lint sikeres; natív előnézet vizuálisan ellenőrizve. Adatmegőrző telefonos telepítés sikeres, visszaolvasott verzió 0.16.5-aa-media / 24.

## 2026-10-19 – 0.16.6 hatótáv színei

Trip és média tesztek, mediaDebug build/lint sikeres. Új teszt: ismeretlen, 0, 99,99, 100, 149,99 és 150 km; a bizonytalanság nem változtat a színkategórián. Adatmegőrző telefonos frissítés sikeres, visszaolvasott verzió 0.16.6-aa-media / 25.

## 2026-10-19 – 0.16.7 zöld hatótáv

Trip/média tesztek, mediaDebug build és lint sikeres. A 250 és 250,01 km határeset külön tesztelve. Adatmegőrző telepítés sikeres; visszaellenőrzött telefonos verzió 0.16.7-aa-media / 26.

## 2026-10-19 – 0.16.8 szívólevegő-csempe

Média tesztek, mediaDebug build és lint sikeres. Natív Canvas előnézet vizuálisan ellenőrizve: alsó sor víz / szívólevegő / hatótáv, felső két sor változatlan. Teszt ellenőrzi az IAT elavulásának szürkülését és az IAT-változás médiafrissítési kulcsát. Változatszétválasztás ellenőrzése sikeres (a többi variáns meglévő buildjével). Adatmegőrző telefonos telepítés sikeres, visszaolvasott verzió 0.16.8-aa-media / 27. Valódi AA-kártyán az új elrendezés olvashatósága még visszaigazolandó.

## 2026-10-19 – 0.16.9 útösszesítő csempe

Média tesztek, mediaDebug build/lint sikeres. Váltás 7999/8000/16000 ms határa tesztelve; aktív út nélkül nincs munkamenetből átvett adat. Natív előnézet vizuálisan ellenőrizve. Variánsszétválasztás rendben (egyéb variánsok meglévő buildjeivel). Adatmegőrző telefonos frissítés sikeres, visszaolvasott verzió 0.16.9-aa-media / 28. Valódi AA-váltás és fejegységes olvashatóság még visszaigazolandó.

## 2026-10-19 – 0.16.10–0.16.11: háromoszlopos sor, térkép, világosítás

Második sor állandó 10 s / napi / út fogyasztás, úttávolság az útátlag alatt. Telefonos HTML automatikus OSM-betöltés, export kézi: generált HTML-kapcsolók tesztelve. Connection és média tesztek, mediaDebug build/lint sikeres. Nyolccsempés világosított natív előnézet vizuálisan ellenőrizve, üres alsó terület megőrizve. Variánsszétválasztás sikeres (többi variáns meglévő buildje). A valódi fejegység fényereje és a telefonos térképcsempék hálózati betöltése még nincs vizuálisan visszaigazolva.

## 2026-10-19 – 0.16.12: +4% magasság

A natív előnézet vizuálisan ellenőrizve. A képpontteszt mintavételi koordinátái az új geometriához igazítva; média tesztek, mediaDebug build és lint sikeres. Üres alsó háttér y=335-től tesztelve. Variánsszétválasztás sikeres a meglévő többi variánssal. Adatmegőrző telepítés sikeres; a valódi AA-kártya további takarását a generált előnézet nem igazolja.

## 2026-10-19 – 0.16.13: napi km az IAT helyén

Média tesztek, mediaDebug build/lint és variánsszétválasztás sikeres (egyéb variánsok meglévő buildjeivel). Napi távolság változásának médiafrissítése és megőrzése elavult szenzorok mellett tesztelve. Natív előnézet vizuálisan ellenőrizve: MA KM alul középen, útátlag második sor jobb szélén külön km nélkül. Telefonos adatmegőrző telepítés és verzióellenőrzés sikeres: 0.16.13-aa-media / 32. Valódi AA elrendezés visszaigazolása még hátravan.

## 2026-10-19 – 0.16.14: teljes útcsempe áthelyezése

Média tesztek, mediaDebug build/lint sikeres; natív előnézet ellenőrizve: két mező a második sorban, útátlag + útkm alul középen. Variánsszétválasztás sikeres meglévő egyéb variánsokkal. Adatmegőrző telefonos frissítés sikeres, 0.16.14-aa-media / 33. Fejegységes visszaigazolás még nincs.

## 2026-10-19 – 0.16.15: aktuális útkilométer

Média tesztek, mediaDebug build/lint sikeres. Natív előnézet ellenőrizve: alul középen ÚT KM, egyetlen nagy távolságérték, útátlag nélkül. Változatszétválasztás meglévő egyéb buildjeivel sikeres. Adatmegőrző telefonos frissítés sikeres, visszaellenőrzött 0.16.15-aa-media / 34. A tényleges AA-kártya visszaigazolása hátravan.

## 2026-10-19 – 0.16.16–0.16.17: kétperces motorleállás és fix rádiósor

Trip, connection és média tesztek, mediaDebug build/lint sikeres. A megfigyelt nulla RPM 120 másodperces határa és az ennél rövidebb leállás utáni folytatás tesztelve; a külön ECU-runtime-visszaesés változatlan szabály. A rádiónév időtől, oldaltól, lejátszási állapottól és Útinformtól függetlenül állandó; szolgáltatás szintű időléptetéses teszt is sikeres. Változatszétválasztás sikeres meglévő többi builddel. Adatmegőrző telefonos telepítés sikeres, verzió 0.16.17-aa-media / 36. Valódi kétperces motorleállást és fejegységes megjelenést nem teszteltünk.

## 2026-10-19 – 0.16.17 commit előtti teljes ellenőrzés

A GitHub workflow teljes Gradle parancsa helyben sikeres: elm/obd/trip/traffic, connection/auto/auto-media tesztek; phone/unsupported/media debug lint; mindhárom debug és phone release build. A változatszétválasztás frissen épített variánsokon sikeres. Buildtermék, telefonos mentés, képernyőkép és hitelesítő adat nem része a commitnak. A GitHub Actions futása ettől külön ellenőrzendő.

## 2026-10-20 — 0.16.18 NAP letöltési korlát

- `:traffic:test`, `:connection:testDebugUnitTest`, `:app:assembleMediaDebug`: sikeres.
- 12 MiB szintetikus XML elfogadás és 24 MiB feletti visszautasítás regressziós teszt.
- Helyi, nem commitolt éles XML-próba: 12 575 682 bájt; feldolgozás sikeres, 0 támogatott / 3145 kihagyott rekord. A mintában lineáris referenciapont + eltolás szerepel; nincs igazolt közeli esemény megjelenítés.
- `scripts/verify_variants.py`: sikeres.
- `adb install -r`: sikeres, mediaDebug 0.16.18. Telefonos felületi és autós megjelenítési próba nem történt.

## 2026-10-21 — 0.17.0 autófenntartási funkciók

- `:trip:test :connection:testDebugUnitTest :auto-media:testDebugUnitTest :app:assembleMediaDebug :app:lintMediaDebug`: sikeres. Rádiókatalógus 21 elem; hivatalos Ez az a nap stream HTTP 200/audio-mpeg próba sikeres.
- Regresszió: két teletankolás eltérése, nulla/ismeretlen nevező, adathiány miatti kalibrációtiltás; dátum/km egymástól független szervizesedékesség; parkoló GPS-pont befagyasztása, újraindulás törlése, 120 s megerősítés, demó/előzetes motorjárás nélküli parkolás tiltása.
- Változatizoláció ellenőrzése sikeres (más változatok korábbi APK-jai alapján); új mediaDebug build elkészült.
- A telefon zárolt: UI, valódi parkolás/50 m gyaloglás, háttér GPS és időjárásos/szervizértesítés végponttól végpontig még nincs ellenőrizve. Feloldást kértünk. Nem írtunk teszt szervizt, tankolást vagy parkolóhelyet az éles telefonra.
- Blokkfotó/AI még nem implementált: a feldolgozási szolgáltatás választása függőben. A kézi teletankolás megerősítése és az eltérés kijelzése elkészült.

## 2026-10-21 — 0.17.2 blokk és tankolási felület

- `:trip:test :connection:testDebugUnitTest :app:assembleMediaDebug :app:lintMediaDebug`: sikeres, diff whitespace ellenőrzés tiszta. Izolációellenőrzés sikeres (többi változat korábbi APK).
- Parser tesztek: vegyes blokk (kávé kizárása), üzemanyaghoz rendelt negatív Ft kedvezmény, bizonytalan kupon/százalékos kedvezmény, végösszeg elutasítása, több üzemanyagtétel, I/l OCR-hiba. Benzintípus tárolási regresszió sikeres.
- 0.17.1 telepítés és felületi próba Samsungon: új parkoló/szervizkártyák látszanak. Képválasztásból a helyi OCR ténylegesen beolvasta a szintetikus tesztblokkot, I/l tévesztést találtunk és kódban/tesztben javítottunk. Tankolást nem mentettünk.
- Felhasználói UI-korrekció után 0.17.2 teljes képernyős hárommezős adatbevitel + összesítő készült. Végső telepítési kísérlet: `adb: no devices found`. Ez a verzió nincs igazoltan telepítve; kamera és az új összesítő végponttól végpontig még nem ellenőrzött.
- Telefonra ideiglenesen másolt saját, mesterséges tesztkép: Download/elm-test-receipt.jpg. Újracsatlakozáskor törlendő, a felhasználó valódi képeihez nem nyúlunk.

### 0.17.2 újracsatlakozás utáni telefonos próba

- `adb install -r` sikeres, felületen 0.17.2 igazolt.
- Képválasztás → helyi OCR → három szerkeszthető mező → Ellenőrzés sikeres. Mesterséges benzin/kávé/kedvezmény blokk: 20 liter, 11 700 Ft, 585 Ft/l; benzinfajta felismerve. Összesítő értékei és megerősítés látható. Nem mentettünk tankolást; Mégse gombbal kiléptünk.
- Teljes képernyős adatbevitel képernyőképen vizuálisan ellenőrizve. Saját tesztkép és ideiglenes telefonos UI/screenshot fájlok törölve. Valódi blokk és kamerás teljes folyamat továbbra sincs igazolva.

## 2026-10-21 — 0.17.3 automatikus parkolóhely

- Connection egységtesztek, mediaDebug build/lint és diff-ellenőrzés sikeres. Változatizoláció sikeres (más variánsok korábbi buildjeivel).
- Parking regresszió a régi enabled=false preferencia mellett is ment; engedélyvesztés nem írja felül a mentett helyet. Motorleállás, újraindítás és 120 s szabály tesztelve.
- Adatmegőrző telefonos telepítés sikeres, 0.17.3 UI igazolt. Parkolókapcsoló nincs; nincs hiányzó helyengedély jelzés. Műszerfal és Napló tetején nincs szervizkártya; Napló új elrendezése képernyőképen is ellenőrizve.
- Autó nélküli próba: tényleges GPS/motorleállás/50 m séta és futás közbeni engedélymegadás még nem volt végponttól végpontig tesztelve.

## 2026-10-21 — 0.17.4 külön Szerviz menü

MediaDebug build és lint sikeres, diff ellenőrzés tiszta. Variánsizoláció sikeres más változatok korábbi APK-jaival. Adatmegőrző telefonos telepítés; Szerviz fül közvetlen megnyitása és négy menüpont képernyőképen ellenőrizve. A mezők teljes szélességűek a hosszú címkékhez. Mentési és értesítési logikát nem módosítottunk, teszt szervizadatot nem mentettünk.

### 0.17.4 debug parkolási előnézet

Felhasználói kérésre aktuális telefonhely + véletlen 2,5 km tesztpont, csak memóriában. Valódi parkolóhelyet nem írtunk át. Telefonos térképhiba diagnózisa: Leaflet és csempék betöltve, DOM magasság 0. Explicit magasság után térkép és autójelölő telefonos képen igazolt. MediaDebug build/lint sikeres. A képernyőkép és aktuális hely nem kerül a repóba.

Parkolási navigációgomb középre igazítása: mediaDebug build és adatmegőrző telefonos telepítés sikeres.

### Google Maps gyalogos navigáció

MediaDebug build/lint sikeres, adatmegőrző telepítés sikeres. Telefonon a parkolási előnézet gombja ténylegesen megnyitotta a Google Maps gyalogos navigációját (pontozott gyalogos útvonal, gyalogos időbecslés). Tesztpontra indult, valódi parkolóadat nem változott. A próbát leállítottuk.

## 2026-10-21 — feltöltés előtti teljes ellenőrzés

A GitHub workflow teljes Gradle parancsa helyben sikeres: elm/obd/trip/traffic és connection/auto/auto-media tesztek, három debug lint, három debug build és phone release. A telefonos parkolási tesztelőnézet bezárva, Activity tesztextra nélkül újranyitva. Személyes adat, tesztkép, helykoordináta és buildtermék nem része a commitnak.

## 0.18.0 — 2026-10-26: útmérések és szerviz

- `:trip:test`, `:connection:testDebugUnitTest`, `:app:lintMediaDebug` sikeres. Új regresszió: friss feszültség/IAT szélsőértékek, elavult minták kizárása, új út nullázása; mentési kör és régi rekordok; dátumrendezés; inkluzív helyi dátumintervallum csak lezárt utakra; műszaki 42/43 napos határ és lejárt dátum.
- PhoneDebug, UnsupportedDebug, MediaDebug és PhoneRelease build; `scripts/verify_variants.py` mind a négy változatra sikeres. `git diff --check` rendben.
- HTML időformázó tényleges függvényével Node ellenőrzés: 3599, 3600, 6417 másodperc és null; 6417 → „1 ó 46 p 57 mp”.
- Samsungon 0.18.0 telepítés adatmegőrzéssel. Szervizkártyák, külön szerkesztőablak és natív naptár megtekintve, mentés nélkül bezárva. Korábbi valódi út HTML-jében az óra/perc/másodperc és az új, régi úton ismeretlen (—) feszültség/IAT mezők vizuálisan ellenőrizve. Új kitalált út/szerviz nem került az adattárba.
- Hátravan: új valódi úton feszültség/IAT tartomány autós összevetése, többnapos időzített műszaki értesítés. Műszaki határidőt a felhasználó ad meg; nem állítottunk be próbadátumot.

## 0.18.1 — 2026-10-26: riasztások

- Új VehicleAlerts tesztek: indítási türelem, 30/10 másodperces alacsony feszültség, külön súlyosbodási kivárás, tartós hiba egyszeri jelzése, egészséges értéknél újraélesítés, hiányzó minta és motorleállás, egymástól független hőfok/hatótáv.
- Robolectric értesítésteszt: magas fontosságú csatorna, rendes ERROR kategória, cím; AA szövegben élő hiba elsőbbsége és kapcsolatjelzés törlése. Nincs hamis üzenetküldő vagy navigációs kategória.
- Valódi generátorhibát/túlmelegedést nem idéztünk elő. A Carpuride megjelenítése és a hang autós próba nélkül nem igazolt; általános AA heads-up értesítés nem támogatott, csak saját média-kártyás figyelmeztetés készült.
- A trip/connection/auto-media összesen 158 tesztje sikeres, a négy alkalmazásváltozat buildje és izolációja sikeres. Samsungon 0.18.1-aa-media adatmegőrző frissítés sikeres, POST_NOTIFICATIONS engedély megadva. A végső szervizcsatorna-egyeztetés után mediaDebug újrafordítva és ismét telepítve.

## 0.18.2 — 2026-10-26: 10 s mérési türelem

- OBD/trip/connection/auto-media tesztek és mediaDebug build/lint sikeres. Új tesztek: NO DATA/ERROR megtartott sikeres időbélyeg; 10 000 ms még használható, 10 001 ms már nem; ismételt hiba nem hosszabbít; kézi törlés megszünteti a tartást; eltérő következő minta nem módosítja visszamenőleg a szünet számítását; út és tank egyező 10 s határ; folyamatos ticker melletti hiány/lejárat.
- Az út háromperces kapcsolathiány-határa az eredeti RPM-mérés idejétől számít, nem a tartott érték utolsó felhasználásától. Meglévő kapcsolatlezárás/értesítés regresszió sikeres.
- AA elavulási tesztek az új 10 s időablakhoz igazítva. Riasztások és vezetési tanácsok measuredFresh értékeket kérnek. Autós szakadozó OBD-próba még nem történt.

## 0.19.0 — 2026-10-26: ChatGPT-blokkfeldolgozás

- Connection egységtesztek, mediaDebug build/lint, phoneDebug, unsupportedDebug és phoneRelease build sikeres; négy változat izolációja és diff whitespace ellenőrzése sikeres.
- Samsungon adatmegőrző telepítés, hivatalos ChatGPT dinamikus regisztráció, felhasználói engedélyezés, ellenőrzött bejelentkezés és modellkatalógus betöltése sikeres. Fiókadat és blokkfotó nincs a repóban.
- A felhasználó által kiválasztott valódi blokk első feldolgozása hibával végződött; mezők nem töltődtek ki, tankolás nem lett elmentve. Pontosabb, érzékeny adatokat nem tartalmazó hibajelzés telepítve; az ismételt telefonos próba folyamatban. A végponttól végpontig működő felismerés még nem igazolt.

### Telefonos blokkpróba — sikeres javítás után

- A Responses adatfolyam lezáró eseményének output tömbje nem tartalmazta a korábban közölt szöveget. Az output_text.done/delta események összegyűjtése megoldotta a hibát; kizárólag response.completed siker után tölthetők ki a mezők. Csonka/failed válasz továbbra is elutasított. Regressziós tesztek sikeresek.
- Felhasználó által kiválasztott valódi blokk: ChatGPT-fiókkal végponttól végpontig feldolgozva, üzemanyag/liter/kedvezmény utáni összeg kitöltve, más termék és külön kedvezménye a modell magyarázata szerint kizárva. A forrásfotóhoz viszonyított helyességet a felhasználónak kell jóváhagynia; a fejlesztő csak a kitöltött mezőket és az összesítőt ellenőrizte.
- Telefonos ellenőrző képernyő megtekintve; teletank megerősítés és mentés nem történt, a felület jóváhagyásra nyitva maradt. Valódi blokk, felismert személyes adatok és telefonos screenshot nem került a repóba.

## 0.20.0 — időszakos statisztikák és útgrafikonok (2026-10-29)

Napló: lenyitható napi/heti/havi diagramok, 12 időszak és lapozás. Megtett km, megfigyelt/becsült elfogyasztott liter, súlyozott l/100 km, tankolt liter és fizetett Ft külön sorozat. Helyi naptár, hétfői hétkezdés; az út az indulás napjához tartozik (éjfélen átnyúló út nincs kitalált aránnyal felosztva). Csak a megőrzött 200 út/100 tankolás; régi törölt rekord nem rekonstruálható. Hiányzó adat nem nulla, részleges adatok jelölve.

Útrészlet és újonnan generált WebDAV HTML: négy offline SVG diagram (OBD-átlagsebesség, akkufeszültség, vízhőfok, terhelés), GPS-pontválasztó és térképjelölő. A meglévő JSONL másodperces OBD-mintáiból GPS-fixenként idővel súlyozott átlag, maximum 10 s integrálható szakasz. Hiányzó GPS/PID, külön fájl és hosszú időrés nem interpolálható. Korábbi GPS-es naplóból is előáll, nyers adat hiányában üres állapot. Meglévő távoli HTML-t nem ír felül automatikusan.

0.20.0 ellenőrzés: trip és connection tesztek sikeresek, beleértve helyi nap/hét/hónap csoportosítás, távolsággal súlyozott fogyasztás, ismeretlen tankolási összegek, aktív út deduplikálás, GPS-fixenkénti idővel súlyozott sebesség, hiányzó PID és hosszú mintakimaradás eseteit. MediaDebug lint/build és mind a négy változat build/izoláció sikeres. A végső csúszkás felület mediaDebug build/lint ismét sikeres.

Samsungon 0.20.0 adatmegőrző telepítés sikeres; napi és havi statisztika választás, valós naplóadatok oszlopdiagramjai és meglévő GPS-es út négy SVG grafikonja vizuálisan ellenőrizve. Tankolást/utat nem hoztunk létre. Személyes képernyőkép nem került a repóba. Új WebDAV-feltöltés és élő autós mintavétel ezen a verzión nem volt tesztelve.

## 0.20.1 — közvetlen grafikonvezérlés
Az útközbeni csúszka eltávolítva: koppintás és vízszintes ujjhúzás a legközelebbi időpontú GPS-pontot választja. Közös függőleges jelölő, időbélyeg és értékfrissítés mind a négy grafikonon, térképjelölő szinkronban. Függőleges görgetés megmarad; billentyűzetes nyilak/Home/End és akadálymentes slider szerep is támogatott. Az időszakos statisztika vezérlése változatlan.

0.20.1: mediaDebug build/lint sikeres, adatmegőrző telefonos telepítés kész. Meglévő út grafikonján vízszintes ujjhúzás után az időpont, a négy érték és a szinkron függőleges jelölő elmozdulása képernyőképen ellenőrizve; függőleges görgetés működik.


## 0.21.1 — Üzemanyag és widget
Trip/connection egységtesztek, mediaDebug lint/build és négy változat build/izoláció sikeres. A tankolási fotó opcionális hivatkozásának controller/store roundtrip tesztje sikeres; régi fotó nélküli rekordok megmaradnak. Adatmegőrző telepítés a Samsungra; az öt alsó menüpont és az Üzemanyag oldal meglévő tankolásokkal képernyőképen ellenőrizve. Új valódi tankolást nem mentettünk: a fotómentés teljes kamerás/felhős folyamata ezen verzión nem volt végponttól végpontig tesztelve. Widget kihelyezve, tankszint/hatótáv és távolság látható; a Samsung a már kihelyezett widgetet 3×1-en tartotta, az új minimum 2×1-re csökkentést enged, ennek kézi átméretezése még nincs igazolva. Navigációt nem indítottunk el. Személyes képek/adatok nem kerültek a repóba.


## 0.22.0 — óvatos tankbecslés
Trip és connection tesztek, mediaDebug lint és mind a négy változat build/izoláció sikeres. Új tesztek: alulbecslés tanulása, nincs ismételt felszorzás/lefelé módosítás, adathiány/kis tankolás/outlier kizárás, tartalék nem módosít nyers kalibrációs adatot, ismeretlen/üres tank kezelése; tartós faktor/mintaszám store roundtrip. A korábbi maradék/hatótáv tesztek elvárásait az explicit biztonsági levonásra módosítottuk. Samsungra adatmegőrző telepítés sikeres, Üzemanyag oldal megnyitva; valós új tankolást nem rögzítettünk. Autós teletank-ciklussal még nem validált, a 2/4,5 l és 5% tartalék nem garantált hibahatár.

Widget üzemanyag-deeplink: mediaDebug build és adatmegőrző telefonos telepítés sikeres. OPEN_FUEL hideg indításkor és már futó, Napló fülön álló activity esetén is Üzemanyag/Teletankoltam felületet nyitott az UI dump szerint.


## 0.23.0 — részleges tankolás
Trip/connection tesztek, mediaDebug lint/build és mind a négy változat build/izoláció sikeres. Tesztelve: részleges liter hozzáadása fogyasztásnullázás nélkül, teletank-ciklus köztes literekkel helyes kalibrációja, ismeretlen kezdőszint megőrzése, új mezők tárolási roundtrip. Samsungra adatmegőrző telepítés, Tankoltam gomb és alapból üres lekattanásig checkbox képernyőképen ellenőrizve. Nem mentettünk kitalált tankolást; új fotó automatikus felhős feldolgozását élő blokkal ezen verzión még nem próbáltuk.


## 0.24.0 — Claude FM és sorrend (2026-11-19)
Nyilvános Claude FM live HLS: yt-dlp referencia és saját visitor/player resolver is 5 s AAC hangot hibamentesen dekódolt ffmpeggel. A weboldal egyszerű muxolt streamje nem volt elég, a beépített út külön audio renditiont kér. Samsungon mediaDebug adatmegőrző telepítés; Claude FM MediaSession PLAYING, hiba nélkül, majd szünet/újraindítás után a felület is „Szól az internetes rádió”. Emberi meghallgatás és AA-fejegységes próba nem történt. Próba végén szünet. Sorrendszerkesztő megnyitva, Claude FM feljebb helyezése UI dumpban igazolt, próbasorrend visszaállítva. Változatizoláció script sikeres (más variánsok korábbi APK-i). Személyes screenshot és lejáró stream URL nem kerül a repóba.

0.24.0 végső ellenőrzés: mediaDebug build és lint sikeres; 44 auto-media egységteszt, 0 hiba. A két korábbi tankszint/hatótáv tesztet az előző verzióban bevezetett biztonsági levonás várható értékeire igazítottuk.

## 0.25.0 — egyszerű blokkbeolvasás és benzinkút (2026-11-19)

- `:trip:test :connection:testDebugUnitTest :app:assembleMediaDebug :app:lintMediaDebug`: sikeres. A belépés utáni modellbetöltés pontosítása után media build/lint újra sikeres.
- Teszt: állomás mező JSON-feldolgozás/mentés; régi adatok kompatibilitása; helyadat frissesség/pontosság. `scripts/verify_variants.py`: sikeres, a nem média APK-k korábbi buildből származnak.
- Fizikai Samsungon a 0.25.0 mediaDebug frissítés telepítve. Tankolás oldal és forrásválasztó vizuálisan ellenőrizve: egy Blokk beolvasása CTA, Fájl feltöltése/Befotózás párbeszéd, szerkeszthető benzinkút mező, teletank checkbox.
- Nem mentettünk teszttankolást. Az új állomásfelismerés teljes felhős menetét valódi blokkal és az új helyadattal még nem teszteltük; a becslés mentés előtt ellenőrizendő. AA/autós próba ehhez nem történt.

## 0.26.0 — tárhelykorlát és Sentry (2026-12-07)
- Telefonos diagnózis: a 200 MB belső korlát telt be, a helyengedélyek megvoltak. A 118 korábbi út fájljaihoz nem nyúltunk.
- Új alapkeret 10 GB, 1–50 GB beállítás; 80%-os figyelmeztetés, korlátnál/500 MB szabad tárhely alatt szünetelés. Határértéktesztek 64 bites méretekkel sikeresek.
- Sentry DSN validálás és személyes eseménymezők szűrésének tesztje sikeres. Nincs megadott valódi DSN, szerveroldali fogadás nincs igazolva. Crash/ANR éles végponttal nincs próbálva.
- Connection egységtesztek, mediaDebug build és lint sikeres; verify_variants sikeres (a többi változat korábbi APK-jával).
- 0.26.0 telepítve fizikai Samsungra. Felületi ellenőrzésnél zárolt képernyő; a feloldást kértük. Valódi autós GPS-próba még szükséges.

### 0.26.0 Sentry végponti próba — 2026-12-07
A felhasználó saját Sentry szerverén Android projekt létrehozva; a telefonos beállítási oldalon DSN mentve és küldés engedélyezve. A Tesztjelentés küldése gomb eseménye megjelent a szerver Issues nézetében (Diagnostics.test, IllegalStateException, egy esemény). A nyers hibaüzenet eltávolítása a szerveren is látható. A DSN nem került forráskódba. Valódi összeomlást/ANR-t nem idéztünk elő.

## 0.27.0 — Közeli események

125 sikeres teszt (traffic 25, connection 56, auto-media 44), mediaDebug lint és a négy változat buildje, verify_variants.py sikeres. Android 15 emulátoron mediaDebug, élő országos adatok és szimulált GPS. Ellenőrizve a műszerfali belépés, az összevont baleset helyszíneléssel, sávlezárással és várható véggel, az akadályok kapcsolója, a tűzeset, a távolságváltozás, a helyi értesítés, a kézi leállítás és az emulátoros frissítést túlélő beállítások. Az autós AA-indítás, a külső térképes megnyitás és a hosszú háttérfutás még nincs igazolva.

Fizikai telefonon a 0.27.0 mediaDebug telepítése és az adatok visszaállítása sikeres. Indítás előtt az összes mentett fájl SHA-256 értéke egyezett. A napló, tankolások, blokkfotók, GPS-fájlok, napi és szervizadatok, rádiókedvencek betöltését ellenőriztük. Az egyszeri aláírásváltás miatt a ChatGPT, WebDAV és NAP hitelesítését újra meg kell adni. A további frissítésekhez az AGENTS.md aláírási eljárása kötelező.

## 0.27.1 — Bejelentkezés és fiókok

A connection tesztek, mediaDebug lint, négy változat buildje és a változatok elkülönítésének ellenőrzése sikeres. Emulátoron megnyílt a ChatGPT bejelentkezési oldal, a WebDAV űrlap és a NAP beállítása. Valós fiókkal a belépést és a feltöltést nem teszteltük. Azonos tanúsítvánnyal, adatmegőrző frissítéssel telepítve a fizikai telefonra. Mind a 444 ellenőrzött beállítás-, útvonal- és fotófájl egyezett, indítás után csak az Android belső ActivityThread.IDS.xml változott.

## 0.28.0 — Automatikus WebDAV-mentés

59 connection teszt, mediaDebug lint és a négy változat buildje, elkülönítése sikeres. A ZIP tesztje ellenőrzi a típushelyes beállításokat, a kizárt hitelesítést, a fájlokat és a folyamatban lévő út miatti halasztást. Fizikai telefonon azonos aláírású frissítés és az első automatikus feltöltés sikeres. A szerverről letöltött ZIP CRC-ellenőrzése, valamennyi útvonal- és fotófájl SHA-256 összevetése sikeres. Külön offline emulátoron az app betöltötte a naplót, tankállapotot, napi adatokat, rádiót, szervizt, GPS-fájlokat és blokkfotókat. Ellenőriztük a kapcsoló megjelenését és az első periódus után a napi ütemezést. A második időzített futást és a három hely körbefordulását még nem figyeltük meg.

## 0.29.0 — Kis pirosom (2026-12-29)

- 235 sikeres teszt, kihagyás nélkül. Az elm és obd modulban 7–7, a trip modulban 83, a traffic modulban 25, a connection modulban 63, az auto modulban 6 és az auto-media modulban 44 teszt futott. Az óraállás tesztjei ellenőrzik a valódi, friss megállási jelet, a demó kizárását, a hónap végét, a mentéskor folyamatban lévő út távját, a korábbi érték megőrzését, az értesítés engedélyét, célját, ismétlését és törlését. Az OCR-szövegekhez szintetikus példák tartoznak.
- Mindhárom debug lint hibamentes, figyelmeztetések maradtak. A phoneDebug, phoneRelease, unsupportedDebug és mediaDebug build és a verify_variants.py ellenőrzése sikeres.
- Android 15 emulátoron a piros, ötajtós 3D-modell vízszintesen körbeforgatható. A Műszerfal álló, keskeny és kinyitott széles nézetben is megjelent. Külön tesztalkalmazásból szimulált 32 napos időközzel és élő, álló autót jelző adatokkal megjelent az Android értesítése. Rákoppintva közvetlenül az óraállás ablaka nyílt meg. Az azonnali ismétlés feltétele hamis lett. A kamerát el lehetett indítani és megszakítani. A képkiválasztóval betöltött ODO 154326 km és TRIP 456.3 próbából a helyi felismerés 154326-ot ajánlott. A mentés és újraindítás után az érték a Műszerfal és a Szerviz képernyőn is megmaradt. Tesztadat csak az emulátorra került.
- Fizikai telefonon a korábbi APK és az új mediaDebug tanúsítványa egyezett az AGENTS.md-ben előírt kulcséval. A 0.28.0-aa-media (58) fölé adatmegőrző frissítéssel felkerült a 0.29.0-aa-media (59). Az APK SHA-256 értékét visszaellenőriztük. A frissítés előtt és után mind a 489 vizsgált fájl SHA-256 értéke egyezett. Indítás után kizárólag az Android ActivityThread.IDS.xml belső fájlja változott. A mentett beállítások, belépési adatok, útvonalfájlok és blokkfotók változatlanok. Az értesítési jogosultság megvan. Az indítás sikeres volt, a zárolt telefonon a megjelenést nem ellenőriztük.
- Valódi ELM327-kapcsolattal, a saját műszeregység kameraképével, ChatGPT-s leolvasással és a fejegységen ez a kiadás még nincs kipróbálva. A 3D-modell az ötajtós változat fotókon alapuló közelítése.

## 0.29.1 — Kalos és parkolóhely (2026-12-29)

- A teljes CI-parancs sikeres. A hét modul 235 tesztje átment, a három debug lint nem jelzett hibát. A négy változat buildje és elkülönítése sikeres. A hálóban 58 840 csúcspont és 98 868 háromszög van. A bináris hossz, a véges koordináták és az indexhatárok ellenőrzése sikeres.
- Android 15 emulátoron a forgatást körben, a kártyát 1080 × 2340 és 904 × 2316 képponton ellenőriztük. A cím, a térképikon és a térképes előnézet koppintása megnyitotta a részleteket. Mentett pont nélkül útmutatás látszott. Szimulált, 11 és 426 méterre lévő helyről és letiltott GPS-szel is megnyílt a mentett pont. A 120 másodperces várakozás leteltével az addig nyitott nézet automatikusan térképre váltott. A térképen megjelentek a csempék, a parkolóhely és a zoomgombok. A próbahelyet kizárólag emulátoron használtuk.
- A telefon 0.29.0-aa-media (59) alkalmazását a projektkulccsal aláírt 0.29.1-aa-media (60) változatra frissítettük. Mindkét tanúsítvány egyezett. A telepített APK azonos az aláírt fájllal. A frissítés és az indítás után mind a 489 ellenőrzött fájl SHA-256 értéke egyezett az eredetivel. A valódi telefonon a Kalos megjelenítését és a parkolókártya jelenlétét ellenőriztük. A valódi autós parkolás és a Google Térképben elindított gyalogos navigáció nem volt része a próbának.

## 0.30.0 — Kompakt telefonos navigáció (2026-12-29)

- A hét modul 235 tesztje átment, kihagyott teszt nincs. A phoneDebug, phoneRelease, unsupportedDebug és mediaDebug lefordult, a `scripts/verify_variants.py` mind a négy változatot rendben találta. A három debug lint egyenként 20 verziófrissítési figyelmeztetést és nulla hibát jelzett.
- Android 15 emulátoron 904 × 2316 képponton, 360 dpi mellett ellenőriztük az öt fő lapot, a fogaskerék menüjét, a közvetlen Csatlakozást, a Közeli eseményeket, az üres parkolókártyát, a visszalépést és a tankolási ablakot. Az OPEN_ODOMETER az óraállás ablakát, az OPEN_FUEL az Üzemanyag lapot nyitotta meg. A képernyő szélesítését (1812 × 2176) túlélte a nyitott WebDAV oldal és visszalépéskor megmaradtak a lenyitott ár részletei. A Kalos a 2316 × 904-es fekvő nézetben is teljes egészében látható. Nagyobb betűkkel is megnéztük a főmenüt.
- Kizárólag emulátoron nyolc mesterséges úttal, nyolc tankolással és öt szervizzel próbáltuk ki a listákat, az ár és a becslés részleteit, az útrészletek GPS nélküli nézetét, a diagramokat és a szervizfigyelmeztetést. Az emulált külső kijelzőn normál betűmérettel hat teljes út, hét tankolás vagy kilenc rádióállomás fért a kezdőnézetbe. Keresés, kedvencek szűrése, sorrendnézet és saját rádió párbeszédablaka ellenőrizve. A próba után az emulátor korábbi adatait és képernyőbeállításait visszaállítottuk.
- A telefon 0.29.1-aa-media (60) változatára azonos csomaggal és ellenőrzött projektkulccsal, helyben frissítve felkerült a 0.30.0-aa-media (61). Telepítéskor nem volt aktív szolgáltatás vagy nyitott út. A visszaolvasott APK SHA-256 értéke egyezett az aláírt fájléval. Mind a 489 ellenőrzött beállítás-, útvonal- és blokkfotófájl SHA-256 értéke változatlan maradt frissítés és indítás után is.
- Az indítás sikerült, a zárolt telefonon a tényleges megjelenést nem ellenőriztük. A fizikai adapter és fejegység kiválasztása, a valódi autós OBD-kapcsolat, az élő rádiólejátszás és az Android Auto használata nem volt része ennek a próbának.

## 0.31.0 — Rendszám és fényezés (2026-12-29)

- A hét modul 240 tesztje sikeres. Öt új teszt ellenőrzi a korábbi beállítások megőrzését, a rendszám formázását, a színek visszaolvasását, az érvénytelen értékek kezelését és a WebDAV-mentéshez készülő archívum tartalmát. A négy build, a három debug lint és a változatok elkülönítésének ellenőrzése sikerült. A lint változatonként 20 függőségi és verziófigyelmeztetést adott.
- A Kalos-háló 58 396 csúcspontot és 98 228 háromszöget tartalmaz. A bináris hossz, a véges koordináták, az indexhatárok és mindkét tábla 95-95 pontjának textúrakoordinátái rendben vannak.
- Android 15 emulátoron 904 × 2316, 1812 × 2176 és 2316 × 904 képponton néztük meg a szerkesztőt. Az ABC-123 és az AB CD-123 próbafelirat elöl és hátul is olvasható, a táblák együtt fordulnak az autóval. A megvizsgált piros, kék, fehér, fekete és egyedi fényezések mellett a lámpák és az üvegek megtartották színüket. Az RGB-csúszkák és a hatjegyű színkód frissítették a képet. Hiányos kódnál és túl hosszú feliratnál a Mentés inaktív maradt.
- Mentés, folyamatleállítás és újraindítás után az egyedi szín és a rendszám megmaradt. Mentés nélküli visszalépés után újranyitva az előző mentett adatok jelentek meg. Az Alaphelyzet és a Mentés visszaállította az emulátoron a piros színt és az alapfeliratot.
- A telefon 0.30.0-aa-media (61) változatára rátelepült a 0.31.0-aa-media (62). A két tanúsítvány egyezett az előírt kulcséval. Nem volt nyitott út vagy futó autós szolgáltatás. A visszaolvasott APK azonos az aláírt változattal. A frissítés előtt és után mind a 489 ellenőrzött fájl SHA-256 értéke egyezett. A telefonon nem írtunk be tesztadatot és nem hoztuk előtérbe az alkalmazást. Fizikai kijelzőn, valódi autóval és élő WebDAV-feltöltéssel ezt a változatot nem próbáltuk ki.

## 0.32.0 — Chevrolet Kalos (2026-12-29)

- 257 sikeres teszt, 0 hiba és 0 kihagyás. Modulonként elm 11, obd 7, trip 88, traffic 25, connection 76, auto 6, auto-media 44. A három debug lint futáson csak verziófrissítési figyelmeztetések maradtak. A phoneDebug, phoneRelease, unsupportedDebug és mediaDebug változat elkészült és átment a verify_variants.py ellenőrzésén.
- Ellenőrzött esetek a név, szín, tábla és üvegsötétítés újratöltése és mentése, a távval súlyozott átlag, a részleges adatok, a naptári ablakok óraátállítás körül, a 201. út, az archívum ismétlődő és hiányos állományai, az esedékesség és a kiugró értékek. Az elemzés bemenetének tesztje kizárja a profilt, helyet, azonosítót és az érvénytelen kódot.
- Szimulált OBD-kapcsolaton ellenőrizve a kézi indítás, a mozgás és elavult mérés miatti tiltás, az üres és hiányzó válasz megkülönböztetése, a korábbi eredmény megtartása és az újraindítás utáni visszaolvasás. A parser tesztjei tartalmaznak régi protokollt, 11/29 bites CAN-t, párhuzamos vezérlőket és töredékes ISO-TP kereteket.
- Android 15 emulátoron keskeny és széles nézetben ellenőrizve a főoldal és az előnézet. A név a fejlécbe került, a jelölőnégyzet és a név folyamatleállítás után is megmaradt. Az Alaphelyzet visszaadta a Chevrolet Kalos nevet. Nyolc kitalált úttal a kiugró fogyasztás a 11,3 és 7,2 l/100 km értékekkel jelent meg. A próbaadatokat csak az emulátoron használtuk, utána az eredeti naplót visszaállítottuk.
- A generált háló 58 406 csúcsú, 98 228 háromszögű. Az indexek, a táblák és a tíz fénypont ellenőrzése sikeres. A modell mindkét végén látszott a világítás és a villogás. Húzás után 3 másodpercnél még azonos volt a kép, az automatikus forgás 4 másodperces késleltetése után már változott. Hosszan tartott érintés alatt végig állt. Az új üvegformát és a sötétítés mindkét állapotát több nézetből ellenőriztük.
- A valódi telefonon a 0.31.0-aa-media (62) változat a 0.32.0-aa-media (63) kiadásra frissült. Az előírt kulcs mindkét aláírással egyezett. A csomag változatlan, az APK címkéje Chevrolet Kalos. Nem volt nyitott út vagy futó autós szolgáltatás. Az APK visszaolvasott SHA-256 értéke egyezett az aláírt csomagéval. A beállítások, útvonalak és blokkfotók mind a 489 ellenőrzött fájlja változatlan maradt. A személyes telefonon nem indítottunk próbamérést és nem nyitottuk meg a felületet. Valódi ECU-val, Android Auto fejegységgel, élő ChatGPT-kéréssel és WebDAV-feltöltéssel a 0.32.0 még nem volt kipróbálva.

## 0.33.0 — Időszakos eltéréskeresés és motoradatok (2026-12-29)

- A helyi tesztfutás 273 sikeres tesztet adott, hiba és kihagyás nélkül. Modulonként elm 11, obd 9, trip 98, traffic 25, connection 80, auto 6 és auto-media 44. Mind a négy változat elkészült és átment a `verify_variants.py` ellenőrzésén.
- Tesztelt esetek a pontosan 100 km-es határ több úttal, az üres hét, a késve ébredő időzítő, a részletes naplóból kikerült előző út, az időzítés újraindítása, a korábbi kiugró út felismerése és az értesítés megkettőzésének megelőzése. A normál eredmény csendben is megmarad. Az órát a tesztekben léptettük előre.
- Mesterséges hűtőfolyadék-görbével ellenőrizve a 60 és 80 °C átlépése, a megtett táv és a két fogyasztási szakasz. A meleg újraindítás, leállás, későn felvett motorüzemidő, megszakítás és hosszú mérési rés nem ad hamis hidegindítási időt. A statisztika nem számolja újra a megismételt mintát. Az eltérő induló hőfokú utak kiszűrése, a meleg alapjárat összehasonlítása, a műszaki adatok mentése és a régi archívum változatlanul hagyása külön tesztet kapott.
- Az OBD-tesztek a támogatott kiegészítő jeleket, a rövid válaszok elutasítását, az előjeles és több-bájtos képleteket, a nyers adatot és az elsődleges lekérdezések sorrendjét is ellenőrzik. Az új PID-ek elérhetősége az autótól függ. A valódi Kalosban a korábban naplózott minták alapján a motorüzemidő, MAF és közvetlen üzemanyagáram hiányozhat.
- Android 15 emulátoron nyolc kitalált út 116,6 kilométere helyi értesítést váltott ki. Az értesítésre koppintva a mentett eltérés és a jellemző fogyasztás nyílt meg. Az új változat valódi autóval, fejegységgel, élő ChatGPT-értékeléssel, új WebDAV-feltöltéssel és hét napnyi valós várakozással még nem volt kipróbálva.
- Fizikai telefonon a korábbi és az új APK azonos csomagját és aláíróját ellenőriztük. A 0.32.0-aa-media (63) verzió helyben frissült 0.33.0-aa-media (64) verzióra. A telepített APK SHA-256 lenyomata megegyezett az aláírt fájléval. Két visszaellenőrzéskor mind a 489 vizsgált beállítás-, útvonal- és blokkfotófájl tartalma bájtra egyezett a frissítés előttivel.
- A kibővített emulátorteszt két külön út eltéréseit jelezte egy jelentésben. A 80 °C eléréséhez 13 perc 32 másodperc kellett a szokásos kb. 8 perc helyett, egy másik úton az átlagfogyasztás 11,3 l/100 km volt. A [képernyőképek](README.md#képernyőképek) kizárólag kitalált adatokkal készültek. A motoradatok, a bemelegedési nézet és a meleg alapjárat mérési statisztikái a Naplóból megnyithatók.
