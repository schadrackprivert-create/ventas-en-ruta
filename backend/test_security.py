import tempfile
import unittest
from unittest.mock import patch
from pathlib import Path
from server import Store, ApiError

class SecurityTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.store = Store(str(Path(self.temp.name) / 'db.sqlite'))

    def tearDown(self):
        self.store.db.close()
        self.temp.cleanup()

    def login(self, password):
        return self.store.dispatch('POST', '/login', {'username': 'admin', 'password': password}, '')

    def test_throttle_and_expiry(self):
        with patch('server.time.time', return_value=1000):
            for _ in range(5):
                with self.assertRaises(ApiError) as err: self.login('bad')
                self.assertEqual(401, err.exception.status)
            with self.assertRaises(ApiError) as err: self.login('Demo2026!')
            self.assertEqual(429, err.exception.status)
        with patch('server.time.time', return_value=1061):
            self.assertIn('token', self.login('Demo2026!'))

    def test_invalid_credential_types(self):
        with self.assertRaises(ApiError) as err:
            self.store.dispatch('POST', '/login', {'username': [], 'password': {}}, '')
        self.assertEqual(400, err.exception.status)

    def test_expired_session_rejected(self):
        token = self.login('Demo2026!')['token']
        self.store.sessions[token] = (1, 0)
        with self.assertRaises(ApiError) as err:
            self.store.dispatch('GET', '/snapshot', {}, token)
        self.assertEqual(401, err.exception.status)
