#!/usr/bin/env node
"use strict";
const {createHash} = require("node:crypto");
const PROJECT = "pikiew-dev-michaelttps";
const DB = "projects/" + PROJECT + "/databases/(default)";
const ROOT = DB + "/documents";
const URL = "https://firestore.googleapis.com/v1/";
const safe = v => typeof v === "string" && /^[A-Za-z0-9_-]{1,128}$/.test(v);
const categories = ["alimentacion","hosteleria","moda","salud_belleza","servicios","cultura","otros"];
function parse(args) {
  const [action, ...pairs] = args;
  if (!["--inspect","--check","--approve","--reject"].includes(action) || pairs.length % 2) throw Error("Modo inválido.");
  const options = {};
  for (let i=0;i<pairs.length;i+=2) {
    const k = pairs[i];
    if (!["--project","--uid","--town","--reviewed-version"].includes(k) || k in options) throw Error("Parámetro inválido.");
    options[k] = pairs[i+1];
  }
  if (options["--project"] !== PROJECT || !safe(options["--uid"]) || !safe(options["--town"])) throw Error("Solo Dev; UID y municipio obligatorios.");
  if (["--approve","--reject"].includes(action) && !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{1,9})?Z$/.test(options["--reviewed-version"] || "")) throw Error("Inspecciona y verifica primero; introduce --reviewed-version con updateTime exacto.");
  if (["--inspect","--check"].includes(action) && options["--reviewed-version"]) throw Error("No se usa reviewed-version en consultas de solo lectura.");
  return {action, uid:options["--uid"], town:options["--town"], version:options["--reviewed-version"]};
}
const sv = v => ({stringValue:v});
const str = (doc,k) => doc.fields?.[k]?.stringValue;
const transform = {fieldPath:"actualizadoEn",setToServerValue:"REQUEST_TIME"};
function validate(doc, uid, town) {
  if (doc.name !== ROOT+"/solicitudesComerciales/"+uid+":"+town || !doc.updateTime ||
      str(doc,"uid") !== uid || str(doc,"municipioId") !== town ||
      !["pendiente","aprobado","rechazado"].includes(str(doc,"estado")) ||
      !categories.includes(str(doc,"categoriaId")) ||
      !str(doc,"nombre") || str(doc,"nombre").trim().length < 2 || str(doc,"nombre").length > 100 ||
      !str(doc,"direccion") || str(doc,"direccion").trim().length < 5 || str(doc,"direccion").length > 200 ||
      !str(doc,"contactoEmail") || str(doc,"contactoEmail").length > 254 ||
      doc.fields?.declaracionTitular?.booleanValue !== true ||
      !doc.fields?.creadoEn?.timestampValue || !doc.fields?.actualizadoEn?.timestampValue) throw Error("Solicitud ausente o inválida.");
}
function buildWrites(doc, options) {
  const {uid,town,action,version} = options;
  validate(doc,uid,town);
  if (!["--approve","--reject"].includes(action) || str(doc,"estado") !== "pendiente" || doc.updateTime !== version)
    throw Error("La solicitud ya fue decidida o cambió desde la inspección. No se realizará ninguna escritura.");
  const id = "sol-"+createHash("sha256").update(uid+":"+town).digest("hex");
  const approved = action === "--approve";
  const decision = {estado:sv(approved?"aprobado":"rechazado")};
  if (approved) decision.comercioId = sv(id);
  const writes = [{
    update:{name:doc.name,fields:decision},
    updateMask:{fieldPaths:Object.keys(decision)},
    updateTransforms:[transform],
    currentDocument:{updateTime:version}
  }];
  if (approved) {
    const create = (name,fields) => ({
      update:{name,fields:Object.fromEntries(Object.entries(fields).map(([k,v])=>[k,sv(v)]))},
      currentDocument:{exists:false},
      updateTransforms:[{fieldPath:"creadoEn",setToServerValue:"REQUEST_TIME"},transform]
    });
    writes.push(create(ROOT+"/municipios/"+town+"/comercios/"+id,{
      nombre:str(doc,"nombre"), categoriaId:str(doc,"categoriaId"), direccion:str(doc,"direccion"),
      descripcion:"", estado:"borrador"
    }),create(ROOT+"/comercioMiembros/"+uid+":"+town,{
      uid, municipioId:town, comercioId:id, permiso:"propietario", estado:"aprobado",
      solicitudId:uid+":"+town
    }));
  }
  return writes;
}
async function verifyApplicant(application, uid, town, request) {
  const municipality = await request(URL+ROOT+"/municipios/"+town);
  if (municipality.fields?.activo?.booleanValue !== true) throw Error("Municipio inactivo.");
  const profile = await request(URL+ROOT+"/usuarios/"+uid);
  if (profile.name !== ROOT+"/usuarios/"+uid) throw Error("Perfil inexistente.");
  const auth = await request("https://identitytoolkit.googleapis.com/v1/projects/"+PROJECT+"/accounts:lookup",{localId:[uid]});
  const user = auth.users?.find(u=>u.localId===uid);
  if (!user || user.disabled===true || user.emailVerified!==true || user.email!==str(application,"contactoEmail"))
    throw Error("La cuenta ya no cumple los requisitos de verificación.");
}
async function verifyApproval(application, uid, town, request) {
  const id = "sol-"+createHash("sha256").update(uid+":"+town).digest("hex");
  if (str(application,"estado") !== "aprobado" || str(application,"comercioId") !== id)
    throw Error("La solicitud no tiene una aprobación comercial coherente.");
  const shop = await request(URL+ROOT+"/municipios/"+town+"/comercios/"+id);
  const member = await request(URL+ROOT+"/comercioMiembros/"+uid+":"+town);
  if (shop.name !== ROOT+"/municipios/"+town+"/comercios/"+id ||
      member.name !== ROOT+"/comercioMiembros/"+uid+":"+town ||
      str(shop,"estado")!=="borrador" || str(member,"estado")!=="aprobado" ||
      str(member,"uid")!==uid || str(member,"municipioId")!==town ||
      str(member,"permiso")!=="propietario" || str(member,"solicitudId")!==uid+":"+town ||
      str(member,"comercioId")!==id) throw Error("Revisión de los documentos necesaria.");
}
async function run(options, request) {
  const {uid,town,action} = options;
  const application = await request(URL+ROOT+"/solicitudesComerciales/"+uid+":"+town);
  validate(application,uid,town);
  if (action === "--inspect") return {
    municipio:town, nombre:str(application,"nombre"), direccion:str(application,"direccion"),
    categoria:str(application,"categoriaId"), contactoPrivado:str(application,"contactoEmail"),
    estado:str(application,"estado"), updateTime:application.updateTime
  };
  if (action === "--check") {
    const estado = str(application,"estado");
    if (estado === "aprobado") {
      await verifyApproval(application,uid,town,request);
      return {estado, verificado:true, publicado:false};
    }
    if (estado === "pendiente") {
      await verifyApplicant(application,uid,town,request);
      return {estado, cuentaVerificada:true, listoParaRevision:true, updateTime:application.updateTime};
    }
    return {estado, publicado:false};
  }
  const writes = buildWrites(application,options);
  if (action === "--approve") await verifyApplicant(application,uid,town,request);
  const result = await request(URL+DB+"/documents:commit",{writes});
  if (!Array.isArray(result.writeResults) || result.writeResults.length !== writes.length)
    throw Error("No se pudo confirmar la decisión. Inspecciona antes de reintentar.");
  const confirmed = await request(URL+application.name);
  const expected = action==="--approve"?"aprobado":"rechazado";
  if (str(confirmed,"estado") !== expected) throw Error("No se pudo confirmar el estado. Inspecciona.");
  if (expected==="aprobado") await verifyApproval(confirmed,uid,town,request);
  return {estado:expected, verificado:true, publicado:false};
}
// Never echo a URL (it may contain a private UID), headers, tokens or a raw error body.
function apiStage(url) {
  if (url.startsWith("https://identitytoolkit.googleapis.com/")) return "Firebase Authentication (consulta administrativa)";
  if (url.endsWith("/documents:commit")) return "Firestore (escritura atómica)";
  if (url.includes("/solicitudesComerciales/")) return "Firestore (solicitud)";
  if (url.includes("/comercioMiembros/")) return "Firestore (membresía)";
  if (url.includes("/comercios/")) return "Firestore (ficha)";
  if (url.includes("/usuarios/")) return "Firestore (perfil)";
  return "Firestore (municipio)";
}
function errorReason(payload) {
  const details = payload?.error?.details;
  const reason = Array.isArray(details) ? details.find(d=>d?.["@type"]==="type.googleapis.com/google.rpc.ErrorInfo")?.reason : undefined;
  const status = payload?.error?.status;
  const safeCode = value => typeof value==="string" && /^[A-Z][A-Z0-9_]{1,79}$/.test(value);
  return safeCode(reason) ? reason : safeCode(status) ? status : "SIN_DETALLE";
}
function makeRequest(token, fetchImpl=fetch) {
  return async (url, body) => {
    const stage = apiStage(url);
    const auth = url.startsWith("https://identitytoolkit.googleapis.com/");
    let response;
    try {
      response = await fetchImpl(url,{method:body?"POST":"GET",
        headers:{Authorization:"Bearer "+token,"Content-Type":"application/json",
          ...(auth?{"x-goog-user-project":PROJECT}:{})},
        ...(body?{body:JSON.stringify(body)}:{}),signal:AbortSignal.timeout(30000)});
    } catch (_) {
      throw Error(stage+": no se pudo contactar con la API. Comprueba el estado antes de reintentar.");
    }
    if (!response.ok) {
      let payload;
      try { payload=await response.json(); } catch (_) {}
      throw Error(stage+": HTTP "+response.status+" ("+errorReason(payload)+"). Comprueba el estado antes de reintentar.");
    }
    return response.json();
  };
}
async function main() {
  const options = parse(process.argv.slice(2));
  const token = process.env.PIKIEW_ACCESS_TOKEN;
  if (!token) throw Error("Falta token temporal IAM de Dev.");
  const request = makeRequest(token);
  console.log(JSON.stringify(await run(options,request),null,2));
}
module.exports={parse,buildWrites,run,makeRequest,ROOT,PROJECT};
if(require.main===module) main().catch(e=>{ console.error(e.message); process.exitCode=1; });
