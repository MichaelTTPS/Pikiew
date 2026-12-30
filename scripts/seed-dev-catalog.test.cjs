"use strict";
const assert = require("node:assert/strict");
const test = require("node:test");
const { PROJECT, TOWN, PHOTOS, LEGACY_PHOTOS, buildFixtures, summary, parseArguments, createClient, run } =
  require("./seed-dev-catalog.cjs");
const date = new Date("2026-12-30T12:00:00Z");
const clock = () => new Date(date);
const fixtures = buildFixtures(date);
const town = { name: TOWN, fields: {
  activo: { booleanValue: true }, slug: { stringValue: "orduna" }, nombre: { stringValue: "Orduña" }
} };
function fakeDb(initial = [town]) {
  const docs = new Map(initial.map(d => [d.name, structuredClone(d)]));
  const calls = [];
  const fetch = async (url, opts) => {
    const prefix = "https://firestore.googleapis.com/v1/";
    assert.ok(url.startsWith(prefix + "projects/" + PROJECT + "/databases/(default)/documents"));
    assert.equal(opts.headers.Authorization, "Bearer fake-token");
    assert.equal(opts.redirect, "error");
    calls.push({url, method: opts.method});
    const route = url.slice(prefix.length);
    if (opts.method === "GET") {
      const doc = docs.get(route);
      if (!doc) return Response.json({error: {status: "NOT_FOUND"}}, {status: 404});
      return Response.json(doc);
    }
    assert.equal(route, "projects/" + PROJECT + "/databases/(default)/documents:commit");
    assert.equal(opts.method, "POST");
    const {writes} = JSON.parse(opts.body);
    for (const w of writes) {
      assert.ok(w.update.name.startsWith(TOWN + "/"));
      assert.ok(w.update.name.split("/").at(-1).startsWith("demo-"));
      if (w.updateMask) {
        assert.deepEqual(w.updateMask, {fieldPaths:["imagenUrl"]});
        assert.deepEqual(Object.keys(w.update.fields), ["imagenUrl"]);
        assert.ok(Object.values(PHOTOS).includes(w.update.fields.imagenUrl.stringValue));
        const doc = docs.get(w.update.name);
        if (!doc || doc.updateTime !== w.currentDocument.updateTime) {
          return Response.json({error:{status:"FAILED_PRECONDITION"}},{status:400});
        }
      } else {
        assert.deepEqual(w.currentDocument, {exists:false});
        if (docs.has(w.update.name)) return Response.json({error:{status:"ALREADY_EXISTS"}},{status:409});
      }
    }
    writes.forEach(w => {
      if (w.updateMask) {
        const doc = docs.get(w.update.name);
        docs.set(w.update.name, {...doc, fields:{...doc.fields, ...w.update.fields}, updateTime:"2026-12-30T12:05:00Z"});
      } else docs.set(w.update.name, {...w.update, updateTime:"2026-12-30T12:01:00Z"});
    });
    return Response.json({writeResults: writes.map(() => ({}))});
  };
  return { docs, calls, client: createClient("fake-token", fetch) };
}

