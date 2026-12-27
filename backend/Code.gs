// Vásárlóapp backend – Google Apps Script web app (doPost, JSON).
// Bound to the spreadsheet. Secrets live in Script Properties: API_KEY, PRICELIST_FOLDER_ID.
// Pure logic is in Logika.gs (unit-tested with Node).

var TERMEK_FEJLEC = ['cikkszam', 'nev', 'ean', 'dbKarton', 'kartonRaklap', 'ar', 'keszlet',
  'kezi_nev', 'kezi_ean', 'kezi_dbKarton', 'kezi_ar',
  'elozo_ar', 'aktualis', 'utolso_arlista', 'forras', 'modositva', 'kep'];
var LISTA_FEJLEC = ['id', 'cikkszam', 'nev', 'ean', 'dbKarton', 'ar', 'rendeltDb',
  'pipalva', 'pipalta', 'pipaltaIdo', 'sorrend', 'modositva', 'torolve', 'rev'];
var ARCHIV = 'Lista_archiv';

function doPost(e) {
  var req;
  try { req = JSON.parse(e.postData.contents); } catch (err) { return kimenet_({}); }
  var kulcs = PropertiesService.getScriptProperties().getProperty('API_KEY');
  if (!kulcs || !req || req.key !== kulcs) return kimenet_({}); // wrong key: return nothing
  var lock = LockService.getScriptLock();
  lock.waitLock(20000);
  try {
    var ops = {
      ping: opPing, setup: opSetup, catalog: opCatalog,
      listChanges: opListChanges, listUpsert: opListUpsert, listCheck: opListCheck,
      listDelete: opListDelete, listClear: opListClear, listArchive: opListArchive,
      productUpsert: opProductUpsert, syncPriceList: opSyncPriceList,
      stockMatch: opStockMatch, stock: opStock, stockReceive: opStockReceive
    };
    if (!ops[req.op]) return kimenet_({ ok: false, hiba: 'Ismeretlen művelet' });
    return kimenet_(Object.assign({ ok: true }, ops[req.op](req)));
  } catch (err) {
    return kimenet_({ ok: false, hiba: String(err && err.message || err) });
  } finally {
    lock.releaseLock();
  }
}

function kimenet_(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj)).setMimeType(ContentService.MimeType.JSON);
}

// ---------- sheet helpers ----------
function ss_() { return SpreadsheetApp.getActiveSpreadsheet(); }

function lap_(nev, fejlec) {
  var s = ss_().getSheetByName(nev);
  if (!s) {
    s = ss_().insertSheet(nev);
    s.getRange(1, 1, 1, fejlec.length).setValues([fejlec]);
    s.setFrozenRows(1);
  }
  return s;
}

function beolvas_(sheet) {
  var v = sheet.getDataRange().getValues();
  if (v.length < 2) return [];
  var h = v[0];
  return v.slice(1).map(function (r) {
    var o = {};
    h.forEach(function (k, i) { o[k] = r[i]; });
    return o;
  });
}

function kiir_(sheet, fejlec, rows) {
  sheet.clearContents();
  var data = [fejlec].concat(rows.map(function (o) {
    return fejlec.map(function (k) { return o[k] === undefined ? '' : o[k]; });
  }));
  sheet.getRange(1, 1, data.length, fejlec.length).setNumberFormat('@'); // text: keep leading zeros
  sheet.getRange(1, 1, data.length, fejlec.length).setValues(data);
  sheet.setFrozenRows(1);
}

function meta_() { return lap_('Meta', ['kulcs', 'ertek']); }

function metaOlvas_() {
  var o = {};
  var v = meta_().getDataRange().getValues();
  for (var i = 1; i < v.length; i++) o[v[i][0]] = v[i][1];
  return o;
}

function metaIr_(kv) {
  var s = meta_(), v = s.getDataRange().getValues(), sor = {};
  for (var i = 1; i < v.length; i++) sor[v[i][0]] = i + 1;
  Object.keys(kv).forEach(function (k) {
    if (sor[k]) s.getRange(sor[k], 2).setValue(kv[k]);
    else { s.appendRow([k, kv[k]]); sor[k] = s.getLastRow(); }
  });
}

function kovRev_() {
  var rev = Number(metaOlvas_().rev || 0) + 1;
  metaIr_({ rev: rev });
  return rev;
}

function most_() { return new Date().toISOString(); }

function legfrissebbDriveFajl_() {
  var folderId = PropertiesService.getScriptProperties().getProperty('PRICELIST_FOLDER_ID');
  if (!folderId) return null;
  var it = DriveApp.getFolderById(folderId).getFiles(), files = [];
  while (it.hasNext()) {
    var f = it.next();
    if (/\.xlsx$/i.test(f.getName())) files.push({ id: f.getId(), name: f.getName() });
  }
  return legfrissebbArlista(files);
}

