import io
import tempfile
import unittest
from pathlib import Path
from server import Store
from wsgi import create_app


class WsgiTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.store = Store(str(Path(self.temp.name) / 'db.sqlite'), demo_enabled=False)
        self.app = create_app(self.store)

    def tearDown(self):
        self.store.db.close()
        self.temp.cleanup()

    def call(self, path, method='GET', body=b'', length=None):
        response = {}
        def start(status, headers): response.update(status=status, headers=dict(headers))
        response['body'] = b''.join(self.app({'PATH_INFO':path,'REQUEST_METHOD':method,'CONTENT_LENGTH':str(len(body)) if length is None else length,'wsgi.input':io.BytesIO(body)}, start))
        return response

    def test_health_and_no_store(self):
        result = self.call('/health')
        self.assertTrue(result['status'].startswith('200'))
        self.assertEqual('no-store', result['headers']['Cache-Control'])

    def test_password_demo_cannot_authenticate(self):
        self.assertTrue(self.call('/login','POST',b'{"username":"admin","password":"Demo2026!"}')['status'].startswith('403'))

    def test_oversize_rejected_before_read(self):
        self.assertTrue(self.call('/orders','POST',length='999999')['status'].startswith('413'))

    def test_malformed_json(self):
        self.assertTrue(self.call('/orders','POST',b'[')['status'].startswith('400'))

    def test_missing_verifier_fails_closed(self):
        self.assertTrue(self.call('/snapshot')['status'].startswith('503'))
