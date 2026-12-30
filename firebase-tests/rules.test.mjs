import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { before, after, test } from "node:test";
import {
  initializeTestEnvironment, assertFails, assertSucceeds
} from "@firebase/rules-unit-testing";
import {
  doc, collection, collectionGroup, query, where, limit, orderBy, documentId, startAfter, getDocFromServer,
  getDocsFromServer, setDoc, updateDoc, deleteDoc, serverTimestamp, Timestamp
} from "firebase/firestore";

// Never run these synthetic tests against a real project or a remote host.
const PROJECT = "demo-pikiew-rules";
if (process.env.FIRESTORE_EMULATOR_HOST !== "127.0.0.1:8285") {
  throw new Error("Run only with firebase emulators:exec --project demo-pikiew-rules and port 8285.");
}
const rules = readFileSync(new URL("../firestore.rules", import.meta.url), "utf8");
const profile = (name = "Vecino ficticio", municipality = "orduna") => ({
  nombre: name, municipioPreferido: municipality,
  creadoEn: serverTimestamp(), actualizadoEn: serverTimestamp()
});
const saved = (kind = "comercio", municipality = "orduna", entity = "panaderia-demo") => ({
  tipo: kind, municipioId: municipality, entityId: entity, fecha: serverTimestamp()
});
const get = (db, path) => getDocFromServer(doc(db, path));
const list = (db, path, ...filters) => getDocsFromServer(query(collection(db, path), ...filters));
let env, guest, alice, bob;
before(async () => {
  env = await initializeTestEnvironment({
    projectId: PROJECT,
    firestore: {host: "127.0.0.1", port: 8285, rules}
  });
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async context => {
    const db = context.firestore();
    const t = Timestamp.fromMillis(1767225600000);
    const now = Date.now();
    const beforeNow = Timestamp.fromMillis(now - 86_400_000);
    const afterNow = Timestamp.fromMillis(now + 86_400_000);
    const later = Timestamp.fromMillis(now + 172_800_000);
    const docs = {
      "municipios/orduna": {nombre: "Orduña", activo: true},
      "municipios/otro-piloto": {nombre: "Municipio ficticio", activo: true},
      "municipios/inactivo": {nombre: "Municipio deshabilitado", activo: false},
      "municipios/orduna/comercios/panaderia-demo": {nombre: "Panadería ficticia", estado: "publicado"},
      "municipios/orduna/comercios/borrador-demo": {nombre: "Borrador", estado: "borrador"},
      "municipios/otro-piloto/comercios/tienda-demo": {nombre: "Tienda ficticia", estado: "publicado"},
      "municipios/inactivo/comercios/oculto": {nombre: "Oculto", estado: "publicado"},
      "municipios/orduna/ofertas/oferta-demo": {titulo: "Oferta ficticia", comercioId: "panaderia-demo", estado: "publicado", inicio: beforeNow, fin: afterNow},
      "municipios/orduna/eventos/evento-demo": {titulo: "Evento ficticio", estado: "publicado", inicio: afterNow, fin: later},
      "usuarios/vecino-a": {nombre: "Perfil A", municipioPreferido: "orduna", creadoEn: t, actualizadoEn: t},
      "usuarios/vecino-b": {nombre: "Perfil B", municipioPreferido: "orduna", creadoEn: t, actualizadoEn: t},
      "usuarios/vecino-a/guardados/evento:orduna:evento-demo": {tipo: "evento", municipioId: "orduna", entityId: "evento-demo", fecha: t},
      "usuarios/vecino-a/guardados/evento:orduna:retirado": {tipo: "evento", municipioId: "orduna", entityId: "retirado", fecha: t},
      "solicitudesComerciales/solicitud-demo": {uid: "vecino-a", estado: "pendiente"},
      "comercioMiembros/miembro-demo": {uid: "vecino-a", comercioId: "panaderia-demo", estado: "aprobado"},
      "municipios/orduna/usuarios/vecino-a": {rol: "legacy"},
      "chats/chat-demo": {mensaje: "Solo dato sintético"}
    };
    for (const [path, data] of Object.entries(docs)) await setDoc(doc(db, path), data);
  });
  guest = env.unauthenticatedContext().firestore();
  alice = env.authenticatedContext("vecino-a", {email_verified: true, email:"a@example.test"}).firestore();
  bob = env.authenticatedContext("vecino-b", {email_verified: true, email:"b@example.test"}).firestore();
});
after(async () => { if (env) await env.cleanup(); });

