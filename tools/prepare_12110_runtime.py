"""Prepare official runtime libraries and assets for the offline 1.21.10 dev run."""

import argparse
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from prepare_client import atomic_writer, fetch_descriptor, host_os, prepare_assets, read_json, rules_allow, safe_path

NATIVES = {
    ("osx", "aarch64"): ("natives-macos-arm64",),
    ("osx", "x86_64"): ("natives-macos", "natives-macos-patch"),
    ("linux", "x86_64"): ("natives-linux",),
    ("windows", "x86_64"): ("natives-windows",),
    ("windows", "aarch64"): ("natives-windows-arm64",),
}


def prepare(cache, descriptor, target_os, arch):
    classifiers = NATIVES.get((target_os, arch))
    if classifiers is None:
        raise ValueError(f"Minecraft 1.21.10 dev launch does not support {target_os}/{arch}")
    artifacts = []
    for library in descriptor["libraries"]:
        if not rules_allow(library.get("rules"), target_os, arch):
            continue
        coordinate = library["name"].split(":")
        if len(coordinate) == 4 and coordinate[-1].startswith("natives-") and coordinate[-1] not in classifiers:
            continue
        artifacts.append(library["downloads"]["artifact"])

    def fetch(artifact):
        return fetch_descriptor(artifact, safe_path(cache / "libraries", artifact["path"]))

    with ThreadPoolExecutor(max_workers=8) as pool:
        libraries = list(pool.map(fetch, artifacts))
    prepare_assets(cache, descriptor["assetIndex"])
    with atomic_writer(cache / "classpath.txt") as output:
        output.write("\n".join(map(str, libraries)).encode("utf-8") + b"\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("descriptor", type=Path)
    parser.add_argument("cache", type=Path)
    parser.add_argument("java_arch")
    args = parser.parse_args()
    arch = {"arm64": "aarch64", "amd64": "x86_64"}.get(args.java_arch, args.java_arch)
    prepare(args.cache.resolve(), read_json(args.descriptor), host_os(), arch)


if __name__ == "__main__":
    main()
