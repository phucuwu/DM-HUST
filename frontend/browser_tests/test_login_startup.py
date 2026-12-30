"""From frontend/, run these commands to test the production entry point.

    python -m pip install playwright
    python -m playwright install chromium
    npm run build
    python browser_tests/test_login_startup.py -v

The browser receives local fixtures for the session and Google stylesheet.
No backend or live Google Fonts connection is needed.
"""

import unittest
from pathlib import Path
from urllib.parse import urlsplit

from playwright.sync_api import expect, sync_playwright

DIST = Path(__file__).resolve().parents[1] / "dist"
ORIGIN = "https://login.test"


def serve_build(route):
    path = urlsplit(route.request.url).path
    if path == "/api/me":
        route.fulfill(status=401, json={})
    elif path == "/dang-nhap":
        route.fulfill(path=DIST / "index.html")
    elif path.startswith("/assets/") and "/" not in path[len("/assets/"):]:
        route.fulfill(path=DIST / path.lstrip("/"))
    else:
        route.abort()


class LoginStartup(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        playwright = sync_playwright().start()
        cls.addClassCleanup(playwright.stop)
        cls.browser = playwright.chromium.launch()
        cls.addClassCleanup(cls.browser.close)

    def setUp(self):
        self.page = self.browser.new_page()
        self.addCleanup(self.page.close)
        self.page.route("**/*", lambda route: route.abort())
        self.page.route(ORIGIN + "/**", serve_build)

    def open_login(self):
        # Waiting for window.load here would also wait for the stalled CSS.
        with self.page.expect_response(ORIGIN + "/api/me", timeout=5000) as session:
            self.page.goto(ORIGIN + "/dang-nhap", wait_until="commit")
        self.assertEqual(session.value.status, 401)
        password = self.page.locator('input[type="password"]')
        expect(password).to_be_visible()
        password.fill("test-only", timeout=5000)
        expect(password).to_have_value("test-only")
        return password

    def test_late_stylesheet_preserves_typing(self):
        pending = []
        self.page.route("https://fonts.googleapis.com/**", lambda route: pending.append(route))
        password = self.open_login()
        self.assertEqual(len(pending), 1)
        self.assertIn("family=Inter", pending[0].request.url)
        # A CSS marker proves the late response has been applied.
        pending[0].fulfill(content_type="text/css", body="body { --inter-test: ready }")
        expect(self.page.locator("body")).to_have_css("--inter-test", "ready")
        expect(password).to_be_focused()
        expect(password).to_have_value("test-only")

    def test_stylesheet_failure_allows_typing(self):
        self.page.route("https://fonts.googleapis.com/**", lambda route: route.abort())
        with self.page.expect_event("requestfailed", lambda req: "fonts.googleapis.com" in req.url):
            self.open_login()


if __name__ == "__main__":
    unittest.main()
