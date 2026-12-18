#!/bin/sh
set -eu
mkdir -p .secrets
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out .secrets/jwt-private.pem
openssl pkey -in .secrets/jwt-private.pem -pubout -out .secrets/jwt-public.pem
chmod 600 .secrets/jwt-private.pem
echo "Claves de desarrollo escritas en .secrets/ (no se versionan)."
