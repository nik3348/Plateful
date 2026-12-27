import http.client
import io
import json
import tempfile
import threading
import unittest
from contextlib import redirect_stdout
from pathlib import Path

import connector


class StoreCase(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.folder = Path(folder.name)
        self.store = connector.Store(self.folder / "data" / "connector.db")

    def cli(self, *args, wait=0):
        out = io.StringIO()
        with redirect_stdout(out):
            code = connector.main(list(args), store=self.store, wait=wait)
        return code, out.getvalue()


class StoreTest(StoreCase):
    def test_resends_until_result(self):
        first = self.store.add({"do": "one"})
        second = self.store.add({"do": "two"})
        expected = [{"id": first, "command": {"do": "one"}}, {"id": second, "command": {"do": "two"}}]
        self.assertEqual(expected, self.store.sync({}, []))
        self.assertEqual(expected, self.store.sync({}, []))
        self.assertEqual(expected[1:], self.store.sync({}, [{"id": first, "message": "ok: done"}]))
        self.assertEqual("ok: done", self.store.result(first))
        self.assertIsNone(self.store.result(second))

    def test_ids_always_rise(self):
        ids = [self.store.add({}) for _ in range(20)]
        self.assertEqual(sorted(set(ids)), ids)
        fresh = connector.Store(self.folder / "other.db")
        connector.time.sleep(0.05)
        self.assertGreater(fresh.add({}), ids[-1])

    def test_cancel(self):
        waiting, sent = self.store.add({}), None
        self.assertTrue(self.store.cancel(waiting))
        self.assertEqual([], self.store.sync({}, []))
        sent = self.store.add({})
        self.store.sync({}, [])
        self.assertFalse(self.store.cancel(sent))  # the phone may already have applied it
        self.store.sync({}, [{"id": sent, "message": "ok: done"}])
        self.assertFalse(self.store.cancel(sent))
        self.assertFalse(self.store.cancel(12345))

    def test_data_folder_is_private(self):
        self.assertEqual(0o700, (self.folder / "data").stat().st_mode & 0o777)


class HttpTest(StoreCase):
    def setUp(self):
        super().setUp()
        self.server = connector.make_server("127.0.0.1", 0, "secret", self.store)
        threading.Thread(target=self.server.serve_forever, daemon=True).start()
        self.addCleanup(self.server.server_close)
        self.addCleanup(self.server.shutdown)

    def post(self, body, token="secret", length=None, path="/sync"):
        c = http.client.HTTPConnection(*self.server.server_address, timeout=5)
        self.addCleanup(c.close)
        headers = {"Content-Length": str(len(body) if length is None else length)}
        if token is not None:
            headers["Authorization"] = "Bearer " + token
        c.request("POST", path, body, headers)
        response = c.getresponse()
        return response.status, response.read()

    good = json.dumps({"snapshot": {"today": "2027-01-05"}, "results": []}).encode()

    def test_http_auth(self):
        for token in (None, "", "wrong", "s\u00e9cret"):
            self.assertEqual(401, self.post(self.good, token)[0])
        self.assertIsNone(self.store.snapshot())
        added = self.store.add({"do": "one"})
        status, body = self.post(self.good)
        self.assertEqual(200, status)
        self.assertEqual({"commands": [{"id": added, "command": {"do": "one"}}]}, json.loads(body))
        self.assertEqual({"today": "2027-01-05"}, self.store.snapshot()[0])

    def test_http_bad_body(self):
        for body in (b"{", b"[]", b"{}", b"\xff", b'{"snapshot": {}, "results": [1]}', b'{"snapshot": 1, "results": []}'):
            self.assertEqual(400, self.post(body)[0], body)
        self.assertEqual(413, self.post(b"{}", length=5 * 1024 * 1024 + 1)[0])
        self.assertEqual(404, self.post(self.good, path="/other")[0])
        self.assertIsNone(self.store.snapshot())
        self.assertEqual(200, self.post(self.good)[0])


class CliTest(StoreCase):
    def test_cli_waiting(self):
        code, out = self.cli('{"do": "settings", "skin": "jars"}')
        waiting = self.store.pending()
        self.assertEqual([{"do": "settings", "skin": "jars"}], [c["command"] for c in waiting])
        self.assertEqual(0, code)
        self.assertIn("waiting", out.lower())
        self.assertIn(str(waiting[0]["id"]), out)

    def answer(self, message):
        """Plays the phone: answers the next command it is given."""
        def phone():
            for _ in range(200):
                commands = self.store.sync({}, [])
                if commands:
                    self.store.sync({}, [{"id": commands[0]["id"], "message": message}])
                    return
                connector.time.sleep(0.02)
        thread = threading.Thread(target=phone)
        thread.start()
        self.addCleanup(thread.join)

    def test_cli_applied(self):
        self.answer("ok: settings changed")
        self.assertEqual((0, "ok: settings changed\n"), self.cli('{"do": "settings"}', wait=5))

    def test_cli_refused(self):
        self.answer("error: name is empty")
        self.assertEqual((1, "error: name is empty\n"), self.cli('{"do": "add"}', wait=5))

    def test_cli_rejects_non_objects(self):
        for text in ("hello", "[]", "{", '{"qty": NaN}', '{"qty": 1e999}'):
            code, _ = self.cli(text)
            self.assertEqual(2, code)
        self.assertEqual([], self.store.pending())

    def test_show_age(self):
        code, out = self.cli("show")
        self.assertEqual(1, code)
        self.assertIn("not synced yet", out)
        self.store.sync({"today": "2027-01-05", "recipes": [{"name": "Dal"}], "fridge": []}, [])
        code, out = self.cli("show")
        self.assertEqual(0, code)
        self.assertRegex(out, r"\d+ seconds? ago")
        self.assertIn("Dal", out)
        code, out = self.cli("show", "fridge")
        self.assertNotIn("Dal", out)
        self.assertIn("2027-01-05", out)
        self.assertEqual(2, self.cli("show", "garage")[0])

    def test_status_and_cancel(self):
        waiting = self.store.add({"do": "one"})
        self.assertIn(str(waiting), self.cli("status")[1])
        self.assertEqual(0, self.cli("cancel", str(waiting))[0])
        self.assertEqual([], self.store.pending())
        self.assertEqual(1, self.cli("cancel", str(waiting))[0])


if __name__ == "__main__":
    unittest.main()
