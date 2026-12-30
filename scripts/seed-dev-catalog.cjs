#!/usr/bin/env node
"use strict";

// Administrative, create-only fixture loader. Never use a real project's credentials
// with an arbitrary project argument: the destination below cannot be changed.
const PROJECT = "pikiew-dev-michaelttps";
const DATABASE = "projects/" + PROJECT + "/databases/(default)";
const ROOT = DATABASE + "/documents";
const URL = "https://firestore.googleapis.com/v1/" + ROOT;
const TOWN = ROOT + "/municipios/orduna";
const MARKER = "pikiew-catalog-demo-v1";
const DAY = 24 * 60 * 60 * 1000;

const LEGACY_PHOTOS = Object.freeze({
  cafe: "https://thumb.wikimedia.org/wikipedia/commons/thumb/4/48/Coffee-morning-breakfast-croissant_%2824300690486%29.jpg/960px-Coffee-morning-breakfast-croissant_%2824300690486%29.jpg",
  books: "https://thumb.wikimedia.org/wikipedia/commons/thumb/d/dc/Books_at_the_bookstore.jpg/960px-Books_at_the_bookstore.jpg",
  produce: "https://thumb.wikimedia.org/wikipedia/commons/thumb/b/b3/Village_vegetables_market.jpg/960px-Village_vegetables_market.jpg"
});
const PHOTOS = Object.freeze({
  cafe: "https://raw.githubusercontent.com/MichaelTTPS/Pikiew/aae1be31b84dc3f9564a44ae6bf2ebf0cea45469/dev-assets/catalog/cafe.jpg",
  books: "https://raw.githubusercontent.com/MichaelTTPS/Pikiew/aae1be31b84dc3f9564a44ae6bf2ebf0cea45469/dev-assets/catalog/libros.jpg",
  produce: "https://raw.githubusercontent.com/MichaelTTPS/Pikiew/aae1be31b84dc3f9564a44ae6bf2ebf0cea45469/dev-assets/catalog/fruta.jpg"
});

function firestoreValue(value) {
  if (value instanceof Date && Number.isFinite(value.getTime())) {
    return { timestampValue: value.toISOString() };
  }
  if (typeof value === "boolean") return { booleanValue: value };
  if (typeof value === "string") return { stringValue: value };
  if (Number.isSafeInteger(value)) return { integerValue: String(value) };
  throw new Error("Tipo no admitido en fixture.");
}

