"""Offline tests for the standalone Minecraft runtime preparer."""

import hashlib
import io
import json
from pathlib import Path
import stat
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import prepare_client as client


def sha1(data):
    return hashlib.sha1(data).hexdigest()


def zip_bytes(entries):
    output = io.BytesIO()
    with zipfile.ZipFile(output, "w") as archive:
        for name, data in entries:
            archive.writestr(name, data)
    return output.getvalue()


class RuleTests(unittest.TestCase):
    def test_default_and_empty_rules(self):
        self.assertTrue(client.rules_allow(None, "linux", "x86_64"))
        self.assertFalse(client.rules_allow([], "linux", "x86_64"))

    def test_last_matching_rule_wins(self):
        rules = [{"action": "allow"}, {"action": "disallow", "os": {"name": "osx"}}]
        self.assertTrue(client.rules_allow(rules, "linux", "x86_64"))
        self.assertFalse(client.rules_allow(rules, "osx", "x86_64"))
        rules.append({"action": "allow", "os": {"name": "osx"}})
        self.assertTrue(client.rules_allow(rules, "osx", "x86_64"))

    def test_nonmatching_allow_is_disallowed(self):
        rules = [{"action": "allow", "os": {"name": "windows"}}]
        self.assertFalse(client.rules_allow(rules, "linux", "x86"))

    def test_arch_and_version_conditions(self):
        rules = [{"action": "allow", "os": {"arch": "x86(_64)?", "version": r"10\..*"}}]
        self.assertTrue(client.rules_allow(rules, "windows", "x86_64", "10.0"))
        self.assertFalse(client.rules_allow(rules, "windows", "x86", "6.1"))
        rules[0]["os"]["arch"] = "x86"
        self.assertFalse(client.rules_allow(rules, "windows", "x86_64", "10.0"))

    def test_all_features_are_false(self):
        for feature in ("is_demo_user", "has_custom_resolution", "unknown_feature"):
            with self.subTest(feature=feature):
                self.assertFalse(client.rules_allow([
                    {"action": "allow", "features": {feature: True}}
                ], "linux", "x86_64"))
                self.assertTrue(client.rules_allow([
                    {"action": "allow", "features": {feature: False}}
                ], "linux", "x86_64"))
        self.assertFalse(client.rules_allow([
            {"action": "allow", "features": {"one": False, "two": True}}
        ], "linux", "x86_64"))

    def test_classifier_arch_substitution(self):
        library = {
            "downloads": {"artifact": {"path": "main.jar"}, "classifiers": {
                "natives-windows-32": {"path": "32.jar"},
                "natives-windows-64": {"path": "64.jar"},
                "natives-osx": {"path": "mac.jar"},
            }},
            "natives": {"windows": "natives-windows-${arch}", "osx": "natives-osx"},
        }
        for arch, expected in (("x86", "32.jar"), ("x86_64", "64.jar")):
            artifact, native = client.library_downloads(library, "windows", arch)
            self.assertEqual(artifact["path"], "main.jar")
            self.assertEqual(native["path"], expected)
        self.assertEqual(client.library_downloads(library, "osx", "x86_64")[1]["path"], "mac.jar")
        self.assertIsNone(client.library_downloads(library, "linux", "x86_64")[1])

    def test_missing_applicable_classifier_is_error(self):
        library = {"name": "missing", "natives": {"linux": "natives-linux"}}
        with self.assertRaisesRegex(ValueError, "Missing native classifier"):
            client.library_downloads(library, "linux", "x86_64")
        library["rules"] = [{"action": "disallow"}]
        self.assertEqual(client.library_downloads(library, "linux", "x86_64"), (None, None))

    def test_mac_uses_only_legacy_lwjgl2(self):
        modern = {"downloads": {"artifact": {"path": "2.9.4.jar"}}, "rules": [
            {"action": "allow"}, {"action": "disallow", "os": {"name": "osx"}},
        ]}
        legacy = {"downloads": {"artifact": {"path": "2.9.2.jar"}}, "rules": [
            {"action": "allow", "os": {"name": "osx"}},
        ]}
        self.assertEqual(client.library_downloads(modern, "osx", "x86_64"), (None, None))
        self.assertEqual(client.library_downloads(legacy, "osx", "x86_64")[0]["path"], "2.9.2.jar")
        self.assertEqual(client.library_downloads(legacy, "linux", "x86_64"), (None, None))


class TemporaryTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name).resolve()


