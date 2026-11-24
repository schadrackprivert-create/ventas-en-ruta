FROM python:3.12-slim
WORKDIR /app
COPY backend/requirements*.txt ./
RUN pip install --no-cache-dir -r requirements-deploy.txt && useradd --uid 10001 --create-home ventas && mkdir /data && chown ventas:ventas /data
COPY backend/*.py ./
USER ventas
ENV VENTAS_DB=/data/ventas.sqlite
EXPOSE 8000
# Un solo proceso: Store mantiene el estado SQLite en memoria; no escalar workers.
CMD ["gunicorn", "--bind", "0.0.0.0:8000", "--workers", "1", "--threads", "4", "--timeout", "60", "wsgi:build_app()"]
