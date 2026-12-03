"""Stage and upload God Wand: Touhou Little Maid Compat to CurseForge."""
import argparse
import hashlib
import html
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tomllib
import urllib.error
import urllib.request
from uuid import uuid4
from zipfile import BadZipFile, ZipFile

ROOT = Path(__file__).resolve().parents[1]
RELEASE_ROOT = ROOT.with_name(f"{ROOT.name}-release")
API = "https://minecraft.curseforge.com/api"
TARGETS = (
    ("forge-1.20.1", "Forge", "1.20.1", "META-INF/mods.toml"),
    ("neoforge-1.21.1", "NeoForge", "1.21.1", "META-INF/neoforge.mods.toml"),
)
DEPENDENCIES = ("god-wand", "touhou-little-maid")


def current_version():
    build = (ROOT / "build.gradle").read_text(encoding="utf-8")
    match = re.search(r"(?m)^\s*version\s*=\s*['\"](\d+\.\d+\.\d+(?:-[\w.-]+)?)['\"]", build)
    if not match:
        raise ValueError("Missing addon version in build.gradle")
    return match[1]


def settings():
    values = {}
    config = ROOT / ".env"
    if config.is_file():
        for line in config.read_text(encoding="utf-8-sig").splitlines():
            key, _, value = line.partition("=")
            if key.strip() in {"CURSEFORGE_PROJECT_ID", "CURSEFORGE_TOKEN"}:
                values[key.strip()] = value.strip().strip('\"\'')
    project = values.get("CURSEFORGE_PROJECT_ID", "")
    token = os.environ.get("CURSEFORGE_TOKEN") or values.get("CURSEFORGE_TOKEN", "")
    return project, token.strip()


def version_notes(version):
    notes = (ROOT / "CHANGELOG.md").read_text(encoding="utf-8")
    match = re.search(rf"(?m)^## (?:\[{re.escape(version)}\]|{re.escape(version)})(?=[ \t]|$)[^\n]*$", notes)
    if match:
        body = re.split(r"(?m)^## ", notes[match.end():], maxsplit=1)[0].strip()
        if body:
            return body
    raise ValueError(f"Missing or empty changelog for {version}")


def changelog_html(notes):
    parts = []
    bullets = []
    for line in notes.splitlines():
        line = html.escape(line.strip())
        line = re.sub(r"\[([^\]]+)\]\((https://[^)\s]+)\)", r'<a href="\2">\1</a>', line)
        line = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", line)
        line = re.sub(r"`(.+?)`", r"<code>\1</code>", line)
        if line.startswith("- "):
            bullets.append(f"<li>{line[2:]}</li>")
        else:
            if bullets:
                parts.append("<ul>" + "".join(bullets) + "</ul>")
                bullets.clear()
            if line:
                parts.append(f"<p>{line}</p>")
    if bullets:
        parts.append("<ul>" + "".join(bullets) + "</ul>")
    return "".join(parts)


def inspect_jar(path, version, metadata):
    with ZipFile(path) as jar:
        if jar.testzip():
            raise ValueError(f"Corrupt JAR: {path.name}")
        data = tomllib.loads(jar.read(metadata).decode("utf-8"))
        mod = data["mods"][0]
        if (mod.get("modId"), mod.get("version"), data.get("license")) != ("godwand_tlm", version, "MIT"):
            raise ValueError(f"Wrong addon, version or license in {path.name}")
        if jar.read("LICENSE") != (ROOT / "LICENSE").read_bytes():
            raise ValueError(f"Wrong LICENSE in {path.name}")
    return hashlib.sha256(path.read_bytes()).hexdigest()


def stage(directory, version):
    artifacts = []
    for module, _, _, metadata in TARGETS:
        source = ROOT / module / "build/libs" / f"godwand-tlm-{module}-{version}.jar"
        artifacts.append((source, inspect_jar(source, version, metadata)))
    notes = version_notes(version)
    assets = ("DESCRIPTION.md", "curseforge-avatar.png", "LICENSE")
    for name in assets:
        if not (ROOT / name).is_file():
            raise FileNotFoundError(ROOT / name)

    directory.mkdir(parents=True, exist_ok=True)
    for source, _ in artifacts:
        shutil.copyfile(source, directory / source.name)
    for name in assets:
        shutil.copyfile(ROOT / name, directory / name)
    (directory / "CHANGELOG.md").write_text(f"## {version}\n\n{notes}\n", encoding="utf-8")
    (directory / "SHA256SUMS.txt").write_text(
        "".join(f"{digest}  {source.name}\n" for source, digest in artifacts), encoding="utf-8"
    )


