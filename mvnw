#!/bin/sh
# Lightweight POSIX Maven Wrapper bootstrapper (Apache-2.0)
# Uses local 'mvn' if available, or downloads Apache Maven 3.9.9 into ~/.m2/wrapper/dists.
set -e

BASE_DIR="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
PROPS_FILE="$BASE_DIR/.mvn/wrapper/maven-wrapper.properties"

if [ -n "$MAVEN_HOME" ] && [ -x "$MAVEN_HOME/bin/mvn" ]; then
  exec "$MAVEN_HOME/bin/mvn" "$@"
fi

DIST_URL="$(grep '^distributionUrl=' "$PROPS_FILE" | cut -d'=' -f2- | tr -d '\r')"
MAVEN_VER="3.9.9"
WRAPPER_DIR="${HOME}/.m2/wrapper/dists/apache-maven-${MAVEN_VER}"
MVN_BIN="${WRAPPER_DIR}/apache-maven-${MAVEN_VER}/bin/mvn"

if [ ! -x "$MVN_BIN" ]; then
  if command -v mvn >/dev/null 2>&1; then
    exec mvn "$@"
  fi
  echo "[mvnw] Downloading Apache Maven ${MAVEN_VER}..." >&2
  mkdir -p "$WRAPPER_DIR"
  TMP_ZIP="${WRAPPER_DIR}/maven.zip"
  curl -fsSL "$DIST_URL" -o "$TMP_ZIP"
  unzip -q -o "$TMP_ZIP" -d "$WRAPPER_DIR"
  rm -f "$TMP_ZIP"
  chmod +x "$MVN_BIN"
fi

exec "$MVN_BIN" "$@"
