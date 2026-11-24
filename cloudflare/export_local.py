"""Exportación consistente para D1. No exporta contraseñas ni tokens."""
import base64
import json
import sqlite3
from pathlib import Path

root = Path(__file__).resolve().parent
def sql(value):
    return "'" + str(value).replace("'", "''") + "'"

with sqlite3.connect(root.parent / 'backend/data/demo.sqlite') as db:
    db.execute('BEGIN')
    data = json.loads(db.execute('SELECT body FROM state WHERE id=1').fetchone()[0])
    for user in data['users']:
        user.pop('salt', None)
        user.pop('password', None)
    # Recibos Python conservados; el Worker compara su JSON semánticamente.
    lines = [f"INSERT INTO state(id,body) VALUES(1,{sql(json.dumps(data,ensure_ascii=False))});"]
    for uid, user_id in db.execute('SELECT uid,user_id FROM firebase_access'):
        lines.append(f'INSERT INTO firebase_access VALUES({sql(uid)},{int(user_id)});')
    for did, image, digest in db.execute('SELECT delivery_id,image,digest FROM evidence'):
        lines.append(f'INSERT INTO evidence VALUES({int(did)},{sql(base64.b64encode(image).decode())},{sql(digest)});')
    db.rollback()
(root / 'import-private.sql').write_text('\n'.join(lines)+'\n', encoding='utf-8')
print('Exportación local preparada sin contraseñas. Solo importar en una base nueva y vacía.')
