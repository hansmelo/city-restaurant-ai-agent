#!/usr/bin/env bash
set -euo pipefail

PAYLOAD=$(cat)
CMD=$(python3 -c 'import sys,json; d=json.loads(sys.argv[1]); print(d.get("toolCall",{}).get("args",{}).get("CommandLine",""))' "$PAYLOAD")
CWD=$(python3 -c 'import sys,json; d=json.loads(sys.argv[1]); print(d.get("cwd","."))' "$PAYLOAD")

deny() {
  python3 -c 'import json,sys; print(json.dumps({"decision":"deny","reason":sys.argv[1]}))' "$1"
  exit 0
}

for flag in "--no-verify" "core.hooksPath" "skipTests" "maven.test.skip" "jacoco.skip" "spotbugs.skip" "pmd.skip" "cpd.skip" "spotless.check.skip" "dependency-check.skip"; do
  if [[ "$CMD" == *"$flag"* ]]; then
    deny "HARNESS BLOCKED: Bypassing quality or security gates ('$flag') is strictly forbidden."
  fi
done

cd "$CWD"

if [[ "$CMD" =~ (^|[;&|[:space:]])git[[:space:]]+commit([[:space:]]|$) ]]; then
  if ! command -v java >/dev/null 2>&1; then
    deny "COMMIT BLOCKED: JDK 21+ is required to verify >=80% JaCoCo coverage, PMD, SpotBugs, and ArchUnit gates before committing."
  fi
  if ! ./mvnw spotless:check pmd:check pmd:cpd-check test jacoco:report jacoco:check spotbugs:check -q >/dev/null 2>&1; then
    deny "COMMIT BLOCKED: Failed >=80% JaCoCo test coverage, PMD quality, Spotless format, CleanArchTest, or SpotBugs/FindSecBugs security checks. Fix issues and add tests first."
  fi
  if command -v trivy >/dev/null 2>&1; then
    if ! trivy fs --scanners vuln,secret --severity HIGH,CRITICAL --exit-code 1 --quiet . >/dev/null 2>&1; then
      deny "COMMIT BLOCKED: Trivy found HIGH/CRITICAL vulnerabilities or hardcoded secrets."
    fi
  fi
fi

if [[ "$CMD" =~ (^|[;&|[:space:]])git[[:space:]]+push([[:space:]]|$) ]]; then
  if ! command -v java >/dev/null 2>&1; then
    deny "PUSH BLOCKED: JDK 21+ is required to run './mvnw verify' before pushing."
  fi
  if ! ./mvnw verify -q >/dev/null 2>&1; then
    deny "PUSH BLOCKED: './mvnw verify' failed (<80% coverage, OWASP CVSS >= 7.0 High/Critical vulnerability, PMD/SpotBugs quality failure, or ArchUnit violation)."
  fi
fi

echo '{"decision":"allow"}'
