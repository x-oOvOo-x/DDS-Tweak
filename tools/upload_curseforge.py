"""Upload hash-verified DDS Tweak runtime JARs to the CurseForge Author API.

No upload is attempted until the complete artifact inventory and every game
version have passed preflight. POST failures are not retried: a lost response
could otherwise produce duplicate CurseForge files.
"""

import argparse
import json
import os
import re
import urllib.error
import urllib.parse
import urllib.request
import uuid
from pathlib import Path

from validate_release_artifacts import validate

API_BASE = "https://minecraft.curseforge.com"
PROJECT_ID = 1734610
USER_AGENT = "DDS-Tweak GitHub-Actions"


def verified_manifest(root: Path, directory: Path, manifest_path: Path) -> dict:
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    version = manifest.get("mod_version", "")
    if not re.fullmatch(r"\d+\.\d+\.\d+", version):
        raise ValueError(f"CurseForge formal publication requires X.Y.Z, got {version!r}")
    if manifest.get("kind") != "production":
        raise ValueError("Only a production manifest may be uploaded")
    verified = validate(root, directory, manifest["source_sha"], production=True)
    if manifest != verified:
        raise ValueError("Release manifest no longer matches the runtime JARs and source")
    return manifest


def resolve_versions(available: list, minecraft_versions: list, approved_ids=None) -> dict:
    """Resolve exact Minecraft, Fabric and Client IDs without invalid category IDs."""
    approved_ids = approved_ids or {}
    names = list(dict.fromkeys(["Fabric", "Client", *minecraft_versions]))
    if any(name not in names or type(value) is not int or value <= 0
           for name, value in approved_ids.items()):
        raise ValueError("Invalid CurseForge approved version override")

    result = {}
    for name in names:
        candidates = [
            item for item in available
            if isinstance(item, dict) and item.get("name") == name
            and type(item.get("id")) is int and item["id"] > 0
        ]
        # The Author API repeats some Minecraft names under non-Minecraft
        # categories: type=1 (mod-class) and type=615 (addons).
        # Do not filter the independent Fabric and Client groups by these IDs.
        matches = candidates if name in ("Fabric", "Client") else [
            item for item in candidates
            if type(item.get("gameVersionTypeID")) is int
            and item["gameVersionTypeID"] not in (1, 615)
        ]
        if name in approved_ids:
            matches = [item for item in matches if item["id"] == approved_ids[name]]
        if len(matches) != 1:
            detail = ", ".join(
                f"id={item['id']} type={item.get('gameVersionTypeID')}"
                for item in candidates
            ) or "none"
            raise ValueError(
                f"CurseForge version {name!r}: expected one valid exact ID, "
                f"found {len(matches)}; candidates: {detail}. "
                "Non-Minecraft version types 1 and 615 are invalid for Fabric mods."
            )
        result[name] = matches[0]["id"]
    return result


def metadata_for(artifact: dict, version: str, changelog: str, ids: dict, release_type: str) -> dict:
    return {
        "changelog": changelog,
        "changelogType": "markdown",
        "displayName": f"DDS Tweak {version} (Minecraft {artifact['minecraft']})",
        "gameVersions": [ids[artifact["minecraft"]], ids["Fabric"], ids["Client"]],
        "releaseType": release_type,
        "isMarkedForManualRelease": False,
        "relations": {"projects": [
            {"slug": "fabric-api", "type": "requiredDependency"},
            {"slug": "malilib", "type": "requiredDependency"},
        ]},
    }


def multipart(metadata: dict, filename: str, data: bytes) -> tuple:
    boundary = "dds-tweak-" + uuid.uuid4().hex
    separator = ("--" + boundary + "\r\n").encode()
    body = b"".join([
        separator,
        b'Content-Disposition: form-data; name="metadata"\r\nContent-Type: application/json\r\n\r\n',
        json.dumps(metadata, ensure_ascii=False).encode("utf-8"), b"\r\n",
        separator,
        f'Content-Disposition: form-data; name="file"; filename="{filename}"\r\n'.encode("ascii"),
        b"Content-Type: application/java-archive\r\n\r\n",
        data, b"\r\n",
        ("--" + boundary + "--\r\n").encode(),
    ])
    return body, f"multipart/form-data; boundary={boundary}"


