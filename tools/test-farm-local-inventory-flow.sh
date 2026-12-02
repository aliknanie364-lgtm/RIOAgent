#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="$ROOT/app/src/main/java/com/rioagent/app/FarmAutomationService.java"
need() { grep -Fq "$1" "$SRC" || { echo "FAIL: missing workflow contract: $1" >&2; exit 1; }; }
need 'WAIT_LOCAL_INVENTORY'
need 'case WAIT_FIELD: return Stage.WAIT_LOCAL_INVENTORY;'
need 'case WAIT_LOCAL_INVENTORY: return Stage.WAIT_SEEDS;'
need 'case WAIT_LOCAL_INVENTORY: return "الوصول إلى المخزون المحلي واستلام البذور";'
need 'value==Stage.WAIT_LOCAL_INVENTORY'
need '"المخزون المحلي"'
need '"local inventory"'
need '"estoque local"'
need 'rio_farm_progress_293'
need '.putInt("version", 2)'
need 'if(p.getInt("version",0)!=2) return;'
echo 'PASS: local inventory precedes seed pickup, has OCR aliases and navigation gate, and progress schema is versioned'
