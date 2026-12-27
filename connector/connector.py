"""Read and change the Toolbox app on the user's phone, over Tailscale.

  ./toolbox show [recipes|plan|shopping|fridge|reminders|settings]
  ./toolbox '{"do": "add", "type": "shopping", "name": "Oat milk", "qty": "2"}'
  ./toolbox -              read one change from standard input
  ./toolbox status         changes still waiting, and the latest answers
  ./toolbox cancel ID      drop a change the phone has not been sent yet
  ./toolbox setup          write connector.properties and start the service
  ./toolbox serve          run the service the app syncs with

The changes are described in docs/superpowers/specs/2026-12-27-connector-design.md.
"""
import hmac
import json
import os
import secrets
import sqlite3
import subprocess
import sys
import time
from contextlib import closing
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parent.parent
PROPERTIES = ROOT / "connector.properties"
DATABASE = Path.home() / ".local/share/toolbox-connector/connector.db"
PORT = 8787
MAX_BODY = 5 * 1024 * 1024


class Store:
    """Changes for the phone, its answers, and what the app last contained."""

    def __init__(self, path):
        self.path = Path(path)
        self.path.parent.mkdir(mode=0o700, parents=True, exist_ok=True)
        with closing(self._open()) as db, db:
            db.execute("create table if not exists commands (id integer primary key, command text, sent integer default 0, result text)")
            db.execute("create table if not exists snapshot (id integer primary key check (id = 1), body text, received real)")

    def _open(self):
        return sqlite3.connect(self.path, timeout=10)

    def add(self, command):
        with closing(self._open()) as db, db:
            db.execute("begin immediate")
            last = db.execute("select max(id) from commands").fetchone()[0] or 0
            # The phone skips ids it has passed, so they must rise even if this file is ever lost
            new = max(int(time.time() * 1000), last + 1)
            db.execute("insert into commands (id, command) values (?, ?)", (new, json.dumps(command)))
            return new

    @staticmethod
    def _pending(db):
        rows = db.execute("select id, command from commands where result is null order by id")
        return [{"id": i, "command": json.loads(c)} for i, c in rows]

    def pending(self):
        with closing(self._open()) as db:
            return self._pending(db)

    def recent(self, count=10):
        with closing(self._open()) as db:
            rows = db.execute("select id, result from commands where result is not null order by id desc limit ?", (count,))
            return rows.fetchall()

    def cancel(self, command_id):
        """False once sent: the phone may already have applied it."""
        with closing(self._open()) as db, db:
            return db.execute(
                "update commands set result = 'cancelled' where id = ? and result is null and sent = 0", (command_id,)
            ).rowcount == 1

    def sync(self, snapshot, results):
        """Takes what the phone sent and returns every change it has not answered."""
        with closing(self._open()) as db, db:
            db.execute("begin immediate")
            for r in results:
                db.execute("update commands set result = ? where id = ? and result is null", (r["message"], r["id"]))
            db.execute("insert or replace into snapshot values (1, ?, ?)", (json.dumps(snapshot), time.time()))
            db.execute("update commands set sent = 1 where result is null")
            return self._pending(db)

    def result(self, command_id):
        with closing(self._open()) as db:
            row = db.execute("select result from commands where id = ?", (command_id,)).fetchone()
            return row and row[0]

    def snapshot(self):
        with closing(self._open()) as db:
            row = db.execute("select body, received from snapshot").fetchone()
            return row and (json.loads(row[0]), row[1])


# --- The service ---

def parse_sync(body):
    data = json.loads(body)
    snapshot, results = data["snapshot"], data["results"]
    if not isinstance(snapshot, dict):
        raise ValueError("snapshot")
    for r in results:
        if type(r["id"]) is not int or not isinstance(r["message"], str):
            raise ValueError("result")
    return snapshot, results


def make_server(host, port, token, store):
    class Handler(BaseHTTPRequestHandler):
        timeout = 10

        def do_POST(self):
            given = self.headers.get("Authorization", "").encode("utf-8", "replace")
            if not hmac.compare_digest(given, b"Bearer " + token.encode()):
                return self.reply(401)
            if self.path != "/sync":
                return self.reply(404)
            length = self.headers.get("Content-Length", "")
            if not length.isdecimal():
                return self.reply(400)
            if int(length) > MAX_BODY:
                return self.reply(413)
            try:
                snapshot, results = parse_sync(self.rfile.read(int(length)))
            except (ValueError, KeyError, TypeError):
                return self.reply(400)
            self.reply(200, {"commands": store.sync(snapshot, results)})

        def reply(self, status, data=None):
            body = json.dumps(data or {}).encode()
            self.send_response(status)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)

        def log_message(self, *args):
            pass  # one line every 10 seconds helps nobody

    return ThreadingHTTPServer((host, port), Handler)


