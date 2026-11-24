ALTER TABLE access_requests ADD COLUMN status TEXT NOT NULL DEFAULT 'pending';
ALTER TABLE access_requests ADD COLUMN company_id TEXT NOT NULL DEFAULT 'ventas-en-ruta';
ALTER TABLE access_requests ADD COLUMN company_name TEXT NOT NULL DEFAULT 'Ventas en Ruta';
ALTER TABLE access_requests ADD COLUMN decided_at TEXT;
ALTER TABLE state ADD COLUMN company_id TEXT NOT NULL DEFAULT 'ventas-en-ruta';
ALTER TABLE firebase_access ADD COLUMN company_id TEXT NOT NULL DEFAULT 'ventas-en-ruta';
CREATE INDEX access_requests_company_status ON access_requests(company_id,status,requested_at);
