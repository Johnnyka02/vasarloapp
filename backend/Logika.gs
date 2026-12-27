// Pure logic (no Apps Script services) so it can be unit-tested with Node.
// Apps Script loads every .gs file into one global scope; Node uses module.exports below.

var ARLISTA_OSZLOPOK = {
  cikkszam: ['cikkszam'],
  nev: ['cikkmegnevezes', 'megnevezes'],
  ean: ['ean'],
  keszlet: ['keszletmennyiseg', 'keszlet'],
  kartonRaklap: ['kartonraklap'],
  dbKarton: ['dbkarton'],
  ar: ['bruttoarhuf', 'bruttoar'],
  kep: ['termekkepelolrol']
};

function normKulcs_(s) {
  return String(s == null ? '' : s).toLowerCase()
    .normalize('NFD').replace(/[̀-ͯ]/g, '')
    .replace(/[^a-z0-9]/g, '');
}

function szoveg_(v) {
  return v == null ? '' : String(v).trim();
}

function szam_(v) {
  if (v === '' || v == null) return null;
  if (typeof v === 'number') return isFinite(v) ? v : null;
  var t = String(v).replace(/\s/g, '').replace(',', '.');
  if (!/^-?\d+(\.\d+)?$/.test(t)) return null;
  return Number(t);
}

// A Táblázat a logikai értékeket szövegként ("true"/"false") is tárolhatja.
function igaz(v) {
  return v === true || String(v).trim().toLowerCase() === 'true';
}

// "Árlista - 2026-11-04.xlsx" -> "2026-11-04" (or null)
function datumFajlnevbol(nev) {
  var m = /(\d{4})-(\d{2})-(\d{2})/.exec(String(nev || ''));
  return m ? m[1] + '-' + m[2] + '-' + m[3] : null;
}

// files: [{id, name}] -> the one with the latest date in its name (ties: later in list loses)
function legfrissebbArlista(files) {
  var best = null;
  (files || []).forEach(function (f) {
    var d = datumFajlnevbol(f.name);
    if (!d) return;
    if (!best || d > best.datum) best = { id: f.id, name: f.name, datum: d };
  });
  return best;
}

// Képcím: csak http(s) hivatkozás fogadható el (a cella szövege lehet pl. „Termékkép elölről”, az nem cím).
function kepUrl_(v) {
  var t = szoveg_(v);
  return /^https?:\/\/\S+$/i.test(t) ? t : '';
}

// A „Termékkép elölről” oszlop helye: {hdr: fejlécsor indexe, col: oszlopindex} vagy null.
// A cellák szövege nem a cím, a hivatkozást a Code.gs olvassa ki a Táblázatból (RichTextValue).
function kepOszlop(rows) {
  for (var i = 0; i < rows.length; i++) {
    var norm = rows[i].map(normKulcs_);
    if (norm.indexOf('cikkszam') >= 0) {
      var j = norm.indexOf('termekkepelolrol');
      return j >= 0 ? { hdr: i, col: j } : null;
    }
  }
  return null;
}

