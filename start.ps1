# Requires Docker. Copy .env.example to .env and fill the required secrets first.
if (-not (Test-Path ".env")) {
    Copy-Item ".env.example" ".env"
    Write-Host "Created .env from .env.example."
    Write-Host "Fill JWT_ACCESS_SECRET, TWO_FACTOR_ENCRYPTION_KEY, and ORDER_DATA_ENCRYPTION_KEY, then re-run this script."
    exit 1
}

docker compose up --build
