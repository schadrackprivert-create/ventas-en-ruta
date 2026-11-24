import test from 'node:test';
import assert from 'node:assert/strict';
import {mutate} from '../src/domain.js';
const admin={id:1,username:'owner',role:'Administrador',active:true};
const seed=()=>({users:[admin,{id:2,role:'Repartidor',active:true}],products:[],clients:[{id:1}],routes:[{id:1,driver_id:2}],orders:[],deliveries:[],audit:[],requests:{}});
const product={name:'Producto real',price:1200,stock:5,unit:'unidad',category:'',active:true};
test('catalogs require admin and enforce optimistic version',async()=>{
 const d=seed();
 await assert.rejects(mutate(d,'POST','/products',product,{...admin,role:'Vendedor'}),e=>e.status===403);
 await mutate(d,'POST','/products',product,admin);
 await assert.rejects(mutate(d,'PATCH','/products/1',{...product,version:0},admin),e=>e.status===409);
 await mutate(d,'PATCH','/products/1',{...product,version:1,active:false},admin);
 assert.equal(d.products[0].version,2);assert.equal(d.products[0].active,false);
});
test('stock aggregates duplicate lines, deducts once and rejects shortages',async()=>{
 const d=seed();await mutate(d,'POST','/products',product,admin);
 await mutate(d,'POST','/orders',{request_id:'one',client_id:1,items:[{product_id:1,quantity:2},{product_id:1,quantity:2}],date:'2026-11-20'},admin);
 await mutate(d,'PATCH','/orders/1',{version:1,status:'Confirmado',route_id:1},admin);
 assert.equal(d.products[0].stock,1);
 await assert.rejects(mutate(d,'PATCH','/orders/1',{version:2,status:'Confirmado',route_id:1},admin),e=>e.status===409);
 assert.equal(d.products[0].stock,1);
 await mutate(d,'POST','/orders',{request_id:'two',client_id:1,items:[{product_id:1,quantity:2}],date:'2026-11-20'},admin);
 await assert.rejects(mutate(d,'PATCH','/orders/2',{version:1,status:'Confirmado',route_id:1},admin),e=>e.status===409);
 assert.equal(d.orders[1].status,'Pendiente');assert.equal(d.products[0].stock,1);
});
test('invalid stock and inactive clients cannot enter new orders',async()=>{
 const d=seed();await assert.rejects(mutate(d,'POST','/products',{...product,stock:-1},admin),e=>e.status===400);
 d.clients[0].active=false;
 await assert.rejects(mutate(d,'POST','/orders',{request_id:'one',client_id:1,items:[],date:'2026-11-20'},admin),e=>e.status===400);
 await assert.rejects(mutate(d,'POST','/settings',{goal:10},{...admin,role:'Vendedor'}),e=>e.status===403);
});