// ---------- ops ----------
function opPing() {
  var m = metaOlvas_(), d = legfrissebbDriveFajl_();
  return {
    rev: Number(m.rev || 0),
    arlistaFajl: m.arlistaFajl || '', arlistaDatum: m.arlistaDatum || '',
    beolvasasIdeje: m.beolvasasIdeje || '',
    driveLegfrissebb: d ? { nev: d.name, datum: d.datum } : null
  };
}

function opSetup() {
  lap_('Termékek', TERMEK_FEJLEC);
  lap_('Lista', LISTA_FEJLEC);
  lap_(ARCHIV, ['archivalva'].concat(LISTA_FEJLEC));
  var m = meta_();
  if (!metaOlvas_().rev) metaIr_({ rev: 0 });
  m.hideSheet();
  return { uzenet: 'Lapok létrehozva' };
}

function opCatalog(req) {
  var rows = beolvas_(lap_('Termékek', TERMEK_FEJLEC));
  if (req.since) rows = rows.filter(function (r) { return String(r.modositva) > String(req.since); });
  var p = opPing();
  return { termekek: rows, mostIdo: most_(), arlistaFajl: p.arlistaFajl, arlistaDatum: p.arlistaDatum,
    driveLegfrissebb: p.driveLegfrissebb };
}

function opListChanges(req) {
  var since = Number(req.rev || 0);
  var rows = beolvas_(lap_('Lista', LISTA_FEJLEC)).filter(function (r) { return Number(r.rev) > since; });
  return { rev: Number(metaOlvas_().rev || 0), tetelek: rows };
}

function listaSorok_() {
  var s = lap_('Lista', LISTA_FEJLEC);
  return { sheet: s, rows: beolvas_(s) };
}

function opListUpsert(req) {
  var l = listaSorok_(), idx = {};
  l.rows.forEach(function (r, i) { idx[r.id] = i; });
  var rev = kovRev_(), t = most_();
  (req.tetelek || []).forEach(function (it) {
    var i = idx[it.id], cur = i === undefined ? { id: it.id, pipalva: false, torolve: false } : l.rows[i];
    ['cikkszam', 'nev', 'ean', 'dbKarton', 'ar', 'rendeltDb', 'sorrend'].forEach(function (k) {
      if (it[k] !== undefined) cur[k] = it[k];
    });
    cur.modositva = t; cur.rev = rev;
    if (i === undefined) { idx[it.id] = l.rows.length; l.rows.push(cur); } else l.rows[i] = cur;
  });
  kiir_(l.sheet, LISTA_FEJLEC, l.rows);
  return { rev: rev };
}

function opListCheck(req) {
  var l = listaSorok_(), rev = kovRev_(), t = most_(), talalt = false;
  l.rows.forEach(function (r) {
    if (r.id !== req.id) return;
    talalt = true;
    r.pipalva = !!req.pipalva;
    r.pipalta = req.pipalva ? (req.pipalta || '') : '';
    r.pipaltaIdo = req.pipalva ? t : '';
    r.modositva = t; r.rev = rev;
  });
  if (!talalt) throw new Error('Nincs ilyen listatétel');
  kiir_(l.sheet, LISTA_FEJLEC, l.rows);
  return { rev: rev };
}

function opListDelete(req) {
  var l = listaSorok_(), rev = kovRev_(), t = most_();
  l.rows.forEach(function (r) {
    if (req.ids.indexOf(r.id) >= 0) { r.torolve = true; r.modositva = t; r.rev = rev; }
  });
  kiir_(l.sheet, LISTA_FEJLEC, l.rows);
  return { rev: rev };
}

function opListClear() {
  var l = listaSorok_(), t = most_();
  var arch = lap_(ARCHIV, ['archivalva'].concat(LISTA_FEJLEC));
  var aktiv = l.rows.filter(function (r) { return !igaz(r.torolve); });
  if (aktiv.length) {
    var data = aktiv.map(function (r) { return [t].concat(LISTA_FEJLEC.map(function (k) { return r[k]; })); });
    var cel = arch.getRange(arch.getLastRow() + 1, 1, data.length, data[0].length);
    cel.setNumberFormat('@'); // szövegként: a vezető nullák (cikkszám, EAN) megmaradnak
    cel.setValues(data);
  }
  // Soft-delete everything so the other phone learns about the clear through listChanges.
  var rev = kovRev_();
  l.rows.forEach(function (r) { r.torolve = true; r.modositva = t; r.rev = rev; });
  kiir_(l.sheet, LISTA_FEJLEC, l.rows);
  return { rev: rev, archivalt: aktiv.length };
}

