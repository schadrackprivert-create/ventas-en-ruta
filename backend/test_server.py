import json
import tempfile
import threading
import unittest
import urllib.request
import urllib.error
from pathlib import Path
from http.server import ThreadingHTTPServer
from server import Store, handler, ApiError, new_user

class ApiTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.path = str(Path(self.temp.name)/'test.sqlite')
        self.store = Store(self.path)
        self.tokens = {name:self.call('POST','/login',dict(username=name,password='Demo2026!'))['token'] for name in ('admin','supervisor','vendedor','repartidor')}

    def tearDown(self):
        self.store.db.close()
        self.temp.cleanup()

    def call(self,method,path,body=None,as_user=None):
        return self.store.dispatch(method,path,body or {},self.tokens[as_user] if as_user else '')

    def reject(self,code,method,path,body=None,as_user=None):
        with self.assertRaises(ApiError) as context: self.call(method,path,body,as_user)
        self.assertEqual(context.exception.status,code)

    def order(self,request_id='test'):
        return dict(request_id=request_id,client_id=1,items=[dict(product_id=2,quantity=3)],date='2026-09-10',priority='Alta')

    def test_authentication_and_logout(self):
        self.reject(401,'GET','/snapshot')
        self.reject(401,'POST','/login',dict(username='vendedor',password='wrong'))
        self.call('POST','/logout',as_user='vendedor')
        self.reject(401,'GET','/snapshot',as_user='vendedor')

    def test_complete_commercial_delivery_flow(self):
        oid=self.call('POST','/orders',self.order(),'vendedor')['id']
        self.call('PATCH',f'/orders/{oid}',dict(version=1,status='Confirmado',route_id=1),'supervisor')
        self.call('PATCH','/deliveries/2',dict(version=1,status='En ruta'),'repartidor')
        self.reject(400,'PATCH','/deliveries/2',dict(version=2,status='Entregado',note=''),'repartidor')
        self.call('PATCH','/deliveries/2',dict(version=2,status='Entregado',note='Entrega ficticia validada'),'repartidor')
        snap=self.call('GET','/snapshot',as_user='supervisor')
        self.assertEqual(snap['orders'][-1]['status'],'Entregado')
        self.assertEqual(snap['sales'][-1]['total'],28800)
        self.assertEqual(len(snap['audit']),4)

    def test_rbac_and_assignment(self):
        self.reject(403,'POST','/orders',self.order(),'repartidor')
        self.reject(403,'PATCH','/deliveries/1',dict(version=1,status='En ruta'),'supervisor')
        self.reject(403,'POST','/users',dict(username='otro',role='Administrador'),'vendedor')
        self.store.data['deliveries'][0]['driver_id']=99
        self.reject(403,'PATCH','/deliveries/1',dict(version=1,status='En ruta'),'repartidor')
        self.assertEqual(self.call('GET','/snapshot',as_user='repartidor')['deliveries'],[])
        self.assertEqual(self.call('GET','/snapshot',as_user='vendedor')['users'],[])

    def test_idempotent_creation_and_payload_conflict(self):
        first=self.call('POST','/orders',self.order(),'vendedor')
        self.assertEqual(first,self.call('POST','/orders',self.order(),'vendedor'))
        self.assertEqual(len(self.store.data['orders']),2)
        changed=self.order(); changed['priority']='Normal'
        self.reject(409,'POST','/orders',changed,'vendedor')

    def test_validation_and_transaction_rollback(self):
        for quantity in (0,-1,1001,True,'2'):
            body=self.order(); body['items'][0]['quantity']=quantity
            self.reject(400,'POST','/orders',body,'vendedor')
        body=self.order(); body['date']='2026-02-30'
        self.reject(400,'POST','/orders',body,'vendedor')
        self.assertEqual(len(self.store.data['orders']),1)
        oid=self.call('POST','/orders',self.order(),'vendedor')['id']
        self.reject(404,'PATCH',f'/orders/{oid}',dict(version=1,status='Confirmado',route_id=999),'supervisor')
        self.assertEqual(self.store.data['orders'][-1]['status'],'Pendiente')

    def test_conflict_and_terminal_state(self):
        self.call('PATCH','/deliveries/1',dict(version=1,status='En ruta'),'repartidor')
        self.reject(409,'PATCH','/deliveries/1',dict(version=1,status='Entregado',note='Demo'),'repartidor')
        self.call('PATCH','/deliveries/1',dict(version=2,status='Entregado',note='Demo'),'repartidor')
        self.reject(409,'PATCH','/deliveries/1',dict(version=3,status='En ruta'),'repartidor')

    def test_failed_delivery_can_retry(self):
        for version,status in enumerate(('En ruta','Fallido','En ruta','Entregado'),1):
            self.call('PATCH','/deliveries/1',dict(version=version,status=status,note='Observación simulada'),'repartidor')
        self.assertEqual(self.store.data['orders'][0]['status'],'Entregado')

    def test_users_and_session_revocation(self):
        self.call('POST','/users',dict(username='vendedor_demo',role='Vendedor'),'admin')
        self.reject(409,'POST','/users',dict(username='vendedor_demo',role='Vendedor'),'admin')
        self.reject(400,'PATCH','/users/1',dict(role='Vendedor',active=False),'admin')
        self.call('PATCH','/users/3',dict(role='Supervisor',active=True),'admin')
        self.reject(401,'GET','/snapshot',as_user='vendedor')

    def test_persistence(self):
        self.call('POST','/orders',self.order(),'vendedor')
        other=Store(self.path)
        try: self.assertEqual(len(other.data['orders']),2)
        finally: other.db.close()

    def test_http_contract(self):
        server=ThreadingHTTPServer(('127.0.0.1',0),handler(self.store))
        worker=threading.Thread(target=server.serve_forever,daemon=True); worker.start()
        try:
            root=f'http://127.0.0.1:{server.server_port}'
            with urllib.request.urlopen(root+'/health') as response: self.assertEqual(json.load(response)['status'],'ok')
            req=urllib.request.Request(root+'/snapshot',headers={'Authorization':'Bearer '+self.tokens['admin']})
            with urllib.request.urlopen(req) as response: self.assertEqual(len(json.load(response)['users']),4)
            req=urllib.request.Request(root+'/login',data=b'[]',headers={'Content-Type':'application/json'})
            with self.assertRaises(urllib.error.HTTPError) as error: urllib.request.urlopen(req)
            self.assertEqual(error.exception.code,400)
        finally: server.shutdown(); server.server_close(); worker.join()

if __name__=='__main__': unittest.main(verbosity=2)
