"""Page groups and English texts that arrive late or never. Run from frontend/ after `npm run build`:

    python browser_tests/test_late_files.py -v

Setup is in test_login_startup.py. The API answers are local fixtures.
"""

import json
import re
import unittest
from urllib.parse import urlsplit

from playwright.sync_api import expect, sync_playwright

from test_login_startup import DIST

ORIGIN = "https://late.test"
INDEX = (DIST / "index.html").read_text(encoding="utf-8")
ENTRY = re.search(r'src="/assets/(index-[^"]+\.js)"', INDEX).group(1)
NEW_ENTRY = "index-NewBuild.js"
ME = {
    "accountId": "00000000-0000-0000-0000-000000000001", "email": "an@example.invalid", "classification": "STUDENT",
    "fullName": "An", "roles": ["STUDENT"], "mustChangePassword": False, "profileStatus": "APPROVED",
}
HOME = {"profile": {"studentId": "20210001", "fullName": "An", "profileStatus": "APPROVED"}, "room": {"state": "NONE"}, "adminChangeNotice": None}


class LateFiles(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        playwright = sync_playwright().start()
        cls.addClassCleanup(playwright.stop)
        cls.browser = playwright.chromium.launch()
        cls.addClassCleanup(cls.browser.close)

    def setUp(self):
        self.deployed = False  # the server has a new build; files of the old one are gone
        self.lost = lambda path: False  # connection drops for these paths
        self.gone = lambda path: False  # 404 for these paths
        self.documents = 0
        self.asked = []
        self.context = self.browser.new_context()
        self.addCleanup(self.context.close)
        self.page = self.context.new_page()
        self.errors = []
        self.page.on("pageerror", lambda error: self.errors.append(str(error)))
        self.page.route("**/*", lambda route: route.abort())
        self.page.route(ORIGIN + "/**", self.serve)

    def serve(self, route):
        path = urlsplit(route.request.url).path
        self.asked.append(path)
        if route.request.resource_type == "document":
            self.documents += 1
        if self.lost(path):
            route.abort("connectionreset")
        elif path.startswith("/api/"):
            body = {"/api/me": ME, "/api/me/home": HOME}.get(path)
            route.fulfill(status=200 if body else 404, json={"success": bool(body), "data": body, "message": None})
        elif path.startswith("/assets/"):
            name = path[len("/assets/"):]
            from_new = NEW_ENTRY in (name, urlsplit(route.request.headers.get("referer", "")).path.split("/")[-1])
            if self.gone(path) or (self.deployed and name.endswith(".js") and not from_new and self.documents < 2):
                route.fulfill(status=404)
            else:
                file = DIST / "assets" / (ENTRY if name == NEW_ENTRY else name)
                body = file.read_text(encoding="utf-8")
                kind = "text/css" if name.endswith(".css") else "text/javascript"
                route.fulfill(body=body.replace(ENTRY, NEW_ENTRY) if self.deployed else body, content_type=kind)
        else:
            route.fulfill(body=INDEX.replace(ENTRY, NEW_ENTRY) if self.deployed else INDEX, content_type="text/html")

    def open_home(self):
        """The home page, with the page group not downloaded yet."""
        self.page.goto(ORIGIN + "/", wait_until="commit")
        expect(self.page.locator("main h1")).to_be_visible()

    def open_invoices(self):
        self.page.locator('aside a[href="/hoa-don"]').click()

    def expect_invoices(self):
        expect(self.page.locator("main h1")).to_have_text("Hóa đơn của tôi")
        self.assertEqual(urlsplit(self.page.url).path, "/hoa-don")
        self.assertEqual(self.errors, [])

    def expect_retry_screen(self):
        expect(self.page.get_by_text("Không tải được trang này")).to_be_visible(timeout=10000)
        expect(self.page.locator("aside nav")).to_be_visible()
        self.assertEqual(self.errors, [])

    def test_file_removed_by_a_deploy_ends_in_one_reload(self):
        self.gone = lambda path: "/student-" in path and not self.deployed  # no download before the deploy
        self.open_home()
        self.page.wait_for_timeout(800)  # the failed idle download must not reload or show anything
        self.assertEqual(self.documents, 1)
        self.deployed = True
        self.open_invoices()
        self.expect_invoices()
        self.page.wait_for_timeout(800)
        self.assertEqual([p for p in self.asked if p.endswith(NEW_ENTRY)], ["/assets/" + NEW_ENTRY])
        self.assertEqual(self.page.evaluate("performance.getEntriesByType('navigation')[0].type"), "reload")

    def test_file_missing_from_the_new_build_too_does_not_loop(self):
        self.gone = lambda path: "/student-" in path
        self.open_home()
        self.deployed = True
        self.open_invoices()
        self.expect_retry_screen()
        self.page.wait_for_timeout(1500)
        self.expect_retry_screen()
        self.assertEqual(len([p for p in self.asked if p.endswith(NEW_ENTRY)]), 1)

    def test_dropped_connection_then_retry_keeps_the_app_open(self):
        self.lost = lambda path: "/student-" in path
        self.open_home()
        self.open_invoices()
        self.expect_retry_screen()
        self.page.evaluate("window.sameDocument = true")
        self.lost = lambda path: False
        self.page.get_by_role("button", name="Thử lại").click()
        self.expect_invoices()
        self.assertTrue(self.page.evaluate("window.sameDocument"))

    def test_shared_file_dropped_then_retry(self):
        shared = lambda path: path.endswith(".js") and not re.search(r"/(index|student|staff|finance)-", path)
        self.lost = shared
        self.open_home()
        self.open_invoices()
        self.expect_retry_screen()
        self.lost = lambda path: False
        self.page.get_by_role("button", name="Thử lại").click()
        self.expect_invoices()

    def test_retry_while_offline_stays_in_the_app(self):
        self.lost = lambda path: "/student-" in path
        self.open_home()
        self.lost = lambda path: True
        self.open_invoices()
        self.expect_retry_screen()
        self.page.evaluate("window.sameDocument = true")
        self.page.get_by_role("button", name="Thử lại").click()
        self.page.wait_for_timeout(500)
        self.expect_retry_screen()
        self.assertTrue(self.page.evaluate("window.sameDocument"))

    def test_saved_english_from_the_first_paint_or_whole_vietnamese(self):
        self.context.add_init_script("localStorage.setItem('dms.lang', 'en')")
        self.open_home()
        expect(self.page.locator("html")).to_have_attribute("lang", "en")
        expect(self.page.locator("aside nav")).to_contain_text("My invoices")
        self.lost = lambda path: "/messages.en-" in path
        self.open_home()
        expect(self.page.locator("html")).to_have_attribute("lang", "vi")
        expect(self.page.locator("aside nav")).to_contain_text("Hóa đơn")
        expect(self.page.locator("aside nav")).not_to_contain_text("My invoices")
        self.assertEqual(self.page.evaluate("localStorage.getItem('dms.lang')"), "en")


if __name__ == "__main__":
    unittest.main()