def request_json(url: str, token: str, data=None, content_type=None):
    headers = {"X-Api-Token": token, "Accept": "application/json",
               "User-Agent": USER_AGENT}
    if content_type:
        headers["Content-Type"] = content_type
    request = urllib.request.Request(url, data=data, headers=headers,
                                     method="POST" if data is not None else "GET")
    try:
        with urllib.request.urlopen(request, timeout=120) as response:
            return json.load(response)
    except urllib.error.HTTPError as exc:
        # The known API path and a bounded, redacted response are safe to log;
        # request headers / token must never be printed.
        raw = exc.read().decode("utf-8", errors="replace").replace(token, "[REDACTED]")
        detail = raw[:700].replace("\r", " ").replace("\n", " ") or "<empty>"
        path = urllib.parse.urlsplit(url).path
        raise RuntimeError(
            f"CurseForge Author API {request.get_method()} {path}: HTTP {exc.code}; "
            f"response: {detail}"
        ) from exc


def upload_one(directory, item, version, changelog, ids, token, project_id, release_type):
    file = directory / item["filename"]
    meta = metadata_for(item, version, changelog, ids, release_type)
    body, content_type = multipart(meta, file.name, file.read_bytes())
    response = request_json(f"{API_BASE}/api/projects/{project_id}/upload-file",
                            token, body, content_type)
    file_id = response.get("id") if isinstance(response, dict) else None
    if type(file_id) is not int or file_id <= 0:
        raise RuntimeError(f"CurseForge did not confirm a file ID for {file.name}")
    return file_id


def publish(directory: Path, manifest: dict, changelog: str,
            token: str, project_id: int, release_type: str, receipt: Path,
            approved_ids=None) -> dict:
    versions = request_json(f"{API_BASE}/api/game/versions", token)
    if not isinstance(versions, list):
        raise ValueError("CurseForge returned an unexpected game version inventory")
    ids = resolve_versions(versions, manifest["active_versions"], approved_ids)
    records = []
    result = {"schema": 1, "project_id": project_id, "version": manifest["mod_version"],
              "source_sha": manifest["source_sha"], "files": records}
    receipt.parent.mkdir(parents=True, exist_ok=True)

    for item in manifest["artifacts"]:
        file = directory / item["filename"]
        file_id = upload_one(directory, item, manifest["mod_version"], changelog,
                             ids, token, project_id, release_type)
        records.append({"minecraft": item["minecraft"], "filename": file.name,
                        "sha256": item["sha256"], "curseforge_file_id": file_id})
        receipt.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
        print(f"CurseForge accepted {file.name} as file {file_id}", flush=True)
    return result


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--directory", type=Path, required=True)
    parser.add_argument("--manifest", type=Path, required=True)
    parser.add_argument("--changelog", type=Path, required=True)
    parser.add_argument("--receipt", type=Path, required=True)
    parser.add_argument("--project-id", type=int, default=PROJECT_ID)
    parser.add_argument("--release-type", choices=("release", "beta", "alpha"), default="release")
    parser.add_argument("--dry-run", action="store_true", help="check local files without HTTP or token")
    parser.add_argument("--mc-26-3-id", type=int, help="explicitly approved Author API ID for ambiguous 26.3")
    args = parser.parse_args()
    try:
        manifest = verified_manifest(args.root, args.directory, args.manifest)
        if args.project_id != PROJECT_ID:
            raise ValueError("Unexpected CurseForge project ID for DDS Tweak")
        changelog = args.changelog.read_text(encoding="utf-8").strip()
        if not changelog:
            raise ValueError("CurseForge changelog must not be empty")
        if args.dry_run:
            print(f"Local preflight passed for {len(manifest['artifacts'])} JARs; no HTTP requests sent")
            return
        token = os.environ.get("CURSEFORGE_API_TOKEN", "")
        if not token:
            raise ValueError("CURSEFORGE_API_TOKEN secret is required")
        overrides = {"26.3": args.mc_26_3_id} if args.mc_26_3_id is not None else None
        publish(args.directory, manifest, changelog, token,
                args.project_id, args.release_type, args.receipt, overrides)
    except (OSError, ValueError, KeyError, RuntimeError) as exc:
        parser.exit(1, f"CurseForge publication FAILED: {exc}\n")


if __name__ == "__main__":
    main()
