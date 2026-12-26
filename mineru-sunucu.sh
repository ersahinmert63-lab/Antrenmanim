#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
UVICORN_BIN="$SCRIPT_DIR/.mineru-venv/bin/uvicorn"
PORT="${MINERU_PORT:-8766}"

if [[ ! -x "$UVICORN_BIN" ]]; then
  echo "Hata: uvicorn bulunamadı ($UVICORN_BIN)."
  exit 1
fi

WIFI_IP="$(ipconfig getifaddr en0 2>/dev/null || ipconfig getifaddr en1 2>/dev/null || echo "127.0.0.1")"
echo "Antrenmanım MinerU Yerel Sunucu başlatılıyor (SADECE yerel Wi-Fi ağı)..."
echo "Telefon Ayarlar > MinerU Sunucu Adresi alanına şunu girin:"
echo "  http://${WIFI_IP}:${PORT}"
echo "Durdurmak için: Ctrl+C"
echo ""

PYTHONPATH="$SCRIPT_DIR/mineru-server" exec "$UVICORN_BIN" server:app --host 0.0.0.0 --port "$PORT"
