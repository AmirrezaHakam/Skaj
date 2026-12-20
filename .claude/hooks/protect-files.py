#!/usr/bin/env python3
"""Claude Code PreToolUse guard for files that agents must not edit directly.

Reads the hook JSON from stdin, extracts ``tool_input.file_path``, and exits 2
when that path is protected. Malformed or incomplete payloads fail closed.
Uses only the Python standard library so it runs on Windows, macOS, and Linux.
"""

from __future__ import annotations

import json
import posixpath
import sys

PROTECTED_DIRS = frozenset({".github", ".githooks"})
PROTECTED_FILES = frozenset(
    {
        "package-lock.json",
        "pnpm-lock.yaml",
        "yarn.lock",
        "gradle.lockfile",
    }
)


def fail_closed(message: str) -> None:
    """Report a malformed payload clearly and stop the tool call."""
    print(f"[protect-files] Blocked: {message}", file=sys.stderr)
    raise SystemExit(2)


def is_protected(file_path: str) -> bool:
    """Return True when any Windows or POSIX path segment is protected."""
    # Git Bash / POSIX tools use "/", while Windows tools pass "\". Normalize
    # both, then collapse "." and ".." so path traversal cannot hide a segment.
    normalized = posixpath.normpath(file_path.replace("\\", "/"))

    for segment in normalized.split("/"):
        if not segment or segment in {".", ".."}:
            continue
        # Windows ignores trailing dots/spaces and is case-insensitive; mirror
        # that before comparing so ".ENV. " cannot slip past the guard.
        name = segment.rstrip(" .").casefold()
        # A colon introduces an alternate data stream on Windows (for example
        # ".env::$DATA" targets ".env"), so judge the base name before it.
        name = name.split(":", 1)[0].rstrip(" .")
        if not name:
            continue
        if name == ".env" or name.startswith(".env."):
            return True
        if name in PROTECTED_DIRS or name in PROTECTED_FILES:
            return True
    return False


def read_file_path() -> str:
    """Parse hook JSON from stdin and return a validated file path."""
    try:
        # Prefer bytes so non-ASCII paths decode as UTF-8 regardless of the
        # Windows console code page; fall back for text-only stdin streams.
        buffer = getattr(sys.stdin, "buffer", None)
        raw = buffer.read() if buffer is not None else sys.stdin.read()
        text = raw.decode("utf-8-sig") if isinstance(raw, bytes) else raw.lstrip("\ufeff")
        payload = json.loads(text)
    except (OSError, AttributeError, UnicodeDecodeError, json.JSONDecodeError) as exc:
        fail_closed(f"malformed hook JSON on stdin ({exc}).")

    if not isinstance(payload, dict):
        fail_closed("hook payload must be a JSON object.")

    tool_input = payload.get("tool_input")
    if not isinstance(tool_input, dict):
        fail_closed("hook payload is missing a 'tool_input' object.")

    file_path = tool_input.get("file_path")
    if not isinstance(file_path, str) or not file_path.strip():
        fail_closed("'tool_input.file_path' must be a non-empty string.")

    return file_path


def main() -> int:
    file_path = read_file_path()
    if is_protected(file_path):
        # Print the exact path received from the tool call; Claude Code shows
        # stderr as the reason the edit was blocked.
        print(file_path, file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
