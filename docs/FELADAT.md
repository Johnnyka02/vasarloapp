# Feladat – vasarloapp
Natív Android app az Estella nagykereskedéshez: két telefon (tulajdonos + feleség) ugyanazt az élő bevásárló listát látja.
Háttér: Google Táblázat + Apps Script webalkalmazás; offline-first (Room); vonalkód-olvasás; árlista-szinkron a Drive „Árlista” mappából.

**A teljes, jóváhagyott terv (v2): `~/tudas/projektek/vasarloapp-terv.md`** (Drive: „Vásárlóapp terv v2.md”). Ez az irányadó; ide csak a kivonat kerül.

Megvalósítási sorrend: 1. backend (`backend/`), 2. app alap, 3. katalógus+kereső, 4. lista, 5. élő szinkron, 6. kamera, 7. árlista-gomb, 8. app-frissítés+CI, 9. csiszolás.

Terv-kiegészítés (2026-12-17, backend): a `Lista` lap kap egy `rev` oszlopot (a `listChanges` ebből adja a különbséget).

## Vonalkód-olvasás (a tulajdonos kérése, 2026-12-18)
Az app vonalkód-olvasása a „HaNiZso Raktár” bevált, javított módszerével készüljön: lásd `docs/ATADAS-vonalkod.md` és `docs/referencia/`.

## Raktár-összefésülés (a tulajdonos kérése és válaszai, 2026-12-27)
Háttér: Főni terve K-20261227-01; a Raktár adatbázisa a Drive „HaNiZso Raktár” Google-táblázata (Termékek: ID, EAN, Cikkszám, Megnevezés, Készlet, Minimum, Beszerzési ár, …). Közös kulcs: az EAN (szöveg, vezető nullák normalizálva).
- A listán lévő termék EAN-ja nincs a Raktárban → a kártya **zöld** („új termék”). Ha benne van, a kártya a készletet mutatja.
- **Kártyánként egy „Feltöltés a raktárba” gomb, csak a lista nézetben** (máshol nincs). Összesítő gomb nincs. A tulajdonos otthon, a ténylegesen megvett darabbal összevetve, tételenként tölt fel.
- Csak **darabszám** megy a Raktárba; a kartont az app darabra számolja. A **kártyán lévő** mennyiség az irányadó (lehet átírva).
- Meglévő termék: a `Készlet` nő + sor a `Mozgások` lapra. Új termék: új sor a Termékek lapon: megnevezés, EAN, készlet, beszerzési ár.
- **Beszerzési ár = a táblázatban lévő listaár**, kedvezmény nélkül; a kézzel átírt ár (`keziAr`) sem számít. Eladási ár nincs.
- **Mix karton** (a megnevezésben szerepel a „mix” szó): az app rákérdez a tényleges darabszámra (a lista 1 db-ot mutat).
- Offline: a feltöltés sorba kerül, később megy el. Dupla feltöltés ellen tranzakció-azonosító + „feltöltve” jelzés.
- A termékképet a Raktár appban a tulajdonos csinálja; letöltött képet nem használunk.
- **Állapot (2026-12-27): M1–M3 kész, élesben működik** (kiadott verzió: v0.1.26). Az írás a Script Properties `RAKTAR_IRAS=1` kapcsolóval él; a Raktár azonosítója `RAKTAR_ID` (nem a repóban). Meglévő terméknél a beszerzési ár csak üres mezőbe kerül (döntés: 2026-12-27).
- Mérföldkövek: M1 `opStockMatch` próbajelentés (csak olvasás) → M2 `opStock` + zöld kártya → M3 `opStockReceive` tesztmásolaton + gomb → M4 élesítés (`RAKTAR_IRAS` kapcsoló). Mindegyik végén jóváhagyás.