def read_properties():
    lines = PROPERTIES.read_text().splitlines()
    return dict(line.split("=", 1) for line in lines if "=" in line)


def serve(store):
    settings = read_properties()
    url = urlsplit(settings["url"])
    make_server(url.hostname, url.port, settings["token"], store).serve_forever()


def setup():
    address = subprocess.run(["tailscale", "ip", "-4"], check=True, capture_output=True, text=True).stdout.split()[0]
    token = read_properties().get("token") if PROPERTIES.exists() else None
    with open(os.open(PROPERTIES, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600), "w") as f:
        f.write(f"url=http://{address}:{PORT}\ntoken={token or secrets.token_urlsafe(32)}\n")
    PROPERTIES.chmod(0o600)

    unit = "toolbox-connector.service"
    units = Path.home() / ".config/systemd/user"
    units.mkdir(parents=True, exist_ok=True)
    (units / unit).write_text((ROOT / "connector" / unit).read_text().replace("@ROOT@", str(ROOT)))
    for command in (["daemon-reload"], ["enable", unit], ["restart", unit]):
        subprocess.run(["systemctl", "--user", *command], check=True)
    print("The service is running. Build and install the app again to connect it.")


# --- The command line ---

def age(seconds):
    for size, unit in ((86400, "day"), (3600, "hour"), (60, "minute"), (1, "second")):
        if seconds >= size or unit == "second":
            count = max(0, int(seconds // size))
            return f"{count} {unit}{'' if count == 1 else 's'} ago"


def show(store, section):
    latest = store.snapshot()
    if not latest:
        print("The phone has not synced yet. Open the app with Tailscale on.")
        return 1
    content, received = latest
    if section and section not in content:
        print("There is no such section. Use one of: " + ", ".join(k for k in content if k != "today"))
        return 2
    waiting = len(store.pending())
    print(f"From the phone {age(time.time() - received)}." + (f" Changes still waiting: {waiting}." if waiting else ""))
    if section:
        content = {"today": content.get("today"), section: content[section]}
    print(json.dumps(content, indent=1, ensure_ascii=False))
    return 0


def send(store, text, wait):
    try:
        command = json.loads(text)
        json.dumps(command, allow_nan=False)  # the phone cannot read those, and would be stuck on this change
    except ValueError:
        command = None
    if not isinstance(command, dict):
        print("Expected one change as a JSON object. See ./toolbox --help")
        return 2
    command_id = store.add(command)
    deadline = time.monotonic() + wait
    while True:
        result = store.result(command_id)
        if result is not None:
            print(result)
            return 0 if result.startswith("ok") else 1
        if time.monotonic() >= deadline:
            break
        time.sleep(0.2)
    print(f"Waiting for the phone (change {command_id}). It will apply when the app next syncs, so do not send it again.")
    return 0


def main(argv=None, store=None, wait=20):
    args = sys.argv[1:] if argv is None else argv
    if not args or args[0] in ("-h", "--help"):
        print(__doc__)
        return 0 if args else 2
    if args == ["setup"]:
        setup()
        return 0
    store = store or Store(DATABASE)
    if args == ["serve"]:
        serve(store)
    elif args[0] == "show" and len(args) <= 2:
        return show(store, args[1] if len(args) == 2 else None)
    elif args == ["status"]:
        for c in store.pending():
            print(f"{c['id']} waiting: {json.dumps(c['command'], ensure_ascii=False)}")
        for command_id, result in store.recent():
            print(f"{command_id} {result}")
    elif args[0] == "cancel" and len(args) == 2 and args[1].isdecimal():
        if not store.cancel(int(args[1])):
            print("Too late to cancel: it is unknown, already answered, or already sent to the phone.")
            return 1
        print("Cancelled.")
    elif len(args) == 1:
        return send(store, sys.stdin.read() if args[0] == "-" else args[0], wait)
    else:
        print(__doc__)
        return 2
    return 0
