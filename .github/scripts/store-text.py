"""Prints the listing's text as Google Play and the Amazon Appstore have it now, and how it differs from store/listing.

Usage: store-text.py  (the secrets of play-listing.py and amazon-upload.py in the environment)

It changes nothing. Google gives a listing only inside an edit, so this makes one and deletes it, with no commit. At
Amazon it only reads: with no edit to read, it says so, and never makes one. It needs google-auth and requests.
"""
import difflib
import json
import os
from pathlib import Path

import requests
from google.auth.exceptions import GoogleAuthError
from google.auth.transport.requests import Request
from google.oauth2 import service_account

PLAY = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/com.biskyt.myplexplayer"
AMAZON = "https://developer.amazon.com/api/appstore/v1/applications/"
LISTING = Path(__file__).resolve().parents[2] / "store" / "listing"
FILES = {
    "title": "title.txt",
    "shortDescription": "short-description.txt",
    "fullDescription": "full-description.txt",
}


def show(store: str, language: str, listing: dict) -> None:
    for field, value in listing.items():
        if not isinstance(value, (str, list)) or field == "language":
            continue
        there = value if isinstance(value, str) else "\n".join(map(str, value))
        print(f"\n===== {store} {language} {field}\n{there}")
        if field in FILES:
            # Amazon has its own description.
            name = "amazon-description.txt" if (store, field) == ("Amazon", "fullDescription") else FILES[field]
            ours = (LISTING / name).read_text(encoding="utf-8")
            lines = [" ".join(line.split()) for line in ours.strip().splitlines()]
            theirs = [" ".join(line.split()) for line in there.strip().splitlines()]
            changes = list(difflib.unified_diff(lines, theirs, "store/listing", store, lineterm="", n=0))
            print(f"----- {field}: " + ("\n".join(["different from store/listing", *changes]) if changes else "the same"))


def play() -> None:
    credentials = service_account.Credentials.from_service_account_info(
        json.loads(os.environ["PLAY_SERVICE_ACCOUNT_JSON"]), scopes=["https://www.googleapis.com/auth/androidpublisher"]
    )
    credentials.refresh(Request())
    session = requests.Session()
    session.headers["Authorization"] = f"Bearer {credentials.token}"
    made = session.post(f"{PLAY}/edits", timeout=60)
    made.raise_for_status()
    edit = f"{PLAY}/edits/{made.json()['id']}"
    try:
        reply = session.get(f"{edit}/listings", timeout=60)
        reply.raise_for_status()
        for listing in reply.json().get("listings", []):
            show("Google Play", listing["language"], listing)
    finally:
        session.delete(edit, timeout=60)


def amazon() -> None:
    reply = requests.post(
        "https://api.amazon.com/auth/o2/token",
        data={
            "grant_type": "client_credentials",
            "client_id": os.environ["AMAZON_CLIENT_ID"],
            "client_secret": os.environ["AMAZON_CLIENT_SECRET"],
            "scope": "appstore::apps:readwrite",
        },
        timeout=60,
    )
    reply.raise_for_status()
    session = requests.Session()
    session.headers["Authorization"] = f"Bearer {reply.json()['access_token']}"
    edits = f"{AMAZON}{os.environ['AMAZON_APP_ID']}/edits"
    # The open edit, else the last one that was submitted.
    for which, url in (("open edit", edits), ("last submitted edit", f"{edits}/previous")):
        reply = session.get(url, timeout=60)
        if reply.status_code != 404:
            reply.raise_for_status()
        # With no edit, Amazon's answer is null or {}.
        edit = (reply.json() if reply.ok and reply.content else None) or {}
        print(f"Amazon's {which}: HTTP {reply.status_code}, status {edit.get('status', 'none')}")
        if not edit.get("id"):
            continue
        reply = session.get(f"{edits}/{edit['id']}/listings", timeout=60)
        reply.raise_for_status()
        # {"listings": {"en-US": {...}}}, as amazon-upload.py found.
        for language, listing in reply.json().get("listings", reply.json()).items():
            show("Amazon", language, listing)
        return
    print("::warning::Amazon has no edit to read. Look in the Developer Console.")


def main() -> None:
    failed = False
    for store in (play, amazon):
        try:
            store()
        except (requests.RequestException, GoogleAuthError, KeyError, ValueError, AttributeError) as e:
            # One store's failure does not hide the other's text. The address in the message has no secret in it.
            print(f"::error::{store.__name__}: {type(e).__name__}: {e}")
            failed = True
    raise SystemExit(failed)


if __name__ == "__main__":
    main()
