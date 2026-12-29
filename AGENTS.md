# Fejlesztő agentek belépési pontja

Ez a Chevrolet Kalos (korábban Kis pirosom és ELM Dash) Android-projekt. A felhasználó elsődleges célpontja **Android Auto**, a telefon kísérőfelület. Az aktuális átadás dátuma 2026-12-29, appverzió 0.33.0.

## Kezdés

1. Olvasd el a [projektátadást](docs/PROJECT_HANDOFF.md): autó, hardver, elfogadott működés, konfiguráció és nyitott feladatok.
2. A [VALIDATION.md](VALIDATION.md) különíti el az automatizált tesztet, a telefonos próbát és a valódi autós visszaigazolást. Egy korábbi autós próba nem bizonyít egy későbbi verziót.
3. Build/telepítés: [README.md](README.md). GitHub: [docs/GITHUB.md](docs/GITHUB.md).
4. A kód az aktuális implementáció forrása; az átadás az elfogadott termékigényt rögzíti. Eltérésnél keresd meg az okot, ne tekintsd a régi README bekezdéseit új felhasználói kérésnek.

## Kötelező telefonos aláírás és adatmegőrző frissítés

A felhasználó telefonjára a 0.27.0 verziótól mindig az alábbi, ellenőrzött kulccsal aláírt `mediaDebug` APK-t telepítsd. Csomag: `hu.elmdash.app.media`. A Gradle automatikusan generált debug kulcsa élesítésre nem használható.

- PKCS12 fájl: `$HOME/Library/Application Support/ELM Dash/Signing/media.p12`, alias: `androiddebugkey`.
- A jelszó a macOS Kulcskarikában van. Szolgáltatás: `ELM Dash Android signing`, fiók: `hu.elmdash.app.media`. Ne írd ki, ne naplózd, ne tedd a repóba, Gradle-konfigurációba vagy parancssori argumentumba.
- Az aláíró tanúsítvány elvárt SHA-256-ujjlenyomata: `aa459075e76c38a0c0ac3fad99b6c4e23858c57466833840c94f53b12e171c90`.

1. Buildeld a `:app:assembleMediaDebug` változatot. A következő parancsokat a repó gyökeréből, beállított `ANDROID_HOME` mellett futtasd. Az aláírt APK külön, privát ideiglenes mappába kerül.
2. Azonosítsd a felhasználó telefonját, majd az `adb -s "$SERIAL" shell pm path hu.elmdash.app.media` által jelzett `base.apk` fájlt másold ki az `adb -s "$SERIAL" pull` paranccsal. Az alábbi aláírás után mindkét APK-n futtasd az `apksigner verify --print-certs` ellenőrzést. Mindkét tanúsítvány SHA-256 értékének a fenti értékkel kell egyeznie.

```sh
(
  set +x
  set -eu
  umask 077
  out="$(mktemp -d)"
  signer="$ANDROID_HOME/build-tools/35.0.0/apksigner"
  ELM_PASS="$(security find-generic-password -a hu.elmdash.app.media -s 'ELM Dash Android signing' -w)"
  export ELM_PASS
  "$signer" sign --ks "$HOME/Library/Application Support/ELM Dash/Signing/media.p12" \
    --ks-key-alias androiddebugkey --ks-pass env:ELM_PASS --key-pass env:ELM_PASS \
    --out "$out/media-signed.apk" app/build/outputs/apk/media/debug/app-media-debug.apk
  unset ELM_PASS
  "$signer" verify --print-certs "$out/media-signed.apk"
  printf '%s\n' "$out/media-signed.apk"
)
```

3. Csak egyező aláírás, azonos csomag és megfelelő verziókód esetén frissíts az `adb -s "$SERIAL" install -r` paranccsal, a fenti **media-signed.apk** fájlt használva. Olvasd vissza a verziót és ellenőrizd az adatok megmaradását.
4. Hiányzó kulcs, eltérő aláírás vagy sikertelen frissítés esetén állj meg és jelezd a felhasználónak. Tilos az alkalmazás eltávolítása, az adatok törlése vagy másik kulcs használata kerülőútként.

## Megőrzendő viselkedés