// rows: 2D array (first non-empty row containing "Cikkszám" is the header)
// linkek (opcionális): a sorokkal párhuzamos tömb, a „Termékkép elölről” cella hivatkozásának címével
// -> {items:[{cikkszam,nev,ean,keszlet,kartonRaklap,dbKarton,ar,kep}], figyelmeztetes:{...}}
function arlistaBeolvas(rows, linkek) {
  var hdrIdx = -1, cols = {};
  for (var i = 0; i < rows.length && hdrIdx < 0; i++) {
    var norm = rows[i].map(normKulcs_);
    if (norm.indexOf('cikkszam') >= 0) {
      hdrIdx = i;
      Object.keys(ARLISTA_OSZLOPOK).forEach(function (k) {
        for (var j = 0; j < norm.length; j++) {
          if (ARLISTA_OSZLOPOK[k].indexOf(norm[j]) >= 0) { cols[k] = j; break; }
        }
      });
    }
  }
  if (hdrIdx < 0) throw new Error('Nem található fejléc (Cikkszám oszlop) az árlistában');
  ['cikkszam', 'nev', 'ar'].forEach(function (k) {
    if (cols[k] === undefined) throw new Error('Hiányzó oszlop az árlistában: ' + k);
  });

  var items = [], seen = {}, eanSeen = {};
  var warn = { ures_dbKarton: [], ures_ar: [], ures_ean: [], dupla_ean: [], dupla_cikkszam: [] };
  for (var r = hdrIdx + 1; r < rows.length; r++) {
    var row = rows[r];
    var cs = szoveg_(row[cols.cikkszam]);
    if (!cs) continue; // empty line
    var it = {
      cikkszam: cs,
      nev: szoveg_(row[cols.nev]),
      ean: cols.ean === undefined ? '' : szoveg_(row[cols.ean]),
      keszlet: cols.keszlet === undefined ? '' : szoveg_(row[cols.keszlet]),
      kartonRaklap: cols.kartonRaklap === undefined ? null : szam_(row[cols.kartonRaklap]),
      dbKarton: cols.dbKarton === undefined ? null : szam_(row[cols.dbKarton]),
      ar: szam_(row[cols.ar]),
      kep: kepUrl_(linkek && linkek[r]) || (cols.kep === undefined ? '' : kepUrl_(row[cols.kep]))
    };
    if (seen[cs]) { warn.dupla_cikkszam.push(cs); continue; } // first wins
    seen[cs] = true;
    if (!it.dbKarton) warn.ures_dbKarton.push(cs);
    if (it.ar === null) warn.ures_ar.push(cs);
    if (!it.ean) warn.ures_ean.push(cs);
    else if (eanSeen[it.ean]) warn.dupla_ean.push(it.ean);
    else eanSeen[it.ean] = true;
    items.push(it);
  }
  return { items: items, figyelmeztetes: warn };
}

// existing: [{cikkszam, ar, ..., kezi_*...}] (Termékek rows as objects)
// -> {rows, stat:{uj, arvaltozas, eltunt, frissitett}}
// kezi_* fields and rows not in the new list are never touched/removed.
function osszefesul(existing, items, datum, mostIso) {
  var byKey = {}, out = [];
  (existing || []).forEach(function (e) {
    var c = Object.assign({}, e);
    c.cikkszam = szoveg_(c.cikkszam);
    byKey[c.cikkszam] = c;
    out.push(c);
  });
  var stat = { uj: 0, arvaltozas: 0, eltunt: 0, frissitett: 0 };
  var incoming = {};
  items.forEach(function (it) {
    incoming[it.cikkszam] = true;
    var cur = byKey[it.cikkszam];
    if (!cur) {
      cur = { cikkszam: it.cikkszam, elozo_ar: '', forras: 'arlista' };
      byKey[it.cikkszam] = cur;
      out.push(cur);
      stat.uj++;
    } else {
      stat.frissitett++;
      var regi = szam_(cur.ar);
      if (regi !== null && it.ar !== null && regi !== it.ar) {
        cur.elozo_ar = regi;
        stat.arvaltozas++;
      }
    }
    cur.nev = it.nev;
    cur.ean = it.ean;
    cur.dbKarton = it.dbKarton === null ? '' : it.dbKarton;
    cur.kartonRaklap = it.kartonRaklap === null ? '' : it.kartonRaklap;
    cur.ar = it.ar === null ? '' : it.ar;
    cur.keszlet = it.keszlet;
    cur.kep = it.kep || cur.kep || ''; // ha az új listában nincs kép, a régi marad
    cur.aktualis = 'IGEN';
    cur.utolso_arlista = datum;
    if (!cur.forras) cur.forras = 'arlista';
    cur.modositva = mostIso;
  });
  out.forEach(function (c) {
    if (!incoming[c.cikkszam] && c.aktualis !== 'NEM') {
      c.aktualis = 'NEM';
      c.modositva = mostIso;
      stat.eltunt++;
    }
  });
  return { rows: out, stat: stat };
}

// Every code in the price list must be in rows with utolso_arlista == datum and aktualis == IGEN.
function ellenoriz(items, rows, datum) {
  var byKey = {};
  rows.forEach(function (r) { byKey[szoveg_(r.cikkszam)] = r; });
  var hianyzo = [];
  items.forEach(function (it) {
    var r = byKey[it.cikkszam];
    if (!r || r.utolso_arlista !== datum || r.aktualis !== 'IGEN') hianyzo.push(it.cikkszam);
  });
  return { rendben: hianyzo.length === 0, hianyzo: hianyzo };
}

