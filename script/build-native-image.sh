#!/usr/bin/env bash
#
# Compila (multi-stage con GraalVM Community Edition) y construye la imagen
# Docker del microservicio en modo nativo.
#
# Solo construye la imagen: no despliega el contenedor. Para levantarla junto a
# su base de datos, usar docker-compose (ver docker-compose/README.md):
#
#   cd docker-compose
#   docker compose --profile native up -d
#
# Uso:
#   bash script/build-native-image.sh
#
# Variables opcionales:
#   IMAGE_NAME (default: system-tracker-service)
#   IMAGE_TAG  (default: native)
#
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
cd "${PROJECT_DIR}"

IMAGE_NAME="${IMAGE_NAME:-system-tracker-service}"
IMAGE_TAG="${IMAGE_TAG:-native}"
DOCKERFILE="docker/Dockerfile.native-community"

if ! command -v docker >/dev/null 2>&1; then
    echo "ERROR: Docker no está instalado o no está en el PATH." >&2
    exit 1
fi

echo "==> Construyendo la imagen ${IMAGE_NAME}:${IMAGE_TAG} (nativo / GraalVM CE)..."
docker build -f "${DOCKERFILE}" -t "${IMAGE_NAME}:${IMAGE_TAG}" .

echo "==> Listo: ${IMAGE_NAME}:${IMAGE_TAG}"
echo "    Para levantarla con su base de datos: cd docker-compose && docker compose --profile native up -d"
