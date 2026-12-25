"""Compare the public MAX Bot API schema and documentation with the reviewed versions."""
import argparse
import hashlib
import json
import sys
import time
from pathlib import Path
from urllib.error import URLError
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parents[1]
SCHEMA = ROOT / "maxapi/spec/schema.yaml"
BASELINE = ROOT / "maxapi/spec/docs.json"
SCHEMA_URL = "https://raw.githubusercontent.com/max-messenger/api-schema/main/schema.yaml"
DOCS = "https://dev.max.ru/docs-api/"
PAGES = [
    "changelog-api", "objects/Update", "objects/Message", "objects/NewMessageBody",
    "objects/ScheduledMessage", "objects/NewScheduledMessageBody",
    "methods/POST/subscriptions", "methods/GET/updates", "methods/POST/uploads",
    "methods/POST/answers", "methods/GET/scheduled-messages/-messageId-",
    *(f"methods/{verb}/{path}" for path in ("messages", "scheduled-messages")
      for verb in ("GET", "POST", "PUT", "DELETE")),
]


def fetch(url):
    for attempt in range(3):
        try:
            with urlopen(Request(url, headers={"User-Agent": "maxapi-docs-check/1"}), timeout=25) as response:
                data = response.read().decode("utf-8-sig").replace("\r\n", "\n")
                if len(data) < 100 or data.lstrip().startswith("<"):
                    raise ValueError(f"Unexpected content at {url}")
                return data
        except (URLError, TimeoutError):
            if attempt == 2:
                raise
            time.sleep(2 ** attempt)


def check(refresh=False):
    schema = fetch(SCHEMA_URL)
    same = schema == SCHEMA.read_text(encoding="utf-8")
    if not same:
        print(f"Schema differs from {SCHEMA_URL}. Review the diff and run SpecConformanceTest.")
    current = {}
    for page in PAGES:
        url = f"{DOCS}{page}/index.md"
        content = " ".join(fetch(url).split())
        current[page] = hashlib.sha256(content.encode()).hexdigest()
    if refresh:
        BASELINE.write_text(json.dumps(current, sort_keys=True, indent=2) + "\n", encoding="utf-8")
        print(f"Updated {len(current)} documentation fingerprints. The schema was left unchanged.")
        return same
    previous = json.loads(BASELINE.read_text(encoding="utf-8"))
    for page in sorted(current.keys() | previous.keys()):
        if current.get(page) != previous.get(page):
            print(f"Documentation changed: {DOCS}{page}/")
            same = False
    if same:
        print(f"Schema and {len(current)} MAX documentation pages match the reviewed versions.")
    return same


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--refresh", action="store_true", help="Update fingerprints after reviewing upstream changes")
    try:
        sys.exit(0 if check(parser.parse_args().refresh) else 1)
    except (OSError, ValueError) as error:
        print(f"Could not verify MAX documentation: {error}", file=sys.stderr)
        sys.exit(2)