// Az archivált listák (legfeljebb a legutóbbi `limit` sor); az app dátum szerint csoportosítja.
function opListArchive(req) {
  var rows = beolvas_(lap_(ARCHIV, ['archivalva'].concat(LISTA_FEJLEC)));
  var limit = Number(req.limit || 1000);
  if (rows.length > limit) rows = rows.slice(rows.length - limit);
  return { tetelek: rows };
}

function opProductUpsert(req) {
  var s = lap_('Termékek', TERMEK_FEJLEC), rows = beolvas_(s), t = most_();
  var p = req.termek || {};
  var cs = szoveg_(p.cikkszam);
  if (!cs) throw new Error('Hiányzó cikkszám');
  var cur = null;
  rows.forEach(function (r) { if (szoveg_(r.cikkszam) === cs) cur = r; });
  if (!cur) {
    cur = { cikkszam: cs, forras: 'kezi', aktualis: 'IGEN', elozo_ar: '' };
    rows.push(cur);
  }
  // Manual edits go to kezi_* only; price-list columns are never touched here.
  ['nev', 'ean', 'dbKarton', 'ar'].forEach(function (k) {
    if (p[k] !== undefined) cur['kezi_' + k] = p[k];
  });
  if (cur.forras === 'kezi') { // app-created product has no price list data: mirror into the base columns
    ['nev', 'ean', 'dbKarton', 'ar'].forEach(function (k) { if (p[k] !== undefined) cur[k] = p[k]; });
  }
  cur.modositva = t;
  kiir_(s, TERMEK_FEJLEC, rows);
  return {};
}

function opSyncPriceList() {
  var f = legfrissebbDriveFajl_();
  if (!f) throw new Error('Nincs árlista (xlsx) az Árlista mappában, vagy hiányzik a PRICELIST_FOLDER_ID');
  var blob = DriveApp.getFileById(f.id).getBlob();
  var tmp = Drive.Files.insert({ title: 'tmp-arlista-' + f.datum, mimeType: MimeType.GOOGLE_SHEETS }, blob, { convert: true });
  var rows, linkek = [];
  try {
    var sh = SpreadsheetApp.openById(tmp.id).getSheets()[0];
    rows = sh.getDataRange().getValues();
    linkek = kepLinkek_(sh, rows);
  } finally {
    try { Drive.Files.remove(tmp.id); } catch (e) { /* best effort */ }
  }
  var beolv = arlistaBeolvas(rows, linkek);
  var s = lap_('Termékek', TERMEK_FEJLEC);
  var m = osszefesul(beolvas_(s), beolv.items, f.datum, most_());
  kiir_(s, TERMEK_FEJLEC, m.rows);
  var ell = ellenoriz(beolv.items, beolvas_(s), f.datum); // re-read from the sheet
  var uzenet = osszegzes(f.name, beolv.items.length, m.stat, ell);
  metaIr_({ arlistaFajl: f.name, arlistaDatum: f.datum, beolvasasIdeje: most_(),
    sorokSzama: beolv.items.length, ellenorzes: ell.rendben ? 'rendben' : 'hiba: ' + ell.hianyzo.join(',') });
  return { rendben: ell.rendben, uzenet: uzenet, statisztika: m.stat, hianyzo: ell.hianyzo,
    figyelmeztetes: beolv.figyelmeztetes };
}

// A „Termékkép elölről” oszlop hivatkozásai (a cella szövege nem a cím): RichTextValue, ennek híján HYPERLINK képlet.
// Hiba esetén üres lista: a képek hiánya nem akaszthatja meg az árlista-szinkront.
function kepLinkek_(sh, rows) {
  var out = [];
  try {
    var ko = kepOszlop(rows);
    if (!ko) return out;
    var rng = sh.getRange(1, ko.col + 1, rows.length, 1);
    var rt = rng.getRichTextValues(), fm = rng.getFormulas();
    for (var i = 0; i < rows.length; i++) {
      var url = '', v = rt[i][0];
      if (v) {
        url = v.getLinkUrl() || '';
        if (!url) v.getRuns().forEach(function (r) { if (!url && r.getLinkUrl()) url = r.getLinkUrl(); });
      }
      if (!url && fm[i][0]) {
        var m = /HYPERLINK\(\s*"([^"]+)"/i.exec(fm[i][0]);
        if (m) url = m[1];
      }
      out[i] = url;
    }
  } catch (e) { return []; }
  return out;
}

// Optional daily trigger target (Triggers → Add trigger → syncNapi, time-driven, once a day).
function syncNapi() { opSyncPriceList(); }

