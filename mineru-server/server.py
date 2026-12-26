"""Yerel Wi-Fi ağı için isteğe bağlı Antrenmanım MinerU FastAPI sunucusu.

Güvenlik: Sadece özel yerel ağ (RFC1918) ve loopback IP adreslerine izin verir.
İnternete açık sunucu olarak çalıştırılmamalıdır.
"""

from __future__ import annotations

import ipaddress
import json
import os
import subprocess
import tempfile
from pathlib import Path

from fastapi import FastAPI, File, HTTPException, Request, UploadFile
from fastapi.responses import JSONResponse

PROJECT_ROOT = Path(__file__).resolve().parent.parent
MINERU_BIN = PROJECT_ROOT / ".mineru-venv" / "bin" / "mineru-kit"
DEFAULT_TIER = os.environ.get("MINERU_TIER", "standard")
MAX_PDF_BYTES = 25 * 1024 * 1024

app = FastAPI(title="Antrenmanım MinerU Yerel Sunucu", version="1.0.0")


def _is_local_ip(host: str | None) -> bool:
    if not host:
        return False
    try:
        ip = ipaddress.ip_address(host)
        return ip.is_loopback or ip.is_private or ip.is_link_local
    except ValueError:
        return False


@app.middleware("http")
async def restrict_to_local_network(request: Request, call_next):
    client_host = request.client.host if request.client else None
    if not _is_local_ip(client_host):
        return JSONResponse(
            status_code=403,
            content={"error": "Yalnızca yerel ağ (LAN) istemcilerine izin verilir."},
        )
    return await call_next(request)


def _read_mineru_version() -> str:
    if not MINERU_BIN.exists():
        return "kurulu değil"
    try:
        res = subprocess.run(
            [str(MINERU_BIN), "version", "--json"],
            capture_output=True,
            text=True,
            timeout=10,
        )
        if res.returncode == 0 and res.stdout.strip():
            data = json.loads(res.stdout)
            return str(data.get("mineru_version") or data.get("version") or res.stdout.strip())
    except Exception:
        pass
    return "4.x"


@app.get("/health")
def health():
    if not MINERU_BIN.exists():
        raise HTTPException(status_code=503, detail="MinerU venv bulunamadı.")
    return {
        "status": "ok",
        "service": "antrenmanim-mineru",
        "mineruVersion": _read_mineru_version(),
        "tier": DEFAULT_TIER,
    }


@app.post("/parse")
async def parse_pdf(file: UploadFile = File(...)):
    if not MINERU_BIN.exists():
        raise HTTPException(status_code=503, detail="MinerU kurulu değil (.mineru-venv).")

    file_name = Path(file.filename or "program.pdf").name
    if not file_name.lower().endswith(".pdf"):
        raise HTTPException(status_code=400, detail="Yalnızca .pdf dosyası kabul edilir.")

    content = await file.read()
    if not content:
        raise HTTPException(status_code=400, detail="Boş dosya gönderildi.")
    if len(content) > MAX_PDF_BYTES:
        raise HTTPException(status_code=413, detail="Dosya boyutu 25 MB sınırını aşıyor.")

    with tempfile.TemporaryDirectory(prefix="antrenmanim_mineru_") as tmp:
        tmp_dir = Path(tmp)
        pdf_path = tmp_dir / file_name
        md_path = tmp_dir / "output.md"
        json_path = tmp_dir / "output.json"
        pdf_path.write_bytes(content)

        for fmt, out_path in (("markdown", md_path), ("middle_json", json_path)):
            proc = subprocess.run(
                [
                    str(MINERU_BIN),
                    "parse",
                    str(pdf_path),
                    "--tier",
                    DEFAULT_TIER,
                    "--disable-image-analysis",
                    "-f",
                    fmt,
                    "-o",
                    str(out_path),
                ],
                capture_output=True,
                text=True,
                timeout=300,
            )
            if proc.returncode != 0 or not out_path.exists():
                detail = (proc.stderr or proc.stdout or "Bilinmeyen MinerU hatası").strip()[-500:]
                raise HTTPException(status_code=500, detail=f"MinerU ({fmt}) hatası: {detail}")

        markdown = md_path.read_text(encoding="utf-8")
        middle_json = json.loads(json_path.read_text(encoding="utf-8"))
        return {
            "fileName": file_name,
            "tier": DEFAULT_TIER,
            "markdown": markdown,
            "middleJson": middle_json,
        }
