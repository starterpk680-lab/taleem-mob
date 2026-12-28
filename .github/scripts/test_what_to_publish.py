"""python3 .github/scripts/test_what_to_publish.py"""
import json
import os
import re
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import what_to_publish as w  # noqa: E402


class WhatToPublish(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.repo, self.new, self.live = (os.path.join(self.tmp.name, d) for d in ("repo", "new", "live"))
        for d in (self.repo, self.new, self.live):
            os.mkdir(d)
        self.git("init", "-q")
        self.first = self.commit({"app/src/main/A.kt": "a", "gateway/src/main/G.kt": "g", "core/src/main/C.kt": "c", "app/whats-new.txt": "# help\n", "gateway/whats-new.txt": "# help\n"})
        self.on_website(self.first)

    def git(self, *a):
        return subprocess.run(["git", "-c", "user.name=t", "-c", "user.email=t@t", *a], cwd=self.repo, check=True, capture_output=True, text=True).stdout.strip()

    def commit(self, files):
        for f, text in files.items():
            p = os.path.join(self.repo, f)
            os.makedirs(os.path.dirname(p), exist_ok=True)
            with open(p, "w") as h:
                h.write(text)
        self.git("add", "-A")
        self.git("commit", "-qm", "Merge pull request #60 from somebody/some-branch")
        return self.git("rev-parse", "HEAD")

    def on_website(self, commit, apps=("taleemerp", "taleem-sms")):
        for a in apps:
            with open(os.path.join(self.live, a + ".json"), "w") as h:
                json.dump({"version_code": 300, "commit": commit} if commit else {"version_code": 281}, h)

    def publish(self, everything=False):
        """Builds both, as each run does; returns {app: notes} of what goes to the website."""
        for a in ("taleemerp", "taleem-sms"):
            open(os.path.join(self.new, a + ".apk"), "w").close()
            with open(os.path.join(self.new, a + ".json"), "w") as h:
                json.dump({"version_code": 301, "notes": ""}, h)
        w.choose(self.new, self.live, everything=everything, repo=self.repo)
        out = {}
        for f in sorted(os.listdir(self.new)):
            if f.endswith(".json"):
                self.assertIn(f[:-5] + ".apk", os.listdir(self.new))
                with open(os.path.join(self.new, f)) as h:
                    d = json.load(h)
                self.assertEqual(self.git("rev-parse", "HEAD"), d["commit"])
                out[f[:-5]] = d["notes"]
        self.assertEqual(len(out) * 2, len(os.listdir(self.new)))
        return out

    def test_only_the_app_that_changed(self):
        self.commit({"gateway/src/main/G.kt": "g2"})
        self.assertEqual({"taleem-sms": ""}, self.publish())
        self.on_website(self.git("rev-parse", "HEAD"), ["taleem-sms"])
        self.commit({"app/src/main/A.kt": "a2"})
        self.assertEqual({"taleemerp": ""}, self.publish())

    def test_a_part_that_both_use_updates_both(self):
        self.commit({"core/src/main/C.kt": "c2"})
        self.assertEqual({"taleemerp", "taleem-sms"}, set(self.publish()))

    def test_a_part_of_core_that_only_the_main_app_draws_with(self):
        self.commit({w.NOT_USED["taleem-sms"][0]: "x"})
        self.assertEqual({"taleemerp"}, set(self.publish()))

    def test_the_sms_app_really_does_not_use_those_parts(self):
        root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
        unused = [os.path.normpath(os.path.join(root, f)) for f in w.NOT_USED["taleem-sms"]]
        code = {}
        for part in ("gateway/src/main", "core/src/main"):
            for d, _, files in os.walk(os.path.join(root, part)):
                for f in files:
                    p = os.path.normpath(os.path.join(d, f))
                    if f.endswith(".kt"):
                        with open(p) as h:
                            code[p] = re.sub(r"/\*.*?\*/|//[^\n]*", "", h.read(), flags=re.S)
        names = []
        for p in unused:
            for receiver, name in re.findall(r"^(?:@\w+ )?(?:data class|class|fun|val|const val) (?:<[^>]*> )?(\w+\.)?(\w+)", code[p], flags=re.M):
                names.append(rf"\.{name}\(" if receiver else rf"\b{name}\b")
        self.assertGreater(len(names), 15)
        for p, text in code.items():
            if p not in unused:
                for n in names:
                    self.assertIsNone(re.search(n, text), f"{p} uses {n}: take that file out of NOT_USED")

    def test_tests_docs_and_the_build_robot_update_nothing(self):
        self.commit({"app/src/test/T.kt": "t", "gateway/src/test/T.kt": "t", "core/src/test/T.kt": "t", "app/src/debug/D.kt": "d", "docs/X.md": "x", ".github/workflows/a.yml": "y", "baselineprofile/src/main/B.kt": "b"})
        self.assertEqual({}, self.publish())

    def test_a_change_whose_build_failed_goes_out_with_the_next_one(self):
        self.commit({"app/src/main/A.kt": "a2"})  # not published
        self.commit({"docs/X.md": "x"})
        self.assertEqual({"taleemerp": ""}, self.publish())

    def test_words_for_people_and_never_githubs(self):
        self.commit({"gateway/src/main/G.kt": "g2", "gateway/whats-new.txt": "# help\nSMS go out faster.\n\nThe log says why.\n"})
        self.assertEqual({"taleem-sms": "SMS go out faster.\nThe log says why."}, self.publish())
        self.on_website(self.git("rev-parse", "HEAD"), ["taleem-sms"])
        self.commit({"gateway/src/main/G.kt": "g3"})
        self.assertEqual({"taleem-sms": ""}, self.publish(), "old words are not shown again as new")

    def test_new_words_alone_are_no_update(self):
        self.commit({"app/whats-new.txt": "Something.\n"})
        self.assertEqual({}, self.publish())

    def test_started_by_hand_publishes_both(self):
        self.assertEqual({"taleemerp", "taleem-sms"}, set(self.publish(everything=True)))

    def test_when_it_cannot_tell_it_publishes(self):
        self.on_website("0" * 40)  # a commit this repository does not have
        self.assertEqual({"taleemerp", "taleem-sms"}, set(self.publish()))
        for f in os.listdir(self.live):
            open(os.path.join(self.live, f), "w").close()  # nothing on the website yet
        self.assertEqual({"taleemerp", "taleem-sms"}, set(self.publish()))

    def test_the_versions_before_this_script_say_no_commit(self):
        self.on_website(None)
        before = w.LAST_WITHOUT_COMMIT
        self.addCleanup(setattr, w, "LAST_WITHOUT_COMMIT", before)
        w.LAST_WITHOUT_COMMIT = self.first
        self.commit({"docs/X.md": "x"})
        self.assertEqual({}, self.publish())
        self.commit({"gateway/src/main/G.kt": "g2"})
        self.assertEqual({"taleem-sms": ""}, self.publish())

    def test_the_real_files_have_short_words(self):
        root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
        for app in w.APPS.values():
            with open(os.path.join(root, app["dir"], "whats-new.txt")) as h:
                words = w.words(h.read())
            self.assertLessEqual(len(words), 300)
            self.assertNotIn("github", words.lower())


if __name__ == "__main__":
    unittest.main()
