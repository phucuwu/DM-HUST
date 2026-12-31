"""Page groups and English texts that arrive late or never. Run from frontend/ after `npm run build`:

    python browser_tests/test_late_files.py -v

Setup is in test_login_startup.py. The API answers are local fixtures. BROWSER=firefox or webkit runs
another browser, after `python -m playwright install firefox webkit`.
"""

import os
import re
import unittest
from urllib.parse import urlsplit

from playwright.sync_api import Error, expect, sync_playwright

from test_login_startup import DIST

ORIGIN = "https://late.test"
INDEX = (DIST / "index.html").read_text(encoding="utf-8")
ENTRY = re.search(r'src="/assets/(index-[^"]+\.js)"', INDEX).group(1)
SCRIPTS = [file.name for file in (DIST / "assets").glob("*.js")]


def renamed(name):
    """The name in the next build. Vite puts a content hash in each name, so every changed file gets another one."""
    stem, content_hash = name[:-len("-12345678.js")], name[-len("12345678.js"):-len(".js")]
    return f"{stem}-{content_hash.swapcase()}.js"


def next_build(text):
    return re.sub("|".join(map(re.escape, SCRIPTS)), lambda match: renamed(match.group()), text)


NEW_ENTRY = renamed(ENTRY)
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
        cls.browser = getattr(playwright, os.environ.get("BROWSER", "chromium")).launch()
        cls.addClassCleanup(cls.browser.close)

    def setUp(self):
        self.deployed = False  # the server has a new build; files of the old one are gone
        self.lost = lambda path: False  # connection drops for these paths
        self.gone = lambda path: False  # 404 for these paths
        self.signed_out = False
        self.hold_reload = False  # the server accepts a reload but does not answer yet
        self.held = None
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
            if self.hold_reload:
                self.held = route
                return
        if self.lost(path):
            route.abort("connectionreset")
        elif path.startswith("/api/"):
            body = None if self.signed_out else {"/api/me": ME, "/api/me/home": HOME}.get(path)
            route.fulfill(status=200 if body else 401 if self.signed_out else 404, json={"success": bool(body), "data": body, "message": None})
        elif path.startswith("/assets/"):
            name = path[len("/assets/"):]
            files = {(renamed(script) if self.deployed else script): script for script in SCRIPTS}
            file = DIST / "assets" / files.get(name, name)
            if self.gone(path) or (name.endswith(".js") and name not in files) or not file.exists():
                route.fulfill(status=404)
            else:
                body = file.read_text(encoding="utf-8")
                kind = "text/css" if name.endswith(".css") else "text/javascript"
                route.fulfill(body=next_build(body) if self.deployed else body, content_type=kind)
        else:
            route.fulfill(body=next_build(INDEX) if self.deployed else INDEX, content_type="text/html")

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

    def test_reload_still_waiting_for_the_server_does_not_wipe_a_form_opened_meanwhile(self):
        self.gone = lambda path: "/student-" in path and not self.deployed
        self.open_home()
        self.page.wait_for_timeout(300)
        self.deployed = self.hold_reload = True
        # In-page steps, because Playwright itself waits for the pending navigation.
        self.page.evaluate('''() => {
            const later = (ms, step) => setTimeout(step, ms)
            later(50, () => document.querySelector('aside a[href="/hoa-don"]').click())
            later(1500, () => document.querySelector('a[href="/doi-mat-khau"]').click())
            later(1700, () => {
                const field = document.querySelector('input[type=password]')
                Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(field, 'typed text')
                field.dispatchEvent(new Event('input', { bubbles: true }))
            })
        }''')
        self.page.wait_for_timeout(2500)
        self.assertIsNotNone(self.held)
        try:
            self.held.fulfill(body=next_build(INDEX), content_type="text/html")
        except Error:
            pass  # the browser has dropped the request
        self.page.wait_for_timeout(500)
        self.assertEqual(urlsplit(self.page.url).path, "/doi-mat-khau")
        expect(self.page.locator("input[type=password]").first).to_have_value("typed text")

    def test_english_removed_by_a_deploy_keeps_a_half_filled_form_until_the_user_reloads(self):
        self.signed_out = True
        self.page.goto(ORIGIN + "/dang-nhap", wait_until="commit")
        email = self.page.locator("input[name=email]")
        email.fill("half@example.invalid")
        self.deployed = True
        self.page.get_by_role("button", name="English", exact=True).click()
        expect(self.page.get_by_role("alert")).to_contain_text("Nội dung đang nhập dở sẽ mất")
        expect(email).to_have_value("half@example.invalid")
        self.assertEqual(self.documents, 1)
        self.page.get_by_role("button", name="Tải lại bằng tiếng Anh").click()
        expect(self.page.locator("h1")).to_have_text("Sign in to HUST Dormitory")
        self.assertEqual(self.documents, 2)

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