def prepare(directory, version, release_type):
    sums = {}
    for line in (directory / "SHA256SUMS.txt").read_text(encoding="utf-8").splitlines():
        digest, name = line.split("  ", 1)
        sums[name] = digest
    notes = (directory / "CHANGELOG.md").read_text(encoding="utf-8").strip()
    heading, _, body = notes.partition("\n")
    if heading != f"## {version}" or not body.strip():
        raise ValueError(f"Missing staged changelog for {version}; run --stage")
    entries = []
    for module, loader, minecraft, descriptor in TARGETS:
        jar = directory / f"godwand-tlm-{module}-{version}.jar"
        digest = inspect_jar(jar, version, descriptor)
        if digest != sums.get(jar.name):
            raise ValueError(f"Checksum mismatch: {jar.name}; run --stage with the intended build")
        entries.append((jar, digest, {
            "displayName": f"God Wand: Touhou Little Maid Compat {version} - {loader} {minecraft}",
            "gameVersionNames": [minecraft, loader, "Client", "Server"],
            "releaseType": release_type,
            "changelogType": "html",
            "changelog": changelog_html(body),
            "relations": {"projects": [{"slug": slug, "type": "requiredDependency"} for slug in DEPENDENCIES]},
        }))
    return entries, notes


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def request(route, token, data=None, content_type=None):
    headers = {"X-Api-Token": token, "User-Agent": "GodWand-TLM-Release/1.0"}
    if content_type:
        headers["Content-Type"] = content_type
    req = urllib.request.Request(API + route, data=data, headers=headers)
    try:
        with urllib.request.build_opener(NoRedirect).open(req, timeout=180) as response:
            return json.load(response)
    except urllib.error.HTTPError as error:
        detail = "Request rejected"
        try:
            payload = json.loads(error.read(16384))
            if isinstance(payload, dict):
                detail = str(payload.get("errorMessage", detail))
        except (OSError, ValueError):
            pass
        raise RuntimeError(f"CurseForge HTTP {error.code}: {detail.replace(token, '[REDACTED]')[:1000]}") from None
    except (OSError, ValueError):
        raise RuntimeError("CurseForge did not return a usable response. Check the project file list before retrying.") from None


def multipart(jar, digest, metadata):
    contents = jar.read_bytes()
    if hashlib.sha256(contents).hexdigest() != digest:
        raise ValueError(f"Staged JAR changed after preview: {jar.name}")
    boundary = f"GodWandTLM{uuid4().hex}"
    body = (f'--{boundary}\r\nContent-Disposition: form-data; name="metadata"\r\n'
            'Content-Type: application/json\r\n\r\n').encode()
    body += json.dumps(metadata).encode()
    body += (f'\r\n--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{jar.name}"\r\n'
             'Content-Type: application/java-archive\r\n\r\n').encode()
    return body + contents + f"\r\n--{boundary}--\r\n".encode(), f"multipart/form-data; boundary={boundary}"


def game_versions(token):
    if not token:
        raise ValueError("Set CURSEFORGE_TOKEN in .env or your environment")
    versions = request("/game/versions", token)
    if not isinstance(versions, list) or not versions or any(
        not isinstance(item, dict) or not isinstance(item.get("name"), str) for item in versions
    ):
        raise RuntimeError("Unexpected CurseForge game version response")
    return {item["name"] for item in versions}


def upload(directory, entries, project, token):
    if not re.fullmatch(r"[1-9][0-9]*", project):
        raise ValueError("Enter the addon's numeric CURSEFORGE_PROJECT_ID in .env")
    required = {tag for _, _, metadata in entries for tag in metadata["gameVersionNames"]}
    missing = required - game_versions(token)
    if missing:
        raise ValueError(f"CurseForge version tags unavailable: {', '.join(sorted(missing))}")

    journal = directory / "curseforge-uploads.json"
    receipts = json.loads(journal.read_text(encoding="utf-8")) if journal.exists() else {}
    for jar, digest, metadata in entries:
        key = f"{project}/{jar.name}/{digest}"
        if key in receipts:
            print(f"Already submitted: {jar.name} (file {receipts[key]})")
            continue
        body, content_type = multipart(jar, digest, metadata)
        result = request(f"/projects/{project}/upload-file", token, body, content_type)
        if not isinstance(result, dict) or type(result.get("id")) is not int:
            raise RuntimeError("CurseForge returned no file ID. Check the project file list before retrying.")
        receipts[key] = result["id"]
        temporary = journal.with_suffix(".tmp")
        temporary.write_text(json.dumps(receipts, indent=2) + "\n", encoding="utf-8")
        temporary.replace(journal)
        print(f"Submitted: {jar.name} (file {result['id']})")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    action = parser.add_mutually_exclusive_group()
    action.add_argument("--dry-run", action="store_true", help="Preview staged files offline (default)")
    action.add_argument("--stage", action="store_true", help="Collect built JARs and preview offline")
    action.add_argument("--build", action="store_true", help="Build, collect JARs and preview offline")
    action.add_argument("--check-token", action="store_true", help="Check API access without uploading")
    action.add_argument("--upload", action="store_true", help="Submit the staged release to CurseForge")
    parser.add_argument("--release-type", choices=("alpha", "beta", "release"), default="release")
    args = parser.parse_args()
    project, token = settings()
    if args.check_token:
        print(f"CurseForge API read access confirmed ({len(game_versions(token))} version tags).")
        return

    version = current_version()
    directory = RELEASE_ROOT / version
    if args.build:
        subprocess.run([str(ROOT / "gradlew.bat"), "build", "--max-workers=1", "--console=plain"], cwd=ROOT, check=True)
    if args.stage or args.build:
        stage(directory, version)
    if not directory.is_dir():
        raise ValueError("No staged release folder; run --stage or --build")
    entries, notes = prepare(directory, version, args.release_type)
    project_display = project if re.fullmatch(r"[1-9][0-9]*", project) else "(not configured)"
    print(f"{directory}\nCurseForge project: {project_display} | {args.release_type}")
    for jar, digest, metadata in entries:
        print(f"  {jar.name} | {', '.join(metadata['gameVersionNames'])} | SHA256 {digest}")
    if args.upload:
        upload(directory, entries, project, token)
    else:
        print(f"\nOffline preview | Required: {', '.join(DEPENDENCIES)}\n\n{notes}")


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, RuntimeError, BadZipFile, subprocess.CalledProcessError) as error:
        print(f"Release stopped: {error}", file=sys.stderr)
        sys.exit(1)
