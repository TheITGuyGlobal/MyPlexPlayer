"""Puts the TV, phone and tablet screenshots in store/ in the place of those in Google Play. With --text, it also sends
the app name and the descriptions in store/listing. The video, the icon and the other graphics stay as they are.

Usage: play-listing.py [--text]  (the service account's JSON key in the environment variable PLAY_SERVICE_ACCOUNT_JSON)

It writes the listing in en-GB, and in the app's default language in Play Console if that is another. It needs google-auth and requests.
"""
import hashlib
import json
import os
import sys
import time
from pathlib import Path

import requests
from google.auth.transport.requests import Request
from google.oauth2 import service_account

PACKAGE = "com.biskyt.myplexplayer"
API = f"https://androidpublisher.googleapis.com/androidpublisher/v3/applications/{PACKAGE}"
UPLOAD = f"https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/{PACKAGE}"
STORE = Path(__file__).resolve().parents[2] / "store"
MOST = 8  # screenshots for each kind of device
TRIES = 3


def shots(folder: str) -> list[Path]:
    return sorted((STORE / folder).glob("*.png"))


# Each kind of screenshot in Play, and its files, in the order Play shows them. One set goes in both tablet fields.
TABLET = shots("screenshots-tablet")
IMAGES = {
    "tvScreenshots": shots("screenshots"),
    "phoneScreenshots": shots("screenshots-phone"),
    "sevenInchScreenshots": TABLET,
    "tenInchScreenshots": TABLET,
}


def fail(message: str) -> None:
    # An annotation on the run (GitHub Actions), so the reason shows on the run's page.
    print(f"::error::{message}")
    sys.exit(1)


class Play:
    def __init__(self, key: dict):
        credentials = service_account.Credentials.from_service_account_info(
            key, scopes=["https://www.googleapis.com/auth/androidpublisher"]
        )
        credentials.refresh(Request())
        self.session = requests.Session()
        self.session.headers["Authorization"] = f"Bearer {credentials.token}"

    def call(self, method: str, url: str, **kwargs) -> dict:
        """Play's answer. A refusal stops the run, with Play's reason."""
        reply = self.session.request(method, url, timeout=120, **kwargs)
        if not reply.ok:
            try:
                message = reply.json()["error"]["message"]
            except (ValueError, KeyError):
                message = reply.text[:500]
            fail(f"Play answered {reply.status_code} to {method} {url.split(PACKAGE)[-1] or '/'}: {message}")
        return reply.json() if reply.content else {}


def text(name: str) -> str:
    return (STORE / "listing" / name).read_text(encoding="utf-8").strip()


def send(play: Play, with_text: bool) -> bool:
    """One Play edit with the listing. False when its commit failed (another edit, a release's, came first)."""
    edit = play.call("POST", f"{API}/edits")["id"]
    edits = f"{API}/edits/{edit}"
    default = play.call("GET", f"{edits}/details")["defaultLanguage"]
    there = {i["language"]: i for i in play.call("GET", f"{edits}/listings").get("listings", [])}
    # The text is UK English. Each release's notes are in en-GB too.
    languages = sorted({default, "en-GB"} if with_text else {default, "en-GB"} & set(there))
    print(f"Languages in Play: {', '.join(sorted(there))} (default {default}). Sent: {', '.join(languages)}")

    for language in languages:
        old = there.get(language, {"language": language})
        new = old | {
            "title": text("title.txt"),
            "shortDescription": text("short-description.txt"),
            "fullDescription": text("full-description.txt"),
        }
        if with_text:
            play.call("PUT", f"{edits}/listings/{language}", json=new)
            print(f"{language}: the text is sent")
        else:
            different = [name for name in new if new[name].strip() != old.get(name, "").strip()]
            print(f"{language}: the text stays. Different from store/listing: {', '.join(different) or 'nothing'}")
        for kind, files in IMAGES.items():
            pictures = [file.read_bytes() for file in files]
            shown = play.call("GET", f"{edits}/listings/{language}/{kind}").get("images", [])
            if [i.get("sha1") for i in shown] == [hashlib.sha1(p).hexdigest() for p in pictures]:
                print(f"{language} {kind}: {len(files)} picture(s), the same as in Play")
                continue
            play.call("DELETE", f"{edits}/listings/{language}/{kind}")
            for data in pictures:
                play.call(
                    "POST",
                    f"{UPLOAD}/edits/{edit}/listings/{language}/{kind}?uploadType=media",
                    data=data,
                    headers={"Content-Type": "image/png"},
                )
            print(f"{language} {kind}: {len(files)} picture(s)")

    # A new app's changes cannot go for review by themselves: Play Console sends them with the first release.
    reply = play.session.post(f"{edits}:commit", timeout=120)
    if not reply.ok and "changesNotSentForReview" in reply.text:
        reply = play.session.post(f"{edits}:commit?changesNotSentForReview=true", timeout=120)
        if reply.ok:
            print("Saved in Play Console. Send the changes for review there (Publishing overview).")
    elif reply.ok:
        print("Saved in Play Console.")
    if not reply.ok:
        print(f"::warning::Play answered {reply.status_code} to the commit: {reply.text[:300]}")
    return reply.ok


def main() -> None:
    key = os.environ.get("PLAY_SERVICE_ACCOUNT_JSON", "")
    if not key.strip():
        fail("No PLAY_SERVICE_ACCOUNT_JSON secret (see RELEASING.md › Google Play)")
    for kind, files in IMAGES.items():
        if not 0 < len(files) <= MOST:
            fail(f"{kind}: {len(files)} pictures in store/. Play takes 1 to {MOST}")
    play = Play(json.loads(key))
    # Play keeps one open edit for each app: a release's upload at the same time makes this commit fail. Then the
    # listing goes again, in a new edit.
    for attempt in range(TRIES):
        if send(play, "--text" in sys.argv[1:]):
            return
        if attempt + 1 < TRIES:
            time.sleep(60)
    fail(f"Play did not save the listing in {TRIES} tries")


if __name__ == "__main__":
    main()