function buildFixtures(anchor = new Date(), photos = PHOTOS) {
  // Millisecond precision, rounded to the second for canonical read-back.
  anchor = new Date(Math.floor(anchor.getTime() / 1000) * 1000);
  if (!Number.isFinite(anchor.getTime())) throw new Error("Fecha de creación inválida.");
  const day = offset => new Date(anchor.getTime() + offset * DAY);
  const documents = [];
  function add(section, id, fields) {
    if (!id.startsWith("demo-")) throw new Error("ID de prueba inválido.");
    documents.push({
      name: TOWN + "/" + section + "/" + id,
      fields: Object.fromEntries(Object.entries({
        ...fields, datosPrueba: true, lotePrueba: MARKER, anclaPrueba: anchor
      }).map(([key, value]) => [key, firestoreValue(value)]))
    });
  }
  function shop(id, name, category, description, photo, status = "publicado") {
    const fields = {
      nombre: name, categoriaId: category, estado: status,
      descripcion: description + " Registro ficticio para probar Pikiew Dev.",
      direccion: "Dirección ficticia — no es un establecimiento real"
    };
    if (photo) fields.imagenUrl = photo;
    add("comercios", id, fields);
  }
  function offer(id, title, shopId, price, start, end, photo, status = "publicado") {
    const fields = {
      titulo: title, comercioId: shopId, estado: status,
      descripcion: "Oferta ilustrativa de prueba, sin validez comercial.",
      condiciones: "No canjeable. Datos DEMO.",
      inicio: day(start), fin: day(end), ...price
    };
    if (photo) fields.imagenUrl = photo;
    add("ofertas", id, fields);
  }
  function event(id, title, start, end, photo, status = "publicado") {
    const fields = {
      titulo: title, lugar: "Espacio ficticio de prueba",
      organizador: "Organización DEMO", estado: status,
      descripcion: "Evento inventado para validar la agenda. No es una convocatoria real.",
      inicio: day(start), fin: day(end)
    };
    if (photo) fields.imagenUrl = photo;
    add("eventos", id, fields);
  }

  shop("demo-cafe", "DEMO · Café de la Plaza", "hosteleria",
    "Café y repostería.", photos.cafe);
  shop("demo-fruteria", "DEMO · Frutería Verde", "alimentacion",
    "Frutas y verduras.", photos.produce);
  shop("demo-libreria", "DEMO · Librería del Barrio", "cultura",
    "Libros y papelería.", photos.books);
  shop("demo-borrador", "DEMO · Comercio no publicado", "otros",
    "Debe quedar oculto.", null, "borrador");

  offer("demo-desayuno", "DEMO · Desayuno completo", "demo-cafe",
    { precioCentimos: 350 }, -1, 7, photos.cafe);
  offer("demo-fruta", "DEMO · Cesta de fruta", "demo-fruteria",
    { precioCentimos: 890 }, -1, 10, photos.produce);
  offer("demo-libros", "DEMO · Descuento en libros", "demo-libreria",
    { descuentoPorcentaje: 15 }, -1, 14, photos.books);
  offer("demo-futura", "DEMO · Oferta futura", "demo-cafe",
    { precioCentimos: 250 }, 3, 10, null);
  offer("demo-caducada", "DEMO · Oferta caducada", "demo-cafe",
    { precioCentimos: 200 }, -7, -1, null);
  offer("demo-borrador", "DEMO · Oferta en borrador", "demo-cafe",
    { precioCentimos: 150 }, -1, 7, null, "borrador");
  offer("demo-comercio-oculto", "DEMO · Oferta de comercio oculto", "demo-borrador",
    { precioCentimos: 100 }, -1, 7, null);

  event("demo-mercado", "DEMO · Mercado de temporada", 2, 2.2, photos.produce);
  event("demo-lectura", "DEMO · Encuentro de lectura", 5, 5.1, photos.books);
  event("demo-pasado", "DEMO · Evento pasado", -3, -2.9, null);
  event("demo-borrador", "DEMO · Evento no publicado", 4, 4.1, null, "borrador");
  return documents;
}

function sectionOf(document) {
  return document.name.split("/").at(-2);
}

function summary(documents, now = new Date()) {
  const count = { comercios: 0, ofertas: 0, eventos: 0 };
  const visible = { comercios: 0, ofertas: 0, eventos: 0 };
  const shops = new Set(documents.filter(d => sectionOf(d) === "comercios" &&
    d.fields.estado.stringValue === "publicado").map(d => d.name.split("/").at(-1)));
  for (const d of documents) {
    const kind = sectionOf(d);
    count[kind]++;
    const f = d.fields;
    if (f.estado.stringValue !== "publicado") continue;
    if (kind === "comercios") visible.comercios++;
    if (kind === "ofertas" && shops.has(f.comercioId.stringValue) &&
        new Date(f.inicio.timestampValue) <= now && now < new Date(f.fin.timestampValue)) visible.ofertas++;
    if (kind === "eventos" && new Date(f.inicio.timestampValue) >= now &&
        now < new Date(f.fin.timestampValue)) visible.eventos++;
  }
  return { count, visible };
}

function canonical(value) {
  if (Array.isArray(value)) return value.map(canonical);
  if (value && typeof value === "object") {
    return Object.fromEntries(Object.keys(value).sort().map(key => [
      key, key === "timestampValue" ? new Date(value[key]).toISOString() : canonical(value[key])
    ]));
  }
  return value;
}

function sameDocument(actual, expected) {
  return actual && actual.name === expected.name &&
    JSON.stringify(canonical(actual.fields)) === JSON.stringify(canonical(expected.fields));
}

