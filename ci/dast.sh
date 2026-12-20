#!/usr/bin/env bash
# DAST: levanta SportPass en contenedores efímeros y lo ataca con OWASP ZAP (API scan, activo y autenticado).
#
#   bash ci/dast.sh            # desde la raíz del repo (necesita Docker)
#
# Pasos:
#   1. Postgres + backend (Dockerfile real) con secretos aleatorios de un solo uso.
#   2. Crea un usuario ADMIN de prueba y obtiene su cookie de sesión: ZAP escanea también lo que está detrás del login.
#   3. Descarga el contrato OpenAPI (/v3/api-docs) para que ZAP conozca todos los endpoints y sus parámetros.
#   4. ZAP: escaneo pasivo + activo (inyección SQL, XSS, path traversal, SSRF, etc.).
#      Falla (exit 1) si aparece alguna regla marcada FAIL en ci/zap/rules.tsv.
#   5. Reportes en ci/zap/out/ (HTML, JSON, Markdown) y destrucción del entorno.
set -euo pipefail

cd "$(dirname "$0")/.."
COMPOSE="docker compose -f ci/docker-compose.dast.yml"
OUT="ci/zap/out"
ZAP_IMAGE="${ZAP_IMAGE:-ghcr.io/zaproxy/zaproxy:stable}"
API="http://127.0.0.1:8080"
COOKIES="$OUT/.cookies"

# Git Bash en Windows: que no reescriba las rutas de los contenedores (/zap/wrk) y usar la ruta de Windows para montar.
export MSYS_NO_PATHCONV=1
HOST_PWD="$(pwd -W 2>/dev/null || pwd)"

export CI_DB_PASSWORD="$(openssl rand -hex 24)"
export CI_JWT_SECRET="$(openssl rand -hex 32)"

limpiar() {
  local code=$?
  if [ "$code" -ne 0 ] && [ "$code" -ne 1 ]; then
    echo "::group::Logs del backend"; $COMPOSE logs backend | tail -200 || true; echo "::endgroup::"
  fi
  $COMPOSE down -v --remove-orphans >/dev/null 2>&1 || true
  rm -f "$COOKIES"
  exit "$code"
}
trap limpiar EXIT

rm -rf "$OUT" && mkdir -p "$OUT"

echo "==> Levantando el entorno efímero"
$COMPOSE up -d --build --wait

echo "==> Usuario ADMIN de prueba"
EMAIL="zap-$(openssl rand -hex 4)@sportpass.test"
PASS="$(openssl rand -hex 16)"
curl -fsS -X POST "$API/api/auth/register" -H 'Content-Type: application/json' \
  -d "{\"email\":\"$EMAIL\",\"password\":\"$PASS\",\"nombre\":\"ZAP\"}" > /dev/null
$COMPOSE exec -T db psql -q -U sportpass -d sportpass -c "UPDATE usuarios SET rol = 'ADMIN' WHERE email = '$EMAIL';"
# El rol viaja en el JWT: login de nuevo para recibir un token de ADMIN.
curl -fsS -c "$COOKIES" -X POST "$API/api/auth/login" -H 'Content-Type: application/json' \
  -d "{\"email\":\"$EMAIL\",\"password\":\"$PASS\"}" > /dev/null
JWT="$(awk '$6 == "jwt" { print $7 }' "$COOKIES")"
rm -f "$COOKIES"
[ -n "$JWT" ] || { echo "No se obtuvo el cookie de sesión"; exit 3; }

echo "==> Contrato OpenAPI"
cp ci/zap/rules.tsv "$OUT/rules.tsv"
curl -fsS -b "jwt=$JWT" "$API/v3/api-docs" -o "$OUT/openapi-completo.json"
# Fuera del escaneo activo: estos endpoints llaman a la API real de Mercado Pago (un tercero).
# Atacarlos sería mandarle cientos de requests maliciosos a un servicio que no es nuestro.
node -e '
  const fs = require("fs");
  const [entrada, salida, ...excluir] = process.argv.slice(1);
  const spec = JSON.parse(fs.readFileSync(entrada, "utf8"));
  for (const p of excluir) delete spec.paths[p];
  fs.writeFileSync(salida, JSON.stringify(spec));
  console.log(`${Object.keys(spec.paths).length} rutas a escanear (excluidas: ${excluir.join(", ")})`);
' "$OUT/openapi-completo.json" "$OUT/openapi.json" /api/pagos/webhook /api/compras/iniciar-pago
chmod -R a+rwX "$OUT"   # ZAP corre como el usuario "zap" (uid 1000) y escribe acá los reportes

echo "==> OWASP ZAP (hasta ~15 minutos)"
set +e
docker run --rm --network sportpass-dast_default \
  -v "$HOST_PWD/$OUT:/zap/wrk:rw" \
  -e ZAP_AUTH_HEADER=Cookie -e ZAP_AUTH_HEADER_VALUE="jwt=$JWT" -e ZAP_AUTH_HEADER_SITE=backend \
  "$ZAP_IMAGE" zap-api-scan.py \
    -t /zap/wrk/openapi.json -f openapi -O http://backend:8080 \
    -c rules.tsv -I \
    -r report.html -J report.json -w report.md \
    -z "-config scanner.maxRuleDurationInMins=2 -config scanner.maxScanDurationInMins=15 -config scanner.threadPerHost=4"
ZAP_EXIT=$?
set -e

# Resumen para la pestaña del job en GitHub Actions.
if [ -n "${GITHUB_STEP_SUMMARY:-}" ] && [ -f "$OUT/report.md" ]; then
  { echo "## OWASP ZAP (DAST)"; echo; cat "$OUT/report.md"; } >> "$GITHUB_STEP_SUMMARY"
fi

# zap-api-scan: 0 = sin fallas, 1 = hay alertas FAIL, 2 = solo avisos (con -I no corta), 3 = error del escaneo.
case "$ZAP_EXIT" in
  0|2) echo "DAST OK: ninguna regla bloqueante"; exit 0 ;;
  1)   echo "DAST BLOQUEADO: ZAP encontró vulnerabilidades (ver $OUT/report.html)"; exit 1 ;;
  *)   echo "DAST: error al ejecutar ZAP (código $ZAP_EXIT)"; exit 3 ;;
esac
