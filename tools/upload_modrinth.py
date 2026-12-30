"""Publish verified DDS Tweak GitHub release JARs to Modrinth, one target at a time."""

import argparse
import hashlib
import json
import os
import re
import urllib.error
import urllib.request
import uuid
from pathlib import Path

from validate_release_artifacts import validate

API = "https://api.modrinth.com/v2"
PROJECT = "dds-tweak"
REPOSITORY = "https://github.com/x-oOvOo-x/DDS-Tweak"
DEPENDENCIES = ("fabric-api", "malilib")


def digest(path, algorithm):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, algorithm).hexdigest()


def read_release(root, directory, tag, source_sha, release):
    if not re.fullmatch(r"v\d+\.\d+\.\d+", tag):
        raise ValueError("Expected a formal release tag")
    if not re.fullmatch(r"[0-9a-f]{40}", source_sha):
        raise ValueError("Invalid tagged source SHA")
    if release.get("tag_name") != tag or release.get("draft") is not False or release.get("prerelease") is not False:
        raise ValueError("Expected the published stable GitHub release for the exact tag")
    manifest_path = directory / "public-release-manifest.json"
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    if manifest != validate(root, directory, source_sha, production=True):
        raise ValueError("Production manifest differs from tagged sources or release JARs")
    if tag != "v" + manifest["mod_version"]:
        raise ValueError("Release tag and mod version differ")
    assets = [a for a in release["assets"] if a["name"].endswith(".jar") or a["name"] == manifest_path.name]
    expected = {a["filename"] for a in manifest["artifacts"]} | {manifest_path.name}
    if len(assets) != len(expected) or {a["name"] for a in assets} != expected:
        raise ValueError("GitHub release asset inventory differs")
    for asset in assets:
        path = directory / asset["name"]
        if asset["state"] != "uploaded" or asset["size"] != path.stat().st_size or asset["digest"] != "sha256:" + digest(path, "sha256"):
            raise ValueError("GitHub asset mismatch: " + path.name)
    return manifest


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


class Client:
    def __init__(self, token=""):
        self.token = token

    def call(self, path, data=None, content_type=None):
        headers = {"User-Agent": "x-oOvOo-x/DDS-Tweak (GitHub release automation)",
                   "Accept": "application/json"}
        if self.token:
            headers["Authorization"] = self.token
        if content_type:
            headers["Content-Type"] = content_type
        req = urllib.request.Request(API + path, data=data, headers=headers)
        try:
            with urllib.request.build_opener(NoRedirect()).open(req, timeout=120) as response:
                return json.load(response)
        except urllib.error.HTTPError as exc:
            # Do not print response bodies or authorization headers.
            raise ValueError(f"Modrinth {req.method} {path}: HTTP {exc.code}") from None


def multipart(metadata, path):
    boundary = "dds-" + uuid.uuid4().hex
    start = ("--" + boundary + "\r\n").encode()
    payload = start + b'Content-Disposition: form-data; name="data"\r\nContent-Type: application/json\r\n\r\n'
    payload += json.dumps(metadata, ensure_ascii=False).encode() + b"\r\n" + start
    payload += (f'Content-Disposition: form-data; name="jar"; filename="{path.name}"\r\n'
                'Content-Type: application/java-archive\r\n\r\n').encode()
    payload += path.read_bytes() + b"\r\n" + ("--" + boundary + "--\r\n").encode()
    return payload, "multipart/form-data; boundary=" + boundary


