import { inflateSync } from 'node:zlib';
export class ApiError extends Error {
  constructor(status, message, code='REQUEST_ERROR') { super(message); this.status = status; this.code=code; }
}
const fail = (status, message) => { throw new ApiError(status, message); };
export const roles = ['Administrador','Supervisor','Vendedor','Repartidor'];
const allow = (u, r) => { if (!r.includes(u.role)) fail(403,'Tu rol no permite esta operación'); };
const find = (d, kind, id) => d[kind].find(x => x.id === id) ?? fail(404,'Registro no encontrado');
const nextId = rows => rows.reduce((n,x)=>Math.max(n,x.id),0)+1;
export const publicUser = u => ({id:u.id,username:u.username,role:u.role,active:u.active});
const canonical = x => JSON.stringify(x, function(k,v) {
  return v && !Array.isArray(v) && typeof v === 'object' ? Object.fromEntries(Object.entries(v).sort(([a],[b])=>a.localeCompare(b))) : v;
});
function audit(d,u,id,event,note='') { d.audit.push({order_id:id,event,actor:u.username,date:new Date().toISOString(),note}); }
export function snapshot(d,u) {
  let {orders,deliveries,routes} = d;
  if(u.role==='Vendedor') {
    orders=orders.filter(o=>o.seller_id===u.id);
    deliveries=deliveries.filter(v=>orders.some(o=>o.id===v.order_id));
  }
  if(u.role==='Repartidor') {
    routes=routes.filter(r=>r.driver_id===u.id);
    deliveries=deliveries.filter(v=>v.driver_id===u.id);
    orders=orders.filter(o=>deliveries.some(v=>v.order_id===o.id));
  }
  return {clients:d.clients,products:d.products,orders,routes,deliveries,
    sales:orders.filter(o=>['Confirmado','En reparto','Entregado'].includes(o.status)).map(o=>({order_id:o.id,total:o.total,date:o.date})),
    users:u.role==='Administrador'?d.users.map(publicUser):[],
    audit:d.audit.filter(a=>(u.role==='Administrador'&&a.order_id===0)||orders.some(o=>o.id===a.order_id)),goal:d.goal,updated_at:new Date().toISOString()};
}
const crcTable=Uint32Array.from({length:256},(_,n)=>{let c=n;for(let k=0;k<8;k++) c=(c>>>1)^((c&1)?0xedb88320:0);return c>>>0;});
function crc32(bytes) {
  let c=0xffffffff;
  for(const b of bytes) c=crcTable[(c^b)&255]^(c>>>8);
  return (c^0xffffffff)>>>0;
}
export function validatePhoto(value) {
  try {
    if(typeof value!=='string'||value.length>349528||! /^(?:[A-Za-z0-9+/]{4})*(?:[A-Za-z0-9+/]{2}==|[A-Za-z0-9+/]{3}=)?$/.test(value)) throw Error();
    const raw=Buffer.from(value,'base64');
    if(raw.length>262144||raw.subarray(0,8).toString('hex')!=='89504e470d0a1a0a') throw Error();
    let pos=8, header, ended=false; const chunks=[];
    while(pos<raw.length) {
      if(pos+12>raw.length) throw Error();
      const size=raw.readUInt32BE(pos), end=pos+12+size, kind=raw.toString('ascii',pos+4,pos+8);
      if(end>raw.length||crc32(raw.subarray(pos+4,end-4))!==raw.readUInt32BE(end-4)) throw Error();
      const chunk=raw.subarray(pos+8,end-4);
      if(!header&&kind!=='IHDR') throw Error();
      if(kind==='IHDR') {
        if(header||size!==13) throw Error();
        const w=chunk.readUInt32BE(0),h=chunk.readUInt32BE(4),color=chunk[9];
        if(w<1||w>1024||h<1||h>1024||chunk[8]!==8||![2,6].includes(color)||chunk[10]||chunk[11]||chunk[12]) throw Error();
        header={h,stride:1+w*(color===2?3:4)};
      } else if(kind==='IDAT') chunks.push(chunk);
      else if(kind==='IEND') { if(size||end!==raw.length) throw Error(); ended=true; }
      else if(/^[A-Z]/.test(kind)) throw Error();
      pos=end;
    }
    if(!ended||!header||!chunks.length) throw Error();
    const packed=Buffer.concat(chunks);
    const decoded=inflateSync(packed,{maxOutputLength:header.h*header.stride+1,info:true});
    if(decoded.engine.bytesWritten!==packed.length||decoded.buffer.length!==header.h*header.stride) throw Error();
    for(let y=0;y<header.h;y++) if(decoded.buffer[y*header.stride]>4) throw Error();
    return raw;
  } catch { fail(400,'Imagen PNG inválida o demasiado grande'); }
}
export async function mutate(d,method,path,b,u,oldEvidence=null) {
  const parts=path.slice(1).split('/');
  if(['clients','products','routes'].includes(parts[0]) && ((method==='POST'&&parts.length===1)||(method==='PATCH'&&parts.length===2))) {
    allow(u,['Administrador']);
    const kind=parts[0],existing=method==='PATCH'?find(d,kind,Number(parts[1])):null;
    if(existing && b.version!==(existing.version??1)) fail(409,'El registro cambió. Actualiza antes de guardar');
    const text=(key,max,required=true)=>{const value=typeof b[key]==='string'?b[key].trim():'';if((required&&!value)||value.length>max||/[\u0000-\u001f]/.test(value))fail(400,`Campo inválido: ${key}`);return value;};
    if(typeof b.active!=='boolean')fail(400,'Estado inválido');
    const record={id:existing?.id??nextId(d[kind]),name:text('name',100),active:b.active,version:existing?(existing.version??1)+1:1};
    if(kind==='products') {
      if(!Number.isInteger(b.price)||b.price<1||b.price>100000000||!Number.isInteger(b.stock)||b.stock<0||b.stock>10000000)fail(400,'Precio o stock inválido');
      Object.assign(record,{price:b.price,stock:b.stock,category:text('category',60,false),unit:text('unit',30)});
    } else if(kind==='clients') {
      if(!Number.isFinite(b.latitude)||Math.abs(b.latitude)>90||!Number.isFinite(b.longitude)||Math.abs(b.longitude)>180)fail(400,'Coordenadas inválidas');
      const phone=text('phone',25,false);if(phone&&!/^[+\d ()-]{6,25}$/.test(phone))fail(400,'Teléfono inválido');
      Object.assign(record,{address:text('address',200),branch:text('branch',80),phone,latitude:b.latitude,longitude:b.longitude});
    } else {
      const driver=find(d,'users',b.driver_id);
      if(!driver.active||driver.role!=='Repartidor')fail(400,'Selecciona un repartidor activo');
      Object.assign(record,{driver_id:driver.id,vehicle:text('vehicle',30),branch:text('branch',80),schedule:text('schedule',80)});
    }
    if(existing)Object.assign(existing,record);else d[kind].push(record);
    audit(d,u,0,`${existing?'Actualización':'Alta'} de ${kind}: ${record.name}`);
    return {result:{ok:true,id:record.id}};
  }
  if(method==='POST'&&path==='/settings') {
    allow(u,['Administrador']);if(!Number.isInteger(b.goal)||b.goal<0||b.goal>2000000000)fail(400,'Meta inválida');
    d.goal=b.goal;audit(d,u,0,'Meta comercial actualizada');return {result:{ok:true}};
  }
  if(method==='POST'&&path==='/orders') {
    allow(u,['Vendedor','Administrador']);
    if(typeof b.request_id!=='string'||!b.request_id||b.request_id.length>100) fail(400,'request_id requerido');
    const receipt=`${u.id}:${b.request_id}`, fingerprint=canonical(b), prev=d.requests[receipt];
    if(prev) {
      if(canonical(JSON.parse(prev.fingerprint))!==fingerprint) fail(409,'Identificador reutilizado con otro contenido');
      return {result:prev.result};
    }
    if(find(d,'clients',b.client_id).active===false)fail(400,'Cliente desactivado');
    if(!Array.isArray(b.items)||!b.items.length||b.items.length>50) fail(400,'Agrega entre 1 y 50 productos');
    let total=0;
    for(const item of b.items) {
      if(!item||!Number.isInteger(item.quantity)||item.quantity<1||item.quantity>1000) fail(400,'Cantidad entre 1 y 1000');
      const product=find(d,'products',item.product_id);
      if(product.active===false)fail(400,'Producto desactivado');
      total+=product.price*item.quantity;
    }
    if(!Number.isSafeInteger(total)||total>2000000000)fail(400,'El importe del pedido supera el límite permitido');
    const priority=b.priority??'Normal';
    if(!['Normal','Alta'].includes(priority)) fail(400,'Prioridad inválida');
    if(typeof b.date!=='string'||!/^\d{4}-\d{2}-\d{2}$/.test(b.date)||!Number.isFinite(Date.parse(b.date))||new Date(b.date).toISOString().slice(0,10)!==b.date) fail(400,'Fecha inválida: usa AAAA-MM-DD');
    const id=nextId(d.orders);
    d.orders.push({id,client_id:b.client_id,seller_id:u.id,items:b.items,total,date:b.date,priority,status:'Pendiente',version:1});
    audit(d,u,id,'Pedido creado');
    const result={ok:true,id}; d.requests[receipt]={fingerprint,result}; return {result};
  }
  if(method==='POST'&&parts.length===3&&parts[0]==='deliveries'&&parts[2]==='evidence') {
    allow(u,['Repartidor','Administrador']);
    const obj=find(d,'deliveries',Number(parts[1]));
    if(u.role==='Repartidor'&&obj.driver_id!==u.id) fail(403,'Entrega no asignada');
    const raw=validatePhoto(b.image_base64);
    const digest=Buffer.from(await crypto.subtle.digest('SHA-256',raw)).toString('hex');
    if(oldEvidence?.digest===digest) return {result:{ok:true}};
    if(b.version!==obj.version) fail(409,'El registro cambió. Actualiza e intenta nuevamente');
    if(obj.status!=='En ruta') fail(409,'Adjunta la foto mientras la entrega esté En ruta');
    obj.has_evidence=true; obj.version++;
    audit(d,u,obj.order_id,oldEvidence?'Evidencia fotográfica reemplazada':'Evidencia fotográfica adjuntada');
    return {result:{ok:true},evidence:{id:obj.id,image:b.image_base64,digest}};
  }
  if(method==='PATCH'&&parts.length===2&&['orders','deliveries','users'].includes(parts[0])) {
    const kind=parts[0],id=Number(parts[1]),obj=find(d,kind,id);
    if(kind==='users') {
      allow(u,['Administrador']);
      if(id===u.id) fail(400,'No puedes modificar tu propio acceso');
      if(!roles.includes(b.role)||typeof b.active!=='boolean') fail(400,'Rol o estado inválido');
      const before=`${obj.role}, ${obj.active?'activo':'suspendido'}`;
      Object.assign(obj,{role:b.role,active:b.active});
      audit(d,u,0,`Acceso actualizado: ${obj.username}`,`${before} → ${obj.role}, ${obj.active?'activo':'suspendido'}`);
      return {result:{ok:true}};
    }
    if(b.version!==obj.version) fail(409,'El registro cambió. Actualiza e intenta nuevamente');
    let orderId; const target=b.status;
    if(kind==='orders') {
      allow(u,['Administrador','Supervisor','Vendedor']);
      if(u.role==='Vendedor'&&(obj.seller_id!==u.id||target!=='Cancelado')) fail(403,'Solo puedes cancelar tus pedidos pendientes');
      if(obj.status!=='Pendiente'||!['Confirmado','Cancelado'].includes(target)) fail(409,'Transición de pedido no permitida');
      if(target==='Confirmado') {
        const route=find(d,'routes',b.route_id),driver=find(d,'users',route.driver_id);
        if(route.active===false)fail(409,'Ruta desactivada');
        if(!driver.active||driver.role!=='Repartidor') fail(409,'La ruta no tiene un repartidor activo');
        const needed=new Map();for(const line of obj.items)needed.set(line.product_id,(needed.get(line.product_id)||0)+line.quantity);
        for(const [id,quantity] of needed) {const product=find(d,'products',id);if(product.active===false|| (product.stock!=null&&product.stock<quantity))fail(409,`Stock insuficiente o producto desactivado: ${product.name}`);}
        for(const [id,quantity] of needed) {const product=find(d,'products',id);if(product.stock!=null){product.stock-=quantity;product.version=(product.version??1)+1;}}
        d.deliveries.push({id:nextId(d.deliveries),order_id:id,route_id:route.id,driver_id:driver.id,status:'Pendiente',note:'',version:1,has_evidence:false});
      }
      orderId=id;
    } else {
      allow(u,['Repartidor','Administrador']);
      if(u.role==='Repartidor'&&obj.driver_id!==u.id) fail(403,'Entrega no asignada');
      if(!({Pendiente:['En ruta'],'En ruta':['Entregado','Fallido'],Fallido:['En ruta']}[obj.status]??[]).includes(target)) fail(409,'Transición de entrega no permitida');
      const note=String(b.note??'').trim();
      if(['Entregado','Fallido'].includes(target)&&!note) fail(400,'Registra una observación');
      if(note.length>300) fail(400,'Máximo 300 caracteres');
      obj.note=note; const order=find(d,'orders',obj.order_id);
      order.status=target==='Entregado'?'Entregado':'En reparto'; order.version++; orderId=order.id;
    }
    obj.status=target; obj.version++;
    audit(d,u,orderId,`${kind}: ${target}`,kind==='deliveries'?obj.note:''); return {result:{ok:true}};
  }
  if(method==='POST'&&path==='/users') {
    allow(u,['Administrador']); const name=String(b.username??'').trim();
    if(!/^[A-Za-z0-9_]{3,24}$/.test(name)||!roles.includes(b.role)) fail(400,'Usuario o rol inválido');
    if(d.users.some(x=>x.username===name)) fail(409,'El usuario ya existe');
    d.users.push({id:nextId(d.users),username:name,role:b.role,active:true}); return {result:{ok:true}};
  }
  fail(404,'Recurso no encontrado');
}
