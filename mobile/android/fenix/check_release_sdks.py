# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at http://mozilla.org/MPL/2.0/.

"""Check Android Gradle Plugin SDK reports for both Canover editions."""

import argparse
import re
from pathlib import Path

BLOCKED = {
    "com.android.billingclient",
    "com.android.installreferrer",
    "com.google.android.gms",
    "com.google.android.play",
    "com.google.firebase",
    "com.google.mlkit",
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("reports", type=Path)
    args = parser.parse_args()
    failed = False
    for variant in ("flagshipRelease", "flexRelease"):
        report = args.reports / variant / "sdkDependencies.txt"
        if not report.is_file():
            parser.error(f"Missing {report}")
        data = report.read_text(encoding="utf-8")
        groups = re.findall(r'^\s*groupId:\s*"([^"]+)"', data, re.MULTILINE)
        if not groups or len(groups) != data.count("maven_library {"):
            parser.error(f"Incomplete or unsupported report format in {report}")
        blocked = BLOCKED.intersection(groups)
        print(f"{variant}: {len(groups)} Maven entries, blocked groups {sorted(blocked)}")
        failed |= bool(blocked)
    return int(failed)


if __name__ == "__main__":
    raise SystemExit(main())