function parseArguments(argv) {
  if (argv.length === 0 || (argv.length === 1 && argv[0] === "--plan")) return "plan";
  if (argv.length === 3 && ["--apply", "--verify", "--repair-images"].includes(argv[0]) &&
      argv[1] === "--project" && argv[2] === PROJECT) return argv[0].slice(2);
  throw new Error("Uso: --plan | --apply --project " + PROJECT + " | --verify --project " + PROJECT + " | --repair-images --project " + PROJECT);
}

function createClient(token, fetchImpl = globalThis.fetch) {
  if (typeof token !== "string" || !token.trim()) {
    throw new Error("Falta PIKIEW_ACCESS_TOKEN. Obtén un token temporal con gcloud.");
  }
  async function request(url, body, allowNotFound = false) {
    const response = await fetchImpl(url, {
      method: body === undefined ? "GET" : "POST",
      headers: { Authorization: "Bearer " + token.trim(), "Content-Type": "application/json" },
      body: body === undefined ? undefined : JSON.stringify(body),
      redirect: "error", signal: AbortSignal.timeout(30000)
    });
    let payload;
    try { payload = await response.json(); } catch { throw new Error("Respuesta de Firestore no válida: HTTP " + response.status); }
    if (allowNotFound && response.status === 404 && payload.error?.status === "NOT_FOUND") return null;
    if (!response.ok) {
      // Only status, never print the bearer token or complete response payload.
      const status = payload.error?.status;
      throw new Error("Firestore HTTP " + response.status + (typeof status === "string" && /^[A-Z_]+$/.test(status) ? " " + status : ""));
    }
    return payload;
  }
  function get(name) {
    if (name !== TOWN && !name.startsWith(TOWN + "/")) throw new Error("Ruta fuera del piloto.");
    return request("https://firestore.googleapis.com/v1/" + name, undefined, true);
  }
  function commit(documents) {
    if (documents.some(d => !d.name.startsWith(TOWN + "/") || !d.name.split("/").at(-1).startsWith("demo-"))) {
      throw new Error("Escritura fuera de las rutas DEMO.");
    }
    return request(URL + ":commit", { writes: documents.map(update => ({
      update, currentDocument: { exists: false }
    })) });
  }
  function repairImages(changes) {
    if (!changes.length || changes.some(change =>
      !change.name.startsWith(TOWN + "/") || !change.name.split("/").at(-1).startsWith("demo-") ||
      !Object.values(PHOTOS).includes(change.imageUrl) ||
      typeof change.updateTime !== "string" || !Number.isFinite(Date.parse(change.updateTime)))) {
      throw new Error("Reparación fuera del lote DEMO o falta la versión del documento.");
    }
    // Only the image field may change. The version precondition prevents
    // modifying a document changed concurrently since verification.
    return request(URL + ":commit", { writes: changes.map(change => ({
      update: { name: change.name, fields: { imagenUrl: { stringValue: change.imageUrl } } },
      updateMask: { fieldPaths: ["imagenUrl"] },
      currentDocument: { updateTime: change.updateTime }
    })) });
  }
  return { get, commit, repairImages };
}

