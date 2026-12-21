#!/usr/bin/env bash
set -euo pipefail

CMD=$(python3 -c "import sys, json; print(json.load(sys.stdin).get('tool_input', {}).get('command', ''))")

FORBIDDEN_FLAGS=(
  "--no-verify"
  "core.hooksPath"
  "skipTests"
  "maven.test.skip"
  "jacoco.skip"
  "spotbugs.skip"
  "pmd.skip"
  "cpd.skip"
  "spotless.check.skip"
  "dependency-check.skip"
)

for flag in "${FORBIDDEN_FLAGS[@]}"; do
  if [[ "$CMD" == *"$flag"* ]]; then
    echo "HARNESS BLOCKED: Bypassing quality or security gates ('$flag') is strictly forbidden." >&2
    exit 2
  fi
done

if [[ "$CMD" =~ (^|[;&|[:space:]])git[[:space:]]+commit([[:space:]]|$) ]]; then
  echo "[Harness Pre-Commit] Verifying Spotless, PMD/CPD, SpotBugs/FindSecBugs, ArchUnit & >=80% JaCoCo coverage..." >&2
  if ! ./mvnw spotless:check pmd:check pmd:cpd-check test jacoco:report jacoco:check spotbugs:check -q; then
    echo "COMMIT BLOCKED: Code failed formatting, static quality (PMD/SpotBugs), Clean Architecture (ArchUnit), or < 80% JaCoCo coverage. Fix issues and add tests before committing." >&2
    exit 2
  fi

  if command -v trivy >/dev/null 2>&1; then
    if ! trivy fs --scanners vuln,secret --severity HIGH,CRITICAL --exit-code 1 --quiet .; then
      echo "COMMIT BLOCKED: Trivy detected HIGH/CRITICAL vulnerability or hardcoded secret." >&2
      exit 2
    fi
  fi
fi

if [[ "$CMD" =~ (^|[;&|[:space:]])git[[:space:]]+push([[:space:]]|$) ]]; then
  echo "[Harness Pre-Push] Running full './mvnw verify' (>=80% coverage + OWASP CVSS >= 7.0 CVE gate)..." >&2
  if ! ./mvnw verify -q; then
    echo "PUSH BLOCKED: './mvnw verify' failed (<80% coverage, OWASP CVSS >= 7.0 High/Critical vulnerability, PMD/SpotBugs issue, or failing integration test)." >&2
    exit 2
  fi
fi

exit 0
