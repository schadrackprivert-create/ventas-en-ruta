"""Asignación local explícita de un UID Firebase a un usuario comercial existente."""
import argparse
import json
import sqlite3
from contextlib import closing
from pathlib import Path


def grant(path, uid, user_id):
    if not isinstance(uid, str) or not 1 <= len(uid) <= 128 or any(c.isspace() for c in uid):
        raise ValueError('UID inválido: copia el UID de Authentication, no el correo')
    if not Path(path).is_file(): raise ValueError('La base no existe; inicia la API antes')
    with closing(sqlite3.connect(path)) as db:
        db.execute('BEGIN IMMEDIATE')
        row = db.execute('SELECT body FROM state WHERE id=1').fetchone()
        users = json.loads(row[0])['users']
        user = next((u for u in users if u['id'] == user_id and u['active']), None)
        if not user: raise ValueError('Usuario comercial inexistente o desactivado')
        db.execute('INSERT INTO firebase_access(uid,user_id) VALUES (?,?)', (uid, user_id))
        db.commit()
        return user['username'], user['role']


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--db', default=str(Path(__file__).parent / 'data' / 'demo.sqlite'))
    parser.add_argument('--uid', required=True)
    parser.add_argument('--user-id', required=True, type=int)
    args = parser.parse_args()
    try:
        name, role = grant(args.db, args.uid, args.user_id)
        print(f'Acceso asignado a {name}, rol {role}.')
    except (ValueError, sqlite3.Error) as exc:
        parser.exit(1, f'No se asignó acceso: {exc}\n')
