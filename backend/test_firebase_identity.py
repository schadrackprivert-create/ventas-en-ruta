import json
import tempfile
import time
import unittest
from pathlib import Path
from types import SimpleNamespace
from cryptography.hazmat.primitives.asymmetric import rsa
from cryptography.hazmat.primitives import serialization
from google.auth import jwt, crypt
from firebase_identity import FirebaseIdentity, InvalidIdentity, IdentityUnavailable
from grant_access import grant
from server import Store, ApiError


class FirebaseTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
        private = cls.key.private_bytes(serialization.Encoding.PEM, serialization.PrivateFormat.PKCS8, serialization.NoEncryption())
        cls.signer = crypt.RSASigner.from_string(private, key_id='test-key')
        cls.public = cls.key.public_key().public_bytes(serialization.Encoding.PEM, serialization.PublicFormat.SubjectPublicKeyInfo).decode()

    def setUp(self):
        self.verifier = FirebaseIdentity('ventas-en-ruta-a996f')
        self.verifier.request = lambda *a, **kw: SimpleNamespace(status=200, data=json.dumps({'test-key': self.public}).encode())
        self.temp = tempfile.TemporaryDirectory()
        self.path = str(Path(self.temp.name) / 'data.sqlite')
        self.store = Store(self.path, self.verifier, demo_enabled=False)

    def tearDown(self):
        self.store.db.close()
        self.temp.cleanup()

    def token(self, **changes):
        now = int(time.time())
        claims = dict(sub='test-firebase-uid', aud='ventas-en-ruta-a996f', iss='https://securetoken.google.com/ventas-en-ruta-a996f', iat=now-10, auth_time=now-10, exp=now+600, email_verified=True)
        claims.update(changes)
        return jwt.encode(self.signer, claims).decode()

    def test_valid_signature_identity(self):
        self.assertEqual('test-firebase-uid', self.verifier(self.token()))

    def test_invalid_claims(self):
        for changes in ({'aud':'other'}, {'iss':'other'}, {'email_verified':False}, {'exp':1}, {'auth_time':time.time()+100}, {'sub':''}):
            with self.subTest(changes=changes), self.assertRaises(InvalidIdentity): self.verifier(self.token(**changes))

    def test_tampered_token_rejected(self):
        token = self.token()
        parts = token.split('.')
        payload = {'sub':'admin'}
        import base64
        parts[1] = base64.urlsafe_b64encode(json.dumps(payload).encode()).rstrip(b'=').decode()
        with self.assertRaises(InvalidIdentity): self.verifier('.'.join(parts))

    def test_no_assignment_denies_access(self):
        with self.assertRaises(ApiError) as err: self.store.dispatch('GET','/identity',{},self.token())
        self.assertEqual(403, err.exception.status)

    def test_role_from_server_not_claim(self):
        grant(self.path, 'test-firebase-uid', 3)
        user = self.store.dispatch('GET','/identity',{},self.token(role='Administrador'))
        self.assertEqual('Vendedor', user['role'])
        with self.assertRaises(ApiError) as err:
            self.store.dispatch('POST','/users',{'username':'hacker','role':'Administrador'},self.token(role='Administrador'))
        self.assertEqual(403, err.exception.status)

    def test_demo_login_disabled(self):
        with self.assertRaises(ApiError) as err: self.store.dispatch('POST','/login',{'username':'admin','password':'Demo2026!'},'')
        self.assertEqual(403, err.exception.status)

    def test_disabled_user_rejected(self):
        grant(self.path, 'test-firebase-uid', 3)
        self.store.find('users',3)['active'] = False
        with self.assertRaises(ApiError) as err: self.store.dispatch('GET','/snapshot',{},self.token())
        self.assertEqual(401, err.exception.status)

    def test_assignment_persists_after_restart(self):
        grant(self.path, 'test-firebase-uid', 3)
        other = Store(self.path, self.verifier, demo_enabled=False)
        try: self.assertEqual(3, other.dispatch('GET','/identity',{},self.token())['id'])
        finally: other.db.close()

    def test_duplicate_assignment_does_not_replace(self):
        import sqlite3
        grant(self.path, 'test-firebase-uid', 3)
        with self.assertRaises(sqlite3.IntegrityError): grant(self.path, 'test-firebase-uid', 1)
        self.assertEqual('Vendedor', self.store.dispatch('GET','/identity',{},self.token())['role'])

    def test_certificate_outage_fails_closed(self):
        from google.auth.exceptions import TransportError
        def unavailable(*a, **kw): raise TransportError('offline')
        self.verifier.request = unavailable
        with self.assertRaises(ApiError) as err: self.store.dispatch('GET','/identity',{},self.token())
        self.assertEqual(503, err.exception.status)
