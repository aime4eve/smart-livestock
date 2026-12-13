#!/usr/bin/env bash
set -euo pipefail

# Generate the self-signed intranet TLS certificate used by the dev/test
# stacks (Issue #81). The certificate is NOT committed to the repository;
# each deploy host generates its own copy at smart-livestock-server/secrets/certs/.
#
#   Expiry: 3650 days from generation. Regenerate by deleting
#   secrets/certs/{fullchain.pem,privkey.pem} and re-running this script,
#   then redeploy (./scripts/deploy.sh dev|test) and re-trust on clients
#   (Android build embeds the public cert — see Mobile network_security_config).
#
# SAN includes the intranet host IP so curl/browsers can validate by IP.
OUT_DIR="$(cd "$(dirname "$0")/../.." && pwd)/secrets/certs"
mkdir -p "$OUT_DIR"

openssl req -x509 -nodes -newkey rsa:2048 -sha256 -days 3650 \
  -keyout "$OUT_DIR/privkey.pem" \
  -out "$OUT_DIR/fullchain.pem" \
  -subj "/CN=smart-livestock-intranet/O=HKTAgentic" \
  -addext "subjectAltName=IP:172.22.1.123,DNS:localhost,IP:127.0.0.1"

chmod 600 "$OUT_DIR/privkey.pem"
chmod 644 "$OUT_DIR/fullchain.pem"
echo "Generated intranet TLS cert (valid 3650 days):"
openssl x509 -in "$OUT_DIR/fullchain.pem" -noout -subject -dates
openssl x509 -in "$OUT_DIR/fullchain.pem" -noout -text | grep -A1 "Subject Alternative Name"
