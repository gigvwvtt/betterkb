#!/usr/bin/env python3
"""Builds the Compose PoC size/build-time/code-metrics summary from CI artifacts."""
from __future__ import annotations

import json
import os
import re
import sys
import struct
import zipfile
from pathlib import Path


def read_int(path: Path) -> int:
    if not path.is_file():
        return 0
    return int(path.read_text().strip() or "0")


def dex_counts(apk: Path) -> tuple[int | None, int | None]:
    if not apk.is_file():
        return None, None
    classes = 0
    method_ids = 0
    try:
        with zipfile.ZipFile(apk) as zf:
            dex_names = [n for n in zf.namelist() if re.fullmatch(r"classes\d*\.dex", n)]
            if not dex_names:
                return None, None
            for name in dex_names:
                data = zf.read(name)
                if len(data) < 104 or data[:4] != b"dex\n":
                    return None, None
                method_ids += struct.unpack_from("<I", data, 88)[0]
                classes += struct.unpack_from("<I", data, 96)[0]
    except (OSError, zipfile.BadZipFile, struct.error):
        return None, None
    return classes, method_ids


def apk_stats(apk: Path) -> dict:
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
    stats["classes"], stats["methods"] = dex_counts(apk)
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


def parse_dependency_tree(path: Path) -> set[tuple[str, str, str]]:
    if not path.is_file():
        return set()
    coords: set[tuple[str, str, str]] = set()
    entry = re.compile(r"(?:---|\+---|\\---)\s+([A-Za-z0-9_.\-]+:[A-Za-z0-9_.\-]+:[A-Za-z0-9_.\-+]+)")
    resolved = re.compile(r"->\s+([A-Za-z0-9_.\-:]+)")
    for line in path.read_text(errors="replace").splitlines():
        if "(c)" in line:
            continue
        match = entry.search(line)
        if not match:
            continue
        token = match.group(1)
        arrow = resolved.search(line)
        if arrow:
            target = arrow.group(1)
            if target.count(":") == 2:
                token = target
            elif target.count(":") == 0:
                base = token.split(":")
                token = f"{base[0]}:{base[1]}:{target}"
        parts = token.split(":")
        if len(parts) == 3:
            coords.add((parts[0], parts[1], parts[2]))
    return coords


def dependency_artifact_sizes(coords: set[tuple[str, str, str]]) -> list[dict]:
    cache = Path.home() / ".gradle/caches/modules-2/files-2.1"
    sizes: list[dict] = []
    for group, name, version in sorted(coords):
        if not (
            group.startswith("androidx.compose")
            or group.startswith("androidx.activity")
            or group.startswith("org.jetbrains.kotlin")
        ):
            continue
        directory = cache / group / name / version
        total = 0
        if directory.is_dir():
            for artifact in directory.glob("*/*"):
                if artifact.suffix in (".aar", ".jar") and not artifact.name.endswith(
                    ("-sources.jar", "-javadoc.jar")
                ):
                    total += artifact.stat().st_size
        if total > 0:
            sizes.append(
                {
                    "coordinate": f"{group}:{name}:{version}",
                    "bytes": total,
                }
            )
    return sorted(sizes, key=lambda item: -item["bytes"])