def plan(client, manifest, directory, changelog):
    project = client.call("/project/" + PROJECT)
    source = (project.get("source_url") or "").rstrip("/")
    if (project["slug"] != PROJECT or project["project_type"] != "mod"
            or not (source == REPOSITORY or source.startswith(REPOSITORY + "/"))
            or project["status"] != "approved"):
        raise ValueError("Unexpected or unapproved Modrinth project")
    dep_ids = []
    for slug in DEPENDENCIES:
        dep = client.call("/project/" + slug)
        if dep["slug"] != slug or dep["project_type"] != "mod":
            raise ValueError("Unexpected dependency: " + slug)
        dep_ids.append(dep["id"])
    games = {g["version"] for g in client.call("/tag/game_version")}
    if not set(manifest["active_versions"]) <= games:
        raise ValueError("Unrecognized Modrinth game versions: " +
                         ", ".join(sorted(set(manifest["active_versions"]) - games)))
    if "fabric" not in {loader["name"] for loader in client.call("/tag/loader")}:
        raise ValueError("Fabric loader is not recognized by Modrinth")
    existing = client.call("/project/" + project["id"] + "/version")
    entries = []
    for item in manifest["artifacts"]:
        mc = item["minecraft"]
        path = directory / item["filename"]
        metadata = {
            "name": f"DDS Tweak {manifest['mod_version']} for Minecraft {mc}",
            "version_number": f"{manifest['mod_version']}-mc{mc}",
            "changelog": changelog,
            "dependencies": [{"project_id": dep, "dependency_type": "required"} for dep in dep_ids],
            "game_versions": [mc], "version_type": "release", "loaders": ["fabric"],
            "featured": False, "status": "listed", "project_id": project["id"],
            "file_parts": ["jar"], "primary_file": "jar",
        }
        matches = [v for v in existing if v["version_number"] == metadata["version_number"]
                   or any(f["filename"] == path.name for f in v["files"])]
        if len(matches) > 1:
            raise ValueError("Multiple matching Modrinth versions: " + path.name)
        previous = matches[0] if matches else None
        if previous:
            verify_version(previous, metadata, path)
        entries.append((metadata, path, previous))
    return entries


def verify_version(version, metadata, path):
    for key in ("project_id", "version_number", "game_versions", "loaders", "version_type", "status"):
        if version.get(key) != metadata[key]:
            raise ValueError(f"Modrinth version mismatch ({key}): {path.name}")
    def deps(data):
        return sorted((d.get("project_id") or "", d.get("version_id") or "",
                       d.get("dependency_type") or "") for d in data)
    if deps(version["dependencies"]) != deps(metadata["dependencies"]):
        raise ValueError("Modrinth dependency mismatch: " + path.name)
    files = version["files"]
    if len(files) != 1:
        raise ValueError("Expected exactly one Modrinth file: " + path.name)
    file = files[0]
    if (file["filename"] != path.name or file["size"] != path.stat().st_size
            or file.get("primary") is not True or file["hashes"]["sha512"] != digest(path, "sha512")):
        raise ValueError("Modrinth file mismatch: " + path.name)


def publish(client, entries, enabled):
    for metadata, path, previous in entries:
        if previous:
            print(f"Verified existing {path.name}: {previous['id']}", flush=True)
        elif enabled:
            payload, content_type = multipart(metadata, path)
            # A failed/ambiguous POST stops the run. Never automatically retry it.
            creation = client.call("/version", payload, content_type)
            version = client.call("/version/" + creation["id"])
            verify_version(version, metadata, path)
            print(f"Published {path.name}: {version['id']}", flush=True)
        else:
            print(f"Would publish {path.name}", flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, required=True)
    parser.add_argument("--directory", type=Path, required=True)
    parser.add_argument("--tag", required=True)
    parser.add_argument("--source-sha", required=True)
    parser.add_argument("--release", type=Path, required=True)
    parser.add_argument("--publish", action="store_true")
    args = parser.parse_args()
    token = os.environ.get("MODRINTH_TOKEN", "") if args.publish else ""
    if args.publish and not token:
        parser.error("Configure MODRINTH_TOKEN in Public Actions secrets")
    try:
        manifest = read_release(args.root, args.directory, args.tag, args.source_sha,
                                json.loads(args.release.read_text(encoding="utf-8")))
        notes = (args.root / "docs/release-notes" / (args.tag + ".md")).read_text(encoding="utf-8")
        client = Client(token)
        publish(client, plan(client, manifest, args.directory, notes), args.publish)
    except (OSError, ValueError, KeyError, TypeError) as exc:
        parser.exit(1, f"Modrinth release stopped: {exc}\n")


if __name__ == "__main__":
    main()
