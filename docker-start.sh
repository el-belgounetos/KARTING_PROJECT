#!/usr/bin/env bash
set -e

echo "==================================================="
echo "  GMK Tournament Event System - Docker Launcher"
echo "==================================================="

if [ "$1" == "--postgres" ]; then
    echo "[MODE] Démarrage avec PostgreSQL..."
    echo "       (Le mot de passe de la base est POSTGRES_PASSWORD, dans le fichier .env)"
    export SPRING_PROFILES_ACTIVE=postgres
    docker compose --profile postgres up --build -d
else
    echo "[MODE] Démarrage standard avec H2..."
    echo "       (Pour activer PostgreSQL : ./docker-start.sh --postgres)"
    docker compose up --build -d
fi

echo ""
echo "==================================================="
echo "[OK] Services en cours d'exécution :"
echo "  - Site du tournoi : http://localhost:4200"
echo "  - API             : http://localhost:8081/swagger-ui/index.html"
echo "==================================================="
