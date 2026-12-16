"""Fetch verified Minecraft 1.21.10 build inputs, without touching the launcher."""

import argparse
from pathlib import Path

from prepare_client import download, fetch_descriptor, manifest, read_json

VERSION = "1.21.10"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("cache", type=Path)
    cache = parser.parse_args().cache
    release = next(entry for entry in manifest(cache)["versions"] if entry["id"] == VERSION)
    descriptor = cache / f"{VERSION}.json"
    download(release["url"], descriptor, release["sha1"])
    downloads = read_json(descriptor)["downloads"]
    fetch_descriptor(downloads["client"], cache / "client.jar")
    fetch_descriptor(downloads["client_mappings"], cache / "client.txt")


if __name__ == "__main__":
    main()
