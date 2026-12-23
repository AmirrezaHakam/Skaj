#!/usr/bin/env python3
"""Exercise RLS on a disposable Supabase project with synthetic fixtures.

Set SUPABASE_URL, SUPABASE_ANON_KEY, SKAJ_SMOKE_WEEK_ID and
SKAJ_SMOKE_{MANAGER,BARISTA,PEER}_{EMAIL,PASSWORD}. All three accounts must
be active with cleared password gates. The specified open, unpublished
draft needs one submission per barista and one vacant, unlocked seat.
Manager update probes preserve field values and advance their revisions.
"""

import os
import sys
import uuid
from urllib.parse import urlencode

from seed_velenjak_auth import ApiError, Supabase


def sign_in(url, key, role):
    client = Supabase(url, key)
    login = client.call("POST", "/auth/v1/token?grant_type=password", {
        "email": os.environ[f"SKAJ_SMOKE_{role}_EMAIL"],
        "password": os.environ[f"SKAJ_SMOKE_{role}_PASSWORD"],
    })
    client.headers["Authorization"] = "Bearer " + login["access_token"]
    return client


def read(client, table, fields, **filters):
    return client.call("GET", "/rest/v1/" + table + "?" + urlencode({
        "select": fields, **{key: "eq." + str(value) for key, value in filters.items()},
    }))


def rpc(client, function, **params):
    return client.call("POST", "/rest/v1/rpc/" + function, params)


def require(condition, label):
    if not condition:
        raise RuntimeError(label)


def denied(action, label):
    try:
        action()
    except ApiError as error:
        if error.status in (401, 403):
            return
        raise RuntimeError(f"{label}: {error}") from None
    raise RuntimeError(f"{label}: unexpected write/read access")


def own_barista(client, branch_id):
    [profile] = read(client, "staff_profiles", "id,role,active,must_change_password", branch_id=branch_id)
    require(profile["role"] == "barista" and profile["active"] and not profile["must_change_password"],
            "Expected an active barista fixture")
    return profile["id"]


def smoke():
    url = os.environ["SUPABASE_URL"]
    key = os.environ["SUPABASE_ANON_KEY"]
    week_id = str(uuid.UUID(os.environ["SKAJ_SMOKE_WEEK_ID"]))
    anonymous = Supabase(url, key)
    manager = sign_in(url, key, "MANAGER")
    barista = sign_in(url, key, "BARISTA")
    peer = sign_in(url, key, "PEER")

    [branch] = read(manager, "branches", "id", slug="velenjak")
    branch_id = branch["id"]
    [week] = read(manager, "schedule_weeks", "id,draft_version,published_version,archived_at,range_label,revision",
                  branch_id=branch_id, id=week_id)
    require(week["published_version"] is None and week["archived_at"] is None, "Expected a disposable unpublished week")
    staff_id, peer_id = own_barista(barista, branch_id), own_barista(peer, branch_id)
    require(staff_id != peer_id, "Expected two distinct barista accounts")
    roster = read(manager, "staff_profiles", "id,role,active,revision", branch_id=branch_id)
    require(any(row["role"] == "manager" and row["active"] for row in roster), "Manager cannot see branch roster")
    [peer_profile] = [row for row in roster if row["id"] == peer_id]
    filters = {"branch_id": branch_id, "week_id": week_id}
    for owner in (staff_id, peer_id):
        require(len(read(manager, "availability_submissions", "staff_id", staff_id=owner, **filters)) == 1,
                "Manager cannot see a fixture submission")
    require(len(read(barista, "availability_submissions", "staff_id", staff_id=staff_id, **filters)) == 1,
            "Barista cannot read own open-week submission")
    require(read(barista, "availability_submissions", "staff_id", staff_id=peer_id, **filters) == [],
            "Barista can see a peer submission")
    require(read(barista, "schedule_weeks", "id", id=week_id) == [], "Draft week snapshots are visible to a barista")
    require(read(barista, "schedule_assignments", "slot_id", **filters) == [], "Draft assignments are visible to a barista")
    denied(lambda: read(anonymous, "branches", "id"), "Anonymous branch read")

    seats = read(manager, "schedule_assignments", "day,slot_id,revision,staff_id,locked,unassigned_reason",
                 version=week["draft_version"], **filters)
    seat = next((row for row in seats if row["staff_id"] is None and not row["locked"]), None)
    require(seat is not None, "Fixture requires a vacant unlocked draft seat")
    roster_patch = {
        "p_branch": branch_id, "p_id": peer_id, "p_revision": peer_profile["revision"],
        "p_patch": {"active": peer_profile["active"]},
    }
    seat_patch = {
        "p_branch": branch_id, "p_week": week_id, "p_version": week["draft_version"],
        "p_day": seat["day"], "p_slot": seat["slot_id"], "p_revision": seat["revision"],
        "p_patch": {"unassigned_reason": seat["unassigned_reason"]},
    }
    week_patch = {
        "p_branch": branch_id, "p_week": week_id, "p_revision": week["revision"],
        "p_patch": {"range_label": week["range_label"]},
    }
    denied(lambda: barista.call("PATCH", "/rest/v1/staff_profiles?" + urlencode({
        "branch_id": "eq." + branch_id, "id": "eq." + staff_id,
    }), {"active": True}), "Barista direct profile write")
    denied(lambda: barista.call("PATCH", "/rest/v1/schedule_assignments?" + urlencode({
        "branch_id": "eq." + branch_id, "week_id": "eq." + week_id,
        "version": "eq." + str(week["draft_version"]),
        "day": "eq." + str(seat["day"]), "slot_id": "eq." + seat["slot_id"],
    }), {"locked": False}), "Barista direct assignment write")
    denied(lambda: rpc(barista, "skaj_update_staff", **roster_patch), "Barista roster RPC")
    denied(lambda: rpc(barista, "skaj_save_assignment", **seat_patch), "Barista assignment RPC")
    denied(lambda: rpc(barista, "skaj_save_week", **week_patch), "Barista week RPC")

    revision = rpc(manager, "skaj_update_staff", **roster_patch)
    require(revision == peer_profile["revision"] + 1, "Manager roster write did not advance revision")
    revised_week = rpc(manager, "skaj_save_week", **week_patch)
    if isinstance(revised_week, list):
        [revised_week] = revised_week
    require(revised_week["revision"] == week["revision"] + 1, "Manager week write did not advance revision")
    changed = rpc(manager, "skaj_save_assignment", **seat_patch)
    if isinstance(changed, list):
        [changed] = changed
    require(changed["revision"] == seat["revision"] + 1, "Manager assignment write did not advance revision")
    print("RLS smoke test passed.")


if __name__ == "__main__":
    try:
        smoke()
    except (ApiError, RuntimeError) as error:
        print(f"RLS smoke test failed: {error}", file=sys.stderr)
        sys.exit(1)
    except (KeyError, ValueError, StopIteration, TypeError):
        print("RLS smoke test failed: missing environment settings or unexpected synthetic fixture data.", file=sys.stderr)
        sys.exit(1)