- Közvetlen Bluetooth Classic SPP ELM327; Torque nem függőség. Egy közös controller és egy valódi OBD-kapcsolat.
- A használt telefonos csomag `hu.elmdash.app.media` (`mediaDebug`). Ne telepíts mellé másik ELM-változatot rutinból; a felhasználó kérte a duplikált app eltávolítását.
- Hiányzó/elavult adat nem nulla. Utolsó szám maradjon szürkén, ne villogjon vagy ugráljon a layout.
- Fogyasztás kijelzése l/100 km, a pillanatnyi helyén 10 s gördülő liter/távolság arány. 5 km/h alatt „—”; ne válts l/h kijelzésre. Nyers fogyasztást integrálj naphoz, úthoz és tankhoz, ne a kijelzési átlagot.
- Nap = helyi naptári nap, éjféli forduló. Út ettől független. Demó soha ne írja felül a valódi napot, tankot vagy útnaplót.
- Friss RPM hiányában 180 s az út türelmi ideje; folyamatos 0 RPM esetén 120 s. A szolgáltatás-élettartam ne előzze meg a késleltetett lezárást.
- Automatikus OBD/radio indulásnál a felhasználó kézi leállítása/szüneteltetése elsőbbséget kap.
- Telefonos alsó menü: Műszerfal, Üzemanyag, Napló, Szerviz, Rádió (ha a változat támogatja). Kapcsolat a Műszerfal → Csatlakozás vagy a fogaskerék → OBD-kapcsolat útvonalon. A fogaskerék rövid beállításlistát nyit. A menüket és a visszalépést a DashboardNavigation.kt és az ElmDashboard.kt kezeli. Napi adatok és útnapló egy oldalon.
- Az AA dashboard médiafelületen kísérleti integráció. Ne ígérj hivatalos támogatást, garantált 1/3-os elrendezést vagy Play-elfogadást.

## Munkavégzés és ellenőrzés

- Számítási/kapcsolati/mentési változtatásnál futtasd a megfelelő egység- és regressziós teszteket; AA-változtatásnál ellenőrizd a `mediaDebug` változatot is.
- Változatszétválasztás: build után `python3 scripts/verify_variants.py`. A CI-ben van a teljes parancs.
- UI-átrendezést telefonon vagy emulátoron is nézz meg; önmagában a build nem bizonyítja az olvashatóságot.
- Teszthez ne rögzíts kitalált tankolást/utat a felhasználó valódi adattárába. Meglévő adatot ne törölj telepítési kerülőútként.
- Ne commitolj `local.properties`, kulcs, személyes ADB/BT-azonosító, logcat, telefonos adatmentés vagy felhasználói screenshot fájlt. A debug aláírókulcsot sem.
- Viselkedésváltoztatás után frissítsd az átadást és a VALIDATION jegyzőkönyvet; írd le azt is, amit még nem teszteltél valódi autóban.
- A felhasználóval magyarul kommunikálunk. A friss felhasználói kérés felülírhat korábbi termékpreferenciát; ne találj ki hiányzó konfigurációt.

## 0.11.1 felületi pontosítás

A felhasználó kérésére a „Demó indítása” gomb kikerült a telefonos Műszerfalról és a Kapcsolat oldalról. A belső szimulátor teszteléshez megmaradt. Ne tedd vissza a gombot új kérés nélkül.

## Útköltség (0.13, új felhasználói döntés)

A saját tankolás összege / betöltött liter adja a következő utak árát. Webes árlekérés és automatikus visszamenőleges kitöltés nincs. A régi útárakat megőrizzük. [TRIP_COST.md](docs/TRIP_COST.md) tetején az aktuális szabály, alatta a történeti 0.12-es specifikáció található. Ne kösd vissza az internetes árletöltést új kérés nélkül.

## GPS / WebDAV 0.14

Lásd [ROUTE_RECORDING.md](docs/ROUTE_RECORDING.md). Csak opt-in valódi utak rögzíthetők; demó nem. Ne commitolj útvonal-JSONL-t, exportot, koordinátát vagy WebDAV-hitelesítő adatot. Új szerver beállítása ne továbbítsa oda a korábbi útvonalakat.

## Úttérkép 0.15

A Napló útrészletei teljes képernyős ablakban, helyben generált HTML/Leaflet nézetben nyílnak. A WebDAV sikerjelölő csak a JSONL és HTML együttes sikerénél írható. A telefonos útrészletekben a térképcsempék automatikusan töltődnek (felhasználói kérés, 0.16.17); az exportált HTML-ben továbbra is gombbal indulnak; hiányzó útvonalat ne rekonstruálj. A fájlban ne legyen célhely/jelszó vagy nyers, HTML-be illesztett szöveg.

## Útinform 0.16