test("visitante: municipios activos, lectura individual y consulta acotada", async () => {
  assert.equal((await assertSucceeds(get(guest, "municipios/orduna"))).exists(), true);
  const snap = await assertSucceeds(list(guest, "municipios", where("activo", "==", true), limit(50)));
  assert.deepEqual(snap.docs.map(d => d.id).sort(), ["orduna", "otro-piloto"]);
  await assertFails(get(guest, "municipios/inactivo"));
  await assertFails(list(guest, "municipios", limit(50)));
  await assertFails(list(guest, "municipios", where("activo", "==", true)));
  await assertFails(list(guest, "municipios", where("activo", "==", true), limit(51)));
});
test("visitante: catálogo publicado de dos municipios, sin borradores ni municipios inactivos", async () => {
  const snap = await assertSucceeds(list(guest, "municipios/orduna/comercios", where("estado", "==", "publicado"), limit(50)));
  assert.deepEqual(snap.docs.map(d => d.id), ["panaderia-demo"]);
  const other = await assertSucceeds(list(guest, "municipios/otro-piloto/comercios", where("estado", "==", "publicado"), limit(10)));
  assert.deepEqual(other.docs.map(d => d.id), ["tienda-demo"]);
  await assertSucceeds(get(guest, "municipios/orduna/ofertas/oferta-demo"));
  await assertSucceeds(get(guest, "municipios/orduna/eventos/evento-demo"));
  await assertFails(get(guest, "municipios/orduna/comercios/borrador-demo"));
  await assertFails(get(alice, "municipios/inactivo/comercios/oculto"));
  await assertFails(list(guest, "municipios/orduna/comercios", limit(50)));
  await assertFails(list(guest, "municipios/orduna/comercios", where("estado", "==", "publicado")));
});
test("visitante: consultas exactas del catálogo Android, paginación y sección vacía", async () => {
  for (const [section, expected] of [["comercios", "panaderia-demo"], ["ofertas", "oferta-demo"], ["eventos", "evento-demo"]]) {
    const filters = [where("estado", "==", "publicado"), orderBy(documentId())];
    const page = await assertSucceeds(list(guest, "municipios/orduna/" + section, ...filters, limit(1)));
    assert.deepEqual(page.docs.map(d => d.id), [expected]);
    const next = await assertSucceeds(list(guest, "municipios/orduna/" + section, ...filters, startAfter(page.docs[0]), limit(50)));
    assert.equal(next.empty, true);
    await assertFails(list(guest, "municipios/inactivo/" + section, ...filters, limit(50)));
  }
  const empty = await assertSucceeds(list(guest, "municipios/otro-piloto/eventos", where("estado", "==", "publicado"), orderBy(documentId()), limit(50)));
  assert.equal(empty.empty, true);
});
test("visitante y vecinos: no pueden escribir municipios, comercios, ofertas o eventos", async () => {
  await assertFails(setDoc(doc(guest, "municipios/nuevo"), {activo: true}));
  await assertFails(updateDoc(doc(alice, "municipios/orduna"), {activo: false}));
  await assertFails(updateDoc(doc(alice, "municipios/orduna/comercios/panaderia-demo"), {estado: "borrador"}));
  await assertFails(setDoc(doc(alice, "municipios/orduna/ofertas/otra"), {estado: "publicado"}));
  await assertFails(deleteDoc(doc(alice, "municipios/orduna/eventos/evento-demo")));
});
test("perfil privado: lectura propia, no lectura ajena ni listado global", async () => {
  assert.equal((await assertSucceeds(get(alice, "usuarios/vecino-a"))).data().nombre, "Perfil A");
  await assertFails(get(bob, "usuarios/vecino-a"));
  await assertFails(get(guest, "usuarios/vecino-a"));
  await assertFails(list(alice, "usuarios", limit(50)));
});
test("registro: solo un perfil propio válido, con marcas de tiempo del servidor", async () => {
  const charlie = env.authenticatedContext("vecino-c").firestore();
  await assertSucceeds(setDoc(doc(charlie, "usuarios/vecino-c"), profile("Perfil C", null)));
  await assertFails(setDoc(doc(charlie, "usuarios/otro-uid"), profile()));
  const dave = env.authenticatedContext("vecino-d").firestore();
  await assertFails(setDoc(doc(dave, "usuarios/vecino-d"), {...profile(), rol: "admin"}));
  await assertFails(setDoc(doc(dave, "usuarios/vecino-d"), {...profile(), verificado: true}));
  await assertFails(setDoc(doc(dave, "usuarios/vecino-d"), {...profile(), creadoEn: Timestamp.fromMillis(1)}));
  await assertFails(setDoc(doc(dave, "usuarios/vecino-d"), profile("Perfil D", "inactivo")));
});
test("perfil: permite nombre y municipio activo, pero no escalada de privilegios", async () => {
  await assertSucceeds(updateDoc(doc(alice, "usuarios/vecino-a"), {nombre: "Perfil A editado", municipioPreferido: "otro-piloto", actualizadoEn: serverTimestamp()}));
  await assertFails(updateDoc(doc(alice, "usuarios/vecino-a"), {rol: "administrador", actualizadoEn: serverTimestamp()}));
  await assertFails(updateDoc(doc(alice, "usuarios/vecino-a"), {verificado: true, actualizadoEn: serverTimestamp()}));
  await assertFails(updateDoc(doc(alice, "usuarios/vecino-a"), {creadoEn: serverTimestamp(), actualizadoEn: serverTimestamp()}));
  await assertFails(updateDoc(doc(alice, "usuarios/vecino-a"), {municipioPreferido: "inactivo", actualizadoEn: serverTimestamp()}));
  await assertFails(updateDoc(doc(bob, "usuarios/vecino-a"), {nombre: "Ajeno", actualizadoEn: serverTimestamp()}));
  await assertFails(deleteDoc(doc(alice, "usuarios/vecino-a")));
});
test("guardados: lista privada, paginada y sin acceso cruzado", async () => {
  const snap = await assertSucceeds(list(alice, "usuarios/vecino-a/guardados", limit(50)));
  assert.equal(snap.size, 2);
  const first = await assertSucceeds(list(alice, "usuarios/vecino-a/guardados", orderBy(documentId()), limit(1)));
  const next = await assertSucceeds(list(alice, "usuarios/vecino-a/guardados", orderBy(documentId()), startAfter(first.docs[0]), limit(50)));
  assert.equal(next.size, 1);
  assert.notEqual(first.docs[0].id, next.docs[0].id);
  await assertFails(list(alice, "usuarios/vecino-a/guardados", limit(51)));
  await assertFails(list(alice, "usuarios/vecino-a/guardados"));
  await assertFails(list(bob, "usuarios/vecino-a/guardados", limit(50)));
  await assertFails(get(guest, "usuarios/vecino-a/guardados/evento:orduna:evento-demo"));
});
test("guardados: alta válida con ID estable, reintento idéntico y retirada propia", async () => {
  const ref = doc(alice, "usuarios/vecino-a/guardados/comercio:orduna:panaderia-demo");
  await assertSucceeds(setDoc(ref, saved()));
  const copy = (await assertSucceeds(getDocFromServer(ref))).data();
  await assertSucceeds(setDoc(ref, copy));
  await assertFails(updateDoc(ref, {entityId: "borrador-demo"}));
  await assertFails(deleteDoc(doc(bob, ref.path)));
  await assertSucceeds(deleteDoc(ref));
});
test("guardados: rechaza referencias falsas, borradores, entidades ajenas al municipio y escritura de otro UID", async () => {
  const root = "usuarios/vecino-a/guardados/";
  await assertFails(setDoc(doc(alice, root + "clave-incorrecta"), saved()));
  await assertFails(setDoc(doc(alice, root + "comercio:orduna:borrador-demo"), saved("comercio", "orduna", "borrador-demo")));
  await assertFails(setDoc(doc(alice, root + "comercio:orduna:tienda-demo"), saved("comercio", "orduna", "tienda-demo")));
  await assertFails(setDoc(doc(alice, root + "comercio:inactivo:oculto"), saved("comercio", "inactivo", "oculto")));
  await assertFails(setDoc(doc(alice, root + "oferta:orduna:inexistente"), saved("oferta", "orduna", "inexistente")));
  await assertFails(setDoc(doc(bob, root + "oferta:orduna:oferta-demo"), saved("oferta", "orduna", "oferta-demo")));
  const orphan = env.authenticatedContext("sin-perfil", {email_verified: true}).firestore();
  await assertFails(setDoc(doc(orphan, "usuarios/sin-perfil/guardados/comercio:orduna:panaderia-demo"), saved()));
});
test("guardados: puede retirar un contenido que ya no existe", async () => {
  await assertSucceeds(deleteDoc(doc(alice, "usuarios/vecino-a/guardados/evento:orduna:retirado")));
});
test("guardados: el propietario sin correo verificado no puede leer ni modificar", async () => {
  const unverified = env.authenticatedContext("vecino-a", {email_verified: false}).firestore();
  const noClaim = env.authenticatedContext("vecino-a").firestore();
  const root = "usuarios/vecino-a/guardados/";
  const existing = root + "evento:orduna:evento-demo";
  const legitimateData = (await assertSucceeds(get(alice, existing))).data();
  for (const db of [unverified, noClaim]) {
    await assertSucceeds(get(db, "usuarios/vecino-a"));
    await assertSucceeds(get(db, "municipios/orduna/comercios/panaderia-demo"));
    await assertFails(list(db, "usuarios/vecino-a/guardados", limit(50)));
    await assertFails(get(db, existing));
    await assertFails(setDoc(doc(db, root + "comercio:orduna:panaderia-demo"), saved()));
    await assertFails(setDoc(doc(db, existing), legitimateData));
    await assertFails(deleteDoc(doc(db, existing)));
  }
});

