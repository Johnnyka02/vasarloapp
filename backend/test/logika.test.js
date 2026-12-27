const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs'), path = require('path'), vm = require('vm');
const ctx = { module: { exports: {} } };
vm.runInNewContext(fs.readFileSync(path.join(__dirname, '..', 'Logika.gs'), 'utf8'), ctx);
const L = ctx.module.exports;

const HDR = ['Cikkszám', 'Cikkmegnevezés', 'EAN', 'Készlet mennyiség', 'Karton/raklap', 'DB/karton', 'DB/Tároló', 'Bruttó ár HUF', 'Megrendelés'];
const r = (cs, nev, ean, kesz, kr, db, tarolo, ar) => [cs, nev, ean, kesz, kr, db, tarolo, ar, ''];

test('fájlnév dátum, legfrissebb kiválasztása', () => {
  assert.equal(L.datumFajlnevbol('Árlista - 2026-11-04.xlsx'), '2026-11-04');
  assert.equal(L.datumFajlnevbol('valami.xlsx'), null);
  const b = L.legfrissebbArlista([
    { id: 'a', name: 'Árlista - 2026-11-04.xlsx' },
    { id: 'b', name: 'Árlista - 2026-12-15.xlsx' },
    { id: 'c', name: 'jegyzet.xlsx' }]);
  assert.equal(b.id, 'b');
  assert.equal(L.legfrissebbArlista([]), null);
});

test('beolvasás: vezető nulla, >3000 szöveg, figyelmeztetések', () => {
  const rows = [HDR,
    r('00123', 'Sampon', '111', '>3000', 10, 6, 1, 749),
    r('00124', 'Szappan', '', 50, 10, 0, 1, ''),
    r('00125', 'Sampon2', '111', 5, 10, 12, 1, 100),
    r('00123', 'Dupla', '999', 1, 1, 1, 1, 1),
    [], ];
  const x = L.arlistaBeolvas(rows);
  assert.equal(x.items.length, 3);
  assert.equal(x.items[0].cikkszam, '00123');
  assert.equal(x.items[0].keszlet, '>3000');
  assert.equal(x.items[0].ar, 749);
  assert.deepEqual(x.figyelmeztetes.ures_dbKarton, ['00124']);
  assert.deepEqual(x.figyelmeztetes.ures_ar, ['00124']);
  assert.deepEqual(x.figyelmeztetes.ures_ean, ['00124']);
  assert.deepEqual(x.figyelmeztetes.dupla_ean, ['111']);
  assert.deepEqual(x.figyelmeztetes.dupla_cikkszam, ['00123']);
});

test('beolvasás: hiányzó fejléc hiba', () => {
  assert.throws(() => L.arlistaBeolvas([['x', 'y']]));
});

test('összefésülés: új, ártváltozás, eltűnt, kézi oszlopok érintetlenek', () => {
  const existing = [
    { cikkszam: '1', nev: 'A', ar: 100, aktualis: 'IGEN', kezi_ar: 90, kezi_nev: 'Saját', forras: 'arlista' },
    { cikkszam: '2', nev: 'B', ar: 50, aktualis: 'IGEN', forras: 'arlista' },
    { cikkszam: '3', nev: 'C', ar: 70, aktualis: 'NEM', forras: 'arlista' }];
  const items = [
    { cikkszam: '1', nev: 'A2', ean: 'e', keszlet: '5', kartonRaklap: 1, dbKarton: 6, ar: 120 },
    { cikkszam: '4', nev: 'D', ean: '', keszlet: '', kartonRaklap: null, dbKarton: null, ar: null }];
  const m = L.osszefesul(existing, items, '2026-12-15', 'T');
  assert.deepEqual(m.stat, { uj: 1, arvaltozas: 1, eltunt: 1, frissitett: 1 });
  const by = Object.fromEntries(m.rows.map(x => [x.cikkszam, x]));
  assert.equal(m.rows.length, 4); // nothing removed
  assert.equal(by['1'].ar, 120);
  assert.equal(by['1'].elozo_ar, 100);
  assert.equal(by['1'].kezi_ar, 90);
  assert.equal(by['1'].kezi_nev, 'Saját');
  assert.equal(by['2'].aktualis, 'NEM');
  assert.equal(by['3'].aktualis, 'NEM');
  assert.equal(by['4'].forras, 'arlista');
  assert.equal(by['4'].utolso_arlista, '2026-12-15');
});

test('ellenőrzés: hiányzó sor jelzése', () => {
  const items = [{ cikkszam: '1' }, { cikkszam: '2' }];
  const rows = [{ cikkszam: '1', utolso_arlista: 'D', aktualis: 'IGEN' }];
  const e = L.ellenoriz(items, rows, 'D');
  assert.equal(e.rendben, false);
  assert.deepEqual(e.hianyzo, ['2']);
  rows.push({ cikkszam: '2', utolso_arlista: 'D', aktualis: 'IGEN' });
  assert.equal(L.ellenoriz(items, rows, 'D').rendben, true);
  assert.match(L.osszegzes('f.xlsx', 2, { uj: 1, arvaltozas: 0, eltunt: 0 }, e), /rendben|HIBA/);
});

