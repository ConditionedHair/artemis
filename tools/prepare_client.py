#!/usr/bin/env python3
"""Prepare the official Minecraft 1.8.9 runtime without an installed launcher.

Usage: python3 tools/prepare_client.py --cache PATH --os osx --arch x86_64
Prints the absolute runtime.json path. Its classpath contains ordinary library
jars and the original client jar, never native classifier jars. Pass natives as
-Djava.library.path, assets as --assetsDir, and assetIndex as --assetIndex.
Pass loggingConfig as -Dlog4j.configurationFile to apply Mojang's mitigation
for the bundled legacy Log4j version. Preparation alone does not apply it.

Requires a separately installed Java 8 (x86_64 on macOS, including under Rosetta
on Apple Silicon). Does not install Java, authenticate, launch, or add OptiFine.
Uses Mojang's original libraries, not security-patched launcher replacements.
All downloads require HTTPS. Mojang SHA-1 values verify every payload except
the manifest, whose trust root is HTTPS and whose local checksum detects cache
corruption. A fully populated cache works offline. Do not prepare or launch
concurrently against the same cache. OS-version rules use the host version only
when preparing for the host OS; cross-target version rules see an empty string.
Legacy assets are also copied to assets/virtual/<index> and/or cache/resources
when requested by the asset index (use cache as gameDir for map_to_resources).
"""

import argparse
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
import hashlib
import json
import os
from pathlib import Path, PurePosixPath, PureWindowsPath
import platform
import re
import shutil
import stat
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
import zipfile


VERSION = "1.8.9"
MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
ASSET_URL = "https://resources.download.minecraft.net"
DOWNLOAD_ATTEMPTS = 5


def require_https(url):
    parsed = urllib.parse.urlsplit(url)
    if parsed.scheme != "https" or not parsed.netloc:
        raise ValueError("Download URL must use HTTPS: " + url)


