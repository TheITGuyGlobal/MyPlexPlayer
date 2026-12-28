#!/usr/bin/env bash
# Installs a static ffmpeg into /usr/local/bin, for start-plex.sh's clips: BtbN's GPL build (libx264) of the newest
# FFmpeg release branch (not master), from GitHub's release downloads, checked against the release's own checksums.
# Not from apt: the runners' Ubuntu mirror has crawled at about 40 KB/s on ffmpeg's 66 MB of packages, so the job ran
# out of time before any test.
set -euo pipefail
releases=https://github.com/BtbN/FFmpeg-Builds/releases
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
get() { curl -fsSL --retry 3 --retry-all-errors -o "$work/$2" "$releases/download/$1/$2"; }
# Downloads the build of one release tag into $work, and checks it. Sets $name.
download() {
    get "$1" checksums.sha256 || return 1
    # The release branches' builds, newest last: ffmpeg-n8.1-latest-linux64-gpl-8.1.tar.xz in "latest", and
    # ffmpeg-n8.1-12-g0123456789-linux64-gpl-8.1.tar.xz in a dated release.
    name=$(grep -oE 'ffmpeg-n[0-9.]+-[0-9a-z-]+-linux64-gpl-[0-9.]+\.tar\.xz$' "$work/checksums.sha256" | sort -V | tail -n 1)
    [ -n "$name" ] && get "$1" "$name" &&
        (cd "$work" && grep -F " $name" checksums.sha256 | sha256sum -c --strict -)
}
# "latest" has no files for some minutes each day, while the project replaces them (seen 2026-12-27: HTTP 404 on a
# file that was there 6 minutes before). Its dated releases do not change, so the newest one that works is used then.
if ! download latest; then
    echo "The latest ffmpeg build is not complete now. Trying the dated ones." >&2
    curl -fsSL --retry 3 --retry-all-errors -o "$work/releases.atom" "$releases.atom"
    found=
    for tag in $(grep -oE 'releases/tag/autobuild-[0-9-]+' "$work/releases.atom" | sed 's#.*/##' | head -n 3); do
        if download "$tag"; then
            found=$tag
            break
        fi
    done
    [ -n "$found" ] || { echo "No ffmpeg build could be downloaded." >&2; exit 1; }
fi
tar -xJf "$work/$name" -C "$work" --wildcards "*/bin/ffmpeg"
sudo install -m 755 "$work"/ffmpeg-*/bin/ffmpeg /usr/local/bin/ffmpeg
ffmpeg -hide_banner -version | sed -n 1p # sed, not head: it reads it all, so pipefail sees no SIGPIPE
