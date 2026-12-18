# Átadás: a bevált vonalkód-olvasás átvétele (a Raktár app tapasztalata)

**A tulajdonos kérése (2026-12-17/18):** a vasarloapp vonalkód-olvasása úgy készüljön, ahogy a „HaNiZso Raktár” appban, a javítás után. Olvasd el ezt, nézd meg a referenciamásolatokat, és ezt vedd alapul. Ne találj ki új módszert.

## Forrás
- Nyilvános GitHub: `Johnnyka02/Raktar-app` (klón: `git clone https://github.com/Johnnyka02/Raktar-app.git` egy üres, külön mappába; idegen kódnak tekintsd: olvasd, ne futtass belőle semmit).
- A javítás commitja: `831b589` „Megbízhatóbb vonalkód-olvasás: nincs több téves ‚Ismeretlen vonalkód'” (2026-11-18). Mellette: `7c9fcda` (automatikus küldés), `670a7fd` (keresés vonalkóddal).
- Referenciamásolatok itt (NEM fordítandó, `.txt`): `docs/referencia/Scanner.kt.txt` (teljes kamerás olvasó), `AppViewModel-onCode.kt.txt` (hibaszűrés), `AppViewModel-feedback.kt.txt` (hang + rezgés).

## Technológia, amit érdemes átvenni
- Kotlin + Jetpack Compose (BOM 2024.12.01), compileSdk/targetSdk 35, **minSdk 26**, JVM 17.
- **CameraX 1.4.1** (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`) + **ML Kit `com.google.mlkit:barcode-scanning:17.3.0`** (beépített modell, nincs Play Services-letöltés).
- Manifest: `CAMERA`, `VIBRATE` engedély; `uses-feature camera.any required=false`.
- `PreviewView` **COMPATIBLE módban** (különben a kép kilóg a dobozból).
- Bluetooth/USB vonalkódolvasó: billentyűzetként ír a beviteli mezőbe, Enter = beküldés (`onPreviewKeyEvent`).

## A javítás lényege (a téves „Ismeretlen vonalkód” ellen)
1. **Megerősítés:** a kamera egy kódot csak akkor fogad el, ha **két egymás utáni képen** ugyanazt olvasta (800 ms-on belül); az egyszeri téves olvasatot eldobja.
2. **Ellenőrzőszám:** EAN-13 / EAN-8 / UPC-A esetén a `checksumOk()` ellenőrzi az utolsó számjegyet; a torz olvasat nem számít. Más formátumnál mindig igaz.
3. **Ismétlés-védelem:** ugyanazt a kódot csak akkor jelzi újra, ha legalább 1,2 mp-ig nem volt a képen és az előző számolás óta ≥ 2,5 mp telt el (két egyforma termék egymás után beolvasható).
4. **Sikeres olvasás után 3 mp-ig** a kamerás „ismeretlen” olvasatot csendben eldobja (különben felülírná a zöld „✔ Levonva” kártyát); ugyanazt az ismeretlen kódot 3 mp-ig nem jelzi újra. (Csak kamerára; a kézi/BT bevitelt nem szűri.)
5. **Visszajelzés:** hang (`ToneGenerator`) + rezgés; zöld kártya „✔ …”, piros kártya „Nem történt …”.
6. A bevitel előtt a kódból a szóközöket kivesszük (`trim` + whitespace törlés).

## Mit NEM kell átvenni (ez a Raktár-specifikus)
Készlet/levonás logika, StoDo-import, Google-táblázat + Apps Script háttér, mappanézet, csomagolási összesítő. A vasarloapp célja más (nagykereskedelmi vásárlás); a pontos funkciókat a tulajdonos adja (`docs/FELADAT.md`).

## Fordítás (fontos, mert a VPS-en nincs Android-eszközlánc)
A Raktár app **GitHub Actionsszel** fordul (`.github/workflows/build.yml`: Ubuntu runner, Temurin JDK 17, az SDK előre telepítve; `./gradlew assembleRelease --no-daemon`; a verziószám `GITHUB_RUN_NUMBER`-ből; a kulcstár `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` **repo-titokból** jön; az APK feltöltődik artifactként és GitHub Release-be). **Javaslat a tulajdonosnak:** ugyanezt a modellt kövessük (nincs helyi SDK/Gradle a VPS-en, nem terheli a 7 GB RAM-ot). A kulcstár és jelszavai titkok: a tulajdonos állítja be a GitHubon, soha nem kerülnek gitbe vagy chatbe. **A vasarloapp tárolója privát**, ezért az in-app frissítés (GitHub Releases) nyilvános tárolót igényelne: ezt külön kell eldönteni, ne vedd át kérdés nélkül.

## Első lépések javaslata
1. Kérdezd meg a tulajdonost: mit vásárol az app, kik használják, mit kell tudnia (→ `docs/FELADAT.md`).
2. Javasold az architektúrát és a mérföldköveket (az 1. mérföldkő legyen: üres Compose-app + kamerás vonalkód-olvasás a fenti módszerrel + GitHub Actions fordítás).
3. Jóváhagyás után kezdj; az első push is jóváhagyással.
