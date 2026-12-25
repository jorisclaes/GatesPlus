#!/usr/bin/env python3
"""Release data from gradle.properties and CHANGELOG.md.

release.py version       the mod version, e.g. 1.0.0-beta
release.py notes         the changelog section of that version (fails when it is missing)
release.py curseforge    the metadata for the CurseForge upload API
"""
import json
import pathlib
import re
import sys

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


def curseforge(props):
    version = props["version"]
    release_type = next((t for t in ("alpha", "beta") if f"-{t}" in version), "release")
    return json.dumps({
        "changelog": notes(version),
        "changelogType": "markdown",
        "displayName": f"GatesPlus {version}",
        "gameVersionNames": [props["minecraft_version"], "Fabric", "Java 25", "Client", "Server"],
        "releaseType": release_type,
        "relations": {"projects": [{"slug": "fabric-api", "type": "requiredDependency"}]},
    })


props = properties()
match sys.argv[1:]:
    case ["version"]:
        print(props["version"])
    case ["notes"]:
        print(notes(props["version"]))
    case ["curseforge"]:
        print(curseforge(props))
    case _:
        sys.exit(__doc__)