def parse_compose_compiler_reports(out_dir: Path) -> dict:
    report_dir = out_dir / "compose-compiler"
    result = {
        "files": 0,
        "composables": 0,
        "skippable": 0,
        "unskippable": [],
        "unstable_classes": [],
        "stable_classes": 0,
    }
    if not report_dir.is_dir():
        return result
    result["files"] = sum(1 for p in report_dir.rglob("*") if p.is_file())
    for path in sorted(report_dir.rglob("*-composables.txt")):
        text = path.read_text(errors="replace")
        current = None
        for line in text.splitlines():
            stripped = line.strip()
            if not stripped or stripped.startswith("//") or stripped.startswith("Restartable"):
                continue
            if re.search(r"\bfun\s+\w+\s*\(", stripped):
                current = stripped
                result["composables"] += 1
                if " skippable " in f" {stripped} " or stripped.startswith("restartable skippable"):
                    result["skippable"] += 1
                    current = None
                else:
                    result["unskippable"].append(stripped.split("(")[0].replace("restartable ", "").strip())
    for path in sorted(report_dir.rglob("*-classes.txt")):
        text = path.read_text(errors="replace")
        for line in text.splitlines():
            stripped = line.strip()
            if stripped.startswith("unstable class "):
                name = stripped.split("unstable class ", 1)[1].split("{")[0].strip()
                result["unstable_classes"].append(name)
            elif stripped.startswith("stable class "):
                result["stable_classes"] += 1
    return result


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
    baseline_ref = os.environ.get("BASELINE_REF", "baseline")

    apks = {}
    for variant in ("debug", "release"):
        for label in ("baseline", "current"):
            apk = out_dir / f"{label}-{variant}.apk"
            apks[f"{label}_{variant}"] = apk_stats(apk)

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
    deps_baseline = parse_dependency_tree(out_dir / "dependencies-baseline.txt")
    deps_current = parse_dependency_tree(out_dir / "dependencies-current.txt")
    dep_sizes = dependency_artifact_sizes(deps_current)
    dep_bytes = sum(item["bytes"] for item in dep_sizes)
    compose_compiler = parse_compose_compiler_reports(out_dir)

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
            lines.append(delta_row(f"{variant} dex method IDs", b["methods"], c["methods"]))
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
        "",
        "## Compose compiler report",
        "",
        f"- Report files copied from CI build: {compose_compiler['files']}.",
        f"- Composables reported: {compose_compiler['composables']} total, {compose_compiler['skippable']} skippable, {len(compose_compiler['unskippable'])} restartable-but-unskippable.",
        f"- Unskippable composables: {', '.join(compose_compiler['unskippable'][:20]) if compose_compiler['unskippable'] else 'none'}.",
        f"- Classes: {compose_compiler['stable_classes']} stable, {len(compose_compiler['unstable_classes'])} unstable ({', '.join(compose_compiler['unstable_classes'][:20]) if compose_compiler['unstable_classes'] else 'none'}).",
        "",
        "## Dependency footprint",
        "",
        f"- Resolved `releaseRuntimeClasspath` coordinates: baseline {len(deps_baseline)} -> current {len(deps_current)} (added {len(deps_current - deps_baseline)}, removed {len(deps_baseline - deps_current)}).",
        f"- Compose/activity/kotlin-stdlib artifact files in Gradle cache: {len(dep_sizes)} modules, {dep_bytes} bytes total (~{dep_bytes / (1024 * 1024):.1f} MiB before dex/resource merging).",
        "",
        "| Top Compose/activity/kotlin dependency artifacts | Cached AAR/JAR bytes |",
        "|---|---:|",
    ]
    for item in dep_sizes[:12]:
        lines.append(f"| {item['coordinate']} | {item['bytes']} |")

    summary = "\n".join(lines) + "\n"
    (out_dir / "summary.md").write_text(summary)
    (out_dir / "metrics.json").write_text(
        json.dumps(
            {
                "baseline_ref": baseline_ref,
                "apks": apks,
                "times": times,
                "code": code,
                "dependencies": {
                    "baseline_coordinates": len(deps_baseline),
                    "current_coordinates": len(deps_current),
                    "compose_artifact_bytes": dep_bytes,
                    "compose_artifacts": dep_sizes,
                },
                "compose_compiler": compose_compiler,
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
        f"SUMMARY: compose_compiler files={compose_compiler['files']} composables={compose_compiler['composables']} "
        f"skippable={compose_compiler['skippable']} unskippable={len(compose_compiler['unskippable'])} "
        f"unstable_classes={len(compose_compiler['unstable_classes'])}"
    )
    print(
        f"SUMMARY: poc_kotlin_files={code['poc']['kotlin_files']} lines={code['poc']['kotlin_lines']} "
        f"composables={code['poc']['composables']} rows={code['poc']['rows']} "
        f"existing_java_lines={code['existing']['java_lines']} existing_layout_lines={code['existing']['layout_xml_lines']}"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
