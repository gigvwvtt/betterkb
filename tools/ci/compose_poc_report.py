#!/usr/bin/env python3
"""Builds the Compose PoC size/build-time/code-metrics summary from CI artifacts."""
from __future__ import annotations

import glob
import json
import os
import re
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path


def read_int(path: Path) -> int:
    if not path.is_file():
        return 0
    return int(path.read_text().strip() or "0")


def find_dexdump() -> str | None:
    roots = [
        os.environ.get("ANDROID_HOME", ""),
        os.environ.get("ANDROID_SDK_ROOT", ""),
    ]
    for root in roots:
        if not root:
            continue
        candidates = sorted(glob.glob(str(Path(root) / "build-tools" / "*" / "dexdump")))
        if candidates:
            return candidates[-1]
    return None


def dex_counts(apk: Path, dexdump: str | None) -> tuple[int | None, int | None]:
    if not dexdump or not apk.is_file():
        return None, None
    classes = 0
    methods = 0
    try:
        with zipfile.ZipFile(apk) as zf, tempfile.TemporaryDirectory() as td:
            dex_names = [n for n in zf.namelist() if re.fullmatch(r"classes\d*\.dex", n)]
            for name in dex_names:
                zf.extract(name, td)
                out = subprocess.run(
                    [dexdump, "-f", str(Path(td) / name)],
                    capture_output=True,
                    text=True,
                    check=False,
                ).stdout
                cls = re.search(r"class_defs_size\s*:\s*(\d+)", out)
                mth = re.search(r"method_ids_size\s*:\s*(\d+)", out)
                if not cls or not mth:
                    return None, None
                classes += int(cls.group(1))
                methods += int(mth.group(1))
    except (OSError, zipfile.BadZipFile, subprocess.SubprocessError):
        return None, None
    return classes, methods


def apk_stats(apk: Path, dexdump: str | None) -> dict:
    stats = {
        "exists": apk.is_file(),
        "bytes": 0,
        "entries": 0,
        "assets": 0,
        "dex_files": 0,
        "dex_uncompressed_bytes": 0,
        "classes": None,
        "methods": None,
    }
    if not apk.is_file():
        return stats
    stats["bytes"] = apk.stat().st_size
    try:
        with zipfile.ZipFile(apk) as zf:
            infos = zf.infolist()
            stats["entries"] = len(infos)
            dex = [i for i in infos if re.fullmatch(r"classes\d*\.dex", i.filename)]
            stats["dex_files"] = len(dex)
            stats["dex_uncompressed_bytes"] = sum(i.file_size for i in dex)
            stats["assets"] = sum(1 for i in infos if i.filename.startswith("assets/"))
    except zipfile.BadZipFile:
        pass
    stats["classes"], stats["methods"] = dex_counts(apk, dexdump)
    return stats


def count_files_lines(paths: list[Path]) -> tuple[int, int]:
    files = 0
    lines = 0
    for path in paths:
        if path.is_file():
            files += 1
            with path.open("rb") as handle:
                lines += sum(1 for _ in handle)
    return files, lines


