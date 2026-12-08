"""Small local OCR sidecar for image-to-text knowledge ingestion."""

from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from io import BytesIO
import json
import os
from pathlib import Path
import subprocess
import tempfile

from PIL import Image, ImageOps, UnidentifiedImageError


MAX_BYTES = int(os.environ.get("OCR_MAX_BYTES", str(10 * 1024 * 1024)))
MAX_PIXELS = int(os.environ.get("OCR_MAX_PIXELS", "20000000"))
OCR_LANGUAGES = os.environ.get("OCR_LANGUAGES", "chi_sim+eng")


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path != "/health":
            self.send_error(404)
            return
        self.reply(200, {"status": "UP", "languages": OCR_LANGUAGES})

    def do_POST(self):
        if self.path != "/ocr":
            self.send_error(404)
            return
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if length < 1 or length > MAX_BYTES:
                self.reply(413, {"error": "image size must be between 1 byte and configured limit"})
                return
            data = self.rfile.read(length)
            with Image.open(BytesIO(data)) as original:
                if original.format not in {"PNG", "JPEG", "GIF", "WEBP"}:
                    self.reply(415, {"error": "only PNG, JPEG, GIF, and WebP images are supported"})
                    return
                if original.width * original.height > MAX_PIXELS:
                    self.reply(413, {"error": "image dimensions exceed configured pixel limit"})
                    return
                original.seek(0)
                image = ImageOps.exif_transpose(original.convert("RGB"))
                with tempfile.TemporaryDirectory(prefix="learning-ocr-") as directory:
                    input_path = Path(directory) / "image.png"
                    image.save(input_path, format="PNG")
                    completed = subprocess.run(
                        ["tesseract", str(input_path), "stdout", "-l", OCR_LANGUAGES, "--psm", "6"],
                        check=True,
                        capture_output=True,
                        text=True,
                        timeout=30,
                    )
            self.reply(200, {"text": completed.stdout.strip()})
        except (UnidentifiedImageError, OSError, ValueError):
            self.reply(415, {"error": "uploaded content is not a supported image"})
        except subprocess.TimeoutExpired:
            self.reply(504, {"error": "OCR processing exceeded 30 seconds"})
        except subprocess.CalledProcessError as error:
            self.reply(500, {"error": error.stderr[-1000:]})

    def reply(self, status, payload):
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, format_string, *args):
        print("%s - %s" % (self.address_string(), format_string % args), flush=True)


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", 8086), Handler).serve_forever()