test("guardados: permite oferta vigente, evento próximo y comercio de otro municipio", async () => {
  for (const [kind, town, entity] of [
    ["oferta", "orduna", "oferta-demo"],
    ["evento", "orduna", "evento-demo"],
    ["comercio", "otro-piloto", "tienda-demo"]
  ]) {
    const ref = doc(bob, "usuarios/vecino-b/guardados/" + kind + ":" + town + ":" + entity);
    await assertSucceeds(setDoc(ref, saved(kind, town, entity)));
    const copy = (await assertSucceeds(getDocFromServer(ref))).data();
    await assertSucceeds(setDoc(ref, copy));
    await assertFails(setDoc(ref, {...saved(kind, town, entity), title: "Campo no permitido"}));
    await assertSucceeds(deleteDoc(ref));
  }
  await assertFails(setDoc(doc(bob, "usuarios/vecino-b/guardados/comercio:orduna:panaderia-demo"), {
    ...saved(), fecha: Timestamp.fromMillis(1)
  }));
});

test("guardados: rechaza altas con ofertas no vigentes, comercio oculto y eventos no próximos", async () => {
  const now = Date.now();
  const past = Timestamp.fromMillis(now - 172_800_000);
  const earlier = Timestamp.fromMillis(now - 86_400_000);
  const future = Timestamp.fromMillis(now + 86_400_000);
  const later = Timestamp.fromMillis(now + 172_800_000);
  await env.withSecurityRulesDisabled(async context => {
    const db = context.firestore();
    const docs = {
      "municipios/orduna/ofertas/guardado-caducado": {estado: "publicado", comercioId: "panaderia-demo", inicio: past, fin: earlier},
      "municipios/orduna/ofertas/guardado-futuro": {estado: "publicado", comercioId: "panaderia-demo", inicio: future, fin: later},
      "municipios/orduna/ofertas/guardado-oculto": {estado: "publicado", comercioId: "borrador-demo", inicio: earlier, fin: future},
      "municipios/orduna/ofertas/guardado-sin-fechas": {estado: "publicado", comercioId: "panaderia-demo"},
      "municipios/orduna/eventos/guardado-pasado": {estado: "publicado", inicio: past, fin: earlier},
      "municipios/orduna/eventos/guardado-en-curso": {estado: "publicado", inicio: earlier, fin: future},
      "municipios/orduna/eventos/guardado-invalido": {estado: "publicado", inicio: later, fin: future}
    };
    for (const [path, data] of Object.entries(docs)) await setDoc(doc(db, path), data);
  });
  const denied = [
    ["oferta", "guardado-caducado"], ["oferta", "guardado-futuro"],
    ["oferta", "guardado-oculto"], ["oferta", "guardado-sin-fechas"],
    ["evento", "guardado-pasado"], ["evento", "guardado-en-curso"], ["evento", "guardado-invalido"]
  ];
  for (const [kind, entity] of denied) {
    await assertFails(setDoc(doc(alice, "usuarios/vecino-a/guardados/" + kind + ":" + entity), saved(kind, "orduna", entity)));
  }
});

