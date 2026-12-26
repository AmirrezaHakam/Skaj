#!/usr/bin/env python3
"""Provision the ignored Velenjak roster using a trusted Supabase connection.

Run against the intended, migrated project with SUPABASE_URL and
SUPABASE_SERVICE_ROLE_KEY. The private credentials file is an append-only JSONL
journal. Deliver only entries with a matching "ready" event for their attempt ID.
Database failures leave inactive reservations that can be retried.
"""

import json
import os
import re
import secrets
import sys
import uuid
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.request import HTTPRedirectHandler, Request, build_opener
from urllib.parse import urlencode, urlsplit


SUPABASE_DIR = Path(__file__).resolve().parents[1] / "supabase"
PROFILE_FIELDS = (
    "id", "personnel_code", "display_name", "role", "star_rating",
    "can_baker_open", "can_cashier", "can_floor", "default_target_shifts",
)


class ApiError(Exception):
    def __init__(self, status):
        self.status = status
        super().__init__(f"Supabase returned HTTP {status}")


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        raise ApiError(code)


class Supabase:
    def __init__(self, url, key):
        parsed = urlsplit(url)
        if (
            parsed.username or parsed.password or parsed.path not in ("", "/")
            or parsed.query or parsed.fragment or not parsed.hostname
            or not (parsed.scheme == "https" or (
                parsed.scheme == "http" and parsed.hostname in ("localhost", "127.0.0.1", "::1")
            ))
        ):
            raise ValueError("SUPABASE_URL must be an HTTPS project origin or loopback HTTP")
        if not key:
            raise ValueError("SUPABASE_SERVICE_ROLE_KEY must be set")
        self.url = url.rstrip("/")
        self.headers = {"apikey": key, "Content-Type": "application/json"}
        if not key.startswith(("sb_secret_", "sb_publishable_")):
            self.headers["Authorization"] = f"Bearer {key}"
        self.opener = build_opener(NoRedirect)

    def call(self, method, path, body=None, prefer=None):
        headers = self.headers.copy()
        if prefer:
            headers["Prefer"] = prefer
        data = None if body is None else json.dumps(body).encode()
        request = Request(self.url + path, data=data, headers=headers, method=method)
        try:
            with self.opener.open(request, timeout=20) as response:
                raw = response.read(2_000_001)
                if len(raw) > 2_000_000:
                    raise RuntimeError("Unexpected Supabase response size")
                return json.loads(raw) if raw else None
        except HTTPError as error:
            error.close()
            raise ApiError(error.code) from None
        except (URLError, TimeoutError):
            raise RuntimeError("Supabase connection failed or timed out") from None


def load_seed():
    data = json.loads((SUPABASE_DIR / "seed_velenjak.local.json").read_bytes())
    branch = data["branch"]
    if branch["slug"] != "velenjak" or branch["timezone"] != "Asia/Tehran":
        raise ValueError("Unexpected pilot branch")
    staff = [{field: row[field] for field in PROFILE_FIELDS} for row in data["staff"]]
    codes = {row["personnel_code"] for row in staff}
    ids = {row["id"] for row in staff}
    if len(staff) != 16 or len(ids) != 16 or len(codes) != 16:
        raise ValueError("Expected 16 unique staff IDs and codes")
    if any(not re.fullmatch(r"VLN[A-Z0-9]{1,29}", code) for code in codes):
        raise ValueError("Invalid pilot personnel code")
    return branch, staff


def journal(path, event=None):
    if event is None:
        return [json.loads(line) for line in path.read_bytes().splitlines()] if path.exists() else []
    flags = os.O_WRONLY | os.O_CREAT | os.O_APPEND | getattr(os, "O_NOFOLLOW", 0)
    with os.fdopen(os.open(path, flags, 0o600), "a", encoding="utf-8", newline="\n") as out:
        out.write(json.dumps(event) + "\n")
        out.flush()
        os.fsync(out.fileno())


def provision(api, credentials):
    branch, staff = load_seed()
    project = api.url
    # Reserve the complete roster in a single transaction. Existing rows are
    # untouched, including password gates and operational edits.
    reserved = api.call("POST", "/rest/v1/rpc/skaj_seed_reserve", {"p_branch": branch, "p_staff": staff})
    events = [event for event in journal(credentials) if event["project"] == project]
    intents = {event["email"]: event for event in events if event["event"] == "pending"}
    ready = {event["attempt"] for event in events if event["event"] == "ready"}
    for profile in reserved:
        email = profile["personnel_code"].lower() + "@skaj.internal"
        intent = intents.get(email)
        linked = profile["auth_user_id"]
        if not linked:
            if intent is None or intent["request"] != profile["provision_request_id"]:
                intent = {
                    "event": "pending", "project": project, "email": email,
                    "attempt": str(uuid.uuid4()), "request": profile["provision_request_id"],
                    "password": "Sk7!" + secrets.token_urlsafe(27),
                }
                journal(credentials, intent)
            # Auth and the database trigger link atomically. An uncertain
            # response is reconciled on the next run using the local intent.
            user = api.call("POST", "/auth/v1/admin/users", {
                "email": email, "password": intent["password"], "email_confirm": True,
                "app_metadata": {"skaj_provision_request": intent["request"], "skaj_attempt": intent["attempt"]},
            })
        elif intent and intent["attempt"] not in ready:
            user = api.call("GET", "/auth/v1/admin/users/" + str(uuid.UUID(linked)))
        else:
            continue
        matching_attempt = user.get("app_metadata", {}).get("skaj_attempt") == intent["attempt"]
        if not linked and not matching_attempt:
            raise RuntimeError("Auth did not confirm the provisioning attempt")
        if matching_attempt:
            filters = urlencode({
                "select": "active,must_change_password",
                "auth_user_id": "eq." + str(uuid.UUID(user["id"])),
                "provision_request_id": "eq." + str(uuid.UUID(intent["request"])),
            })
            [current] = api.call("GET", "/rest/v1/staff_profiles?" + filters)
            if not current["active"] or not current["must_change_password"]:
                raise RuntimeError("Provisioned profile is not active with a temporary password")
            journal(credentials, {
                "event": "ready", "project": project, "attempt": intent["attempt"],
            })
    print("Roster accounts reconciled. Use the private credentials journal to deliver ready entries.")


def main():
    try:
        key = os.environ["SUPABASE_SERVICE_ROLE_KEY"]
        if key.startswith("sb_publishable_"):
            print("Provisioning stopped: SUPABASE_SERVICE_ROLE_KEY contains a publishable key. "
                  "Use a project secret key or legacy service-role key.", file=sys.stderr)
            return 1
        api = Supabase(os.environ["SUPABASE_URL"], key)
        # Exclusive lock prevents simultaneous writes to this local journal.
        lock = SUPABASE_DIR / "credentials-lock.local.json"
        with lock.open("x", encoding="utf-8"):
            pass
        try:
            provision(api, SUPABASE_DIR / "credentials.local.txt")
        finally:
            lock.unlink()
    except (ApiError, RuntimeError) as error:
        print(f"Provisioning stopped: {error}. Rerun after resolving the issue.", file=sys.stderr)
        return 1
    except (OSError, KeyError, TypeError, ValueError):
        print("Provisioning stopped: check the private seed, environment, journal and local lock.", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
