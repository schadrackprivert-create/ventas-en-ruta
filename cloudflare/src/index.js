import { createRemoteJWKSet, jwtVerify } from 'jose';
import { ApiError, mutate, publicUser, snapshot, validatePhoto } from './domain.js';

const keys = createRemoteJWKSet(new URL('https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com'));
export async function verifyIdentity(token, project, resolver=keys, detailed=false) {
  if(!token||token.length>16384) throw new ApiError(401,'Sesión inválida. Vuelve a iniciar sesión.');
  try {
    const {payload:p}=await jwtVerify(token,resolver,{algorithms:['RS256'],audience:project,issuer:`https://securetoken.google.com/${project}`,requiredClaims:['sub','exp','iat','auth_time','email_verified']});
    const now=Date.now()/1000;
    if(typeof p.sub!=='string'||!p.sub.length||p.sub.length>128||p.email_verified!==true||
       !Number.isFinite(p.iat)||!Number.isFinite(p.auth_time)||p.iat>now||p.auth_time>now||p.auth_time<0||p.exp<=p.iat) throw Error();
    return detailed ? {uid:p.sub,email:typeof p.email==='string'?p.email.slice(0,254):'',name:typeof p.name==='string'?p.name.slice(0,100):''} : p.sub;
  } catch(e) {
    if(e.code==='ERR_JWKS_TIMEOUT'||e instanceof TypeError) throw new ApiError(503,'No se pudo verificar la identidad. Inténtalo más tarde.');
    throw new ApiError(401,'Cuenta no verificada o sesión inválida. Vuelve a iniciar sesión.');
  }
}
async function readBody(request,limit) {
  if(!request.body) return {};
  const reader=request.body.getReader(),chunks=[]; let size=0;
  while(true) {
    const {done,value}=await reader.read(); if(done) break;
    size+=value.byteLength;
    if(size>limit) { await reader.cancel(); throw new ApiError(413,'Solicitud demasiado grande'); }
    chunks.push(value);
  }
  if(!size) return {};
  try {
    const body=JSON.parse(Buffer.concat(chunks).toString('utf8'));
    if(!body||Array.isArray(body)||typeof body!=='object') throw Error();
    return body;
  } catch { throw new ApiError(400,'Se requiere un objeto JSON válido'); }
}
export async function dispatch(db,uid,method,path,body,identity=null,company='ventas-en-ruta',companyName='Ventas en Ruta') {
  if(body.company_id!==undefined && body.company_id!==company) throw new ApiError(403,'No tienes acceso a esa empresa','COMPANY_DENIED');
  // One consistent read of the access mapping and state; no isolate-local state cache.
  const row=await db.prepare('SELECT s.body,s.revision,a.user_id,a.company_id AS access_company FROM state s LEFT JOIN firebase_access a ON a.uid=? WHERE s.id=1 AND s.company_id=?').bind(uid,company).first();
  if(!row) throw new ApiError(503,'Base comercial pendiente de configurar');
  if(row.user_id!=null && row.access_company!==company) throw new ApiError(403,'Tu cuenta no pertenece a esta empresa','COMPANY_DENIED');
  if(row.user_id==null) {
    if(identity && method==='GET' && path==='/identity') await db.prepare('INSERT INTO access_requests(uid,email,name,requested_at,company_id,company_name) VALUES(?,?,?,?,?,?) ON CONFLICT(uid) DO UPDATE SET email=excluded.email,name=excluded.name WHERE access_requests.company_id=excluded.company_id').bind(uid,identity.email,identity.name,new Date().toISOString(),company,companyName).run();
    const request=await db.prepare('SELECT status,company_id FROM access_requests WHERE uid=?').bind(uid).first();
    if(request && request.company_id!==company) throw new ApiError(403,'Tu solicitud pertenece a otra empresa','COMPANY_DENIED');
    if(request?.status==='rejected') throw new ApiError(403,'Tu solicitud fue rechazada. Contacta al administrador de tu empresa.','ACCESS_REJECTED');
    if(request?.status==='approved') throw new ApiError(403,'Tu acceso fue revocado. Contacta al administrador.','ACCESS_REVOKED');
    throw new ApiError(403,'Tu solicitud está pendiente. Un administrador debe aprobar tu acceso; después vuelve a comprobarlo.','ACCESS_PENDING');
  }
  const data=JSON.parse(row.body),user=data.users.find(u=>u.id===row.user_id);
  if(!user?.active) throw new ApiError(401,'Tu cuenta está suspendida. Contacta al administrador.','ACCESS_SUSPENDED');
  if(method==='POST'&&path==='/profile') {
    const name=typeof body.name==='string'?body.name.trim():'';
    if(name.length<2||name.length>100||/[\u0000-\u001f]/.test(name)) throw new ApiError(400,'Escribe un nombre de 2 a 100 caracteres');
    if(Object.keys(body).some(k=>!['name','image_base64'].includes(k))) throw new ApiError(400,'Solo puedes modificar tu nombre y fotografía');
    if(body.image_base64!==undefined && body.image_base64!==null) validatePhoto(body.image_base64);
    const previous=await db.prepare('SELECT image_base64 FROM account_profiles WHERE uid=? AND company_id=?').bind(uid,company).first();
    const image=body.image_base64===undefined?(previous?.image_base64??null):body.image_base64;
    await db.prepare('INSERT INTO account_profiles(uid,company_id,name,image_base64,updated_at) VALUES(?,?,?,?,?) ON CONFLICT(uid) DO UPDATE SET name=excluded.name,image_base64=excluded.image_base64,updated_at=excluded.updated_at WHERE account_profiles.company_id=excluded.company_id').bind(uid,company,name,image,new Date().toISOString()).run();
    return {ok:true};
  }
  if(identity && method==='GET'&&path==='/identity') await db.prepare("INSERT INTO access_requests(uid,email,name,requested_at,status,company_id,company_name) VALUES(?,?,?,?,'approved',?,?) ON CONFLICT(uid) DO UPDATE SET email=excluded.email,name=excluded.name,status='approved' WHERE access_requests.company_id=excluded.company_id").bind(uid,identity.email,identity.name,new Date().toISOString(),company,companyName).run();
  if(method==='GET'&&path==='/identity') return {...publicUser(user),company_id:company};
  if(method==='GET'&&path==='/snapshot') {
    const result=snapshot(data,user);
    result.current_user=publicUser(user);
    const profile=await db.prepare('SELECT name,image_base64,updated_at FROM account_profiles WHERE uid=? AND company_id=?').bind(uid,company).first();
    result.profile={name:profile?.name||identity?.name||user.username,email:identity?.email||'',image_base64:profile?.image_base64??null,company_name:companyName};
    result.access_requests=user.role==='Administrador' ? (await db.prepare('SELECT r.*,a.user_id FROM access_requests r LEFT JOIN firebase_access a ON a.uid=r.uid AND a.company_id=r.company_id WHERE r.company_id=? ORDER BY CASE r.status WHEN \'pending\' THEN 0 ELSE 1 END, r.requested_at DESC LIMIT 100').bind(company).all()).results.map(r=>({...r,status:r.user_id!=null?(data.users.find(u=>u.id===r.user_id)?.active?'approved':'suspended'):r.status})) : [];
    return result;
  }
  if(method==='POST'&&path==='/logout') return {ok:true};
  const photo=/^\/deliveries\/(\d+)\/evidence$/.exec(path);
  let old;
  if(photo) {
    const id=Number(photo[1]);
    if(!snapshot(data,user).deliveries.some(d=>d.id===id)) throw new ApiError(403,'No tienes acceso a esta entrega');
    old=await db.prepare('SELECT image_base64,digest FROM evidence WHERE delivery_id=?').bind(id).first();
    if(method==='GET') {
      if(!old) throw new ApiError(404,'Esta entrega no tiene foto');
      return {image_base64:old.image_base64,mime_type:'image/png'};
    }
  }
  let change,grant,decision;
  if(method==='PATCH'&&/^\/users\/\d+$/.test(path)) {
    const target=Number(path.split('/')[2]);
    const targetAccess=await db.prepare('SELECT company_id FROM firebase_access WHERE user_id=?').bind(target).first();
    if(targetAccess && targetAccess.company_id!==company) throw new ApiError(403,'El usuario pertenece a otra empresa','COMPANY_DENIED');
  }
  if(method==='POST'&&path==='/access-decisions') {
    if(user.role!=='Administrador') throw new ApiError(403,'Solo el administrador puede decidir solicitudes');
    if(body.uid===uid) throw new ApiError(400,'No puedes modificar tu propio acceso');
    if(body.status!=='rejected'||typeof body.uid!=='string') throw new ApiError(400,'Decisión inválida');
    const pending=await db.prepare("SELECT uid FROM access_requests WHERE uid=? AND company_id=? AND status IN ('pending','rejected') AND uid NOT IN (SELECT uid FROM firebase_access)").bind(body.uid,company).first();
    if(!pending) throw new ApiError(409,'Solicitud inexistente o ya aprobada; usa Suspender para una cuenta aprobada');
    decision={uid:body.uid,status:'rejected'};
    data.audit.push({order_id:0,event:'Solicitud rechazada',actor:user.username,date:new Date().toISOString(),note:body.uid});
    change={result:{ok:true}};
  } else
  if(method==='POST'&&path==='/access-grants') {
    if(user.role!=='Administrador') throw new ApiError(403,'Solo el administrador puede aprobar accesos');
    if(typeof body.uid!=='string'||!['Administrador','Supervisor','Vendedor','Repartidor'].includes(body.role)) throw new ApiError(400,'Selecciona una solicitud y un rol válido');
    if(body.uid===uid) throw new ApiError(400,'No puedes aprobarte a ti mismo');
    const pending=await db.prepare("SELECT uid,email,name FROM access_requests WHERE uid=? AND company_id=? AND status IN ('pending','rejected') AND uid NOT IN (SELECT uid FROM firebase_access)").bind(body.uid,company).first();
    if(!pending) throw new ApiError(409,'La solicitud ya fue resuelta o no existe');
    const id=data.users.reduce((n,u)=>Math.max(n,u.id),0)+1;
    data.users.push({id,username:pending.email||pending.name||`cuenta${id}`,role:body.role,active:true});
    data.audit.push({order_id:0,event:`Acceso aprobado: ${pending.email||pending.uid} · ${body.role}`,actor:user.username,date:new Date().toISOString(),note:''});
    grant={uid:pending.uid,id}; decision={uid:pending.uid,status:'approved'}; change={result:{ok:true}};
  } else change=await mutate(data,method,path,body,user,old);
  const {result,evidence}=change;
  const serialized=JSON.stringify(data);
  if(Buffer.byteLength(serialized)>1500000) throw new ApiError(507,'Capacidad del módulo académico alcanzada. Contacta al administrador.');
  const commit=crypto.randomUUID();
  const statements=[db.prepare('UPDATE state SET body=?,revision=revision+1,commit_id=? WHERE id=1 AND revision=? AND EXISTS(SELECT 1 FROM firebase_access WHERE uid=? AND user_id=?)').bind(serialized,commit,row.revision,uid,user.id)];
  // D1 batch is transactional. A unique commit marker prevents an evidence write
  // when another request won the optimistic concurrency check.
  if(evidence) statements.push(db.prepare('INSERT OR REPLACE INTO evidence(delivery_id,image_base64,digest) SELECT ?,?,? FROM state WHERE id=1 AND commit_id=?').bind(evidence.id,evidence.image,evidence.digest,commit));
  if(grant) {
    statements.push(db.prepare('INSERT INTO firebase_access(uid,user_id,company_id) SELECT ?,?,? FROM state WHERE id=1 AND commit_id=?').bind(grant.uid,grant.id,company,commit));
  }
  if(decision) statements.push(db.prepare('UPDATE access_requests SET status=?,decided_at=? WHERE uid=? AND company_id=? AND EXISTS(SELECT 1 FROM state WHERE id=1 AND commit_id=?)').bind(decision.status,new Date().toISOString(),decision.uid,company,commit));
  const results=await db.batch(statements);
  if(results[0].meta.changes!==1) throw new ApiError(409,'El registro cambió. Actualiza e intenta nuevamente');
  return result;
}
export default {
  async fetch(request,env) {
    let status=200,result;
    try {
      const path=new URL(request.url).pathname;
      if(request.method==='GET'&&path==='/health') result={status:'ok'};
      else {
        if(path==='/login') throw new ApiError(403,'El acceso de demostración está deshabilitado. Usa tu cuenta Firebase.');
        if(!['GET','POST','PATCH'].includes(request.method)) throw new ApiError(405,'Método no permitido');
        const auth=request.headers.get('Authorization')??'';
        const identity=await verifyIdentity(auth.startsWith('Bearer ')?auth.slice(7):'',env.FIREBASE_PROJECT_ID,keys,true);
        const body=await readBody(request,(path==='/profile'||/^\/deliveries\/\d+\/evidence$/.test(path))?360000:65536);
        result=await dispatch(env.DB,identity.uid,request.method,path,body,identity,env.COMPANY_ID||'ventas-en-ruta',env.COMPANY_NAME||'Ventas en Ruta');
      }
    } catch(e) { status=e instanceof ApiError?e.status:500; result={error:e instanceof ApiError?e.message:'Error interno del servidor',code:e instanceof ApiError?e.code:'INTERNAL_ERROR'}; }
    return Response.json(result,{status,headers:{'Cache-Control':'no-store','X-Content-Type-Options':'nosniff','Strict-Transport-Security':'max-age=31536000'}});
  }
};