// Hungarian summary line shown by the app.
function osszegzes(fajlnev, sorok, stat, ell) {
  return 'Beolvasott árlista: ' + fajlnev + ' (' + sorok + ' sor). ' +
    stat.uj + ' új termék, ' + stat.arvaltozas + ' árváltozás, ' +
    stat.eltunt + ' már nem szerepel az árlistában. Ellenőrzés: ' +
    (ell.rendben ? 'rendben ✓' : 'HIBA, hiányzó cikkszámok: ' + ell.hianyzo.slice(0, 20).join(', '));
}

// --- Raktár-összefésülés (M1, csak olvasás) ---
// EAN normalizálás: csak számjegyek; 9–12 jegyű (UPC, elveszett vezető nulla) esetén 13 jegyre nullázva;
// 1–8 jegyű belső kód / EAN-8 változatlan; 13 jegynél hosszabb változatlan.
function eanNorm(v) {
  var t = (v == null ? '' : (typeof v === 'number' ? String(Math.round(v)) : String(v))).replace(/\D/g, '');
  if (!t) return '';
  if (t.length >= 9 && t.length < 13) t = ('0000000000000' + t).slice(-13);
  return t;
}

// Fejléc-név alapján keresi az oszlopot (nem pozíció alapján); hiányzó oszlopnál hibát dob.
function oszlopIndex(fejlec, nev) {
  var cel = normKulcs_(nev);
  for (var i = 0; i < fejlec.length; i++) if (normKulcs_(fejlec[i]) === cel) return i;
  throw new Error('Hiányzó oszlop a Raktárban: ' + nev);
}

// katalogus: [{ean, nev}], raktarEanok: nyers EAN-értékek (a Raktár Termékek lapjáról).
function raktarEgyezes(katalogus, raktarEanok) {
  var raktar = {}, raktarUres = 0, raktarTobb = 0;
  raktarEanok.forEach(function (v) {
    var k = eanNorm(v);
    if (!k) { raktarUres++; return; }
    if (raktar[k]) raktarTobb++;
    raktar[k] = (raktar[k] || 0) + 1;
  });
  var kat = {}, katUres = 0, egyezo = 0, csakKat = [], nemEgyertelmu = 0;
  katalogus.forEach(function (t) {
    var k = eanNorm(t.ean);
    if (!k) { katUres++; return; }
    if (kat[k]) return;
    kat[k] = true;
    if (raktar[k]) { egyezo++; if (raktar[k] > 1) nemEgyertelmu++; }
    else csakKat.push(t.nev || k);
  });
  var csakRaktar = Object.keys(raktar).filter(function (k) { return !kat[k]; }).length;
  return {
    katalogusDb: Object.keys(kat).length, raktarDb: Object.keys(raktar).length,
    egyezo: egyezo, nemEgyertelmu: nemEgyertelmu,
    csakKatalogus: csakKat.length, csakRaktar: csakRaktar,
    katalogusUresEan: katUres, raktarUresEan: raktarUres, raktarDuplaEan: raktarTobb,
    mintaCsakKatalogus: csakKat.slice(0, 10)
  };
}

// Raktár-készlet a kért EAN-okra (csak olvasás). fejlec+sorok a Raktár Termékek lapjáról;
// kert: nyers EAN-ok. Eredmény: { normEan: { keszlet, minimum, nev } } (csak a megtalált EAN-ok).
function keszletTerkep(fejlec, sorok, kert) {
  var iE = oszlopIndex(fejlec, 'EAN'), iK = oszlopIndex(fejlec, 'Készlet'),
    iM = oszlopIndex(fejlec, 'Minimum'), iN = oszlopIndex(fejlec, 'Megnevezés');
  var kell = {};
  kert.forEach(function (e) { var k = eanNorm(e); if (k) kell[k] = true; });
  var out = {};
  sorok.forEach(function (r) {
    var k = eanNorm(r[iE]);
    if (!k || !kell[k] || out[k]) return;
    out[k] = { keszlet: szam_(r[iK]), minimum: szam_(r[iM]), nev: szoveg_(r[iN]) };
  });
  return out;
}

// --- Raktár-írás (M3): a terv tiszta függvényben készül, az írást a Code.gs végzi ---
// ertekek: { 'Fejléc neve': érték }; a fejléc sorrendjében sort ad, ami nincs megadva, üres.
function sorEpit_(fejlec, ertekek) {
  var m = {};
  Object.keys(ertekek).forEach(function (k) { m[normKulcs_(k)] = ertekek[k]; });
  return fejlec.map(function (h) {
    var k = normKulcs_(h);
    return Object.prototype.hasOwnProperty.call(m, k) ? m[k] : '';
  });
}

