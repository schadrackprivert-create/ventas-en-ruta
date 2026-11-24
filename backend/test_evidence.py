import base64
import json
import struct
import threading
import unittest
import urllib.request
import zlib
from http.server import ThreadingHTTPServer
from unittest.mock import patch
import test_server as fixtures
from server import Store, handler, new_user, ApiError


def png(color=b'\xff\x00\x00\xff'):
    def chunk(kind, value):
        return struct.pack('>I', len(value)) + kind + value + struct.pack('>I', zlib.crc32(kind + value))
    return (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', 1, 1, 8, 6, 0, 0, 0))
            + chunk(b'IDAT', zlib.compress(b'\x00' + color)) + chunk(b'IEND', b''))


class EvidenceTests(unittest.TestCase):
    setUp = fixtures.ApiTests.setUp
    tearDown = fixtures.ApiTests.tearDown
    call = fixtures.ApiTests.call
    reject = fixtures.ApiTests.reject

    def en_route(self):
        self.call('PATCH', '/deliveries/1', dict(version=1, status='En ruta'), 'repartidor')

    def payload(self, version=2, color=b'\xff\x00\x00\xff'):
        return dict(version=version, image_base64=base64.b64encode(png(color)).decode())

    def test_persistence_and_metadata_without_image_in_snapshot(self):
        self.en_route()
        self.call('POST', '/deliveries/1/evidence', self.payload(), 'repartidor')
        snapshot = self.call('GET', '/snapshot', as_user='supervisor')
        self.assertTrue(snapshot['deliveries'][0]['has_evidence'])
        self.assertNotIn('image_base64', json.dumps(snapshot))
        other = Store(self.path)
        try:
            token = other.dispatch('POST', '/login', dict(username='vendedor', password='Demo2026!'), '')['token']
            result = other.dispatch('GET', '/deliveries/1/evidence', {}, token)
            self.assertEqual(base64.b64decode(result['image_base64']), png())
        finally:
            other.db.close()

    def test_permissions_read_and_write(self):
        self.en_route()
        self.reject(401, 'GET', '/deliveries/1/evidence')
        for user in ('vendedor', 'supervisor'):
            self.reject(403, 'POST', '/deliveries/1/evidence', self.payload(), user)
        self.store.data['deliveries'][0]['driver_id'] = 99
        self.reject(403, 'POST', '/deliveries/1/evidence', self.payload(), 'repartidor')
        self.call('POST', '/deliveries/1/evidence', self.payload(), 'admin')
        self.reject(403, 'GET', '/deliveries/1/evidence', as_user='repartidor')
        self.store.data['orders'][0]['seller_id'] = 99
        self.reject(403, 'GET', '/deliveries/1/evidence', as_user='vendedor')
        self.assertEqual(self.call('GET', '/snapshot', as_user='vendedor')['audit'], [])

    def test_retry_conflict_and_terminal_state(self):
        self.en_route()
        self.call('POST', '/deliveries/1/evidence', self.payload(), 'repartidor')
        self.call('POST', '/deliveries/1/evidence', self.payload(), 'repartidor')
        self.assertEqual(self.store.data['deliveries'][0]['version'], 3)
        self.assertEqual(len(self.store.data['audit']), 2)
        self.reject(409, 'POST', '/deliveries/1/evidence', self.payload(color=b'\x00\xff\x00\xff'), 'repartidor')
        self.call('PATCH', '/deliveries/1', dict(version=3, status='Entregado', note='Caja recibida'), 'repartidor')
        self.reject(409, 'POST', '/deliveries/1/evidence', self.payload(4, b'\x00\xff\x00\xff'), 'repartidor')
        self.assertEqual(self.store.data['audit'][-1]['note'], 'Caja recibida')

    def test_replace_creates_event_and_updates_photo(self):
        self.en_route()
        self.call('POST', '/deliveries/1/evidence', self.payload(), 'repartidor')
        self.call('POST', '/deliveries/1/evidence', self.payload(3, b'\x00\xff\x00\xff'), 'repartidor')
        result = self.call('GET', '/deliveries/1/evidence', as_user='supervisor')
        self.assertEqual(base64.b64decode(result['image_base64']), png(b'\x00\xff\x00\xff'))
        self.assertIn('reemplazada', self.store.data['audit'][-1]['event'])

    def test_invalid_images_do_not_modify_delivery(self):
        self.en_route()
        for value in (None, 'not-base64', 'a' * 350000, base64.b64encode(b'<html>test</html>').decode(),
                      base64.b64encode(png()[:-4]).decode(), base64.b64encode(png(b'\x00' * 100000)).decode()):
            self.reject(400, 'POST', '/deliveries/1/evidence', dict(version=2, image_base64=value), 'repartidor')
        self.assertFalse(self.store.data['deliveries'][0]['has_evidence'])
        self.assertEqual(self.store.data['deliveries'][0]['version'], 2)
        self.assertEqual(self.store.db.execute('SELECT COUNT(*) FROM evidence').fetchone()[0], 0)

    def test_photo_and_event_rollback_together(self):
        self.en_route()
        with patch.object(self.store, 'save', side_effect=RuntimeError('write failed')):
            with self.assertRaises(RuntimeError): self.call('POST', '/deliveries/1/evidence', self.payload(), 'repartidor')
        self.assertFalse(self.store.data['deliveries'][0]['has_evidence'])
        self.assertEqual(len(self.store.data['audit']), 1)
        self.assertEqual(self.store.db.execute('SELECT COUNT(*) FROM evidence').fetchone()[0], 0)

    def test_photo_requires_en_route_and_missing_photo_404(self):
        self.reject(409, 'POST', '/deliveries/1/evidence', self.payload(1), 'repartidor')
        self.reject(404, 'GET', '/deliveries/1/evidence', as_user='supervisor')

    def test_http_photo_roundtrip(self):
        self.en_route()
        server = ThreadingHTTPServer(('127.0.0.1', 0), handler(self.store))
        worker = threading.Thread(target=server.serve_forever, daemon=True); worker.start()
        try:
            url = f'http://127.0.0.1:{server.server_port}/deliveries/1/evidence'
            headers = {'Authorization': 'Bearer ' + self.tokens['repartidor'], 'Content-Type': 'application/json'}
            req = urllib.request.Request(url, data=json.dumps(self.payload()).encode(), headers=headers)
            with urllib.request.urlopen(req) as response: self.assertTrue(json.load(response)['ok'])
            with urllib.request.urlopen(urllib.request.Request(url, headers=headers)) as response:
                self.assertEqual(base64.b64decode(json.load(response)['image_base64']), png())
        finally:
            server.shutdown(); server.server_close(); worker.join()


if __name__ == '__main__': unittest.main()
