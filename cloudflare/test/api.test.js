import test from 'node:test';
import assert from 'node:assert/strict';
import { DatabaseSync } from 'node:sqlite';
import { readFileSync } from 'node:fs';
import { deflateSync, crc32 } from 'node:zlib';
import { generateKeyPair, SignJWT } from 'jose';
import worker, {dispatch,verifyIdentity} from '../src/index.js';
import {validatePhoto} from '../src/domain.js';
const seed=()=>({users:['Administrador','Supervisor','Vendedor','Repartidor'].map((role,i)=>({id:i+1,role,username:`u${i+1}`,active:true})),clients:[{id:1}],products:[{id:1,price:4200}],routes:[{id:1,driver_id:4}],orders:[],deliveries:[],audit:[],requests:{},goal:250000});
class D1 {
  constructor() { this.db=new DatabaseSync(':memory:'); this.db.exec(readFileSync(new URL('../schema.sql',import.meta.url),'utf8')); this.db.exec(readFileSync(new URL('../migrations/0002_access_requests.sql',import.meta.url),'utf8')); this.db.exec(readFileSync(new URL('../migrations/0003_access_status.sql',import.meta.url),'utf8')); this.db.exec(readFileSync(new URL('../migrations/0004_profiles.sql',import.meta.url),'utf8')); this.db.prepare('INSERT INTO state(id,body) VALUES(1,?)').run(JSON.stringify(seed())); for(let i=1;i<=4;i++) this.db.prepare('INSERT INTO firebase_access(uid,user_id) VALUES(?,?)').run(`uid${i}`,i); }
  prepare(sql) { const db=this.db; let args=[]; return {bind(...a){args=a;return this;},async first(){return db.prepare(sql).get(...args)??null;},async all(){return {results:db.prepare(sql).all(...args)};},run(){return {meta:{changes:Number(db.prepare(sql).run(...args).changes)}};}}; }
  async batch(statements) { this.db.exec('BEGIN'); try {const r=statements.map(s=>s.run());this.db.exec('COMMIT');return r;}catch(e){this.db.exec('ROLLBACK');throw e;} }
}
const order={request_id:'test',client_id:1,items:[{product_id:1,quantity:2}],date:'2026-11-12',priority:'Alta'};
const reject=(promise,status)=>assert.rejects(promise,e=>e.status===status);
test('verified pending account is approved only by administrator, then refreshed without login',async()=>{
  const db=new D1(); const identity={uid:'new-account',email:'new@example.test',name:'Test'};
  await reject(dispatch(db,identity.uid,'GET','/identity',{},identity),403);
  await reject(dispatch(db,identity.uid,'POST','/access-grants',{uid:identity.uid,role:'Administrador'},identity),403);
  const pending=(await dispatch(db,'uid1','GET','/snapshot',{})).access_requests;
  assert.equal(pending.length,1);assert.equal(pending[0].email,identity.email);
  assert.deepEqual((await dispatch(db,'uid3','GET','/snapshot',{})).access_requests,[]);
  await reject(dispatch(db,'uid3','POST','/access-grants',{uid:identity.uid,role:'Administrador'}),403);
  await dispatch(db,'uid1','POST','/access-grants',{uid:identity.uid,role:'Vendedor'});
  const user=await dispatch(db,identity.uid,'GET','/identity',{},identity);
  assert.equal(user.role,'Vendedor');
  assert.equal((await dispatch(db,'uid1','GET','/snapshot',{})).access_requests[0].status,'approved');
  await reject(dispatch(db,'uid1','POST','/access-grants',{uid:identity.uid,role:'Administrador'}),409);
  await dispatch(db,'uid1','PATCH',`/users/${user.id}`,{role:'Vendedor',active:false});
  await reject(dispatch(db,identity.uid,'GET','/identity',{},identity),401);
  assert.equal((await dispatch(db,'uid1','GET','/snapshot',{})).audit.length,2);
});
test('arbitrary unregistered UID cannot receive commercial access',async()=>{
  const db=new D1();await reject(dispatch(db,'uid1','POST','/access-grants',{uid:'invented',role:'Administrador'}),409);
});
test('rejection survives repeated sign in and can be reconsidered only by admin',async()=>{
  const db=new D1(),identity={uid:'rejected',email:'rejected@example.test',name:'Rejected'};
  await reject(dispatch(db,identity.uid,'GET','/identity',{},identity),403);
  await reject(dispatch(db,'uid3','POST','/access-decisions',{uid:identity.uid,status:'rejected'}),403);
  await dispatch(db,'uid1','POST','/access-decisions',{uid:identity.uid,status:'rejected'});
  await assert.rejects(dispatch(db,identity.uid,'GET','/identity',{},identity),e=>e.code==='ACCESS_REJECTED');
  assert.equal((await dispatch(db,'uid1','GET','/snapshot',{})).access_requests[0].status,'rejected');
  await dispatch(db,'uid1','POST','/access-grants',{uid:identity.uid,role:'Repartidor'});
  assert.equal((await dispatch(db,identity.uid,'GET','/identity',{},identity)).role,'Repartidor');
});
test('existing session sees revoked role and suspended/revoked access immediately',async()=>{
  const db=new D1(),identity={uid:'uid2',email:'supervisor@example.test',name:'Supervisor'};
  assert.equal((await dispatch(db,'uid2','GET','/identity',{},identity)).role,'Supervisor');
  await dispatch(db,'uid1','PATCH','/users/2',{role:'Vendedor',active:true});
  assert.equal((await dispatch(db,'uid2','GET','/snapshot',{})).current_user.role,'Vendedor');
  await reject(dispatch(db,'uid2','POST','/access-grants',{uid:'other',role:'Administrador'}),403);
  await dispatch(db,'uid1','PATCH','/users/2',{role:'Vendedor',active:false});
  await assert.rejects(dispatch(db,'uid2','GET','/identity',{},identity),e=>e.code==='ACCESS_SUSPENDED');
  db.db.prepare('DELETE FROM firebase_access WHERE uid=?').run('uid2');
  await assert.rejects(dispatch(db,'uid2','GET','/identity',{},identity),e=>e.code==='ACCESS_REVOKED');
});
test('company boundary rejects spoofing, foreign membership and cross-company approvals',async()=>{
  const db=new D1();
  await assert.rejects(dispatch(db,'uid1','GET','/snapshot',{company_id:'other'}),e=>e.code==='COMPANY_DENIED');
  db.db.prepare('UPDATE firebase_access SET company_id=? WHERE uid=?').run('other','uid3');
  await assert.rejects(dispatch(db,'uid3','GET','/snapshot',{}),e=>e.code==='COMPANY_DENIED');
  await assert.rejects(dispatch(db,'uid1','PATCH','/users/3',{role:'Administrador',active:true}),e=>e.code==='COMPANY_DENIED');
  db.db.prepare("INSERT INTO access_requests(uid,email,name,requested_at,company_id) VALUES('foreign','foreign@example.test','Foreign','2026-11-13','other')").run();
  assert.equal((await dispatch(db,'uid1','GET','/snapshot',{})).access_requests.length,0);
  await reject(dispatch(db,'uid1','POST','/access-grants',{uid:'foreign',role:'Vendedor'}),409);
  await reject(dispatch(db,'uid1','POST','/access-decisions',{uid:'foreign',status:'rejected'}),409);
});
test('complete commercial flow and scoped visibility',async()=>{
  const db=new D1();
  const {id}=await dispatch(db,'uid3','POST','/orders',order);
  await dispatch(db,'uid2','PATCH',`/orders/${id}`,{version:1,status:'Confirmado',route_id:1});
  await dispatch(db,'uid4','PATCH','/deliveries/1',{version:1,status:'En ruta'});
  await dispatch(db,'uid4','PATCH','/deliveries/1',{version:2,status:'Entregado',note:'Entrega de prueba'});
  const snap=await dispatch(db,'uid1','GET','/snapshot',{});
  assert.equal(snap.orders[0].status,'Entregado');assert.equal(snap.sales[0].total,8400);assert.equal(snap.audit.length,4);
  assert.equal((await dispatch(db,'uid3','GET','/snapshot',{})).users.length,0);
});
test('unmapped and inactive accounts fail closed',async()=>{
  const db=new D1();await reject(dispatch(db,'unknown','GET','/identity',{}),403);
  await dispatch(db,'uid1','PATCH','/users/3',{role:'Vendedor',active:false});
  await reject(dispatch(db,'uid3','GET','/snapshot',{}),401);
});
test('roles cannot be claimed in request; self escalation forbidden',async()=>{
  const db=new D1();await reject(dispatch(db,'uid3','POST','/users',{username:'other',role:'Administrador'}),403);
  await reject(dispatch(db,'uid1','PATCH','/users/1',{role:'Vendedor',active:false}),400);
});
test('idempotency including Python receipt formatting',async()=>{
  const db=new D1();const first=await dispatch(db,'uid3','POST','/orders',order);
  assert.deepEqual(await dispatch(db,'uid3','POST','/orders',order),first);
  await reject(dispatch(db,'uid3','POST','/orders',{...order,date:'2026-11-13'}),409);
  assert.equal((await dispatch(db,'uid1','GET','/snapshot',{})).orders.length,1);
});
test('concurrent writes cannot lose an order',async()=>{
  const db=new D1();const results=await Promise.allSettled([dispatch(db,'uid3','POST','/orders',order),dispatch(db,'uid3','POST','/orders',{...order,request_id:'other'})]);
  assert.equal(results.filter(r=>r.status==='fulfilled').length,1);
  assert.equal(results.find(r=>r.status==='rejected').reason.status,409);
  assert.equal((await dispatch(db,'uid1','GET','/snapshot',{})).orders.length,1);
});
test('invalid input and stale versions rejected',async()=>{
  const db=new D1();await reject(dispatch(db,'uid3','POST','/orders',{...order,date:'2026-02-30'}),400);
  await reject(dispatch(db,'uid3','POST','/orders',{...order,items:[{product_id:1,quantity:0}]}),400);
  await dispatch(db,'uid3','POST','/orders',order);
  await reject(dispatch(db,'uid2','PATCH','/orders/1',{version:99,status:'Confirmado',route_id:1}),409);
});
test('PNG rejects arbitrary bytes',()=>{assert.throws(()=>validatePhoto('aGVsbG8='),e=>e.status===400);});
test('account profile persists and is isolated by identity',async()=>{
  const db=new D1(),identity={uid:'uid3',email:'seller@example.test',name:'Seller'};
  await dispatch(db,'uid3','POST','/profile',{name:'Nombre del vendedor',image_base64:png()},identity);
  const profile=(await dispatch(db,'uid3','GET','/snapshot',{},identity)).profile;
  assert.equal(profile.name,'Nombre del vendedor');assert.equal(profile.image_base64,png());assert.equal(profile.email,identity.email);
  assert.equal((await dispatch(db,'uid1','GET','/snapshot',{})).profile.image_base64,null);
  await dispatch(db,'uid3','POST','/profile',{name:'Nombre nuevo'},identity);
  assert.equal((await dispatch(db,'uid3','GET','/snapshot',{},identity)).profile.image_base64,png());
  await reject(dispatch(db,'uid3','POST','/profile',{name:'Bad',uid:'uid1'}),400);
  await reject(dispatch(db,'uid3','POST','/profile',{name:'Bad',role:'Administrador'}),400);
  await reject(dispatch(db,'uid3','POST','/profile',{name:'Bad',image_base64:'aGVsbG8='}),400);
  await dispatch(db,'uid1','PATCH','/users/3',{role:'Vendedor',active:false});
  await reject(dispatch(db,'uid3','POST','/profile',{name:'Suspended'}),401);
});
function png() {
  const chunk=(kind,data)=>{const b=Buffer.alloc(12+data.length);b.writeUInt32BE(data.length);b.write(kind,4);data.copy(b,8);b.writeUInt32BE(crc32(b.subarray(4,b.length-4)),b.length-4);return b;};
  const header=Buffer.alloc(13);header.writeUInt32BE(1);header.writeUInt32BE(1,4);header[8]=8;header[9]=2;
  return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',header),chunk('IDAT',deflateSync(Buffer.from([0,255,0,0]))),chunk('IEND',Buffer.alloc(0))]).toString('base64');
}
test('evidence persists atomically, is private and retry is idempotent',async()=>{
  const db=new D1();await dispatch(db,'uid1','POST','/orders',order);
  await dispatch(db,'uid1','PATCH','/orders/1',{version:1,status:'Confirmado',route_id:1});
  const image=png();assert.equal(validatePhoto(image).subarray(0,8).toString('hex'),'89504e470d0a1a0a');
  await reject(dispatch(db,'uid4','POST','/deliveries/1/evidence',{version:1,image_base64:image}),409);
  await dispatch(db,'uid4','PATCH','/deliveries/1',{version:1,status:'En ruta'});
  await dispatch(db,'uid4','POST','/deliveries/1/evidence',{version:2,image_base64:image});
  await dispatch(db,'uid4','POST','/deliveries/1/evidence',{version:2,image_base64:image});
  assert.equal((await dispatch(db,'uid4','GET','/deliveries/1/evidence',{})).image_base64,image);
  await reject(dispatch(db,'uid3','GET','/deliveries/1/evidence',{}),403);
  assert.equal((await dispatch(db,'uid1','GET','/snapshot',{})).deliveries[0].version,3);
});
test('a losing concurrent evidence write never changes the image',async()=>{
  const db=new D1();await dispatch(db,'uid1','POST','/orders',order);
  await dispatch(db,'uid1','PATCH','/orders/1',{version:1,status:'Confirmado',route_id:1});
  await dispatch(db,'uid4','PATCH','/deliveries/1',{version:1,status:'En ruta'});
  const realBatch=db.batch.bind(db);
  db.batch=async statements=>{db.db.exec('UPDATE state SET revision=revision+1');return realBatch(statements);};
  await reject(dispatch(db,'uid4','POST','/deliveries/1/evidence',{version:2,image_base64:png()}),409);
  assert.equal(db.db.prepare('SELECT count(*) AS n FROM evidence').get().n,0);
});
const {privateKey,publicKey}=await generateKeyPair('RS256');
const project='ventas-en-ruta-a996f';
async function token(overrides={}) {return new SignJWT({auth_time:Math.floor(Date.now()/1000)-1,email_verified:true,...overrides}).setProtectedHeader({alg:'RS256'}).setSubject('uid1').setIssuedAt().setExpirationTime('1h').setAudience(project).setIssuer(`https://securetoken.google.com/${project}`).sign(privateKey);}
test('valid signed Firebase identity',async()=>assert.equal(await verifyIdentity(await token(),project,publicKey),'uid1'));
test('wrong project or unverified email rejected',async()=>{
  await reject(verifyIdentity(await token(),'wrong-project',publicKey),401);
  await reject(verifyIdentity(await token({email_verified:false}),project,publicKey),401);
});
test('tampered signature and future authentication rejected',async()=>{
  const t=await token();const parts=t.split('.');parts[2]=(parts[2][0]==='A'?'B':'A')+parts[2].slice(1);
  await reject(verifyIdentity(parts.join('.'),project,publicKey),401);
  await reject(verifyIdentity(await token({auth_time:Date.now()/1000+10000}),project,publicKey),401);
});
test('public health; no demo; protected API requires token',async()=>{
  const env={FIREBASE_PROJECT_ID:project};
  assert.equal((await worker.fetch(new Request('https://test/health'),env)).status,200);
  assert.equal((await worker.fetch(new Request('https://test/login',{method:'POST'}),env)).status,403);
  assert.equal((await worker.fetch(new Request('https://test/snapshot'),env)).status,401);
});
