"""
Which of the two apps goes to the website, and with which words.

Every build makes both apps, but a phone should only be told about an update when something in its own
app changed. The website's .json says from which commit its version was built ("commit"); an app is
published when its code, or code that both apps use, is different since then.

    python3 .github/scripts/what_to_publish.py NEW_DIR LIVE_DIR [--all]

NEW_DIR   taleemerp.apk/.json and taleem-sms.apk/.json of this build; what does not go out is removed
LIVE_DIR  the .json files that are on the website now
--all     both, whatever changed (the build was started by hand, e.g. after changing the domain)
"""
import json
import os
import subprocess
import sys

APPS = {"taleemerp": {"dir": "app"}, "taleem-sms": {"dir": "gateway"}}
BOTH_USE = ["core", "gradle", "build.gradle.kts", "settings.gradle.kts", "gradle.properties"]
# Parts of core that only the main app draws with: the SMS app has no tab bar and none of these pages.
# test_what_to_publish.py fails when the SMS app starts to use one of them.
DESIGN = "core/src/main/java/store/taleemerp/core/designsystem"
NOT_USED = {"taleem-sms": [f"{DESIGN}/{f}.kt" for f in ("Blur", "FloatingTabBar", "Lamp", "Pages", "Paid")]}
NOT_IN_THE_APP = ["src/test", "src/androidTest", "src/debug", "whats-new.txt"]

# Version 1.0.281, the last one published before the .json had a "commit".
LAST_WITHOUT_COMMIT = "3e141d1dbd888fceaa9a3e36f901c22dc537954e"


def differs(repo, since, paths, unused=()):
    """True also when it cannot be told: an update too many is better than a missing one."""
    skip = [f":(exclude){d}/{n}" for d in ("app", "gateway", "core") for n in NOT_IN_THE_APP] + [f":(exclude){f}" for f in unused]
    r = subprocess.run(["git", "diff", "--quiet", since, "HEAD", "--", *paths, *skip], cwd=repo, stderr=subprocess.DEVNULL)
    return r.returncode != 0


def words(text):
    """The lines of whats-new.txt without the help lines (#)."""
    return "\n".join(line.strip() for line in text.splitlines() if line.strip() and not line.startswith("#"))


def read(path):
    try:
        with open(path) as h:
            d = json.load(h)
        return d if isinstance(d, dict) else {}
    except (OSError, ValueError):
        return {}


def choose(new, live, everything=False, repo="."):
    head = subprocess.run(["git", "rev-parse", "HEAD"], cwd=repo, check=True, capture_output=True, text=True).stdout.strip()
    for app, about in APPS.items():
        now = read(os.path.join(live, app + ".json"))
        since = now.get("commit") or (LAST_WITHOUT_COMMIT if now else None)
        if not everything and since and not differs(repo, since, [about["dir"], *BOTH_USE], NOT_USED.get(app, ())):
            for end in (".apk", ".json"):
                os.remove(os.path.join(new, app + end))
            print(f"{app}: nothing changed since version {now.get('version_name', now.get('version_code'))}, stays as it is")
            continue
        path = os.path.join(new, app + ".json")
        d = read(path)
        file = f"{about['dir']}/whats-new.txt"
        d["notes"] = ""
        if since and differs_file(repo, since, file):  # words already shown with an older version are not new
            with open(os.path.join(repo, file)) as h:
                d["notes"] = words(h.read())
        d["commit"] = head
        with open(path, "w") as h:
            json.dump(d, h, ensure_ascii=False, indent=2)
        print(f"{app}: goes to the website as {d.get('version_name', d.get('version_code'))}")


def differs_file(repo, since, file):
    r = subprocess.run(["git", "diff", "--quiet", since, "HEAD", "--", file], cwd=repo, stderr=subprocess.DEVNULL)
    return r.returncode == 1


if __name__ == "__main__":
    choose(sys.argv[1], sys.argv[2], everything="--all" in sys.argv[3:])