Lásd [TRAFFIC.md](docs/TRAFFIC.md). Külön opt-in helyfigyelés, titkosított NAP URL, GPS csak memóriában. Nem ismeri a Waze útvonalát, nincs útillesztés; TMC/OpenLR eseményt nem szabad kitalált koordinátával megjeleníteni. A médiafelület és az éles NAP még autós/adatforrás-próbát igényel. A `:traffic:test` is része a CI-nek.

## 0.18.2 — rövid mérési kimaradás
Felhasználói kérésre 10 s-ig az utolsó sikeres érték használható a kijelzésben és a fogyasztás/táv számításában. Eredeti mérési időbélyeg marad; hiba nem hosszabbítja meg. 10 s felett hiányos adat; explicit leállítás/új folyamat nem áthidalható. Hibariasztás továbbra is ténylegesen friss mérést használ.

## 0.19.0 — blokkfeldolgozás ChatGPT-belépéssel
Lásd [RECEIPT_CHATGPT.md](docs/RECEIPT_CHATGPT.md). Felhasználói döntés: felhős képfelismerés a ChatGPT-csomag keretéből, külön API-ra automatikus váltás nélkül. Fotó csak explicit feldolgozásra küldhető; eredmény szerkeszthető javaslat, mentéshez teletank megerősítés szükséges. Tokeneket/nyugtákat soha ne commitolj. Helyi OCR megmarad.

## 0.29.0 — Kis pirosom

A telefonos Műszerfal tetején az alapból piros, 2005-ös, ötajtós Chevrolet Kalos forgatható. A saját 3D-hálót a `python3 scripts/kalos.py` állítja elő. A forrást és a csomagolt `kalos.bin` fájlt együtt frissítsd. Az átnevezés a csomagazonosítót, az aláírókulcsot, a tárhelyeket és a WebDAV-útvonalakat nem érinti.

Az óraállásra valódi, élő OBD-kapcsolat és friss, mért 0 km/h mellett lehet emlékeztetni. A fényképből származó érték javaslat. Mentéshez mindig kell a felhasználó jóváhagyása, a ChatGPT-nek küldéshez külön gombnyomás.

## 0.31.0 — Rendszám és szín

A rendszámot és a fényezést a Beállítások → Rendszám és szín oldal menti a `SessionStore.carAppearance` mezőbe. A megjelenés mentése ne nullázzon mérést, és ne változtassa meg a fogyasztási profilt. A rendszám személyes adat. Ne kerüljön a modellbe, a forráskódba, naplóüzenetbe vagy képernyőképbe. Teszthez csak kitalált rendszámot használj emulátoron. A tábla mérete és helye a `scripts/kalos.py` és a `kalos_frag.glsl` fájlban összetartozik.

## 0.32.0 — Chevrolet Kalos

- A fogaskerék → Autó neve és megjelenése szerkesztőből kerül a saját név a Műszerfal tetejére. Az alkalmazásnév és az üres név alapértéke Chevrolet Kalos. A modell hátsó sötétítése alapból be van kapcsolva. A modell világítása és animációja kizárólag helyi látvány.
- Kapcsolat nélkül az élő műszerek rejtve maradnak. A parkolóhely utáni összesítés a lezárt utakon alapul. A kézi OBD-kódolvasás csak friss, mért 0 km/h-nál és valódi élő kapcsolaton futhat. Csak olvasás engedélyezett, a közös munkamenetben.
- Az eltéréskeresés alapból helyi. A járműelemzéshez csak kifejezett gombnyomásra küldhető számszerű műszaki összesítés és szűrt kódlista. Saját név, rendszám, útvonal vagy helyadat nem továbbítható az elemzéshez.

## 0.33.0 — Automatikus ellenőrzés és mérések

- A DashboardGraph figyeli a lezárt utak azonosítóját. A helyi ellenőrzés az új utak összesen 100 kilométeres határát elérő út lezárásakor vagy egy hét után fut. Használat nélküli időszakban nincs elemzés és értesítés. A kézi ChatGPT-kérés külön művelet marad.
- Az első észlelt motorjárástól a 60 és 80 °C-ig tartó idő összehasonlításra szolgál. Az időhöz monoton órát, a statisztikákhoz PID-enként különálló, sikeres méréseket használj. Régi utakból hiányzó adatot ne pótolj feltételezéssel. A kiegészítő Mode 01 jelek csak pozitív támogatási bit alapján kérdezhetők le. A gyors alapsorozat előnyt élvez.
