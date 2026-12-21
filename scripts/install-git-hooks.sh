#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$REPO_ROOT"

chmod +x mvnw .githooks/pre-commit .githooks/pre-push \
  .claude/hooks/git-gate.sh \
  .agents/hooks/pre-command-gate.sh

git config core.hooksPath .githooks
echo "Activated versioned Git hooks (.githooks/pre-commit & .githooks/pre-push)."
