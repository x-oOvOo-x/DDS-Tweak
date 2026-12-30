import hashlib
import json
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import Mock, patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import upload_modrinth as mod


class ModrinthTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.path = self.root / "dds-tweak-v0.4.1-mc26.1.2.jar"
        self.path.write_bytes(b"test fixture")
        self.manifest = {"mod_version": "0.4.1", "active_versions": ["26.1.2"],
                         "artifacts": [{"minecraft": "26.1.2", "filename": self.path.name}]}
        self.responses = {
            "/project/dds-tweak": {"slug": "dds-tweak", "id": "project", "source_url": mod.REPOSITORY,
                                   "status": "approved", "project_type": "mod"},
            "/project/fabric-api": {"slug": "fabric-api", "id": "api", "project_type": "mod"},
            "/project/malilib": {"slug": "malilib", "id": "lib", "project_type": "mod"},
            "/tag/game_version": [{"version": "26.1.2"}],
            "/tag/loader": [{"name": "fabric"}],
            "/project/project/version": [],
        }
        self.client = Mock()
        self.client.call.side_effect = lambda path, *args: self.responses[path]

    def existing(self):
        metadata, _, _ = mod.plan(self.client, self.manifest, self.root, "notes")[0]
        return {**metadata, "id": "remote", "files": [{"filename": self.path.name, "primary": True,
                  "size": self.path.stat().st_size, "hashes": {"sha512": mod.digest(self.path, "sha512")}}]}

    def test_dry_run_never_posts(self):
        entries = mod.plan(self.client, self.manifest, self.root, "notes")
        self.assertEqual(entries[0][0]["game_versions"], ["26.1.2"])
        self.assertEqual(entries[0][0]["version_number"], "0.4.1-mc26.1.2")
        mod.publish(self.client, entries, False)
        self.assertTrue(all(len(c.args) == 1 for c in self.client.call.call_args_list))

    def test_preflight_rejects_unknown_game(self):
        self.responses["/tag/game_version"] = []
        with self.assertRaisesRegex(ValueError, "Unrecognized"):
            mod.plan(self.client, self.manifest, self.root, "notes")

    def test_existing_matching_version_is_not_uploaded_again(self):
        self.responses["/project/project/version"] = [self.existing()]
        entries = mod.plan(self.client, self.manifest, self.root, "notes")
        mod.publish(self.client, entries, True)
        self.assertTrue(all(len(c.args) == 1 for c in self.client.call.call_args_list))

    def test_conflicting_and_duplicate_versions_fail(self):
        version = self.existing()
        self.responses["/project/project/version"] = [version, version]
        with self.assertRaisesRegex(ValueError, "Multiple matching"):
            mod.plan(self.client, self.manifest, self.root, "notes")
        version["files"][0]["hashes"]["sha512"] = "wrong"
        self.responses["/project/project/version"] = [version]
        with self.assertRaisesRegex(ValueError, "file mismatch"):
            mod.plan(self.client, self.manifest, self.root, "notes")

    def test_upload_response_is_verified_and_no_automatic_retry(self):
        entries = mod.plan(self.client, self.manifest, self.root, "notes")
        self.responses["/version"] = {"id": "remote"}
        self.responses["/version/remote"] = self.existing()
        mod.publish(self.client, entries, True)
        posts = [c for c in self.client.call.call_args_list if len(c.args) > 1]
        self.assertEqual(len(posts), 1)
        self.assertIn(b'name="data"', posts[0].args[1])
        self.assertIn(b'name="jar"', posts[0].args[1])
        self.assertIn(self.path.read_bytes(), posts[0].args[1])
        self.client.call.reset_mock()
        self.client.call.side_effect = ValueError("ambiguous POST")
        with self.assertRaisesRegex(ValueError, "ambiguous"):
            mod.publish(self.client, entries, True)
        self.assertEqual(self.client.call.call_count, 1)

    def test_github_manifest_and_asset_digests_must_match(self):
        manifest_path = self.root / "public-release-manifest.json"
        manifest_path.write_text(json.dumps(self.manifest))
        release = {"tag_name": "v0.4.1", "draft": False, "prerelease": False,
                   "assets": [{"name": p.name, "size": p.stat().st_size, "state": "uploaded",
                               "digest": "sha256:" + mod.digest(p, "sha256")}
                              for p in (self.path, manifest_path)]}
        with patch.object(mod, "validate", return_value=self.manifest):
            self.assertEqual(mod.read_release(self.root, self.root, "v0.4.1", "a" * 40, release), self.manifest)
            release["assets"][0]["digest"] = "sha256:wrong"
            with self.assertRaisesRegex(ValueError, "asset mismatch"):
                mod.read_release(self.root, self.root, "v0.4.1", "a" * 40, release)


if __name__ == "__main__":
    unittest.main()