class DownloadTests(TemporaryTest):
    def test_verified_cache_does_not_contact_network(self):
        path = self.root / "cached"
        path.write_bytes(b"good")
        with patch.object(client, "open_url", side_effect=AssertionError("network")):
            self.assertEqual(client.download("https://example.test/file", path, sha1(b"good"), 4), path)
        self.assertFalse(client.verified(path, sha1(b"good"), 5))
        self.assertFalse(client.verified(path, sha1(b"bad")))

    def test_corrupt_cache_is_replaced(self):
        path = self.root / "cached"
        path.write_bytes(b"bad")
        with patch.object(client, "open_url", return_value=io.BytesIO(b"good")) as fetch:
            client.download("https://example.test/file", path, sha1(b"good"), 4)
        fetch.assert_called_once()
        self.assertEqual(path.read_bytes(), b"good")
        self.assertEqual(list(self.root.iterdir()), [path])

    def test_failed_checksum_or_size_preserves_existing_file(self):
        path = self.root / "cached"
        path.write_bytes(b"old")
        for digest, size in ((sha1(b"expected"), 3), (sha1(b"new"), 99)):
            with self.subTest(digest=digest), patch.object(client, "open_url", return_value=io.BytesIO(b"new")):
                with self.assertRaisesRegex(ValueError, "mismatch"):
                    client.download("https://example.test/file", path, digest, size)
                self.assertEqual(path.read_bytes(), b"old")
                self.assertEqual(list(self.root.iterdir()), [path])

    def test_interrupted_download_does_not_publish_partial_file(self):
        class Interrupted(io.BytesIO):
            def read(self, size):
                if self.tell():
                    raise OSError("connection lost")
                return super().read(size)
        path = self.root / "new"
        with patch.object(client, "open_url", return_value=Interrupted(b"partial")):
            with self.assertRaises(OSError):
                client.download("https://example.test/file", path, sha1(b"partial"))
        self.assertFalse(path.exists())
        self.assertEqual(list(self.root.iterdir()), [])

    def test_invalid_hash_and_http_are_rejected_before_network(self):
        with patch.object(client, "open_url", side_effect=AssertionError("network")):
            for url, digest in (("http://example.test/file", sha1(b"x")),
                                ("file:///tmp/file", sha1(b"x")),
                                ("https://example.test/file", "bad")):
                with self.subTest(url=url, digest=digest), self.assertRaises(ValueError):
                    client.download(url, self.root / "cached", digest)
        with self.assertRaisesRegex(ValueError, "HTTPS"):
            client.HTTPSRedirectHandler().redirect_request(None, None, 302, "", {}, "http://example.test")

    def test_manifest_checksum_cache_and_corruption(self):
        data = b'{"versions": []}'
        with patch.object(client, "open_url", side_effect=lambda url: io.BytesIO(data)) as fetch:
            self.assertEqual(client.manifest(self.root), {"versions": []})
            self.assertEqual(client.manifest(self.root), {"versions": []})
            self.assertEqual(fetch.call_count, 1)
            (self.root / "metadata/version_manifest_v2.json").write_bytes(b"corrupt")
            self.assertEqual(client.manifest(self.root), {"versions": []})
            self.assertEqual(fetch.call_count, 2)


class NativeTests(TemporaryTest):
    def archive(self, entries):
        jar = self.root / "natives.jar"
        jar.write_bytes(zip_bytes(entries))
        return jar

    def test_extracts_natives_with_metadata_and_default_exclusions(self):
        jar = self.archive([
            ("META-INF/MANIFEST.MF", b"manifest"), ("skip/file", b"skip"),
            ("liblwjgl.dylib", b"native"), ("sub/", b""), ("sub/jinput.dll", b"input"),
        ])
        output = self.root / "output"
        client.extract_natives(jar, output, ["skip/"])
        self.assertEqual((output / "liblwjgl.dylib").read_bytes(), b"native")
        self.assertEqual((output / "sub/jinput.dll").read_bytes(), b"input")
        self.assertFalse((output / "META-INF").exists())
        self.assertFalse((output / "skip").exists())

    def test_unsafe_archive_paths_are_rejected(self):
        for name in ("../escape", "sub/../../escape", "/absolute", "C:/escape",
                     "C:escape", "\\\\server\\share", "sub\\..\\escape", "./", "file:stream"):
            with self.subTest(name=name), self.assertRaises(ValueError):
                client.extract_natives(self.archive([(name, b"evil")]), self.root / "output")
        self.assertFalse((self.root / "escape").exists())

    def test_zip_symlinks_are_rejected(self):
        entry = zipfile.ZipInfo("link")
        entry.create_system = 3
        entry.external_attr = (stat.S_IFLNK | 0o777) << 16
        with self.assertRaisesRegex(ValueError, "symlink"):
            client.extract_natives(self.archive([(entry, b"../outside")]), self.root / "output")

    def test_preexisting_symlink_cannot_escape_destination(self):
        output = self.root / "output"
        output.mkdir()
        outside = self.root / "outside"
        outside.mkdir()
        try:
            (output / "link").symlink_to(outside, target_is_directory=True)
        except (OSError, NotImplementedError):
            self.skipTest("symlinks not available")
        with self.assertRaises(ValueError):
            client.extract_natives(self.archive([("link/evil", b"evil")]), output)
        self.assertEqual(list(outside.iterdir()), [])


