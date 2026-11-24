"""Verificación de ID tokens con certificados públicos de Google; sin claves privadas."""
import time
import threading


class InvalidIdentity(Exception):
    pass


class IdentityUnavailable(Exception):
    pass


class FirebaseIdentity:
    def __init__(self, project):
        if not project:
            raise ValueError('FIREBASE_PROJECT_ID requerido')
        import requests
        import cachecontrol
        from google.auth.transport.requests import Request
        self.project = project
        self.request = Request(session=cachecontrol.CacheControl(requests.Session()))
        self.lock = threading.Lock()

    def __call__(self, token):
        from google.oauth2.id_token import verify_firebase_token
        from google.auth.exceptions import TransportError
        if not isinstance(token, str) or not 1 <= len(token) <= 16384:
            raise InvalidIdentity()
        try:
            # CacheControl respeta la caducidad de los certificados de Google.
            with self.lock:
                claims = verify_firebase_token(token, lambda *args, **kwargs: self.request(*args, **{**kwargs, 'timeout': 10}), audience=self.project)
        except TransportError as exc:
            raise IdentityUnavailable() from exc
        except (ValueError, KeyError, TypeError) as exc:
            raise InvalidIdentity() from exc
        return self.validate_claims(claims)

    def validate_claims(self, claims):
        now = time.time()
        if (claims.get('iss') != f'https://securetoken.google.com/{self.project}'
                or claims.get('aud') != self.project
                or not isinstance(claims.get('sub'), str)
                or not 1 <= len(claims['sub']) <= 128
                or claims.get('email_verified') is not True):
            raise InvalidIdentity()
        for field in ('exp', 'iat', 'auth_time'):
            if type(claims.get(field)) not in (int, float): raise InvalidIdentity()
        if claims['exp'] <= now or claims['iat'] > now or claims['auth_time'] > now:
            raise InvalidIdentity()
        return claims['sub']