test("plan is reproducible and has only uniquely named DEMO documents", async () => {
  assert.deepEqual(fixtures, buildFixtures(date));
  assert.equal(fixtures.length, new Set(fixtures.map(d => d.name)).size);
  assert.ok(fixtures.every(d => d.name.startsWith(TOWN + "/") &&
    d.name.split("/").at(-1).startsWith("demo-") && d.fields.datosPrueba.booleanValue));
  assert.deepEqual(summary(fixtures, date), {
    count: {comercios: 4, ofertas: 7, eventos: 4},
    visible: {comercios: 3, ofertas: 3, eventos: 2}
  });
  const result = await run("plan", null, clock);
  assert.equal(result.visible.ofertas, 3);
  assert.ok(fixtures.find(d => d.name.endsWith("/demo-desayuno")).fields.precioCentimos.integerValue === "350");
  assert.ok(fixtures.find(d => d.name.endsWith("/demo-desayuno")).fields.inicio.timestampValue);
});
test("rejects all projects other than the exact dev project", () => {
  assert.equal(parseArguments(["--apply", "--project", PROJECT]), "apply");
  assert.equal(parseArguments(["--verify", "--project", PROJECT]), "verify");
  assert.throws(() => parseArguments(["--apply", "--project", "pikiew"]));
  assert.throws(() => parseArguments(["--apply"]));
  assert.throws(() => parseArguments(["--delete", "--project", PROJECT]));
  assert.throws(() => createClient(""));
});
test("initial apply makes one atomic create-only commit and verifies every record", async () => {
  const db = fakeDb();
  const result = await run("apply", db.client, clock);
  assert.equal(result.result, "CARGA DEMO COMPLETADA Y VERIFICADA");
  assert.deepEqual(result.visible, {comercios: 3, ofertas: 3, eventos: 2});
  assert.equal(db.docs.size, 16);
  assert.equal(db.calls.filter(c => c.method === "POST").length, 1);
  assert.deepEqual(db.docs.get(TOWN), town);
});
test("second apply and verify read the original lot without overwriting or renewing dates", async () => {
  const db = fakeDb();
  await run("apply", db.client, clock);
  const old = structuredClone(db.docs);
  const report = await run("apply", db.client, () => new Date("2026-12-31T12:00:00Z"));
  assert.match(report.result, /LOTE EXISTENTE VERIFICADO/);
  await run("verify", db.client, clock);
  assert.equal(db.calls.filter(c => c.method === "POST").length, 1);
  assert.deepEqual(db.docs, old);
});
test("rejects disabled/missing town and foreign or partial collisions without writing", async () => {
  for (const initial of [[], [ {...town, fields:{...town.fields, activo:{booleanValue:false}}} ],
    [town, {name:fixtures[0].name, fields:{ nombre:{stringValue:"foreign"} }}],
    [town, fixtures[0]]]) {
    const db = fakeDb(initial);
    await assert.rejects(run("apply", db.client, clock));
    assert.equal(db.calls.filter(c => c.method === "POST").length, 0);
  }
});
test("verify refuses a modified existing lot and cannot create documents", async () => {
  const db = fakeDb([town, ...fixtures]);
  db.docs.get(fixtures[0].name).fields.nombre = {stringValue:"edited"};
  await assert.rejects(run("verify", db.client, clock), /modificado/);
  await assert.rejects(run("apply", db.client, clock), /modificado/);
  assert.equal(db.calls.filter(c => c.method === "POST").length, 0);
  const empty = fakeDb();
  await assert.rejects(run("verify", empty.client, clock), /aún no existe/);
  assert.equal(empty.calls.filter(c => c.method === "POST").length, 0);
});
test("failed server commit propagates error instead of reporting success", async () => {
  const db = fakeDb();
  const broken = {get: db.client.get, commit: async () => { throw Error("concurrent creation"); }};
  await assert.rejects(run("apply", broken, clock), /concurrent creation/);
  assert.equal(db.docs.size, 1);
});

test("legacy lot repairs exactly eight image fields, keeping dates and other data intact", async () => {
  const legacy = buildFixtures(date, LEGACY_PHOTOS).map(d => ({...d, updateTime:"2026-12-30T12:00:00Z"}));
  const db = fakeDb([town, ...legacy]);
  const original = structuredClone(db.docs);
  assert.match((await run("verify", db.client, clock)).result, /imágenes antiguas/);
  const updated = await run("repair-images", db.client, clock);
  assert.match(updated.result, /IMÁGENES DEMO ACTUALIZADAS Y VERIFICADAS \(8 documentos\)/);
  assert.equal(db.docs.size, original.size);
  assert.equal(db.calls.filter(c=>c.method==="POST").length, 1);
  assert.deepEqual(db.docs.get(TOWN), town);
  for (const doc of fixtures) {
    const actual = db.docs.get(doc.name);
    assert.deepEqual(actual.fields, doc.fields);
    const before = original.get(doc.name);
    const withoutImage = fields => Object.fromEntries(Object.entries(fields).filter(([k])=>k!=="imagenUrl"));
    assert.deepEqual(withoutImage(actual.fields), withoutImage(before.fields));
  }
  assert.match((await run("repair-images", db.client, clock)).result, /LOTE EXISTENTE VERIFICADO/);
  assert.equal(db.calls.filter(c=>c.method==="POST").length, 1);
});
test("repair refuses modified or missing lots and does not create records", async () => {
  const legacy = buildFixtures(date, LEGACY_PHOTOS).map(d=>({...d,updateTime:"2026-12-30T12:00:00Z"}));
  const db = fakeDb([town, ...legacy]);
  db.docs.get(legacy[0].name).fields.nombre = {stringValue:"edited"};
  await assert.rejects(run("repair-images", db.client, clock), /modificado/);
  assert.equal(db.calls.filter(c=>c.method==="POST").length, 0);
  const empty = fakeDb();
  await assert.rejects(run("repair-images", empty.client, clock), /aún no existe/);
  assert.equal(empty.calls.filter(c=>c.method==="POST").length, 0);
});
test("repair refuses concurrent document changes", async () => {
  const legacy = buildFixtures(date, LEGACY_PHOTOS).map(d=>({...d,updateTime:"2026-12-30T12:00:00Z"}));
  const db = fakeDb([town, ...legacy]);
  const client = {...db.client, repairImages: changes => {
    db.docs.get(changes[0].name).updateTime = "2026-12-30T12:03:00Z";
    return db.client.repairImages(changes);
  }};
  await assert.rejects(run("repair-images", client, clock), /FAILED_PRECONDITION/);
  assert.equal(db.docs.get(legacy[0].name).fields.imagenUrl.stringValue, LEGACY_PHOTOS.cafe);
});
