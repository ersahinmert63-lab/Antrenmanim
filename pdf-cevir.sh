#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MINERU_BIN="$SCRIPT_DIR/.mineru-venv/bin/mineru-kit"
OUT_DIR="$SCRIPT_DIR/cikti"
TIER="${MINERU_TIER:-standard}"

if [[ $# -lt 1 ]]; then
  echo "Kullanım: ./pdf-cevir.sh <dosya.pdf>"
  echo "İsteğe bağlı: MINERU_TIER=flash|basic|standard|advanced ./pdf-cevir.sh <dosya.pdf>"
  exit 1
fi

INPUT_PDF="$1"
if [[ ! -f "$INPUT_PDF" ]]; then
  echo "Hata: PDF dosyası bulunamadı: $INPUT_PDF"
  exit 1
fi

if [[ ! -x "$MINERU_BIN" ]]; then
  echo "Hata: MinerU sanal ortamı bulunamadı ($MINERU_BIN)."
  echo "Kurulum:"
  echo "  /opt/homebrew/bin/python3.12 -m venv .mineru-venv"
  echo "  .mineru-venv/bin/pip install -U \"mineru>=4.0,<5\" fastapi uvicorn python-multipart"
  exit 1
fi

mkdir -p "$OUT_DIR"
FILE_NAME="$(basename "$INPUT_PDF")"
BASE_NAME="${FILE_NAME%.*}"
MD_OUT="$OUT_DIR/${BASE_NAME}.md"
JSON_OUT="$OUT_DIR/${BASE_NAME}.json"

echo "MinerU dönüştürme başlıyor (tier: $TIER)..."
echo "Kaynak PDF: $INPUT_PDF"

"$MINERU_BIN" parse "$INPUT_PDF" \
  --tier "$TIER" \
  --disable-image-analysis \
  -f markdown \
  -o "$MD_OUT"

"$MINERU_BIN" parse "$INPUT_PDF" \
  --tier "$TIER" \
  --disable-image-analysis \
  -f middle_json \
  -o "$JSON_OUT"

echo ""
echo "Tamamlandı!"
ls -lh "$MD_OUT" "$JSON_OUT"
echo ""
echo "Android uygulamasına aktarmak için 'MinerU (.md / .json) İçe Aktar' butonunu kullanın."
