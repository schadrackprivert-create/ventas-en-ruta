"""Entrada para Gunicorn en un servidor HTTPS; nunca habilita acceso demo."""
import json
import os
from pathlib import Path
from http import HTTPStatus
from server import Store, ApiError
from firebase_identity import FirebaseIdentity


def create_app(store):
    def application(environ, start_response):
        try:
            method = environ.get('REQUEST_METHOD', '')
            path = environ.get('PATH_INFO', '/')
            try: size = int(environ.get('CONTENT_LENGTH') or '0')
            except ValueError: raise ApiError(400, 'Content-Length inválido')
            limit = 360000 if method == 'POST' and path.startswith('/deliveries/') and path.endswith('/evidence') else 65536
            if not 0 <= size <= limit: raise ApiError(413, 'Solicitud demasiado grande')
            try: body = json.loads(environ['wsgi.input'].read(size)) if size else {}
            except (ValueError, UnicodeError): raise ApiError(400, 'JSON inválido')
            if not isinstance(body, dict): raise ApiError(400, 'Se requiere objeto JSON')
            auth = environ.get('HTTP_AUTHORIZATION', '')
            token = auth[7:] if auth.startswith('Bearer ') else ''
            result = store.dispatch(method, path, body, token)
            status = 200
        except ApiError as exc:
            status, result = exc.status, {'error': exc.message}
        except Exception:
            status, result = 500, {'error': 'Error interno del servidor'}
        data = json.dumps(result, ensure_ascii=False).encode()
        start_response(f'{status} {HTTPStatus(status).phrase}', [('Content-Type', 'application/json; charset=utf-8'), ('Content-Length', str(len(data))), ('Cache-Control', 'no-store'), ('X-Content-Type-Options', 'nosniff')])
        return [data]
    return application


def build_app():
    project = os.environ['FIREBASE_PROJECT_ID']
    database = os.environ.get('VENTAS_DB', '/data/ventas.sqlite')
    Path(database).parent.mkdir(parents=True, exist_ok=True)
    return create_app(Store(database, FirebaseIdentity(project), demo_enabled=False))
