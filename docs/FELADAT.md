# Feladat – vasarloapp
Natív Android app az Estella nagykereskedéshez: két telefon (tulajdonos + feleség) ugyanazt az élő bevásárló listát látja.
Háttér: Google Táblázat + Apps Script webalkalmazás; offline-first (Room); vonalkód-olvasás; árlista-szinkron a Drive „Árlista” mappából.

**A teljes, jóváhagyott terv (v2): `~/tudas/projektek/vasarloapp-terv.md`** (Drive: „Vásárlóapp terv v2.md”). Ez az irányadó; ide csak a kivonat kerül.

Megvalósítási sorrend: 1. backend (`backend/`), 2. app alap, 3. katalógus+kereső, 4. lista, 5. élő szinkron, 6. kamera, 7. árlista-gomb, 8. app-frissítés+CI, 9. csiszolás.

Terv-kiegészítés (2026-12-17, backend): a `Lista` lap kap egy `rev` oszlopot (a `listChanges` ebből adja a különbséget).

## Vonalkód-olvasás (a tulajdonos kérése, 2026-12-18)
Az app vonalkód-olvasása a „HaNiZso Raktár” bevált, javított módszerével készüljön: lásd `docs/ATADAS-vonalkod.md` és `docs/referencia/`.