test("privilegios comerciales y rutas históricas: cerrados hasta implementar autorización", async () => {
  await assertFails(get(alice, "solicitudesComerciales/solicitud-demo"));
  await assertFails(setDoc(doc(alice, "solicitudesComerciales/otra"), {uid: "vecino-a", estado: "aprobado"}));
  await assertFails(get(alice, "comercioMiembros/miembro-demo"));
  await assertFails(setDoc(doc(alice, "comercioMiembros/otro"), {uid: "vecino-a", estado: "aprobado"}));
  await assertFails(get(alice, "municipios/orduna/usuarios/vecino-a"));
  await assertFails(get(alice, "chats/chat-demo"));
  await assertFails(setDoc(doc(alice, "rutaDesconocida/documento"), {valor: true}));
  await assertFails(getDocsFromServer(query(collectionGroup(guest, "comercios"), where("estado", "==", "publicado"), limit(50))));
});

const application = (uid = "vecino-a", town = "orduna", email = "a@example.test") => ({
  uid, municipioId:town, nombre:"DEMO Comercio", categoriaId:"otros",
  direccion:"Dirección ficticia", contactoEmail:email, declaracionTitular:true,
  estado:"pendiente", creadoEn:serverTimestamp(), actualizadoEn:serverTimestamp()
});
test("solicitudes: alta privada, ID determinista, correo verificado, una sola solicitud", async () => {
  const path = "solicitudesComerciales/vecino-a:orduna";
  const ref = doc(alice,path);
  assert.equal((await assertSucceeds(get(alice,path))).exists(),false);
  await assertFails(get(guest,path));
  await assertFails(get(bob,path));
  await assertSucceeds(setDoc(ref,application()));
  assert.equal((await assertSucceeds(get(alice,path))).data().estado,"pendiente");
  await assertFails(get(bob,path));
  await assertFails(list(alice,"solicitudesComerciales",where("uid","==","vecino-a"),limit(10)));
  await assertFails(setDoc(ref,application()));
  await assertFails(updateDoc(ref,{estado:"aprobado",comercioId:"falso"}));
  await assertFails(updateDoc(ref,{nombre:"Otro"}));
  await assertFails(deleteDoc(ref));
});
test("solicitudes: rechaza identidad ajena, datos inválidos y escalada", async () => {
  const ref=doc(bob,"solicitudesComerciales/vecino-b:orduna");
  const good=application("vecino-b","orduna","b@example.test");
  for (const bad of [
    {...good, uid:"vecino-a"}, {...good, estado:"aprobado"}, {...good, rol:"admin"},
    {...good, contactoEmail:"another@example.test"}, {...good, declaracionTitular:false},
    {...good, categoriaId:"ayuntamiento"}, {...good, nombre:"a"},
    {...good, direccion:"x"}, {...good, creadoEn:Timestamp.fromMillis(1)}
  ]) await assertFails(setDoc(ref,bad));
  await assertFails(setDoc(doc(bob,"solicitudesComerciales/otro-id"),good));
  await assertFails(setDoc(doc(bob,"solicitudesComerciales/vecino-b:inactivo"),application("vecino-b","inactivo","b@example.test")));
  const unverified=env.authenticatedContext("vecino-b",{email_verified:false,email:"b@example.test"}).firestore();
  await assertFails(get(unverified,"solicitudesComerciales/vecino-b:orduna"));
  await assertFails(setDoc(doc(unverified,"solicitudesComerciales/vecino-b:orduna"),good));
  const noProfile=env.authenticatedContext("nuevo",{email_verified:true,email:"new@example.test"}).firestore();
  await assertFails(setDoc(doc(noProfile,"solicitudesComerciales/nuevo:orduna"),application("nuevo","orduna","new@example.test")));
  await assertSucceeds(setDoc(ref,good));
});
test("solicitudes: decisiones administrativas privadas y borrador sin publicación", async () => {
  const path="solicitudesComerciales/vecino-b:orduna";
  await env.withSecurityRulesDisabled(async context=>{
    const db=context.firestore();
    await updateDoc(doc(db,path),{estado:"aprobado",comercioId:"nuevo-demo",actualizadoEn:serverTimestamp()});
    await setDoc(doc(db,"municipios/orduna/comercios/nuevo-demo"),{nombre:"DEMO Comercio",categoriaId:"otros",direccion:"Dirección ficticia",descripcion:"",estado:"borrador",creadoEn:serverTimestamp(),actualizadoEn:serverTimestamp()});
    await setDoc(doc(db,"comercioMiembros/vecino-b:orduna"),{uid:"vecino-b",municipioId:"orduna",estado:"aprobado",permiso:"propietario",comercioId:"nuevo-demo",solicitudId:"vecino-b:orduna"});
  });
  assert.equal((await assertSucceeds(get(bob,path))).data().estado,"aprobado");
  await assertFails(get(alice,path));
  await assertSucceeds(get(bob,"comercioMiembros/vecino-b:orduna"));
  await assertFails(get(guest,"municipios/orduna/comercios/nuevo-demo"));
  await assertFails(updateDoc(doc(bob,"municipios/orduna/comercios/nuevo-demo"),{estado:"publicado"}));
  await assertFails(setDoc(doc(bob,"ayuntamientoMiembros/vecino-b:orduna"),{uid:"vecino-b",estado:"aprobado"}));
});