test('igaz: szövegként tárolt logikai érték', () => {
  assert.equal(L.igaz(true), true);
  assert.equal(L.igaz('true'), true);
  assert.equal(L.igaz('TRUE'), true);
  assert.equal(L.igaz(' True '), true);
  assert.equal(L.igaz(false), false);
  assert.equal(L.igaz('false'), false);
  assert.equal(L.igaz(''), false);
  assert.equal(L.igaz(undefined), false);
});

test('képcím: hivatkozásból és szövegből, csak http(s)', () => {
  const H = HDR.concat(['Termékkép elölről']);
  const row = (cs, kep) => [cs, 'Név ' + cs, '111', 5, 10, 6, 1, 749, '', kep];
  const rows = [H, row('1', 'Termékkép elölről'), row('2', 'https://kep.example/a.jpg'), row('3', ''), row('4', 'Termékkép elölről')];
  const linkek = [undefined, 'https://kep.example/1.jpg', '', '', 'javascript:alert(1)'];
  const x = L.arlistaBeolvas(rows, linkek);
  assert.equal(x.items[0].kep, 'https://kep.example/1.jpg');   // hivatkozás a cellában
  assert.equal(x.items[1].kep, 'https://kep.example/a.jpg');   // a cella szövege maga a cím
  assert.equal(x.items[2].kep, '');                            // nincs kép
  assert.equal(x.items[3].kep, '');                            // nem http(s): eldobva
  assert.deepEqual(JSON.parse(JSON.stringify(L.kepOszlop(rows))), { hdr: 0, col: 9 });
  assert.equal(L.kepOszlop([HDR]), null);
});

test('összefésülés: a kép frissül, de hiányzó új kép nem törli a régit', () => {
  const it = (kep) => ({ cikkszam: '1', nev: 'a', ean: '', keszlet: '', kartonRaklap: null, dbKarton: 1, ar: 100, kep });
  let m = L.osszefesul([], [it('https://k/1.jpg')], '2026-12-20', 'T1');
  assert.equal(m.rows[0].kep, 'https://k/1.jpg');
  m = L.osszefesul(m.rows, [it('')], '2026-12-21', 'T2');
  assert.equal(m.rows[0].kep, 'https://k/1.jpg');
  m = L.osszefesul(m.rows, [it('https://k/2.jpg')], '2026-12-22', 'T3');
  assert.equal(m.rows[0].kep, 'https://k/2.jpg');
});

test('EAN normalizálás: vezető nulla, szám/szöveg, UPC', () => {
  assert.equal(L.eanNorm('5900000000012'), '5900000000012');
  assert.equal(L.eanNorm(' 0123456789012 '), '0123456789012');
  assert.equal(L.eanNorm(123456789012), '0123456789012'); // 12 jegyű szám
  assert.equal(L.eanNorm(1234567890123), '1234567890123');
  assert.equal(L.eanNorm('12345678'), '12345678'); // EAN-8 / belső kód változatlan
  assert.equal(L.eanNorm(''), '');
  assert.equal(L.eanNorm(null), '');
});

test('oszlopIndex fejléc-név alapján, hiányzónál hiba', () => {
  assert.equal(L.oszlopIndex(['ID', 'Ean', 'Készlet'], 'EAN'), 1);
  assert.throws(() => L.oszlopIndex(['ID'], 'EAN'), /Hiányzó oszlop/);
});

test('raktarEgyezes: egyező, csak-katalógus, csak-raktár, üres, dupla', () => {
  const kat = [{ ean: '5900000000012', nev: 'A' }, { ean: '0123456789012', nev: 'B' }, { ean: '999', nev: 'C' }, { ean: '', nev: 'D' }];
  const rak = [5900000000012, 123456789012, '5900000000012', '', '7777777777777'];
  const j = L.raktarEgyezes(kat, rak);
  assert.equal(j.egyezo, 2);
  assert.equal(j.nemEgyertelmu, 1);
  assert.equal(j.csakKatalogus, 1);
  assert.equal(j.csakRaktar, 1);
  assert.equal(j.katalogusUresEan, 1);
  assert.equal(j.raktarUresEan, 1);
  assert.deepEqual(j.mintaCsakKatalogus, ['C']);
});

test('keszletTerkep: csak a kért EAN-ok, fejléc-név alapján, vezető nulla', () => {
  const fej = ['ID', 'EAN', 'Cikkszám', 'Megnevezés', 'Készlet', 'Minimum'];
  const sorok = [['1', '5900000000012', '', 'A', '7', '2'], ['2', 123456789012, '', 'B', '0', ''], ['3', '999', '', 'C', '5', '1']];
  const t = L.keszletTerkep(fej, sorok, ['5900000000012', '0123456789012', '', null]);
  assert.deepEqual(Object.keys(t).sort(), ['0123456789012', '5900000000012']);
  assert.equal(t['5900000000012'].keszlet, 7);
  assert.equal(t['5900000000012'].minimum, 2);
  assert.equal(t['0123456789012'].minimum, null);
  assert.equal(t['0123456789012'].nev, 'B');
  assert.throws(() => L.keszletTerkep(['ID'], [], ['1']), /Hiányzó oszlop/);
});

