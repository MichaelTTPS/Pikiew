"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const {parse, buildWrites, run, makeRequest, ROOT, PROJECT} = require("./review-dev-business.cjs");
const uid="test-user",town="orduna",version="2026-12-30T12:00:00.123456Z";
const sv=v=>({stringValue:v});
const doc={name:ROOT+"/solicitudesComerciales/"+uid+":"+town,updateTime:version,fields:{
  uid:sv(uid),municipioId:sv(town),nombre:sv("DEMO Comercio"),direccion:sv("Dirección ficticia"),
  categoriaId:sv("otros"),contactoEmail:sv("demo@example.test"),estado:sv("pendiente"),
  declaracionTitular:{booleanValue:true},creadoEn:{timestampValue:version},actualizadoEn:{timestampValue:version}
}};
const opts={action:"--approve",uid,town,version};
test("project fixed, mandatory reviewed version and safe IDs",()=>{
  assert.throws(()=>parse(["--approve","--project",PROJECT,"--uid",uid,"--town",town]));
  assert.throws(()=>parse(["--inspect","--project","pikiew","--uid",uid,"--town",town]));
  assert.throws(()=>parse(["--inspect","--project",PROJECT,"--uid","a/b","--town",town]));
  assert.equal(parse(["--approve","--project",PROJECT,"--uid",uid,"--town",town,"--reviewed-version",version]).version,version);
});
test("atomic approval creates only draft and private membership, version guarded",()=>{
  const writes=buildWrites(doc,opts);
  assert.equal(writes.length,3);
  assert.deepEqual(writes[0].currentDocument,{updateTime:version});
  assert.equal(writes[1].update.fields.estado.stringValue,"borrador");
  assert.deepEqual(writes[1].currentDocument,{exists:false});
  assert.deepEqual(writes[2].currentDocument,{exists:false});
  assert.equal(writes[2].update.fields.comercioId.stringValue,writes[0].update.fields.comercioId.stringValue);
  assert.ok(!JSON.stringify(writes[1]).includes("demo@example.test"));
  assert.ok(!Object.hasOwn(writes[1].update.fields,"uid"));
  assert.throws(()=>buildWrites(doc,{...opts,version:"other"}));
  assert.throws(()=>buildWrites({...doc,fields:{...doc.fields,estado:sv("aprobado")}},opts));
});
test("rejection creates no shop or membership",()=>{
  const writes=buildWrites(doc,{...opts,action:"--reject"});
  assert.equal(writes.length,1);
  assert.equal(writes[0].update.fields.estado.stringValue,"rechazado");
});
test("inspect does not mutate, unverified Auth aborts before commit",async()=>{
  let calls=[];
  const request=async(url,body)=>{
    calls.push([url,body]);
    if(url.includes("solicitudesComerciales"))return doc;
    if(url.includes("/municipios/"))return {fields:{activo:{booleanValue:true}}};
    if(url.includes("/usuarios/"))return {name:ROOT+"/usuarios/"+uid};
    if(url.includes("accounts:lookup"))return {users:[{localId:uid,email:"demo@example.test",emailVerified:false}]};
    throw Error("Unexpected request");
  };
  assert.equal((await run({...opts,action:"--inspect"},request)).estado,"pendiente");
  assert.equal(calls.length,1);
  await assert.rejects(run(opts,request),/verificación/);
  assert.ok(!calls.some(([url])=>url.includes(":commit")));
});
test("verified Auth approval confirms all three documents",async()=>{
  let writes, count=0;
  const request=async(url,body)=>{
    if(url.includes(":commit")) { writes=body.writes; return {writeResults:[{},{},{}]}; }
    if(url.includes("solicitudesComerciales")) {
      count++; return count===1?doc:{...doc,fields:{...doc.fields,...writes[0].update.fields}};
    }
    if(url.includes("/comercios/"))return writes[1].update;
    if(url.includes("/comercioMiembros/"))return writes[2].update;
    if(url.includes("/municipios/"))return {fields:{activo:{booleanValue:true}}};
    if(url.includes("/usuarios/"))return {name:ROOT+"/usuarios/"+uid};
    if(url.includes("accounts:lookup"))return {users:[{localId:uid,email:"demo@example.test",emailVerified:true}]};
    throw Error("Unexpected request");
  };
  assert.deepEqual(await run(opts,request),{estado:"aprobado",verificado:true,publicado:false});
});

test("read-only check validates pending request without commit",async()=>{
  const calls=[];
  const request = async (url,body) => {
    calls.push([url,body]);
    if(url.includes("solicitudesComerciales"))return doc;
    if(url.includes("/municipios/"))return {fields:{activo:{booleanValue:true}}};
    if(url.includes("/usuarios/"))return {name:ROOT+"/usuarios/"+uid};
    if(url.includes("accounts:lookup"))return {users:[{localId:uid,email:"demo@example.test",emailVerified:true}]};
    throw Error("Unexpected request");
  };
  assert.deepEqual(await run({...opts,action:"--check"},request),
    {estado:"pendiente",cuentaVerificada:true,listoParaRevision:true,updateTime:version});
  assert.equal(calls.length,4);
  assert.ok(calls.every(([url])=>!url.includes(":commit")));
  assert.equal(parse(["--check","--project",PROJECT,"--uid",uid,"--town",town]).action,"--check");
});
test("approved check verifies stored draft and membership without writes",async()=>{
  const writes=buildWrites(doc,opts);
  const approved={...doc,fields:{...doc.fields,...writes[0].update.fields}};
  let calls=0;
  const request=async(url,body)=>{
    calls++; assert.equal(body,undefined);
    if(url.includes("solicitudesComerciales"))return approved;
    if(url.includes("/comercios/"))return writes[1].update;
    if(url.includes("/comercioMiembros/"))return writes[2].update;
    throw Error("Unexpected request");
  };
  assert.deepEqual(await run({...opts,action:"--check"},request),{estado:"aprobado",verificado:true,publicado:false});
  assert.equal(calls,3);
  await assert.rejects(run({...opts,action:"--check"},async(url,body)=>{
    const value=await request(url,body);
    return url.includes("/comercioMiembros/")?{...value,fields:{...value.fields,permiso:sv("otro")}}:value;
  }),/Revisión/);
});
test("auth request uses fixed Dev quota project and sanitizes forbidden error",async()=>{
  const request=makeRequest("secret-token",async(url,options)=>{
    assert.equal(options.headers["x-goog-user-project"],PROJECT);
    assert.equal(options.headers.Authorization,"Bearer secret-token");
    return {ok:false,status:403,json:async()=>({error:{
      message:"secret-token and private email",
      details:[{"@type":"type.googleapis.com/google.rpc.ErrorInfo",reason:"SERVICE_DISABLED"}]
    }})};
  });
  await assert.rejects(request("https://identitytoolkit.googleapis.com/v1/projects/"+PROJECT+"/accounts:lookup",{localId:[uid]}),e=>{
    assert.match(e.message,/Firebase Authentication.*HTTP 403.*SERVICE_DISABLED/);
    assert.ok(!e.message.includes("secret-token")&&!e.message.includes("private email"));
    return true;
  });
});