const managedShopPath = "municipios/orduna/comercios/nuevo-demo";
const managedMemberPath = "comercioMiembros/vecino-b:orduna";
const managedApplicationPath = "solicitudesComerciales/vecino-b:orduna";
const draftEdit = (extra={}) => ({
  descripcion:"Descripción DEMO", horario:"Lunes 9:00–18:00",
  telefonoPublico:"", actualizadoEn:serverTimestamp(), ...extra
});
test("panel: acceso directo de propietario verificado, no acceso privado de otros ni listados de membresías", async () => {
  const snapshot = await assertSucceeds(get(bob,managedShopPath));
  assert.equal(snapshot.data().estado,"borrador");
  await assertFails(get(guest,managedShopPath));
  await assertFails(get(alice,managedShopPath));
  await assertFails(get(alice,managedMemberPath));
  await assertFails(get(guest,managedMemberPath));
  const unverified=env.authenticatedContext("vecino-b",{email_verified:false}).firestore();
  await assertFails(get(unverified,managedMemberPath));
  await assertFails(get(unverified,managedShopPath));
  await assertFails(list(bob,"comercioMiembros",where("uid","==","vecino-b"),limit(10)));
  await assertFails(list(bob,"municipios/orduna/comercios",where("estado","==","borrador"),limit(10)));
  const publicShops=await assertSucceeds(list(bob,"municipios/orduna/comercios",where("estado","==","publicado"),limit(50)));
  assert.ok(!publicShops.docs.some(d=>d.id==="nuevo-demo"));
});
test("panel: edición de campos permitidos en borrador y conservación de identidad y timestamps", async () => {
  const ref = doc(bob,managedShopPath);
  const old = (await assertSucceeds(getDocFromServer(ref))).data();
  await assertSucceeds(updateDoc(ref,draftEdit()));
  const saved = (await assertSucceeds(getDocFromServer(ref))).data();
  assert.equal(saved.descripcion,"Descripción DEMO");
  assert.equal(saved.horario,"Lunes 9:00–18:00");
  assert.equal(saved.telefonoPublico,"");
  assert.equal(saved.nombre,old.nombre);
  assert.equal(saved.categoriaId,old.categoriaId);
  assert.equal(saved.direccion,old.direccion);
  assert.equal(saved.estado,"borrador");
  assert.ok(saved.creadoEn.isEqual(old.creadoEn));
  await assertSucceeds(updateDoc(ref,draftEdit({telefonoPublico:"+34 000 000 000"})));
  await assertSucceeds(updateDoc(ref,draftEdit({telefonoPublico:""})));
  await assertFails(get(guest,managedShopPath));
});
test("panel: bloquea publicación, cambio de identidad, campos nuevos, eliminación y escalada", async () => {
  const ref = doc(bob,managedShopPath);
  for (const bad of [
    {estado:"publicado"},{nombre:"Otro"},{categoriaId:"moda"},{direccion:"Otra dirección"},
    {imagenUrl:"https://example.test/imagen"},{rol:"admin"},{contactoEmail:"demo@example.test"},
    {creadoEn:serverTimestamp()},{actualizadoEn:Timestamp.fromMillis(1)},
    {descripcion:"a".repeat(601)},{horario:"a".repeat(301)},{telefonoPublico:"persona@example.test"},
    {telefonoPublico:"+------0"},{telefonoPublico:"1234567890123456"},{telefonoPublico:10}
  ]) await assertFails(updateDoc(ref,draftEdit(bad)));
  await assertFails(updateDoc(doc(alice,managedShopPath),draftEdit()));
  await assertFails(updateDoc(doc(guest,managedShopPath),draftEdit()));
  await assertFails(updateDoc(doc(bob,"municipios/orduna/comercios/borrador-demo"),draftEdit()));
  await assertFails(updateDoc(doc(bob,"municipios/orduna/comercios/panaderia-demo"),draftEdit()));
  await assertFails(updateDoc(doc(bob,"municipios/otro-piloto/comercios/tienda-demo"),draftEdit()));
  await assertFails(deleteDoc(ref));
  await assertFails(setDoc(doc(bob,"municipios/orduna/comercios/autoalta"),{nombre:"No autorizado",estado:"borrador"}));
  await assertFails(updateDoc(doc(bob,managedMemberPath),{permiso:"administrador"}));
  await assertFails(deleteDoc(doc(bob,managedMemberPath)));
  await assertFails(setDoc(doc(alice,"comercioMiembros/vecino-a:orduna"),{uid:"vecino-a",municipioId:"orduna",comercioId:"nuevo-demo",permiso:"propietario",estado:"aprobado",solicitudId:"vecino-a:orduna"}));
  await assertFails(setDoc(doc(bob,"municipios/orduna/ofertas/autoalta"),{estado:"publicado",comercioId:"nuevo-demo"}));
});
test("panel: revocación o aprobación inconsistente impide acceso y edición", async () => {
  const adminUpdate=async(path,data)=>env.withSecurityRulesDisabled(async context=>updateDoc(doc(context.firestore(),path),data));
  const ref=doc(bob,managedShopPath);
  const denied=async()=>{
    await assertFails(get(bob,managedShopPath));
    await assertFails(updateDoc(ref,draftEdit()));
  };
  await adminUpdate(managedMemberPath,{estado:"revocado"});
  await denied();
  await adminUpdate(managedMemberPath,{estado:"aprobado",permiso:"editor"});
  await denied();
  await adminUpdate(managedMemberPath,{permiso:"propietario",comercioId:"borrador-demo"});
  await denied();
  await assertFails(get(bob,"municipios/orduna/comercios/borrador-demo"));
  await adminUpdate(managedMemberPath,{comercioId:"nuevo-demo"});
  await adminUpdate(managedApplicationPath,{estado:"pendiente"});
  await denied();
  await adminUpdate(managedApplicationPath,{estado:"aprobado"});
  await adminUpdate("municipios/orduna",{activo:false});
  await denied();
  await adminUpdate("municipios/orduna",{activo:true});
  await assertSucceeds(get(bob,managedShopPath));
});