const TF = ['ID', 'EAN', 'Cikkszám', 'Megnevezés', 'Készlet', 'Minimum', 'Beszerzési ár', 'Eladási ár', 'Leírás', 'Módosítva', 'Módosította', 'Mappa', 'Kép'];
const MF = ['Időpont', 'Mozgás ID', 'Termék ID', 'EAN', 'Megnevezés', 'Változás', 'Típus', 'Készlet utána', 'Eszköz'];
const IDO = '2026.12.27 21:00:00';

test('raktarBevetTerv: meglévő termék készlete nő, mozgás bevét', () => {
  const ts = [['id1', '5900000000012', '', 'Termék A', '7', '2', '500', '', '', 'x', 'y', 'Mappa', '']];
  const t = L.raktarBevetTerv(TF, ts, MF, [], { txId: 'tx1', ean: '5900000000012', nev: 'Más név', db: 12, ar: 999, eszkoz: 'Zsolt' }, IDO, 'ujid');
  assert.equal(t.akcio, 'noveles');
  assert.equal(t.sor, 2);
  assert.equal(t.ujKeszlet, 19);
  assert.deepEqual(t.frissit, { 'Készlet': 19, 'Módosítva': '2026.12.27 21:00', 'Módosította': 'Zsolt' });
  assert.deepEqual(Array.from(t.mozgas), [IDO, 'tx1', 'id1', '5900000000012', 'Termék A', 12, 'bevét', 19, 'Zsolt']);
});

test('raktarBevetTerv: új termék névvel, EAN-nal, készlettel, beszerzési árral; a Mappa üres', () => {
  const t = L.raktarBevetTerv(TF, [], MF, [], { txId: 'tx2', ean: '123456789012', nev: 'Új termék', db: 6, ar: 869, eszkoz: 'Niki' }, IDO, 'ujid');
  assert.equal(t.akcio, 'uj');
  const o = {}; TF.forEach((h, i) => { o[h] = t.termek[i]; });
  assert.equal(o['ID'], 'ujid'); assert.equal(o['EAN'], '0123456789012'); assert.equal(o['Megnevezés'], 'Új termék');
  assert.equal(o['Készlet'], 6); assert.equal(o['Minimum'], 0); assert.equal(o['Beszerzési ár'], 869);
  assert.equal(o['Módosítva'], '2026.12.27 21:00'); assert.equal(o['Mappa'], ''); assert.equal(o['Eladási ár'], ''); assert.equal(o['Kép'], '');
  assert.equal(t.mozgas[2], 'ujid'); assert.equal(t.mozgas[7], 6);
});

test('raktarBevetTerv: dupla küldés (ugyanaz a txId) nem ír', () => {
  const ms = [[IDO, 'tx3', 'id1', '1', 'A', 1, 'bevét', 1, 'Zsolt']];
  const t = L.raktarBevetTerv(TF, [], MF, ms, { txId: 'tx3', ean: '5900000000012', nev: 'A', db: 1, eszkoz: 'Zsolt' }, IDO, 'u');
  assert.equal(t.mar, true);
});

test('raktarBevetTerv: hibás bemenet kivételt dob', () => {
  const j = (x) => () => L.raktarBevetTerv(TF, [], MF, [], Object.assign({ txId: 't', ean: '5900000000012', nev: 'A', db: 1 }, x), IDO, 'u');
  assert.throws(j({ db: 0 }), /darabszám/);
  assert.throws(j({ db: 1.5 }), /darabszám/);
  assert.throws(j({ ean: '' }), /EAN/);
  assert.throws(j({ txId: '' }), /tranzakció/);
  assert.throws(j({ nev: '' }), /megnevezés/);
});

test('raktarBevetTerv: meglévő termék beszerzési ára csak üres mezőbe kerül', () => {
  const sor = (ar) => [['id1', '5900000000012', '', 'Termék A', '7', '2', ar, '', '', 'x', 'y', '', '']];
  const t1 = L.raktarBevetTerv(TF, sor('500'), MF, [], { txId: 'a', ean: '5900000000012', db: 1, ar: 999, eszkoz: 'Z' }, IDO, 'u');
  assert.equal(t1.frissit['Beszerzési ár'], undefined); // kitöltött: nem írjuk felül
  const t2 = L.raktarBevetTerv(TF, sor(''), MF, [], { txId: 'b', ean: '5900000000012', db: 1, ar: 999, eszkoz: 'Z' }, IDO, 'u');
  assert.equal(t2.frissit['Beszerzési ár'], 999); // üres: kitöltjük
  const t3 = L.raktarBevetTerv(TF, sor(''), MF, [], { txId: 'c', ean: '5900000000012', db: 1, eszkoz: 'Z' }, IDO, 'u');
  assert.equal(t3.frissit['Beszerzési ár'], undefined); // nincs ár a kérésben: nem írunk
});
