# Image Docker de MS7 - WellNest AI Engine (FastAPI), utilisee par docker-compose.yml a la racine
FROM python:3.12-slim
WORKDIR /app
# MS7_HOST=0.0.0.0 : ecoute sur toutes les interfaces, pour que « docker run -p 8087:8087 » fonctionne aussi seul.
# (127.0.0.1 par defaut hors Docker ; docker-compose.yml le remplace par « ms7 », le nom annonce a Eureka.)
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1 PYTHONIOENCODING=utf-8 MS7_HOST=0.0.0.0
# Paquets precompiles uniquement : aucun script d'installation n'est execute
COPY requirements.txt .
RUN pip install --no-cache-dir --disable-pip-version-check --only-binary ':all:' -r requirements.txt
COPY app ./app
# Utilisateur sans droits ; data/ sert seulement a la base SQLite locale (Docker utilise PostgreSQL, base ms7_db)
RUN useradd --system --uid 1001 wellnest && mkdir -p data && chown wellnest data
USER wellnest
EXPOSE 8087
CMD ["python", "-m", "app.main"]
