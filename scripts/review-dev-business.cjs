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
  if (!["--inspect","--approve","--reject"].includes(action) || pairs.length % 2) throw Error("Modo inválido.");
  const options = {};
  for (let i=0;i<pairs.length;i+=2) {
    const k = pairs[i];
    if (!["--project","--uid","--town","--reviewed-version"].includes(k) || k in options) throw Error("Parámetro inválido.");
    options[k] = pairs[i+1];
  }
  if (options["--project"] !== PROJECT || !safe(options["--uid"]) || !safe(options["--town"])) throw Error("Solo Dev; UID y municipio obligatorios.");
  if (action !== "--inspect" && !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{1,9})?Z$/.test(options["--reviewed-version"] || "")) throw Error("Inspecciona y verifica primero; introduce --reviewed-version con updateTime exacto.");
  if (action === "--inspect" && options["--reviewed-version"]) throw Error("No se usa reviewed-version al inspeccionar.");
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
async function run(options, request) {
  const {uid,town,action} = options;
  const application = await request(URL+ROOT+"/solicitudesComerciales/"+uid+":"+town);
  validate(application,uid,town);
  if (action === "--inspect") return {
    municipio:town, nombre:str(application,"nombre"), direccion:str(application,"direccion"),
    categoria:str(application,"categoriaId"), contactoPrivado:str(application,"contactoEmail"),
    estado:str(application,"estado"), updateTime:application.updateTime
  };
  const writes = buildWrites(application,options);
  if (action === "--approve") {
    const municipality = await request(URL+ROOT+"/municipios/"+town);
    if (municipality.fields?.activo?.booleanValue !== true) throw Error("Municipio inactivo.");
    const profile = await request(URL+ROOT+"/usuarios/"+uid);
    if (profile.name !== ROOT+"/usuarios/"+uid) throw Error("Perfil inexistente.");
    // IAM-authorized Firebase Auth lookup, not a client assertion.
    const auth = await request("https://identitytoolkit.googleapis.com/v1/projects/"+PROJECT+"/accounts:lookup",
      {localId:[uid]});
    const user = auth.users?.find(u=>u.localId===uid);
    if (!user || user.disabled===true || user.emailVerified!==true || user.email!==str(application,"contactoEmail"))
      throw Error("La cuenta ya no cumple los requisitos de verificación.");
  }
  const result = await request(URL+DB+"/documents:commit",{writes});
  if (!Array.isArray(result.writeResults) || result.writeResults.length !== writes.length)
    throw Error("No se pudo confirmar la decisión. Inspecciona antes de reintentar.");
  const confirmed = await request(URL+application.name);
  const expected = action==="--approve"?"aprobado":"rechazado";
  if (str(confirmed,"estado") !== expected) throw Error("No se pudo confirmar el estado. Inspecciona.");
  if (expected==="aprobado") {
    const shop = await request(URL+writes[1].update.name);
    const member = await request(URL+writes[2].update.name);
    if (str(shop,"estado")!=="borrador" || str(member,"estado")!=="aprobado" ||
        str(member,"comercioId")!==str(confirmed,"comercioId")) throw Error("Revisión de los documentos necesaria.");
  }
  return {estado:expected, verificado:true, publicado:false};
}
async function main() {
  const options = parse(process.argv.slice(2));
  const token = process.env.PIKIEW_ACCESS_TOKEN;
  if (!token) throw Error("Falta token temporal IAM de Dev.");
  const request = async (url, body) => {
    const response = await fetch(url,{method:body?"POST":"GET",
      headers:{Authorization:"Bearer "+token,"Content-Type":"application/json"},
      ...(body?{body:JSON.stringify(body)}:{}),signal:AbortSignal.timeout(30000)});
    if (!response.ok) throw Error("Operación de API no confirmada (HTTP "+response.status+"). Inspecciona antes de reintentar.");
    return response.json();
  };
  console.log(JSON.stringify(await run(options,request),null,2));
}
module.exports={parse,buildWrites,run,ROOT,PROJECT};
if(require.main===module) main().catch(e=>{ console.error(e.message); process.exitCode=1; });