class PreparationTests(TemporaryTest):
    def fixture(self):
        self.payloads = {}

        def descriptor(path, data):
            url = "https://example.test/" + path
            self.payloads[url] = data
            return {"path": path, "id": path, "url": url, "sha1": sha1(data), "size": len(data)}

        ordinary = descriptor("group/library.jar", b"library")
        native = descriptor("group/native.jar", zip_bytes([
            ("liblwjgl.dylib", b"native"), ("META-INF/MANIFEST.MF", b"metadata"),
            ("excluded/file", b"excluded"),
        ]))
        asset = b"asset"
        digest = sha1(asset)
        self.payloads[client.ASSET_URL + "/" + digest[:2] + "/" + digest] = asset
        index = {"virtual": True, "map_to_resources": True, "objects": {
            "sounds/test.ogg": {"hash": digest, "size": len(asset)},
            "sounds/duplicate.ogg": {"hash": digest, "size": len(asset)},
        }}
        asset_index = descriptor("1.8", json.dumps(index).encode())
        logging = descriptor("client-1.7.xml", b"<Configuration/>")
        metadata = {
            "id": client.VERSION,
            "downloads": {"client": descriptor("original.jar", b"original client")},
            "libraries": [
                {"downloads": {"artifact": ordinary}},
                {"downloads": {"classifiers": {"natives-osx": native}},
                 "natives": {"osx": "natives-osx"}, "extract": {"exclude": ["excluded/"]}},
                {"downloads": {"artifact": {"url": "http://not-allowed.test"}},
                 "rules": [{"action": "allow", "os": {"name": "windows"}}]},
            ],
            "assetIndex": asset_index,
            "logging": {"client": {"file": logging}},
        }
        version = descriptor("1.8.9.json", json.dumps(metadata).encode())
        version["id"] = client.VERSION
        self.payloads[client.MANIFEST_URL] = json.dumps({"versions": [version]}).encode()
        return metadata

    def fetch(self, url):
        return io.BytesIO(self.payloads[url])

    def test_runtime_contract_caching_and_legacy_assets(self):
        self.fixture()
        cache = self.root / "cache"
        with patch.object(client, "open_url", side_effect=self.fetch) as fetch:
            path = client.prepare(cache, "osx", "x86_64")
            # Duplicate asset hashes require only one fetch.
            self.assertEqual(fetch.call_count, len(self.payloads))
        self.assertEqual(path, cache / "runtime.json")
        runtime = client.read_json(path)
        self.assertEqual(set(runtime), {"classpath", "natives", "assets", "assetIndex", "loggingConfig"})
        self.assertEqual(runtime["classpath"], [str(cache / "libraries/group/library.jar"),
                                                str(cache / "client-1.8.9.jar")])
        self.assertEqual(runtime["natives"], str(cache / "natives/osx"))
        self.assertEqual(runtime["assets"], str(cache / "assets"))
        self.assertEqual(runtime["assetIndex"], "1.8")
        self.assertEqual(Path(runtime["loggingConfig"]).read_bytes(), b"<Configuration/>")
        for item in runtime["classpath"] + [runtime["natives"], runtime["assets"], runtime["loggingConfig"]]:
            self.assertTrue(Path(item).is_absolute())
        for base in (cache / "assets/virtual/1.8", cache / "resources"):
            self.assertEqual((base / "sounds/test.ogg").read_bytes(), b"asset")
        self.assertEqual((cache / "natives/osx/liblwjgl.dylib").read_bytes(), b"native")
        self.assertFalse((cache / "natives/osx/excluded").exists())
        (cache / "natives/osx/stale.dll").write_bytes(b"stale")
        (cache / "assets/virtual/1.8/sounds/test.ogg").write_bytes(b"broken copy")
        with patch.object(client, "open_url", side_effect=AssertionError("must be offline")):
            self.assertEqual(client.prepare(cache, "osx", "x86_64"), path)
        self.assertFalse((cache / "natives/osx/stale.dll").exists())
        self.assertEqual((cache / "assets/virtual/1.8/sounds/test.ogg").read_bytes(), b"asset")

    def test_corrupt_logging_and_client_are_redownloaded(self):
        self.fixture()
        with patch.object(client, "open_url", side_effect=self.fetch):
            path = client.prepare(self.root, "osx", "x86_64")
        runtime = client.read_json(path)
        Path(runtime["loggingConfig"]).write_bytes(b"corrupt")
        (self.root / "client-1.8.9.jar").write_bytes(b"corrupt")
        with patch.object(client, "open_url", side_effect=self.fetch) as fetch:
            client.prepare(self.root, "osx", "x86_64")
            self.assertEqual(fetch.call_count, 2)

    def test_bad_metadata_checksum_prevents_runtime_emission(self):
        self.fixture()
        self.payloads["https://example.test/1.8.9.json"] = b"tampered"
        with patch.object(client, "open_url", side_effect=self.fetch):
            with self.assertRaisesRegex(ValueError, "SHA-1 mismatch"):
                client.prepare(self.root, "osx", "x86_64")
        self.assertFalse((self.root / "runtime.json").exists())
        self.assertFalse((self.root / "metadata/1.8.9.json").exists())

    def test_mac_requires_x64_without_java_or_network(self):
        with patch.object(client, "open_url", side_effect=AssertionError("network")):
            with self.assertRaisesRegex(ValueError, "x86_64 Java 8"):
                client.prepare(self.root, "osx", "x86")


if __name__ == "__main__":
    unittest.main()