// --- Raktár-összefésülés, M1: csak olvasás. A Raktár táblázat azonosítója a Script Properties
// RAKTAR_ID kulcsán van (nem kerül kódba). Semmit nem ír a Raktárba.
function opStockMatch() {
  var id = PropertiesService.getScriptProperties().getProperty('RAKTAR_ID');
  if (!id) throw new Error('RAKTAR_ID nincs beállítva a Script Properties-ben');
  var lap = SpreadsheetApp.openById(id).getSheetByName('Termékek');
  if (!lap) throw new Error('A Raktárban nincs „Termékek” lap');
  var v = lap.getDataRange().getValues();
  var ix = oszlopIndex(v[0], 'EAN');
  var eanok = v.slice(1).map(function (r) { return r[ix]; });
  var kat = beolvas_(lap_('Termékek', TERMEK_FEJLEC)).map(function (r) {
    return { ean: szoveg_(r.kezi_ean) || r.ean, nev: r.nev };
  });
  var eredmeny = raktarEgyezes(kat, eanok);
  eredmeny.raktarEanSzamKent = v.slice(1).filter(function (r) { return typeof r[ix] === 'number'; }).length;
  return { jelentes: eredmeny };
}

// Kézi próba a szerkesztőből (Futtatás): a jelentést a Végrehajtási naplóba írja. Csak olvas.
function stockMatchProba() { Logger.log(JSON.stringify(opStockMatch(), null, 2)); }

// M2: készlet a kért EAN-okra. Csak olvas; a Raktárba nem ír.
function opStock(req) {
  var id = PropertiesService.getScriptProperties().getProperty('RAKTAR_ID');
  if (!id) throw new Error('RAKTAR_ID nincs beállítva a Script Properties-ben');
  var lap = SpreadsheetApp.openById(id).getSheetByName('Termékek');
  if (!lap) throw new Error('A Raktárban nincs „Termékek” lap');
  var v = lap.getDataRange().getValues();
  return { keszlet: keszletTerkep(v[0], v.slice(1), req.eans || []), mostIdo: most_() };
}

// M3: a megvásárolt darabszám bevételezése a Raktárba. Csak ha a Script Properties-ben RAKTAR_IRAS=1.
// A céltáblázat a RAKTAR_ID (teszthez ideiglenesen a tesztmásolat azonosítója). A zárolást a doPost adja.
function opStockReceive(req) {
  var p = PropertiesService.getScriptProperties();
  if (p.getProperty('RAKTAR_IRAS') !== '1') throw new Error('A Raktárba írás ki van kapcsolva (RAKTAR_IRAS=1 kell)');
  var id = p.getProperty('RAKTAR_ID');
  if (!id) throw new Error('RAKTAR_ID nincs beállítva a Script Properties-ben');
  var ss = SpreadsheetApp.openById(id);
  var tl = ss.getSheetByName('Termékek'), ml = ss.getSheetByName('Mozgások');
  if (!tl || !ml) throw new Error('A Raktárban hiányzik a Termékek vagy a Mozgások lap');
  var tv = tl.getDataRange().getValues(), mv = ml.getDataRange().getValues();
  var ido = Utilities.formatDate(new Date(), 'Europe/Budapest', 'yyyy.MM.dd HH:mm:ss');
  var terv = raktarBevetTerv(tv[0], tv.slice(1), mv[0], mv.slice(1), req.tetel || {}, ido, Utilities.getUuid());
  if (terv.mar) return { eredmeny: 'mar_megvolt', cel: ss.getName() };
  if (terv.akcio === 'noveles') {
    Object.keys(terv.frissit).forEach(function (nev) {
      var c = tl.getRange(terv.sor, oszlopIndex(tv[0], nev) + 1);
      if (typeof terv.frissit[nev] === 'string') c.setNumberFormat('@');
      c.setValue(terv.frissit[nev]);
    });
  } else {
    ujSorIr_(tl, tv[0], terv.termek, ['ID', 'EAN', 'Módosítva']);
  }
  ujSorIr_(ml, mv[0], terv.mozgas, ['Időpont', 'Mozgás ID', 'Termék ID', 'EAN']);
  SpreadsheetApp.flush();
  return { eredmeny: terv.akcio, keszlet: terv.ujKeszlet, cel: ss.getName() };
}

// Új sor a lap végére; a megadott oszlopok szövegként (nem alakul dátummá / számmá, vezető nulla marad).
function ujSorIr_(lap, fejlec, sor, szovegOszlopok) {
  var r = lap.getLastRow() + 1;
  szovegOszlopok.forEach(function (n) { lap.getRange(r, oszlopIndex(fejlec, n) + 1).setNumberFormat('@'); });
  lap.getRange(r, 1, 1, sor.length).setValues([sor]);
}
