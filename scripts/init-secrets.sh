#!/usr/bin/env bash
# Creates any MISSING secret files under ./secrets (never overwrites). Works in Git Bash / WSL / macOS / Linux.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p secrets

gen() {  # gen <file> <command...>   -> writes the command's stdout WITHOUT a trailing newline
  local f="secrets/$1"; shift
  if [ -f "$f" ]; then echo "exists   $f"; else printf '%s' "$("$@")" > "$f"; echo "created  $f"; fi
}

gen db_password               openssl rand -hex 16
gen notes_client_secret       openssl rand -hex 24
gen bootstrap_admin_password  openssl rand -base64 18
gen grafana_admin_password    openssl rand -base64 18
# Google login is optional; "disabled" keeps the app starting without credentials.
gen google_client_id          printf 'disabled'
gen google_client_secret      printf 'disabled'

if [ ! -f secrets/jwt_private.pem ]; then
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out secrets/jwt_private.pem   # PKCS#8
  openssl rsa -pubout -in secrets/jwt_private.pem -out secrets/jwt_public.pem
  echo "created  secrets/jwt_private.pem + jwt_public.pem"
fi

# Local dev only: containers run as a non-root user and must be able to read bind-mounted secret files.
chmod 644 secrets/* 2>/dev/null || true
echo "Done. secrets/ is git-ignored. Admin login: admin@nexus.local / $(cat secrets/bootstrap_admin_password)"
