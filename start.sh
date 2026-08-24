#!/usr/bin/env sh
# Requires Docker. Copy .env.example to .env and fill the required secrets first.
set -e
if [ ! -f .env ]; then
  cp .env.example .env
  echo "Created .env from .env.example."
  echo "Fill JWT_ACCESS_SECRET, TWO_FACTOR_ENCRYPTION_KEY, and ORDER_DATA_ENCRYPTION_KEY, then re-run this script."
  exit 1
fi
docker compose up --build
