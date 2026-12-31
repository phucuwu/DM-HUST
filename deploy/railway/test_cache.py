"""Run python deploy/railway/test_cache.py with Docker from the repository root."""

from http.client import HTTPConnection
from pathlib import Path
from subprocess import check_output
from tempfile import TemporaryDirectory
from time import sleep
import unittest


class CacheTest(unittest.TestCase):
    def test_asset_headers(self):
        with TemporaryDirectory() as directory:
            site = Path(directory)
            assets = site / "assets"
            assets.mkdir()
            (site / "index.html").write_text("shell")
            for name in ("app-aB_12-34.js", "messages.en-DT49caS_.js", "app-12345678.css", "app.js",
                         "app-short.css", "app-12345678.svg", "app-12345678.html"):
                (assets / name).write_text("asset")

            config = Path(__file__).with_name("Caddyfile").resolve()
            container = check_output([
                "docker", "run", "--rm", "-d", "-p", "127.0.0.1::8080",
                "-v", f"{site}:/app/site:ro", "-v", f"{config}:/etc/caddy/Caddyfile:ro",
                "caddy:2.11.9-alpine",
            ], text=True).strip()
            try:
                address = check_output(["docker", "port", container, "8080"], text=True).strip()
                for attempt in range(50):
                    try:
                        self.check(address, "/login", 200, "no-cache")
                        break
                    except OSError:
                        if attempt == 49:
                            raise
                        sleep(0.1)
                immutable = "public, max-age=31536000, immutable"
                script = "/assets/app-aB_12-34.js"
                etag = self.check(address, script, 200, immutable)
                self.check(address, script, 304, None, {"If-None-Match": etag})
                self.check(address, script, 206, None, {"Range": "bytes=0-1"})
                self.check(address, "/assets/messages.en-DT49caS_.js", 200, immutable)
                self.check(address, "/assets/app-12345678.css", 200, immutable)
                self.check(address, "/assets/gone-12345678.js", 404, None)
                for name in ("app.js", "app-short.css", "app-12345678.svg", "app-12345678.html"):
                    self.check(address, "/assets/" + name, 200, None)
                for path in ("/index.html", "/nested/app-12345678.js"):
                    self.check(address, path, 200, "no-cache")
            finally:
                check_output(["docker", "rm", "-f", container])

    def check(self, address, path, status, policy, headers=None):
        connection = HTTPConnection(address, timeout=5)
        try:
            connection.request("GET", path, headers=headers or {})
            response = connection.getresponse()
            self.assertEqual(response.status, status, path)
            self.assertEqual(response.getheader("Cache-Control"), policy, path)
            if policy == "no-cache":
                self.assertEqual(response.read(), b"shell")
            return response.getheader("ETag")
        finally:
            connection.close()


if __name__ == "__main__":
    unittest.main()
