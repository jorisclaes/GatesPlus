#!/usr/bin/env python3
"""Release data from gradle.properties and CHANGELOG.md.

release.py version [build]       the mod version, e.g. 1.0.0-beta
release.py notes [build]         the changelog section of that version (fails when it is missing)
release.py curseforge [build]    the metadata for the CurseForge upload API

With a build, e.g. staging.3, it is a test build: version 1.0.0-beta+staging.3, a warning above the
notes and always type alpha on CurseForge.
"""
import json
import pathlib
import re
import sys

TEST_BUILD = "> **Test build** of the next release. For testing only: make a backup of your world first.\n\n"
ROOT = pathlib.Path(__file__).resolve().parents[2]


def properties():
    lines = (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines()
    return dict(line.split("=", 1) for line in lines if "=" in line and not line.startswith("#"))


def notes(version):
    text = (ROOT / "CHANGELOG.md").read_text(encoding="utf-8")
    for section in re.split(r"^## ", text, flags=re.M)[1:]:
        title, _, body = section.partition("\n")
        if title.split()[:1] == [version] and body.strip():
            return body.strip()
    sys.exit(f"CHANGELOG.md has no text under '## {version}'")


def curseforge(version, text, minecraft, test_build):
    release_type = "alpha" if test_build else next((t for t in ("alpha", "beta") if f"-{t}" in version), "release")
    return json.dumps({
        "changelog": text,
        "changelogType": "markdown",
        "displayName": f"GatesPlus {version}",
        "gameVersionNames": [minecraft, "Fabric", "Java 25", "Client", "Server"],
        "releaseType": release_type,
        "relations": {"projects": [{"slug": "fabric-api", "type": "requiredDependency"}]},
    })


def main(command, build=None):
    props = properties()
    base = props["version"]
    version = f"{base}+{build}" if build else base
    if command == "version":
        print(version)
        return
    text = (TEST_BUILD if build else "") + notes(base)
    if command == "notes":
        print(text)
    elif command == "curseforge":
        print(curseforge(version, text, props["minecraft_version"], bool(build)))
    else:
        sys.exit(__doc__)


if len(sys.argv) not in (2, 3):
    sys.exit(__doc__)
main(*sys.argv[1:])