def code_metrics(baseline: Path, current: Path) -> dict:
    poc_dir = current / "mobile/android/app/src/debug/java/ru/betterkb/mobile/composepoc"
    poc_kt = sorted(poc_dir.glob("*.kt")) if poc_dir.is_dir() else []
    poc_test = current / "mobile/android/app/src/test/java/ru/betterkb/mobile/composepoc/ComposePocFilterTest.kt"
    poc_res = [
        current / "mobile/android/app/src/debug/res/values/compose_poc.xml",
        current / "mobile/android/app/src/debug/res/values-ru/compose_poc.xml",
    ]
    poc_kt_files, poc_kt_lines = count_files_lines(poc_kt)
    poc_test_files, poc_test_lines = count_files_lines([poc_test])
    poc_res_files, poc_res_lines = count_files_lines(poc_res)
    composables = 0
    for path in poc_kt:
        for line in path.read_text().splitlines():
            if line.strip() == "@Composable":
                composables += 1
    catalog_path = poc_dir / "ComposePocCatalog.kt"
    catalog = catalog_path.read_text() if catalog_path.is_file() else ""
    categories = len(re.findall(r"PocCategory\(", catalog))
    rows = len(re.findall(r'\brow\(\s*(?:"|PocKeys\.)', catalog))

    existing_java = [
        baseline / "mobile/android/app/src/main/java/ru/betterkb/mobile/SettingsActivity.java",
        baseline / "mobile/android/app/src/main/java/ru/betterkb/mobile/settings/SettingsScreenBuilder.java",
        baseline / "mobile/android/app/src/main/java/ru/betterkb/mobile/settings/SettingsFilter.java",
        baseline / "mobile/android/app/src/main/java/ru/betterkb/mobile/CustomizationActivity.java",
        baseline / "mobile/android/app/src/main/java/ru/betterkb/mobile/customization/CustomizationPager.java",
    ]
    existing_layouts = [
        baseline / "mobile/android/app/src/main/res/layout/activity_settings.xml",
        baseline / "mobile/android/app/src/main/res/layout/activity_customization.xml",
        baseline / "mobile/android/app/src/main/res/layout/item_theme_card.xml",
        baseline / "mobile/android/app/src/main/res/layout/pref_nav.xml",
        baseline / "mobile/android/app/src/main/res/layout/pref_test_input.xml",
    ]
    existing_java_files, existing_java_lines = count_files_lines(existing_java)
    existing_layout_files, existing_layout_lines = count_files_lines(existing_layouts)
    all_layouts = sorted((baseline / "mobile/android/app/src/main/res/layout").glob("*.xml"))

    return {
        "poc": {
            "kotlin_files": poc_kt_files,
            "kotlin_lines": poc_kt_lines,
            "test_files": poc_test_files,
            "test_lines": poc_test_lines,
            "composables": composables,
            "categories": categories,
            "rows": rows,
            "layout_xml_files": 0,
            "resource_xml_files": poc_res_files,
            "resource_xml_lines": poc_res_lines,
        },
        "existing": {
            "java_files": existing_java_files,
            "java_lines": existing_java_lines,
            "layout_xml_files": existing_layout_files,
            "layout_xml_lines": existing_layout_lines,
            "repo_layout_xml_files": len(all_layouts),
        },
    }


def delta_row(label: str, base: int, cur: int, unit: str = "") -> str:
    delta = cur - base
    pct = (delta * 100.0 / base) if base else 0.0
    return f"| {label} | {base}{unit} | {cur}{unit} | {delta:+d}{unit} | {pct:+.1f}% |"


