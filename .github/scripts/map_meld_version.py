#!/usr/bin/env python3
"""Map upstream Meld versions to Melody versions and update app/build.gradle.kts.

Mapping rules (baseline: Meld 0.9.2 -> Melody 1.0.0):
  - Meld 0.9.x[.h] (x >= 2) -> Melody 1.0.(x - 2)[.h]  [0.9.2 -> 1.0.0, 0.9.2.2 -> 1.0.0.2, 0.9.3 -> 1.0.1]
  - Meld 0.m.p[.h] (m >= 10) -> Melody 1.(m - 9).p[.h]  [0.10.0 -> 1.1.0]
  - Meld M.m.p[.h] (M >= 1)  -> Melody (M + 1).m.p[.h]  [1.0.0 -> 2.0.0]
"""

from __future__ import annotations

import argparse
from pathlib import Path
import re
import sys

SEMVER_PATTERN = re.compile(r"(\d+)\.(\d+)(?:\.(\d+))?(?:\.(\d+))?")
VERSION_NAME_PATTERN = re.compile(r'^(\s*versionName\s*=\s*")([^"]+)(")', re.MULTILINE)
VERSION_CODE_PATTERN = re.compile(r'^(\s*versionCode\s*=\s*)(\d+)', re.MULTILINE)


def parse_semver(version: str) -> tuple[int, int, int, int]:
    cleaned = version.strip().lstrip("vV")
    match = SEMVER_PATTERN.search(cleaned)
    if not match:
        raise ValueError(f"Unsupported version string: {version!r}")
    major = int(match.group(1))
    minor = int(match.group(2))
    patch = int(match.group(3) or 0)
    hotfix = int(match.group(4) or 0)
    return major, minor, patch, hotfix


def compare_versions(v1: str, v2: str) -> int:
    t1 = parse_semver(v1)
    t2 = parse_semver(v2)
    return (t1 > t2) - (t1 < t2)


def map_meld_to_melody(meld_version: str) -> str:
    major, minor, patch, hotfix = parse_semver(meld_version)
    if major == 0:
        if minor < 9 or (minor == 9 and patch < 2):
            raise ValueError(f"Meld version {meld_version!r} is older than baseline 0.9.2")
        melody_major = 1
        melody_minor = minor - 9
        melody_patch = (patch - 2) if minor == 9 else patch
    else:
        melody_major = major + 1
        melody_minor = minor
        melody_patch = patch
    base = f"{melody_major}.{melody_minor}.{melody_patch}"
    return f"{base}.{hotfix}" if hotfix > 0 else base


def read_gradle_version(gradle_path: Path) -> tuple[str, int]:
    content = gradle_path.read_text(encoding="utf-8")
    name_match = VERSION_NAME_PATTERN.search(content)
    code_match = VERSION_CODE_PATTERN.search(content)
    if not name_match or not code_match:
        raise RuntimeError(f"Could not find versionName/versionCode in {gradle_path}")
    return name_match.group(2), int(code_match.group(2))


def update_gradle_version(gradle_path: Path, new_version_name: str, new_version_code: int) -> None:
    content = gradle_path.read_text(encoding="utf-8")
    updated = VERSION_NAME_PATTERN.sub(rf"\g<1>{new_version_name}\g<3>", content, count=1)
    updated = VERSION_CODE_PATTERN.sub(rf"\g<1>{new_version_code}", updated, count=1)
    gradle_path.write_text(updated, encoding="utf-8")


def run_self_test() -> None:
    cases = [
        ("0.9.2", "1.0.0"),
        ("v0.9.2", "1.0.0"),
        ("0.9.2.1", "1.0.0.1"),
        ("v0.9.2.2", "1.0.0.2"),
        ("0.9.3", "1.0.1"),
        ("v0.9.3", "1.0.1"),
        ("0.9.3.1", "1.0.1.1"),
        ("0.9.10", "1.0.8"),
        ("0.10.0", "1.1.0"),
        ("0.10.4", "1.1.4"),
        ("0.11.0", "1.2.0"),
        ("1.0.0", "2.0.0"),
        ("1.0.0.1", "2.0.0.1"),
        ("1.2.3", "2.2.3"),
        ("2.0.0", "3.0.0"),
    ]
    for meld_v, expected in cases:
        actual = map_meld_to_melody(meld_v)
        assert actual == expected, f"{meld_v}: expected {expected}, got {actual}"
    print(f"SELF_TEST_PASSED: {len(cases)} cases")


def main() -> int:
    parser = argparse.ArgumentParser(description="Map upstream Meld version to Melody version")
    parser.add_argument("--meld-version", help="Explicit upstream Meld version to map")
    parser.add_argument("--upstream-gradle", type=Path, help="Path to upstream Meld build.gradle.kts")
    parser.add_argument("--gradle-file", type=Path, default=Path("app/build.gradle.kts"))
    parser.add_argument("--tracker-file", type=Path, default=Path(".github/upstream-meld-version.txt"))
    parser.add_argument("--apply", action="store_true", help="Write updated versionName/versionCode if newer")
    parser.add_argument("--self-test", action="store_true", help="Run unit self-tests")
    args = parser.parse_args()

    if args.self_test:
        run_self_test()
        return 0

    meld_ver = args.meld_version
    if not meld_ver and args.upstream_gradle:
        meld_ver, _ = read_gradle_version(args.upstream_gradle)
    if not meld_ver:
        print("Error: supply --meld-version or --upstream-gradle", file=sys.stderr)
        return 2

    target_melody = map_meld_to_melody(meld_ver)
    current_melody, current_code = read_gradle_version(args.gradle_file)
    tracked_meld = args.tracker_file.read_text(encoding="utf-8").strip() if args.tracker_file.exists() else "0.9.2"

    meld_advanced = compare_versions(meld_ver, tracked_meld) > 0
    melody_needs_bump = compare_versions(target_melody, current_melody) > 0

    print(f"UPSTREAM_MELD_VERSION={meld_ver}")
    print(f"TRACKED_MELD_VERSION={tracked_meld}")
    print(f"CURRENT_MELODY_VERSION={current_melody}")
    print(f"TARGET_MELODY_VERSION={target_melody}")
    print(f"MELD_ADVANCED={'true' if meld_advanced else 'false'}")
    print(f"MELODY_NEEDS_BUMP={'true' if melody_needs_bump else 'false'}")

    if args.apply and melody_needs_bump:
        new_code = current_code + 1
        update_gradle_version(args.gradle_file, target_melody, new_code)
        args.tracker_file.write_text(f"{meld_ver.strip().lstrip('vV')}\n", encoding="utf-8")
        print(f"UPDATED_TO={target_melody} (code={new_code})")
    elif args.apply and meld_advanced:
        args.tracker_file.write_text(f"{meld_ver.strip().lstrip('vV')}\n", encoding="utf-8")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
