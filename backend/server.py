"""API REST académica. Python 3.10+, sin dependencias externas."""
import argparse
import os
import base64
import binascii
import hashlib
import hmac
import json
import secrets
import sqlite3
import threading
import time
import struct
import zlib
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

ROLES = ('Administrador', 'Supervisor', 'Vendedor', 'Repartidor')
PASSWORD = 'Demo2026!'
MAX_PHOTO = 256 * 1024

def validate_photo(value):
    """PNG RGB/RGBA de 8 bits, acotado; nunca se acepta una ruta del cliente."""
    if not isinstance(value, str) or len(value) > 4 * ((MAX_PHOTO + 2) // 3):
        raise ApiError(400, 'La foto debe ser PNG de hasta 256 KB')
    try:
        raw = base64.b64decode(value, validate=True)
        if len(raw) > MAX_PHOTO or raw[:8] != b'\x89PNG\r\n\x1a\n': raise ValueError()
        pos, header, data, ended = 8, None, bytearray(), False
        while pos < len(raw):
            size = int.from_bytes(raw[pos:pos+4], 'big')
            kind = raw[pos+4:pos+8]
            chunk = raw[pos+8:pos+8+size]
            end = pos + 12 + size
            if end > len(raw) or zlib.crc32(kind + chunk) != int.from_bytes(raw[pos+8+size:end], 'big'): raise ValueError()
            if header is None and kind != b'IHDR': raise ValueError()
            if kind == b'IHDR':
                if header is not None or size != 13: raise ValueError()
                width, height, depth, color, compression, filtering, interlace = struct.unpack('>IIBBBBB', chunk)
                if not (1 <= width <= 1024 and 1 <= height <= 1024 and depth == 8 and color in (2, 6)
                        and compression == filtering == interlace == 0): raise ValueError()
                header = (width, height, 3 if color == 2 else 4)
            elif kind == b'IDAT': data.extend(chunk)
            elif kind == b'IEND':
                if size != 0 or end != len(raw): raise ValueError()
                ended = True
            elif kind[:1].isupper(): raise ValueError()
            pos = end
        if not ended or not header or not data: raise ValueError()
        width, height, channels = header
        stride = 1 + width * channels
        decoder = zlib.decompressobj()
        pixels = decoder.decompress(bytes(data), height * stride + 1)
        if len(pixels) != height * stride or not decoder.eof or decoder.unused_data: raise ValueError()
        if any(pixels[y * stride] > 4 for y in range(height)): raise ValueError()
        return raw
    except (ValueError, binascii.Error, struct.error, zlib.error):
        raise ApiError(400, 'Imagen PNG inválida o demasiado grande')

def stamp():
    return datetime.now(timezone.utc).isoformat(timespec='seconds')

def password_hash(password, salt):
    return hashlib.pbkdf2_hmac('sha256', password.encode(), salt.encode(), 100000).hex()

def new_user(uid, username, role):
    salt = secrets.token_hex(16)
    return dict(id=uid, username=username, role=role, active=True, salt=salt, password=password_hash(PASSWORD, salt))

def seed():
    return dict(
        users=[new_user(i+1, name, role) for i, (name, role) in enumerate(zip(('admin','supervisor','vendedor','repartidor'), ROLES))],
        clients=[dict(id=i, name=name, address=f'Calle Simulada {i*100}, Santiago', branch='Alameda', latitude=-33.45+i/1000, longitude=-70.66+i/1000) for i,name in enumerate(('Almacén Aurora','Comercial Horizonte','Minimarket Cordillera'),1)],
        products=[dict(id=1,name='Pack agua 6 unidades',price=4200),dict(id=2,name='Caja jugos 12 unidades',price=9600),dict(id=3,name='Caja galletas 24 unidades',price=12000)],
        orders=[dict(id=1,client_id=1,seller_id=3,items=[dict(product_id=1,quantity=10)],total=42000,date='2026-09-09',priority='Alta',status='Confirmado',version=1)],
        routes=[dict(id=1,name='Ruta Alameda',driver_id=4,vehicle='DEMO-01',branch='Alameda',schedule='09:00 - 18:00')],
        deliveries=[dict(id=1,order_id=1,route_id=1,driver_id=4,status='Pendiente',note='',version=1,has_evidence=False)],
        audit=[], requests={}, goal=250000)

class ApiError(Exception):
    def __init__(self, status, message): self.status, self.message = status, message

class Store:
    def __init__(self, path, identity_verifier=None, demo_enabled=True):
        self.identity_verifier = identity_verifier
        self.demo_enabled = demo_enabled
        self.lock = threading.RLock()
        self.db = sqlite3.connect(path, check_same_thread=False)
        self.db.execute('CREATE TABLE IF NOT EXISTS state (id INTEGER PRIMARY KEY, body TEXT NOT NULL)')
        self.db.execute('CREATE TABLE IF NOT EXISTS evidence (delivery_id INTEGER PRIMARY KEY, image BLOB NOT NULL, digest TEXT NOT NULL)')
        self.db.execute('CREATE TABLE IF NOT EXISTS firebase_access (uid TEXT PRIMARY KEY, user_id INTEGER NOT NULL UNIQUE)')
        row = self.db.execute('SELECT body FROM state WHERE id=1').fetchone()
        self.data = json.loads(row[0]) if row else seed()
        for delivery in self.data['deliveries']: delivery.setdefault('has_evidence', False)
        self.sessions = {}
        self.login_attempts = {}
        self.save()

    def save(self):
        self.db.execute('INSERT OR REPLACE INTO state VALUES (1, ?)', (json.dumps(self.data),))
        self.db.commit()

    def find(self, collection, uid):
        obj = next((v for v in self.data[collection] if v['id'] == uid), None)
        if not obj: raise ApiError(404, 'Registro no encontrado')
        return obj

    def require(self, user, roles):
        if user['role'] not in roles: raise ApiError(403, 'Tu rol no permite esta operación')

    def snapshot(self, user):
        d = self.data
        orders = d['orders']
        deliveries = d['deliveries']
        routes = d['routes']
        if user['role'] == 'Vendedor':
            orders = [o for o in orders if o['seller_id'] == user['id']]
            deliveries = [v for v in deliveries if v['order_id'] in [o['id'] for o in orders]]
        if user['role'] == 'Repartidor':
            routes = [r for r in routes if r['driver_id'] == user['id']]
            deliveries = [v for v in deliveries if v['driver_id'] == user['id']]
            orders = [o for o in orders if o['id'] in [v['order_id'] for v in deliveries]]
        ids = {o['id'] for o in orders}
        sales = [dict(order_id=o['id'],total=o['total'],date=o['date']) for o in orders if o['status'] in ('Confirmado','En reparto','Entregado')]
        return dict(clients=d['clients'],products=d['products'],orders=orders,routes=routes,deliveries=deliveries,sales=sales,
                    users=[{k:u[k] for k in ('id','username','role','active')} for u in d['users']] if user['role']=='Administrador' else [],
                    audit=[a for a in d['audit'] if a['order_id'] in ids],goal=d['goal'],updated_at=stamp())

    def dispatch(self, method, path, body, token):
        with self.lock:
            if method == 'GET' and path == '/health': return dict(status='ok')
            if method == 'POST' and path == '/login':
                if not self.demo_enabled: raise ApiError(403, 'El acceso de demostración está deshabilitado. Usa tu cuenta Firebase.')
                now = time.time()
                self.login_attempts = {k: v for k, v in self.login_attempts.items() if v[1] > now}
                self.sessions = {k: v for k, v in self.sessions.items() if v[1] > now}
                name = body.get('username')
                password = body.get('password')
                if not isinstance(name, str) or not isinstance(password, str) or len(name) > 100 or len(password) > 256:
                    raise ApiError(400, 'Credenciales inválidas')
                attempts, until = self.login_attempts.get(name, (0, now + 60))
                if attempts >= 5: raise ApiError(429, 'Demasiados intentos. Espera un minuto.')
                u = next((u for u in self.data['users'] if u['username']==body.get('username')), None)
                if not u or not u['active'] or not hmac.compare_digest(u['password'],password_hash(str(body.get('password','')),u['salt'])):
                    if len(self.login_attempts) >= 10000: raise ApiError(429, 'Demasiados intentos. Espera un minuto.')
                    self.login_attempts[name] = (attempts + 1, until)
                    raise ApiError(401,'Usuario o contraseña incorrectos')
                self.login_attempts.pop(name, None)
                token = secrets.token_urlsafe(32)
                self.sessions[token] = (u['id'],time.time()+28800)
                return dict(token=token,user={k:u[k] for k in ('id','username','role','active')})
            if self.demo_enabled:
                session = self.sessions.get(token)
                if not session or session[1]<time.time(): raise ApiError(401,'Sesión vencida. Vuelve a ingresar')
                user = self.find('users',session[0])
            else:
                from firebase_identity import InvalidIdentity, IdentityUnavailable
                if self.identity_verifier is None: raise ApiError(503, 'Verificación de identidad no disponible')
                try: firebase_uid = self.identity_verifier(token)
                except InvalidIdentity: raise ApiError(401, 'Cuenta no verificada o sesión inválida. Vuelve a iniciar sesión.')
                except IdentityUnavailable: raise ApiError(503, 'No se pudo verificar la identidad. Inténtalo más tarde.')
                access = self.db.execute('SELECT user_id FROM firebase_access WHERE uid=?', (firebase_uid,)).fetchone()
                if not access: raise ApiError(403, 'Tu cuenta está verificada, pero falta que un administrador te asigne acceso comercial.')
                user = self.find('users', access[0])
            if not user['active']: raise ApiError(401,'Usuario desactivado')
            if method == 'GET' and path == '/identity':
                return {k:user[k] for k in ('id','username','role','active')}
            if method == 'POST' and path == '/logout':
                self.sessions.pop(token,None)
                return dict(ok=True)
            if method == 'GET' and path == '/snapshot': return self.snapshot(user)
            parts = path.strip('/').split('/')
            if method == 'GET' and len(parts) == 3 and parts[0] == 'deliveries' and parts[2] == 'evidence':
                try: did = int(parts[1])
                except ValueError: raise ApiError(400, 'Identificador inválido')
                if not any(d['id'] == did for d in self.snapshot(user)['deliveries']):
                    raise ApiError(403, 'No tienes acceso a esta entrega')
                row = self.db.execute('SELECT image FROM evidence WHERE delivery_id=?', (did,)).fetchone()
                if not row: raise ApiError(404, 'Esta entrega no tiene foto')
                return dict(image_base64=base64.b64encode(row[0]).decode(), mime_type='image/png')
            # Every write is transactional, including the idempotency receipt.
            before = json.dumps(self.data)
            try:
                result = self.mutate(method,path,body,user)
                self.save()
                return result
            except Exception:
                self.data = json.loads(before)
                self.db.rollback()
                raise

    def mutate(self, method, path, body, user):
        if method == 'POST' and path == '/orders':
            self.require(user,('Vendedor','Administrador'))
            key = str(body.get('request_id',''))
            if not key or len(key)>100: raise ApiError(400,'request_id requerido')
            receipt = f"{user['id']}:{key}"
            fingerprint = json.dumps(body,sort_keys=True)
            if receipt in self.data['requests']:
                previous = self.data['requests'][receipt]
                if previous['fingerprint'] != fingerprint: raise ApiError(409,'Identificador reutilizado con otro contenido')
                return previous['result']
            self.find('clients',body.get('client_id'))
            items = body.get('items')
            if not isinstance(items,list) or not items or len(items)>50: raise ApiError(400,'Agrega entre 1 y 50 productos')
            total = 0
            for item in items:
                if not isinstance(item,dict): raise ApiError(400,'Producto inválido')
                q = item.get('quantity')
                if type(q) is not int or not 1<=q<=1000: raise ApiError(400,'Cantidad entre 1 y 1000')
                total += self.find('products',item.get('product_id'))['price']*q
            priority = body.get('priority','Normal')
            if priority not in ('Normal','Alta'): raise ApiError(400,'Prioridad inválida')
            try: datetime.strptime(body['date'],'%Y-%m-%d')
            except (KeyError,ValueError,TypeError): raise ApiError(400,'Fecha inválida: usa AAAA-MM-DD')
            oid = max((o['id'] for o in self.data['orders']),default=0)+1
            order = dict(id=oid,client_id=body['client_id'],seller_id=user['id'],items=items,total=total,date=body['date'],priority=priority,status='Pendiente',version=1)
            self.data['orders'].append(order)
            self.audit(user,oid,'Pedido creado')
            result = dict(ok=True,id=oid)
            self.data['requests'][receipt] = dict(fingerprint=fingerprint,result=result)
            return result
        parts = path.strip('/').split('/')
        if method == 'POST' and len(parts) == 3 and parts[0] == 'deliveries' and parts[2] == 'evidence':
            self.require(user, ('Repartidor', 'Administrador'))
            try: did = int(parts[1])
            except ValueError: raise ApiError(400, 'Identificador inválido')
            obj = self.find('deliveries', did)
            if user['role'] == 'Repartidor' and obj['driver_id'] != user['id']: raise ApiError(403, 'Entrega no asignada')
            raw = validate_photo(body.get('image_base64'))
            digest = hashlib.sha256(raw).hexdigest()
            old = self.db.execute('SELECT digest FROM evidence WHERE delivery_id=?', (did,)).fetchone()
            if old and old[0] == digest: return dict(ok=True)  # Reintento tras perder la respuesta.
            if body.get('version') != obj['version']: raise ApiError(409, 'El registro cambió. Actualiza e intenta nuevamente')
            if obj['status'] != 'En ruta': raise ApiError(409, 'Adjunta la foto mientras la entrega esté En ruta')
            self.db.execute('INSERT OR REPLACE INTO evidence VALUES (?, ?, ?)', (did, raw, digest))
            obj['has_evidence'] = True
            obj['version'] += 1
            self.audit(user, obj['order_id'], 'Evidencia fotográfica reemplazada' if old else 'Evidencia fotográfica adjuntada')
            return dict(ok=True)
        if method == 'PATCH' and len(parts)==2 and parts[0] in ('orders','deliveries','users'):
            try: uid = int(parts[1])
            except ValueError: raise ApiError(400,'Identificador inválido')
            kind = parts[0]
            obj = self.find(kind,uid)
            if kind == 'users':
                self.require(user,('Administrador',))
                if uid == user['id']: raise ApiError(400,'No puedes modificar tu propio acceso')
                role, active = body.get('role'), body.get('active')
                if role not in ROLES or type(active) is not bool: raise ApiError(400,'Rol o estado inválido')
                obj.update(role=role,active=active)
                self.sessions = {t:s for t,s in self.sessions.items() if s[0]!=uid}
                return dict(ok=True)
            if body.get('version') != obj['version']: raise ApiError(409,'El registro cambió. Actualiza e intenta nuevamente')
            target = body.get('status')
            if kind == 'orders':
                self.require(user,('Administrador','Supervisor','Vendedor'))
                if user['role']=='Vendedor' and (obj['seller_id']!=user['id'] or target!='Cancelado'):
                    raise ApiError(403,'Solo puedes cancelar tus pedidos pendientes')
                if obj['status']!='Pendiente' or target not in ('Confirmado','Cancelado'): raise ApiError(409,'Transición de pedido no permitida')
                if target == 'Confirmado':
                    route = self.find('routes',body.get('route_id'))
                    driver = self.find('users',route['driver_id'])
                    if not driver['active'] or driver['role']!='Repartidor': raise ApiError(409,'La ruta no tiene un repartidor activo')
                    did = max((d['id'] for d in self.data['deliveries']),default=0)+1
                    self.data['deliveries'].append(dict(id=did,order_id=uid,route_id=route['id'],driver_id=route['driver_id'],status='Pendiente',note='',version=1,has_evidence=False))
                order_id = uid
            else:
                self.require(user,('Repartidor','Administrador'))
                if user['role']=='Repartidor' and obj['driver_id']!=user['id']: raise ApiError(403,'Entrega no asignada')
                transitions = {'Pendiente':('En ruta',),'En ruta':('Entregado','Fallido'),'Fallido':('En ruta',)}
                if target not in transitions.get(obj['status'],()): raise ApiError(409,'Transición de entrega no permitida')
                note = str(body.get('note','')).strip()
                if target in ('Entregado','Fallido') and not note: raise ApiError(400,'Registra una observación ficticia')
                if len(note)>300: raise ApiError(400,'Máximo 300 caracteres')
                obj['note'] = note
                order = self.find('orders',obj['order_id'])
                order['status'] = 'Entregado' if target=='Entregado' else 'En reparto'
                order['version'] += 1
                order_id = order['id']
            obj['status'] = target
            obj['version'] += 1
            self.audit(user,order_id,f'{kind}: {target}', obj.get('note', '') if kind == 'deliveries' else '')
            return dict(ok=True)
        if method == 'POST' and path == '/users':
            self.require(user,('Administrador',))
            name = str(body.get('username','')).strip()
            role = body.get('role')
            if not name.isascii() or not name.replace('_','').isalnum() or not 3<=len(name)<=24 or role not in ROLES:
                raise ApiError(400,'Usuario: 3-24 letras, números o guion bajo; rol válido')
            if any(u['username']==name for u in self.data['users']): raise ApiError(409,'El usuario ya existe')
            self.data['users'].append(new_user(max(u['id'] for u in self.data['users'])+1,name,role))
            return dict(ok=True)
        raise ApiError(404,'Recurso no encontrado')

    def audit(self,user,order_id,event,note=''):
        self.data['audit'].append(dict(order_id=order_id,event=event,actor=user['username'],date=stamp(),note=note))

def handler(store):
    class Handler(BaseHTTPRequestHandler):
        def respond(self):
            try:
                try: length = int(self.headers.get('Content-Length','0'))
                except ValueError: raise ApiError(400, 'Content-Length inválido')
                photo_upload = self.command == 'POST' and self.path.startswith('/deliveries/') and self.path.endswith('/evidence')
                if not 0<=length<=(360000 if photo_upload else 65536): raise ApiError(413,'Solicitud demasiado grande')
                try: body = json.loads(self.rfile.read(length)) if length else {}
                except (ValueError,UnicodeError): raise ApiError(400,'JSON inválido')
                if not isinstance(body,dict): raise ApiError(400,'Se requiere objeto JSON')
                token = self.headers.get('Authorization','').removeprefix('Bearer ')
                result = store.dispatch(self.command,self.path,body,token)
                status = 200
            except ApiError as e: status,result = e.status,dict(error=e.message)
            except Exception:
                import traceback
                traceback.print_exc()
                status,result = 500,dict(error='Error interno del servidor')
            raw = json.dumps(result,ensure_ascii=False).encode()
            self.send_response(status)
            self.send_header('Content-Type','application/json; charset=utf-8')
            self.send_header('Content-Length',str(len(raw)))
            self.send_header('Cache-Control','no-store')
            self.send_header('X-Content-Type-Options','nosniff')
            self.end_headers()
            self.wfile.write(raw)
        do_GET = do_POST = do_PATCH = respond
    return Handler

if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--host',default='127.0.0.1')
    parser.add_argument('--port',type=int,default=8000)
    parser.add_argument('--db',default=str(Path(__file__).parent/'data'/'demo.sqlite'))
    parser.add_argument('--demo', action='store_true', help='Habilita cuentas ficticias; usar solo en localhost')
    parser.add_argument('--firebase-project', default=os.environ.get('FIREBASE_PROJECT_ID', 'ventas-en-ruta-a996f'))
    args = parser.parse_args()
    Path(args.db).parent.mkdir(parents=True,exist_ok=True)
    if args.demo and args.host not in ('127.0.0.1', 'localhost', '::1'):
        parser.error('El modo demo solo puede escuchar en localhost')
    verifier = None
    if not args.demo:
        from firebase_identity import FirebaseIdentity
        verifier = FirebaseIdentity(args.firebase_project)
    server = ThreadingHTTPServer((args.host,args.port),handler(Store(args.db, verifier, args.demo)))
    print(f'API disponible en http://{args.host}:{args.port} · modo {"demo" if args.demo else "Firebase"}',flush=True)
    server.serve_forever()