def main() -> int:
    if len(sys.argv) < 4:
        print("usage: compose_poc_report.py BASELINE_DIR CURRENT_DIR OUT_DIR", file=sys.stderr)
        return 2
    baseline = Path(sys.argv[1])
    current = Path(sys.argv[2])
    out_dir = Path(sys.argv[3])
    dexdump = find_dexdump()
    baseline_ref = os.environ.get("BASELINE_REF", "baseline")

    apks = {}
    for variant in ("debug", "release"):
        for label in ("baseline", "current"):
            apk = out_dir / f"{label}-{variant}.apk"
            apks[f"{label}_{variant}"] = apk_stats(apk, dexdump)

    times = {
        "build_ms": {
            "baseline": read_int(out_dir / "build-baseline-ms.txt"),
            "current": read_int(out_dir / "build-current-ms.txt"),
        },
        "gradle_clean_ms": {
            "baseline": read_int(out_dir / "gradle-baseline-ms.txt"),
            "current": read_int(out_dir / "gradle-current-ms.txt"),
        },
    }
    code = code_metrics(baseline, current)

    lines = [
        "# Compose PoC measurements",
        "",
        f"Baseline ref: `{baseline_ref}`",
        "",
        "## APK size",
        "",
        "| Artifact | Baseline | Current | Delta | Delta % |",
        "|---|---:|---:|---:|---:|",
    ]
    for variant in ("debug", "release"):
        b = apks[f"baseline_{variant}"]
        c = apks[f"current_{variant}"]
        lines.append(delta_row(f"{variant} APK bytes", b["bytes"], c["bytes"]))
        lines.append(delta_row(f"{variant} entries", b["entries"], c["entries"]))
        lines.append(delta_row(f"{variant} classes*.dex entries", b["dex_files"], c["dex_files"]))
        lines.append(
            delta_row(
                f"{variant} dex uncompressed bytes",
                b["dex_uncompressed_bytes"],
                c["dex_uncompressed_bytes"],
            )
        )
        if b["classes"] is not None and c["classes"] is not None:
            lines.append(delta_row(f"{variant} classes", b["classes"], c["classes"]))
            lines.append(delta_row(f"{variant} methods", b["methods"], c["methods"]))
    lines += [
        "",
        "## Build time (same Ubuntu runner, sequential, approximate)",
        "",
        "| Measurement | Baseline ms | Current ms | Delta ms | Delta % |",
        "|---|---:|---:|---:|---:|",
        delta_row(
            "build.sh --all",
            times["build_ms"]["baseline"],
            times["build_ms"]["current"],
        ),
        delta_row(
            "gradlew clean assembleDebug assembleRelease",
            times["gradle_clean_ms"]["baseline"],
            times["gradle_clean_ms"]["current"],
        ),
        "",
        "## Code and layout metrics",
        "",
        "| Metric | Baseline Java/XML screens | Compose PoC |",
        "|---|---:|---:|",
        f"| Source files | {code['existing']['java_files']} Java | {code['poc']['kotlin_files']} Kotlin (+{code['poc']['test_files']} test) |",
        f"| Source lines | {code['existing']['java_lines']} | {code['poc']['kotlin_lines']} (+{code['poc']['test_lines']} test) |",
        f"| Layout XML files | {code['existing']['layout_xml_files']} (repo total {code['existing']['repo_layout_xml_files']}) | {code['poc']['layout_xml_files']} |",
        f"| Layout XML lines | {code['existing']['layout_xml_lines']} | {code['poc']['layout_xml_files']} (new resource XML: {code['poc']['resource_xml_files']} files / {code['poc']['resource_xml_lines']} lines) |",
        f"| Composable functions | n/a | {code['poc']['composables']} |",
        f"| Settings rows / categories in PoC | n/a | {code['poc']['rows']} rows / {code['poc']['categories']} categories |",
        "",
        "## Notes and caveats",
        "",
        "- Build times come from sequential builds on the same CI runner. The current branch build also resolves Compose dependencies, so the delta is approximate and includes dependency download/first compile.",
        "- `gradlew clean` only clears the app build directory; native Blood/JNI libraries are already built by `build.sh` before the timed Gradle run.",
        "- Compose dependencies are declared as `implementation`, so the release APK measures dependency footprint while the Compose Activity itself is debug-only. Release has `minifyEnabled false`, so shrinking would reduce this footprint.",
        "- Code metrics compare the PoC (settings list, live preview, themes, presets, sliders, dialogs, search) against SettingsActivity + SettingsScreenBuilder + SettingsFilter + CustomizationActivity + CustomizationPager and their five layout XMLs. The PoC is a focused subset and reuses existing string resources; use it to compare structure, not as a full feature-parity line count.",
        "- PoC Kotlin files count excludes the unit test and debug resource XML; resource XML holds only prefixed strings and one theme.",
    ]

    summary = "\n".join(lines) + "\n"
    (out_dir / "summary.md").write_text(summary)
    (out_dir / "metrics.json").write_text(
        json.dumps(
            {
                "baseline_ref": baseline_ref,
                "apks": apks,
                "times": times,
                "code": code,
            },
            indent=2,
            sort_keys=True,
        )
        + "\n"
    )

    b = apks["baseline_debug"]
    c = apks["current_debug"]
    br = apks["baseline_release"]
    cr = apks["current_release"]
    print(
        f"SUMMARY: apk_debug bytes={b['bytes']}->{c['bytes']} delta={c['bytes'] - b['bytes']:+d} "
        f"apk_release bytes={br['bytes']}->{cr['bytes']} delta={cr['bytes'] - br['bytes']:+d}"
    )
    print(
        f"SUMMARY: build_ms={times['build_ms']['baseline']}->{times['build_ms']['current']} "
        f"gradle_clean_ms={times['gradle_clean_ms']['baseline']}->{times['gradle_clean_ms']['current']}"
    )
    print(
        f"SUMMARY: poc_kotlin_files={code['poc']['kotlin_files']} lines={code['poc']['kotlin_lines']} "
        f"composables={code['poc']['composables']} rows={code['poc']['rows']} "
        f"existing_java_lines={code['existing']['java_lines']} existing_layout_lines={code['existing']['layout_xml_lines']}"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