class HTTPSRedirectHandler(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        require_https(newurl)
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def open_url(url):
    require_https(url)
    return urllib.request.build_opener(HTTPSRedirectHandler()).open(url, timeout=30)


def checked_sha1(value):
    if not isinstance(value, str) or not re.fullmatch(r"[0-9a-fA-F]{40}", value):
        raise ValueError("Invalid SHA-1: " + repr(value))
    return value.lower()


def file_sha1(path):
    digest = hashlib.sha1()
    with path.open("rb") as source:
        for block in iter(lambda: source.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def verified(path, sha1, size=None):
    sha1 = checked_sha1(sha1)
    return (path.is_file() and (size is None or path.stat().st_size == size)
            and file_sha1(path) == sha1)


@contextmanager
def atomic_writer(path):
    path.parent.mkdir(parents=True, exist_ok=True)
    fd, temporary = tempfile.mkstemp(prefix="." + path.name + ".", dir=path.parent)
    temporary = Path(temporary)
    try:
        with os.fdopen(fd, "wb") as output:
            yield output
            output.flush()
            os.fsync(output.fileno())
        os.replace(temporary, path)
    finally:
        if temporary.exists():
            temporary.unlink()


def download(url, path, sha1, size=None):
    """Reuse only verified files; never publish a partial or mismatched download.

    sha1=None is reserved for the HTTPS manifest bootstrap.
    """
    require_https(url)
    if sha1 is not None:
        sha1 = checked_sha1(sha1)
        if verified(path, sha1, size):
            return path
    for attempt in range(DOWNLOAD_ATTEMPTS):
        try:
            return fetch_once(url, path, sha1, size)
        except (urllib.error.URLError, OSError) as error:
            # HTTP errors are definitive; transient DNS and socket failures are retried.
            if isinstance(error, urllib.error.HTTPError) or attempt + 1 == DOWNLOAD_ATTEMPTS:
                raise
            delay = 2 ** attempt
            print("Retrying in {}s after {}: {}".format(delay, error, url), file=sys.stderr)
            time.sleep(delay)


def fetch_once(url, path, sha1, size):
    digest = hashlib.sha1()
    length = 0
    with open_url(url) as response, atomic_writer(path) as output:
        for block in iter(lambda: response.read(1024 * 1024), b""):
            output.write(block)
            digest.update(block)
            length += len(block)
        if sha1 is not None and digest.hexdigest() != sha1:
            raise ValueError("SHA-1 mismatch: " + url)
        if size is not None and length != size:
            raise ValueError("Size mismatch: " + url)
    return path


def read_json(path):
    with path.open(encoding="utf-8") as source:
        return json.load(source)


def manifest(cache):
    path = cache / "metadata" / "version_manifest_v2.json"
    checksum = path.with_suffix(".json.sha1")
    try:
        if verified(path, checksum.read_text(encoding="ascii").strip()):
            return read_json(path)
    except (OSError, ValueError):
        pass
    download(MANIFEST_URL, path, None)
    data = read_json(path)
    with atomic_writer(checksum) as output:
        output.write((file_sha1(path) + "\n").encode("ascii"))
    return data


def host_os():
    return {"Darwin": "osx", "Linux": "linux", "Windows": "windows"}.get(platform.system())


def rules_allow(rules, target_os, arch, os_version=None):
    """Last matching rule wins. All launcher feature flags are false."""
    if rules is None:
        return True
    if os_version is None:
        os_version = platform.version() if target_os == host_os() else ""
    allowed = False
    for rule in rules:
        restriction = rule.get("os", {})
        if restriction.get("name", target_os) != target_os:
            continue
        if "arch" in restriction and not re.fullmatch(restriction["arch"], arch):
            continue
        if "version" in restriction and not re.fullmatch(restriction["version"], os_version):
            continue
        if any(value is not False for value in rule.get("features", {}).values()):
            continue
        action = rule["action"]
        if action not in ("allow", "disallow"):
            raise ValueError("Unknown library rule action: " + action)
        allowed = action == "allow"
    return allowed


def library_downloads(library, target_os, arch):
    """Return (ordinary artifact or None, selected native classifier or None)."""
    if not rules_allow(library.get("rules"), target_os, arch):
        return None, None
    downloads = library.get("downloads", {})
    native = None
    classifier = library.get("natives", {}).get(target_os)
    if classifier is not None:
        classifier = classifier.replace("${arch}", "64" if arch == "x86_64" else "32")
        try:
            native = downloads["classifiers"][classifier]
        except KeyError:
            raise ValueError("Missing native classifier {} for {}".format(
                classifier, library.get("name", "library"))) from None
    return downloads.get("artifact"), native


def safe_path(root, name):
    """Reject ZIP/metadata traversal, Windows paths, and escaping local symlinks."""
    if (not name or "\\" in name or "\x00" in name or ":" in name
            or PurePosixPath(name).is_absolute() or PureWindowsPath(name).drive
            or ".." in name.split("/")):
        raise ValueError("Unsafe relative path: " + repr(name))
    path = root.joinpath(*PurePosixPath(name).parts)
    if path == root or root.resolve() not in path.resolve().parents:
        raise ValueError("Path escapes destination: " + repr(name))
    return path


def extract_natives(jar, destination, exclusions=()):
    destination.mkdir(parents=True, exist_ok=True)
    exclusions = ("META-INF/",) + tuple(exclusions)
    with zipfile.ZipFile(jar) as archive:
        for entry in archive.infolist():
            path = safe_path(destination, entry.filename)
            mode = entry.external_attr >> 16
            if stat.S_ISLNK(mode):
                raise ValueError("Native archive contains a symlink: " + entry.filename)
            if entry.filename.startswith(exclusions) or entry.is_dir():
                continue
            path.parent.mkdir(parents=True, exist_ok=True)
            with archive.open(entry) as source, atomic_writer(path) as output:
                shutil.copyfileobj(source, output)


def fetch_descriptor(descriptor, path):
    return download(descriptor["url"], path, descriptor["sha1"], descriptor.get("size"))


def copy_asset(source, destination, sha1, size):
    if not verified(destination, sha1, size):
        with source.open("rb") as incoming, atomic_writer(destination) as output:
            shutil.copyfileobj(incoming, output)


def prepare_assets(cache, descriptor):
    assets = cache / "assets"
    index_id = descriptor["id"]
    index_path = safe_path(assets / "indexes", index_id + ".json")
    index = read_json(fetch_descriptor(descriptor, index_path))
    objects = {checked_sha1(entry["hash"]): entry["size"]
               for entry in index["objects"].values()}

    def fetch_asset(item):
        sha1, size = item
        relative = sha1[:2] + "/" + sha1
        download(ASSET_URL + "/" + relative, assets / "objects" / relative, sha1, size)

    # Fetch each content hash once, with bounded concurrency for the many small files.
    with ThreadPoolExecutor(max_workers=8) as pool:
        for count, _ in enumerate(pool.map(fetch_asset, objects.items()), 1):
            if len(objects) > 100 and (count % 100 == 0 or count == len(objects)):
                print("Assets verified: {}/{}".format(count, len(objects)), file=sys.stderr)
    for name, entry in index["objects"].items():
        sha1 = checked_sha1(entry["hash"])
        source = assets / "objects" / sha1[:2] / sha1
        if index.get("virtual"):
            destination = safe_path(safe_path(assets / "virtual", index_id), name)
            copy_asset(source, destination, sha1, entry["size"])
        if index.get("map_to_resources"):
            destination = safe_path(cache / "resources", name)
            copy_asset(source, destination, sha1, entry["size"])
    return assets


def prepare(cache, target_os, arch):
    if target_os not in ("osx", "linux", "windows") or arch not in ("x86_64", "x86"):
        raise ValueError("Unsupported OS or architecture")
    if target_os == "osx" and arch != "x86_64":
        raise ValueError("macOS requires x86_64 Java 8, not x86 or ARM Java")
    cache = Path(cache).expanduser().resolve()
    versions = manifest(cache)["versions"]
    version = next((entry for entry in versions if entry["id"] == VERSION), None)
    if version is None:
        raise ValueError("Minecraft " + VERSION + " is absent from Mojang's manifest")
    metadata = read_json(fetch_descriptor(version, cache / "metadata" / (VERSION + ".json")))
    if metadata["id"] != VERSION:
        raise ValueError("Unexpected Minecraft version in metadata")
    client = fetch_descriptor(metadata["downloads"]["client"], cache / ("client-" + VERSION + ".jar"))
    classpath = []
    native_jars = []
    for library in metadata["libraries"]:
        artifact, native = library_downloads(library, target_os, arch)
        if artifact:
            path = fetch_descriptor(artifact, safe_path(cache / "libraries", artifact["path"]))
            if str(path) not in classpath:
                classpath.append(str(path))
        if native:
            path = fetch_descriptor(native, safe_path(cache / "libraries", native["path"]))
            native_jars.append((path, library.get("extract", {}).get("exclude", [])))
    classpath.append(str(client))
    assets = prepare_assets(cache, metadata["assetIndex"])
    logging = metadata["logging"]["client"]["file"]
    logging_config = fetch_descriptor(logging, safe_path(cache / "logging", logging["id"]))
    natives = cache / "natives" / target_os
    natives.parent.mkdir(parents=True, exist_ok=True)
    # Rebuild only after all downloads succeed, removing stale natives when arch changes.
    with tempfile.TemporaryDirectory(prefix=".extract-", dir=natives.parent) as temporary:
        stage = Path(temporary)
        for jar, exclusions in native_jars:
            extract_natives(jar, stage, exclusions)
        if natives.exists():
            shutil.rmtree(natives)
        os.replace(stage, natives)
    runtime = {"classpath": classpath, "natives": str(natives),
               "assets": str(assets), "assetIndex": metadata["assetIndex"]["id"],
               "loggingConfig": str(logging_config)}
    output_path = cache / "runtime.json"
    with atomic_writer(output_path) as output:
        output.write((json.dumps(runtime, indent=2) + "\n").encode("utf-8"))
    return output_path


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--cache", type=Path, required=True)
    parser.add_argument("--os", choices=("osx", "linux", "windows"), required=True)
    parser.add_argument("--arch", choices=("x86_64", "x86"), required=True,
                        help="Java architecture, not host hardware (macOS requires x86_64)")
    args = parser.parse_args(argv)
    try:
        output_path = prepare(args.cache, args.os, args.arch)
    except (OSError, ValueError, KeyError, TypeError, zipfile.BadZipFile, urllib.error.URLError) as error:
        print("prepare_client: " + str(error), file=sys.stderr)
        return 1
    print(output_path)
    return 0


if __name__ == "__main__":
    sys.exit(main())
