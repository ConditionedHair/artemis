#!/usr/bin/env python3
"""Install the locally built Artemis client as a standalone Minecraft 1.21.10 version."""

import argparse
from contextlib import ExitStack
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import tempfile
import zipfile


VANILLA_ID = "1.21.10"
PROFILE_ID = "artemis-1.21.10"
MAIN_CLASS = "net.minecraft.client.main.Main"


def local_path(value):
    if not value:
        raise argparse.ArgumentTypeError("expected an explicit path")
    return Path(value)


def input_file(path):
    path = path.expanduser()
    if not path.is_file():
        raise ValueError(f"Expected a local file: {path}")
    return path


def load_descriptor(path):
    with path.open(encoding="utf-8") as source:
        descriptor = json.load(source)
    if (not isinstance(descriptor, dict) or descriptor.get("id") != VANILLA_ID
            or descriptor.get("type") != "release" or descriptor.get("mainClass") != MAIN_CLASS
            or "inheritsFrom" in descriptor or "jar" in descriptor
            or not all(isinstance(descriptor.get(key), kind) for key, kind in (
                ("arguments", dict), ("libraries", list), ("assetIndex", dict), ("javaVersion", dict),
            ))):
        raise ValueError(f"Expected the full official {VANILLA_ID} version JSON: {path}")

    downloads = descriptor.get("downloads")
    client = downloads.get("client") if isinstance(downloads, dict) else None
    if (not isinstance(client, dict) or type(client.get("size")) is not int or client["size"] <= 0
            or not isinstance(client.get("sha1"), str) or not re.fullmatch(r"[0-9a-f]{40}", client["sha1"])):
        raise ValueError(f"Missing or invalid official client download metadata: {path}")

    descriptor["id"] = PROFILE_ID
    del downloads["client"]
    return json.dumps(descriptor, indent=2, ensure_ascii=False) + "\n", client


def check_client_jar(source, official_client):
    with zipfile.ZipFile(source) as archive:
        entry = MAIN_CLASS.replace(".", "/") + ".class"
        if entry not in archive.NameToInfo or not archive.getinfo(entry).file_size:
            raise ValueError("Expected a combined patched client JAR containing " + entry)

    source.seek(0)
    if os.fstat(source.fileno()).st_size == official_client["size"]:
        digest = hashlib.sha1()
        for block in iter(lambda: source.read(1024 * 1024), b""):
            digest.update(block)
        if digest.hexdigest() == official_client["sha1"]:
            raise ValueError("The supplied JAR is the unmodified vanilla client")
        source.seek(0)


def check_existing_install(profile, jar_file, json_file):
    refusal = ValueError(f"Refusing to overwrite {profile}. It is not an Artemis install, so move it aside first.")
    if profile.is_symlink() or not profile.is_dir():
        raise refusal
    if any(path.is_symlink() or not path.is_file() for path in (jar_file, json_file)):
        raise refusal
    try:
        descriptor = json.loads(json_file.read_text(encoding="utf-8"))
    except ValueError:
        raise refusal from None
    if (not isinstance(descriptor, dict) or descriptor.get("id") != PROFILE_ID
            or descriptor.get("mainClass") != MAIN_CLASS):
        raise refusal


def install(minecraft_dir, version_json, patched_jar):
    minecraft_dir = minecraft_dir.expanduser().resolve(strict=True)
    if not minecraft_dir.is_dir():
        raise ValueError(f"Expected an existing Minecraft directory: {minecraft_dir}")
    profile_json, official_client = load_descriptor(input_file(version_json))

    with input_file(patched_jar).open("rb") as source:
        check_client_jar(source, official_client)

        versions = minecraft_dir / "versions"
        versions.mkdir(exist_ok=True)
        if versions.is_symlink() or versions.resolve(strict=True) != versions:
            raise ValueError(f"Refusing a redirected versions directory: {versions}")
        profile = versions / PROFILE_ID
        jar_file = profile / f"{PROFILE_ID}.jar"
        json_file = profile / f"{PROFILE_ID}.json"
        with ExitStack() as rollback:
            try:
                profile.mkdir()
            except FileExistsError:
                check_existing_install(profile, jar_file, json_file)
                updated = True
            else:
                rollback.callback(profile.rmdir)
                for path in (jar_file, json_file):
                    rollback.callback(path.unlink, missing_ok=True)
                updated = False

            with tempfile.TemporaryDirectory(prefix=".artemis-", dir=versions) as staging:
                staged_jar = Path(staging) / jar_file.name
                staged_json = Path(staging) / json_file.name
                with staged_jar.open("xb") as output:
                    shutil.copyfileobj(source, output)
                with staged_json.open("x", encoding="utf-8", newline="\n") as output:
                    output.write(profile_json)
                os.replace(staged_jar, jar_file)
                os.replace(staged_json, json_file)
            rollback.pop_all()

    return profile, updated


def main():
    parser = argparse.ArgumentParser(
        description=__doc__, allow_abbrev=False,
        epilog="Close the launcher before installing. Reopen it, select artemis-1.21.10 "
               "in a new installation and set a separate Game Directory.",
    )
    parser.add_argument("--minecraft-dir", required=True, type=local_path, metavar="PATH",
                        help="existing launcher data directory, not the separate Game Directory")
    parser.add_argument("--version-json", required=True, type=local_path, metavar="PATH",
                        help="verified official 1.21.10 descriptor from Gradle")
    parser.add_argument("--patched-jar", required=True, type=local_path, metavar="PATH",
                        help="combined Artemis client JAR from Gradle")
    args = parser.parse_args()
    try:
        profile, updated = install(args.minecraft_dir, args.version_json, args.patched_jar)
    except (OSError, RuntimeError, ValueError, zipfile.BadZipFile) as error:
        parser.exit(1, f"{parser.prog}: {error}\n")
    print(f"{'Updated' if updated else 'Installed'} {PROFILE_ID} in {profile}")


if __name__ == "__main__":
    main()