// tetel: { txId, ean, nev, db, ar, eszkoz }. Visszatérés: { mar: true } ha a txId már szerepel a Mozgások
// lapon (dupla küldés), különben a teendők terve. Hibás bemenetre kivételt dob (nem ír semmit).
function raktarBevetTerv(tF, tS, mF, mS, tetel, ido, ujId) {
  var db = Number(tetel.db);
  if (!(db >= 1 && db <= 100000) || Math.floor(db) !== db) throw new Error('Érvénytelen darabszám');
  var ean = eanNorm(tetel.ean);
  if (!ean) throw new Error('Hiányzik az EAN');
  var txId = szoveg_(tetel.txId);
  if (!txId) throw new Error('Hiányzik a tranzakció-azonosító');
  var eszkoz = szoveg_(tetel.eszkoz) || 'Ismeretlen';
  var idoPerc = String(ido).substring(0, 16); // a Termékek lap Módosítva oszlopa percig megy (mint a Raktár appban)
  var iMid = oszlopIndex(mF, 'Mozgás ID');
  for (var m = 0; m < mS.length; m++) if (szoveg_(mS[m][iMid]) === txId) return { mar: true };
  var iE = oszlopIndex(tF, 'EAN'), iK = oszlopIndex(tF, 'Készlet'),
    iId = oszlopIndex(tF, 'ID'), iN = oszlopIndex(tF, 'Megnevezés');
  var sor = -1;
  for (var i = 0; i < tS.length; i++) if (eanNorm(tS[i][iE]) === ean) { sor = i; break; }
  var mozgas = function (termekId, nev, utana) {
    return sorEpit_(mF, {
      'Időpont': ido, 'Mozgás ID': txId, 'Termék ID': termekId, 'EAN': ean, 'Megnevezés': nev,
      'Változás': db, 'Típus': 'bevét', 'Készlet utána': utana, 'Eszköz': eszkoz
    });
  };
  if (sor >= 0) {
    var regi = szam_(tS[sor][iK]); if (regi == null) regi = 0;
    var uj = regi + db;
    var nevR = szoveg_(tS[sor][iN]);
    // Meglévő termék ára csak akkor kerül be, ha a Raktárban a beszerzési ár még üres; kitöltöttet nem írunk felül.
    var frissit = { 'Készlet': uj, 'Módosítva': idoPerc, 'Módosította': eszkoz };
    var arUj = szam_(tetel.ar);
    if (arUj != null && szam_(tS[sor][oszlopIndex(tF, 'Beszerzési ár')]) == null) frissit['Beszerzési ár'] = arUj;
    return { mar: false, akcio: 'noveles', sor: sor + 2, regiKeszlet: regi, ujKeszlet: uj,
      frissit: frissit,
      mozgas: mozgas(szoveg_(tS[sor][iId]), nevR, uj) };
  }
  var nev = szoveg_(tetel.nev);
  if (!nev) throw new Error('Új termékhez kell a megnevezés');
  var ar = szam_(tetel.ar);
  return { mar: false, akcio: 'uj', ujKeszlet: db,
    termek: sorEpit_(tF, {
      'ID': ujId, 'EAN': ean, 'Megnevezés': nev, 'Készlet': db, 'Minimum': 0,
      'Beszerzési ár': ar == null ? '' : ar, 'Módosítva': idoPerc, 'Módosította': eszkoz
    }),
    mozgas: mozgas(ujId, nev, db) };
}

if (typeof module !== 'undefined' && module.exports) {
  module.exports = {
    igaz: igaz, datumFajlnevbol: datumFajlnevbol, legfrissebbArlista: legfrissebbArlista,
    arlistaBeolvas: arlistaBeolvas, kepOszlop: kepOszlop, osszefesul: osszefesul,
    ellenoriz: ellenoriz, osszegzes: osszegzes,
    eanNorm: eanNorm, oszlopIndex: oszlopIndex, raktarEgyezes: raktarEgyezes, keszletTerkep: keszletTerkep, sorEpit_: sorEpit_, raktarBevetTerv: raktarBevetTerv
  };
}