async function run(mode, client, clock = () => new Date()) {
  const planned = buildFixtures(clock());
  if (mode === "plan") return { result: "PLAN (sin conexión ni escrituras)", ...summary(planned, clock()) };
  if (!["apply", "verify", "repair-images"].includes(mode)) throw new Error("Modo inválido.");
  const town = await client.get(TOWN);
  if (!town || town.name !== TOWN || town.fields?.activo?.booleanValue !== true ||
      town.fields?.slug?.stringValue !== "orduna" || town.fields?.nombre?.stringValue !== "Orduña") {
    throw new Error("No se encontró el municipio piloto Orduña activo en el proyecto dev. No se ha escrito nada.");
  }
  const found = await Promise.all(planned.map(d => client.get(d.name)));
  const existing = found.filter(Boolean);
  if (existing.length) {
    if (existing.length !== planned.length ||
        existing.some(d => d.fields?.lotePrueba?.stringValue !== MARKER || d.fields?.datosPrueba?.booleanValue !== true)) {
      throw new Error("Colisión o lote incompleto. No se sobrescribirá ni creará ningún documento.");
    }
    const anchor = new Date(existing[0].fields?.anclaPrueba?.timestampValue);
    const expected = buildFixtures(anchor);
    const legacy = buildFixtures(anchor, LEGACY_PHOTOS);
    const isCurrent = found.every((d, i) => sameDocument(d, expected[i]));
    const isLegacy = found.every((d, i) => sameDocument(d, legacy[i]));
    if (!isCurrent && !isLegacy) {
      throw new Error("El lote existente fue modificado. No se sobrescribirá ningún documento.");
    }
    if (mode === "repair-images" && isLegacy && !isCurrent) {
      const changes = expected.flatMap((doc, i) => sameDocument(found[i], doc) ? [] : [{
        name: doc.name, imageUrl: doc.fields.imagenUrl.stringValue,
        updateTime: found[i].updateTime
      }]);
      const result = await client.repairImages(changes);
      if (!Array.isArray(result.writeResults) || result.writeResults.length !== changes.length) {
        throw new Error("Respuesta de reparación inesperada. Ejecuta --verify antes de reintentar.");
      }
      const readBack = await Promise.all(expected.map(d => client.get(d.name)));
      if (!readBack.every((d, i) => sameDocument(d, expected[i]))) {
        throw new Error("No se pudo verificar el lote reparado. Ejecuta --verify.");
      }
      return { result: "IMÁGENES DEMO ACTUALIZADAS Y VERIFICADAS (" + changes.length + " documentos)", ...summary(expected, clock()) };
    }
    const note = isLegacy && !isCurrent ? "; imágenes antiguas, usa --repair-images" : "";
    return { result: "LOTE EXISTENTE VERIFICADO (sin cambios; no se renuevan fechas" + note + ")", ...summary(isCurrent ? expected : legacy, clock()) };
  }
  if (mode !== "apply") throw new Error("El lote aún no existe. Ejecuta --apply para crearlo.");
  // Atomic create-only write. The precondition also protects against concurrent
  // document creation after the preflight. There is deliberately no delete/update mode.
  const result = await client.commit(planned);
  if (!Array.isArray(result.writeResults) || result.writeResults.length !== planned.length) {
    throw new Error("Respuesta del commit inesperada. Ejecuta --verify antes de reintentar.");
  }
  const readBack = await Promise.all(planned.map(d => client.get(d.name)));
  if (!readBack.every((d, i) => sameDocument(d, planned[i]))) {
    throw new Error("La escritura respondió correctamente pero no se pudo verificar todo el lote. Ejecuta --verify.");
  }
  return { result: "CARGA DEMO COMPLETADA Y VERIFICADA", ...summary(planned, clock()) };
}

async function main() {
  const mode = parseArguments(process.argv.slice(2));
  if (process.env.FIRESTORE_EMULATOR_HOST && mode !== "plan") {
    throw new Error("FIRESTORE_EMULATOR_HOST está definido; quítalo antes de operar en dev.");
  }
  console.log("Proyecto fijo:", PROJECT);
  console.log("Municipio: orduna (solo documentos demo-*)");
  const report = await run(mode, mode === "plan" ? null : createClient(process.env.PIKIEW_ACCESS_TOKEN));
  console.log(report.result);
  console.table(Object.keys(report.count).map(tipo => ({
    tipo, documentos: report.count[tipo], visiblesEnAppAhora: report.visible[tipo]
  })));
}
if (require.main === module) main().catch(error => {
  console.error("CARGA DETENIDA:", error.message);
  process.exitCode = 1;
});
module.exports = { PROJECT, TOWN, PHOTOS, LEGACY_PHOTOS, buildFixtures, summary, parseArguments, createClient, run };
