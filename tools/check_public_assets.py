#!/usr/bin/env python3
"""Validate the strict-permissive public data pack and its provenance.

Modes:
  --verify [--pack DIR] [--repo-root DIR]   offline manifest/file/license guard
  --self-test                               tiny pure-Python self-test

The check is pure stdlib and never uses the network. It prints bounded
per-failure lines and a final summary, and exits nonzero on any failure.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_PACK = ROOT / "data" / "public"
MAX_FAILURE_LINES = 80
MAX_CONTENT_SCAN_BYTES = 8 * 1024 * 1024

ALLOWED_LICENSES = {
    "MIT",
    "Apache-2.0",
    "BSD-2-Clause",
    "BSD-3-Clause",
    "ISC",
    "Unicode-3.0",
    "CC0-1.0",
    "CC-BY-2.0-FR",
    "CC-BY-3.0",
    "CC-BY-4.0",
    "OFL-1.1",
}
FORBIDDEN_LICENSE_MARKERS = (
    "-SA", "ShareAlike", "MPL", "GPL", "AGPL", "LGPL",
    "-NC", "-ND", "NonCommercial", "NoDerivatives", "Proprietary", "UNKNOWN",
)
FORBIDDEN_NAME_TOKENS = (
    "fleksy", "waveemoji", "waveblockedwords", "ru_next_words",
    "fleksy-emojis", "en_nwpv3", "ru_swipe_frequency", "en_50k",
    "emoji_dictionary.cereal", "emoji_keywords.cereal", "emoji_net.pt",
    "emoji_net.mlmodel", "main_char_dictionary", ".apk", ".jet",
)
FORBIDDEN_CONTENT_TOKENS = (
    "fleksy", "waveemoji", "waveblockedwords", "ru_next_words",
    "fleksy-emojis", "en_nwpv3", "ru_swipe_frequency",
    "emoji_dictionary.cereal", "emoji_keywords.cereal", "emoji_net",
)
TEXT_SUFFIXES = {
    ".txt", ".tsv", ".json", ".md", ".csv", ".yml", ".yaml", ".toml",
    ".xml", ".html", ".lock",
}
SHA256_RE = re.compile(r"^[0-9a-f]{64}$")

# SHA-256 of legacy data/ files (excluding open_morphology, licenses and public).
# Any byte-identical copy under data/public fails regardless of its filename.
FORBIDDEN_HASHES = {
    "0069e931eb1ca0aaf638ea806b0d9d5810d787c51ada944da564a2fb213af41d",
    "00d9dc7a50726e99ab4d5bb50ce8087ce709a1416afad65a9dec0821c03ba442",
    "017c0be9aaa6d0359737e1fa762ad304c0e0107927faff5a6c1f415c7f5244ed",
    "02df050f7613770f502b6db7730a609877f8c54cc284263b41244a7deabf9212",
    "04e061bf47ecc3b4872fddff3029e8d41b27db16e3d4b6a59b404cfd13091e91",
    "077cdab15161232a9ba7124d2ddd7a9425145750788e9a966c156cc66274f525",
    "07f706f4f6c751b3291ab36f4430cbd01319fde97061c7160769ce5563f7d3d7",
    "099bd0c27b514d54284360ad9ce2b4ef7b6903b22e848b67ab10f6aa2adb4baa",
    "0cfd8a2a2eaa77eac3e5a8a77bf2816894e180ebca403c5f38f4bb6da6465818",
    "0d63bf76b6e69bb638100ea69fc164b6a31201e5b21bf2428b6fa6dd7e8a6da5",
    "10eddbcd086ff26a814a140e1d5b20a1ba0ee8b0870be1a9a09268ba7aeaa094",
    "1516fdc3e8bfacb31e49a786cdcb34e50222cf34979a689c4039a9b948d6945e",
    "15d6c6897cf0954a214ddccb7db577fa983a36cc086aad5b531f6bdfed816b92",
    "189cc1458ad1364bc49e46f5e41dc33165e2dd6d66f3df3be2f224934c413190",
    "1fb0576ef07cf5a543789d394cde1168573fc9e7adf427fd143249fd5547458d",
    "22ed7023c0d49d1a79a1ff81ccaec8aeca224cb75f49b43bfb8f89b162f93ad0",
    "24a826d083790c21c7e78d046ed8393ed1b783e39ef0ec5a953cd721f0069e61",
    "264639732f5adf80fac1e4a9ef3f0eb58e58b5aead07850087662dedeba11b12",
    "2ebc4d484b1dc41ac1fe01c5eaf19408d60d5f5865c2ac5c8856e2816f93a92a",
    "2ecffc27b404ee9e364cdb41a51c0a280daaaf28b050fd0a5141376ce05c9721",
    "3140bdce43ae1cd40b2dfa2ec1291f4917f477ff7d0573e4b77c6f1bc1d3ffad",
    "3203125d194f4b9f478fa1b6864d0f2870ccfe5adb2c28c2f015bedef38eaf29",
    "3399833d1401c7abb0c93dc384d4b7f9a6f927c38100e5dc6acbb03702b9ab13",
    "35bcb57b10b838544ef5cef81cc4a8079bd0e91b65011d5b08ea8adfbcc00960",
    "36569d0f387a8d59e52e67fa8c3491086dd45e607dc44c12f0357749c8154f48",
    "3f5b112e4324136c2ba82d3151038607e3dd1dfa0911c226929d7544cc11adf3",
    "480192844e7fdfe9591bbf0b9cfbb96ed5751cfbba7024fd45d8cb7508e07d5c",
    "484d10f0683e9e9f588de978f70cd3ad17cb3522bc0ca6efc4491c83429d323c",
    "502ee33a6e140ad6ef10ef8b762a8e5cf01f33316f318800795725f4cfd539d9",
    "50bf8d30d1ed4f5cedceb3e40e74d793ec6bec0f16d9f3dd0a2c9e313402e10f",
    "5351ff405b1126ef555791dd4d9798a48e3e9a501a9fc481a9da957752cfb458",
    "566d0614a54f3c243bca4097c9bb824d46275abff31582157e73c166b7089500",
    "56a4a033857476a2c053cf812443178b79135d6fb02840313d9ea432a5282a51",
    "581dd106a134ff9f2706e23cde9fe95cd24d96ead6357cd3bd3bba9e166a764e",
    "583aba114df59d6e6bb98c3b7d9328ca34e409cbe90d4bc29e89b10a8dbc5e66",
    "5a6d41243584b9c594b35191e9b5851ff8f9d3571e4ca71efde557a7af8f56b2",
    "62019d62cfc42105234ef1d98a191b04eccfea3ec9a6eab1d3f9c7e7541b5f11",
    "6801e5cbc04bf9ce9e95d9e01abf4e94fa2e360aade0a7f59e6439ee63601bad",
    "6a83e4deb5e38d873b1ccfb4be4fb25903878c07c8522af708027ac8b540c6b1",
    "6c0f539cafd6a7c315688f4230e2198ce92e88bb3d2eaf87bdc194f75936f313",
    "70dd9d382f5b28dfe04dd4fd030dca98c377a44f273ed32925630efaa2d2a741",
    "719243fc48c199a400d000ca6c372ffe56b9e752916afe6bd81495e253dd7f5c",
    "725f57e0bd122f46d8e358c3542a4e1d126e468075c5e4d6644fd0d21c47bbc3",
    "7bcf89a2c42ae74458f127adaed5ca4ded8483a71605ead5ad9e74f0750bfb76",
    "7e166371fccd7dde2cde10ed8b6a6e01176f5e5d88bdc75354dccffa063afb58",
    "7ec8f6de52c38f36a04add5d1613b116aed576e10c5e3b40d0001e8572de978c",
    "83defa364a79c87e6f4e18f6589a4b4a5e1fe5722d5afe9792cd9ee3aec509f8",
    "85febe3efafed0d6e3b99287a1268815a938ff9fba3b940c6e9605b393a0f760",
    "881686fe66a168b79f6a9ee2f6cbbf944cfb12bfb7040913ef535cb29bd86ec9",
    "8bc1d43dd54ea0c4432b1f6ae497759a332e984224819cf8a4f2337681c803b4",
    "8d00401b6728c8d6feeaa5455583c1a33408dd020aae4aa55609b25004d1d99d",
    "907ec96a0226c086f87ce9264e6556a36b016a58940fd6f4e95038b307013df0",
    "908558d74db18b486239a557ff7a692178b7ac8555cab04ac3ea8326e6129675",
    "95137645f34e9c1c33eeca2de81cf04a949ee4fe5c00021cfbc4ede412aafe5f",
    "97cad9fbaeed511f13b64187c322b764fd12233855b67f84a32ebe22550ccab8",
    "989f967d5040d6cc3b69c16b14d7f4266e8e5192ccef46192f85e9b64bb86aab",
    "9f6e854b729e0d5a963b0f282ba72aa6aef2dfae647b7eea9bc8c5f5c532fd30",
    "a76fb387afea36eaa56804fcd80d23aca2160f56eaa2cb6aa9a7e81e060fadfa",
    "aadc72a76ca45db39099034966fc81097289f450253f609778ea94c18ac04760",
    "ad31d18520dda6f0d02233bddbd5b56fd61f910c0f53944e7881ad2dc26ec1ac",
    "af4d7d1fc980ee7f988a5114dd34478dd5c7abd1e66a45c25a5da330f06faba5",
    "af55514eca385fcad82d92b25912fff9584948c2ca26fe8d3dd271dd14837382",
    "af799f736a9b8b163bc577ae263e5298d3d689b9b1d472f24a4f611207b8bb5b",
    "b0faf13173216e0006ba548d57a621ae1df0fb3e888738df1b9ec09d210903c9",
    "b765780a1277c3b1e326205c972b1ea1631732ec54ab489d13d21618ceab4fec",
    "b89e7484258508a768db6059a1de1a6229a9fa66a25b6f97804429afbb878d1d",
    "bb63dd5be1b338a80ec6898a16191117af88168d4c2fc8eee4cbf750d72e738d",
    "bb96cdcb56d28342c1e909db6b2525448b7767136b7e86a2ccc649a1be66fc19",
    "bbe98b4b92902b392bdefa2e555a108fdb42a5dd79d261674be5ab666229e19f",
    "bc8312665e14ad1d5e77b467a374345a936dcab4a50669d600edcc48dff88c25",
    "c84eaf5e324fe5deb0aa491935bff5e9338b6cd687f6f7aacc56988594a39859",
    "c9cc991deb5d27f267830a19f2301eb164d9e61ec08669c1a1a291c5620ff40a",
    "cf8bd958045a88f7427ad78bed040bc8d2b989d1223dfae13f7ab9da7f05cfaf",
    "d2934a5844e93b09bd53dfd9695dd37e22d2ba0da068a0e19a5249a362350338",
    "d2d3be47a7e7aca50b22e715350789d100e7555c1375c29d00956bc163a3fbce",
    "d3212b2a0e4a555cd6b8017c9a7181fd4f10ffd170517724fe724f49241c85fc",
    "d5808d8ec04603b765c09c06a03f0273ccf36bb35a3902287e56b7e7d872ca92",
    "d9e50546fd7e8b6fe6542a2b33c51d1331092b2a3916ec09f80d97856068705b",
    "d9ffbb8e9bfa673f2218e166b7d809f9577ef702bb9a1ac26a1c9fc386467259",
    "dcff3ad4316192f4dc4ff7d26e637c6ff314ef1ca0f3f720c5649018a71056c0",
    "df5feb5345ceb674c842d8cc8e73af62d8a0a1aa709f57ac3bf392c1e943bf58",
    "e35252aa3dc2e84e9d7211586fee9aede2a426d3230c8b131881d985f16ff836",
    "e45b26ed6635cfb10d090b8ff5ae75288247040ae36671f1f352860f16575179",
    "e7c1ca9db565e85b0c802946028687e7afa81e1f6d0a6c7815f46626bbe5dfe7",
    "e7ea653ddec2d2a74d0dcbff099c009cc7469ec323a50c89a2915ce44ca4c0b4",
    "e953d15442ceb0a2eefd2910ca1e01e1bbf5cb261dc8ac905c918c8ae3edfe31",
    "ede602b6d0569606692e91bdf8fd5fe66cf281547d21640d92b2ed2ef73c4270",
    "f2eea0da9735b7040efbfa813f5f875ec931de5a0ec70a6f28213ea60a87bb38",
    "f43edb46a08e1538413ea2383ef01ed93cdab191a2c57d2489d9590985858cf7",
    "f4cce0f8567e877e108e8bdd18c74e9b23bff2d5f418ac04306ae003b025baf2",
    "f73ef6ca84f4e24f7c86f92b5cde053a1c5d669e5ec754cac55fabe1e981c740",
    "f81f7c570b6433764da99aa30f4dfb08d81c5926301377b709af23a13b1f9596",
    "f97704382f97273ff59488b1885e7ac90d20f81fd92e5fbad3e3ce43633f495c",
    "fb94a5eba8c3da570dc6a25ce47cf605b125053f4905810a82845fc7cb514b40",
    "fc7f435a6db9cba9ad8cbbb4c57d14479f6398705cf30035640819b033872f0d",
    "fcadc46034b36032aaff98f1361b751bdc66df8fc407b4bdff3e0f26d9b9f2a9",
}


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 16), b""):
            h.update(chunk)
    return h.hexdigest()


def license_problem(value) -> str | None:
    if not isinstance(value, str) or not value:
        return "missing license value"
    if value not in ALLOWED_LICENSES:
        markers = [marker for marker in FORBIDDEN_LICENSE_MARKERS if marker.lower() in value.lower()]
        if markers:
            return f"license={value} reason=not in allowlist rejected_marker={markers[0]}"
        return f"license={value} reason=not in allowlist"
    return None


def repo_path(value, base: Path, repo_root: Path) -> Path | None:
    if not isinstance(value, str) or not value:
        return None
    path = (base / value).resolve()
    try:
        path.relative_to(repo_root.resolve())
    except ValueError:
        return None
    return path


def verify_pack(pack_dir: Path, repo_root: Path) -> tuple[list[str], dict]:
    pack_dir = pack_dir.resolve()
    repo_root = repo_root.resolve()
    errors: list[str] = []
    stats = {
        "files": 0,
        "hashes": 0,
        "licenses": 0,
        "sources": 0,
        "related": 0,
        "q6": "absent",
        "q6_files": 0,
    }

    def add(message: str) -> None:
        errors.append(message)

    manifest_path = pack_dir / "manifest.json"
    if not manifest_path.is_file():
        add(f"missing manifest path={manifest_path}")
        return errors, stats
    try:
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    except json.JSONDecodeError as exc:
        add(f"invalid manifest JSON path={manifest_path} line={exc.lineno} column={exc.colno} error={exc.msg}")
        return errors, stats
    if not isinstance(manifest, dict):
        add(f"manifest must be a JSON object path={manifest_path}")
        return errors, stats

    required_top = ("pack", "version", "path_base", "generator", "sources", "licenses", "files")
    for key in required_top:
        if key not in manifest:
            add(f"manifest field missing field={key} path={manifest_path}")
    if manifest.get("path_base") != "repo_root":
        add(f"manifest path_base must be repo_root actual={manifest.get('path_base')!r}")
    if not manifest.get("public_sources_only"):
        add("manifest public_sources_only must be true")
    if not isinstance(manifest.get("policy"), str) or not manifest.get("policy"):
        add("manifest policy must be a non-empty string")

    policy = manifest.get("license_policy")
    if isinstance(policy, dict):
        allowed = policy.get("allowed_licenses", [])
        if not isinstance(allowed, list):
            add("manifest license_policy.allowed_licenses must be a list")
        else:
            for item in allowed:
                problem = license_problem(item)
                if problem:
                    add(f"manifest allowlist {problem}")

    generator = manifest.get("generator")
    if not isinstance(generator, dict):
        add("manifest generator must be an object")
    else:
        gen_rel = generator.get("path")
        gen_path = repo_path(gen_rel, repo_root, repo_root)
        if gen_path is None:
            add(f"generator path invalid path={gen_rel!r}")
        elif not gen_path.is_file():
            add(f"missing generator path={gen_rel}")
        elif not isinstance(generator.get("sha256"), str) or not SHA256_RE.fullmatch(generator["sha256"]):
            add(f"generator sha256 invalid path={gen_rel} value={generator.get('sha256')!r}")
        else:
            actual = sha256_file(gen_path)
            stats["hashes"] += 1
            if actual != generator["sha256"]:
                add(
                    f"generator hash mismatch path={gen_rel} "
                    f"expected_sha256={generator['sha256']} actual_sha256={actual}"
                )
        if not generator.get("version"):
            add(f"generator version missing path={gen_rel}")

    sources = manifest.get("sources")
    source_ids: set[str] = set()
    referenced_license_paths: set[str] = set()
    if not isinstance(sources, list) or not sources:
        add("manifest sources must be a non-empty list")
        sources = []
    for index, source in enumerate(sources):
        label = source.get("id") if isinstance(source, dict) else None
        label = label or f"#{index}"
        if not isinstance(source, dict):
            add(f"source entry must be an object source={label}")
            continue
        stats["sources"] += 1
        for key in ("id", "name", "url", "revision", "sha256", "license",
                    "license_text", "attribution", "changes"):
            if not isinstance(source.get(key), str) or not source.get(key):
                add(f"source={label} missing field={key}")
        source_id = source.get("id")
        if isinstance(source_id, str):
            if source_id in source_ids:
                add(f"duplicate source id={source_id}")
            source_ids.add(source_id)
        digest = source.get("sha256")
        if isinstance(digest, str) and not SHA256_RE.fullmatch(digest):
            add(f"source={label} invalid sha256={digest}")
        problem = license_problem(source.get("license"))
        if problem:
            add(f"source={label} {problem}")
        for text_key in ("license_text", "notice_text"):
            text_rel = source.get(text_key)
            if not text_rel:
                continue
            if not isinstance(text_rel, str) or not text_rel.startswith("data/licenses/"):
                add(f"source={label} {text_key} must start with data/licenses/ path={text_rel!r}")
            else:
                referenced_license_paths.add(text_rel)
                if not (repo_root / text_rel).is_file():
                    add(f"source={label} missing {text_key} path={text_rel}")

    licenses = manifest.get("licenses")
    listed_license_paths: set[str] = set()
    if not isinstance(licenses, list) or not licenses:
        add("manifest licenses must be a non-empty list")
        licenses = []
    for index, entry in enumerate(licenses):
        label = entry.get("path") if isinstance(entry, dict) else f"#{index}"
        if not isinstance(entry, dict):
            add(f"license entry must be an object license={label}")
            continue
        rel = entry.get("path")
        if not isinstance(rel, str) or not rel.startswith("data/licenses/"):
            add(f"license path must start with data/licenses/ path={rel!r}")
            continue
        if rel in listed_license_paths:
            add(f"duplicate license path={rel}")
        listed_license_paths.add(rel)
        path = repo_path(rel, repo_root, repo_root)
        if path is None:
            add(f"license path invalid path={rel}")
            continue
        if not path.is_file():
            add(f"missing license path={rel}")
            continue
        stats["licenses"] += 1
        data = path.read_bytes()
        expected_sha = entry.get("sha256")
        if not isinstance(expected_sha, str) or not SHA256_RE.fullmatch(expected_sha):
            add(f"license invalid sha256 path={rel} value={expected_sha!r}")
        else:
            actual = hashlib.sha256(data).hexdigest()
            stats["hashes"] += 1
            if actual != expected_sha:
                add(
                    f"license hash mismatch path={rel} "
                    f"expected_sha256={expected_sha} actual_sha256={actual}"
                )
        expected_bytes = entry.get("bytes")
        if isinstance(expected_bytes, int):
            if len(data) != expected_bytes:
                add(f"license size mismatch path={rel} expected_bytes={expected_bytes} actual_bytes={len(data)}")
        else:
            add(f"license invalid bytes path={rel} value={expected_bytes!r}")
        problem = license_problem(entry.get("license")) if entry.get("license") is not None else None
        if problem:
            add(f"license entry path={rel} {problem}")

    for rel in sorted(referenced_license_paths - listed_license_paths):
        add(f"license text not listed in manifest.licenses path={rel}")

    files = manifest.get("files")
    listed_files: set[str] = set()
    if not isinstance(files, list) or not files:
        add("manifest files must be a non-empty list")
        files = []
    for index, entry in enumerate(files):
        label = entry.get("path") if isinstance(entry, dict) else f"#{index}"
        if not isinstance(entry, dict):
            add(f"file entry must be an object file={label}")
            continue
        rel = entry.get("path")
        if not isinstance(rel, str) or not rel.startswith("data/public/"):
            add(f"file path must start with data/public/ path={rel!r}")
            continue
        if rel.startswith("data/public/q6/") or rel == "data/public/manifest.json":
            add(f"main manifest must not list q6 or itself path={rel}")
            continue
        if rel in listed_files:
            add(f"duplicate file path={rel}")
        listed_files.add(rel)
        path = repo_path(rel, repo_root, repo_root)
        if path is None:
            add(f"file path invalid path={rel}")
            continue
        if not path.is_file():
            add(f"manifest file missing path={rel}")
            continue
        stats["files"] += 1
        actual_sha = sha256_file(path)
        stats["hashes"] += 1
        expected_sha = entry.get("sha256")
        if not isinstance(expected_sha, str) or not SHA256_RE.fullmatch(expected_sha):
            add(f"file invalid sha256 path={rel} value={expected_sha!r}")
        elif actual_sha != expected_sha:
            add(
                f"file hash mismatch path={rel} "
                f"expected_sha256={expected_sha} actual_sha256={actual_sha}"
            )
        expected_bytes = entry.get("bytes")
        actual_bytes = path.stat().st_size
        if not isinstance(expected_bytes, int):
            add(f"file invalid bytes path={rel} value={expected_bytes!r}")
        elif actual_bytes != expected_bytes:
            add(f"file size mismatch path={rel} expected_bytes={expected_bytes} actual_bytes={actual_bytes}")
        problem = license_problem(entry.get("license"))
        if problem:
            add(f"file={rel} {problem}")
        license_text = entry.get("license_text")
        if not isinstance(license_text, str) or license_text not in listed_license_paths:
            add(f"file={rel} license_text not in manifest.licenses path={license_text!r}")
        source_list = entry.get("source_ids")
        if not isinstance(source_list, list) or not source_list:
            add(f"file={rel} source_ids must be a non-empty list")
        else:
            for source_id in source_list:
                if source_id not in source_ids:
                    add(f"file={rel} unknown source_id={source_id}")
        for key in ("attribution", "changes", "generator"):
            if not isinstance(entry.get(key), str) or not entry.get(key):
                add(f"file={rel} missing field={key}")

    for path in sorted(pack_dir.rglob("*")):
        if not path.is_file():
            continue
        relative = path.relative_to(pack_dir).as_posix()
        if relative == "manifest.json" or relative.startswith("q6/"):
            continue
        try:
            rel_repo = path.resolve().relative_to(repo_root).as_posix()
        except ValueError:
            rel_repo = relative
        if rel_repo not in listed_files:
            add(f"file not listed in manifest path={rel_repo}")

    related = manifest.get("related", [])
    if isinstance(related, list):
        for index, entry in enumerate(related):
            if not isinstance(entry, dict):
                add(f"related entry must be an object index={index}")
                continue
            rel = entry.get("manifest") or entry.get("path")
            path = repo_path(rel, repo_root, repo_root)
            if path is None or not path.is_file():
                add(f"missing related manifest path={rel}")
                continue
            stats["related"] += 1
            expected_sha = entry.get("sha256")
            if isinstance(expected_sha, str) and SHA256_RE.fullmatch(expected_sha):
                actual = sha256_file(path)
                stats["hashes"] += 1
                if actual != expected_sha:
                    add(
                        f"related manifest hash mismatch path={rel} "
                        f"expected_sha256={expected_sha} actual_sha256={actual}"
                    )
            else:
                add(f"related manifest invalid sha256 path={rel} value={expected_sha!r}")
    elif "related" in manifest:
        add("manifest related must be a list")

    def scan_forbidden() -> None:
        for path in sorted(pack_dir.rglob("*")):
            if not path.is_file():
                continue
            relative = path.relative_to(pack_dir).as_posix()
            low_rel = relative.lower()
            for token in FORBIDDEN_NAME_TOKENS:
                if token in low_rel:
                    add(f"forbidden legacy name path={path.relative_to(repo_root).as_posix()} token={token}")
            digest = sha256_file(path)
            stats["hashes"] += 1
            if digest in FORBIDDEN_HASHES:
                add(f"forbidden legacy hash path={path.relative_to(repo_root).as_posix()} sha256={digest}")
            suffix = path.suffix.lower()
            try:
                size = path.stat().st_size
            except OSError:
                size = 0
            if suffix in TEXT_SUFFIXES and size <= MAX_CONTENT_SCAN_BYTES:
                data = path.read_bytes().lower()
                for token in FORBIDDEN_CONTENT_TOKENS:
                    if token.encode("utf-8") in data:
                        add(f"forbidden legacy token path={path.relative_to(repo_root).as_posix()} token={token}")

    scan_forbidden()

    q6_dir = pack_dir / "q6"
    if q6_dir.exists():
        stats["q6"] = "present"
        q6_manifest = q6_dir / "manifest.json"
        q6_files = sorted(path for path in q6_dir.rglob("*") if path.is_file())
        stats["q6_files"] = len(q6_files)
        if not q6_manifest.is_file():
            add(f"q6 pack present without manifest path={q6_manifest.relative_to(repo_root).as_posix()}")
        else:
            try:
                q6_data = json.loads(q6_manifest.read_text(encoding="utf-8"))
            except json.JSONDecodeError as exc:
                add(
                    f"invalid q6 manifest JSON path={q6_manifest.relative_to(repo_root).as_posix()} "
                    f"line={exc.lineno} column={exc.colno} error={exc.msg}"
                )
                q6_data = None
            if isinstance(q6_data, dict):
                listed_q6: set[Path] = set()
                sections = []
                for key in ("files", "outputs", "assets", "licenses"):
                    value = q6_data.get(key)
                    if isinstance(value, list):
                        sections.append((key, value))
                    elif value is not None:
                        add(f"q6 manifest field {key} must be a list")
                total_entries = 0
                for section, entries in sections:
                    for index, entry in enumerate(entries):
                        if isinstance(entry, str):
                            path_value = entry
                            sha = None
                            size = None
                            license_value = None
                        elif isinstance(entry, dict):
                            path_value = entry.get("path")
                            sha = entry.get("sha256")
                            size = entry.get("bytes")
                            license_value = entry.get("license")
                        else:
                            add(f"q6 manifest {section}[{index}] must be an object or string")
                            continue
                        total_entries += 1
                        if not isinstance(path_value, str) or not path_value:
                            add(f"q6 manifest {section}[{index}] missing path")
                            continue
                        if path_value.startswith("data/"):
                            q6_path = repo_path(path_value, repo_root, repo_root)
                        elif path_value.startswith("q6/"):
                            q6_path = repo_path(path_value, pack_dir, repo_root)
                        else:
                            q6_path = repo_path(path_value, q6_dir, repo_root)
                        if q6_path is None:
                            add(f"q6 manifest path invalid path={path_value!r}")
                            continue
                        listed_q6.add(q6_path)
                        if not q6_path.is_file():
                            add(f"q6 manifest file missing path={q6_path.relative_to(repo_root).as_posix()}")
                            continue
                        if sha is not None:
                            if not isinstance(sha, str) or not SHA256_RE.fullmatch(sha):
                                add(f"q6 manifest invalid sha256 path={path_value!r} value={sha!r}")
                            else:
                                actual = sha256_file(q6_path)
                                stats["hashes"] += 1
                                if actual != sha:
                                    add(
                                        f"q6 file hash mismatch path={q6_path.relative_to(repo_root).as_posix()} "
                                        f"expected_sha256={sha} actual_sha256={actual}"
                                    )
                        if size is not None:
                            actual_size = q6_path.stat().st_size
                            if not isinstance(size, int):
                                add(f"q6 manifest invalid bytes path={path_value!r} value={size!r}")
                            elif actual_size != size:
                                add(
                                    f"q6 file size mismatch path={q6_path.relative_to(repo_root).as_posix()} "
                                    f"expected_bytes={size} actual_bytes={actual_size}"
                                )
                        if license_value is not None:
                            problem = license_problem(license_value)
                            if problem:
                                add(f"q6 file={path_value} {problem}")
                if total_entries == 0:
                    add(f"q6 manifest has no files/outputs/assets/licenses entries path={q6_manifest.relative_to(repo_root).as_posix()}")
                for path in q6_files:
                    if path.resolve() == q6_manifest.resolve():
                        continue
                    if path.resolve() not in {item.resolve() for item in listed_q6}:
                        add(f"q6 file not listed in q6 manifest path={path.relative_to(repo_root).as_posix()}")
            elif q6_data is not None:
                add(f"q6 manifest must be a JSON object path={q6_manifest.relative_to(repo_root).as_posix()}")
    return sorted(set(errors)), stats


def print_report(errors: list[str], stats: dict) -> None:
    for line in errors[:MAX_FAILURE_LINES]:
        print(f"[FAIL] {line}", file=sys.stderr, flush=True)
    if len(errors) > MAX_FAILURE_LINES:
        print(
            f"[FAIL] ... omitted {len(errors) - MAX_FAILURE_LINES} more failures",
            file=sys.stderr,
            flush=True,
        )
    status = "FAIL" if errors else "PASS"
    print(
        "SUMMARY: check_public_assets "
        f"status={status} files={stats['files']} hashes={stats['hashes']} "
        f"licenses={stats['licenses']} sources={stats['sources']} "
        f"related={stats['related']} q6={stats['q6']} "
        f"q6_files={stats['q6_files']} failures={len(errors)}",
        flush=True,
    )


def verify_command(pack_dir: Path, repo_root: Path) -> int:
    print(f"[check] pack={pack_dir} repo_root={repo_root}", flush=True)
    errors, stats = verify_pack(pack_dir, repo_root)
    manifest_path = pack_dir / "manifest.json"
    if manifest_path.is_file():
        try:
            manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
            print(
                f"[check] manifest path={manifest_path} pack={manifest.get('pack')} "
                f"version={manifest.get('version')} files={len(manifest.get('files', []))} "
                f"licenses={len(manifest.get('licenses', []))} "
                f"sources={len(manifest.get('sources', []))}",
                flush=True,
            )
        except json.JSONDecodeError:
            pass
    print(
        f"[check] forbidden_scan files={stats['files']} q6={stats['q6']} "
        f"legacy_errors={sum(1 for item in errors if 'forbidden legacy' in item)}",
        flush=True,
    )
    print_report(errors, stats)
    return 1 if errors else 0


def self_test() -> int:
    cases: list[tuple[str, str]] = []

    def make_fixture(root: Path) -> tuple[Path, Path]:
        repo = root
        pack = repo / "data" / "public"
        (pack / "q6").mkdir(parents=True, exist_ok=True)
        (pack / "q6").rmdir()
        (repo / "tools").mkdir(parents=True, exist_ok=True)
        gen_bytes = b"#!/usr/bin/env python3\nprint('fixture')\n"
        (repo / "tools" / "gen_public_pack.py").write_bytes(gen_bytes)
        lic_bytes = b"MIT fixture license text\n"
        lic_path = repo / "data" / "licenses" / "public" / "MIT.txt"
        lic_path.parent.mkdir(parents=True, exist_ok=True)
        lic_path.write_bytes(lic_bytes)
        foo_bytes = b"fixture public data\n"
        foo_path = pack / "foo.txt"
        foo_path.parent.mkdir(parents=True, exist_ok=True)
        foo_path.write_bytes(foo_bytes)
        manifest = {
            "pack": "fixture-public",
            "version": 1,
            "path_base": "repo_root",
            "public_sources_only": True,
            "policy": "strict permissive fixture",
            "license_policy": {"allowed_licenses": sorted(ALLOWED_LICENSES)},
            "generator": {
                "path": "tools/gen_public_pack.py",
                "version": "1.0.0",
                "sha256": hashlib.sha256(gen_bytes).hexdigest(),
            },
            "sources": [{
                "id": "authored",
                "name": "fixture",
                "url": "https://example.invalid/source",
                "revision": "1",
                "sha256": "0" * 64,
                "license": "MIT",
                "license_text": "data/licenses/public/MIT.txt",
                "attribution": "fixture",
                "changes": "none",
            }],
            "licenses": [{
                "path": "data/licenses/public/MIT.txt",
                "description": "fixture license",
                "url": "https://example.invalid/license",
                "sha256": hashlib.sha256(lic_bytes).hexdigest(),
                "bytes": len(lic_bytes),
            }],
            "files": [{
                "path": "data/public/foo.txt",
                "sha256": hashlib.sha256(foo_bytes).hexdigest(),
                "bytes": len(foo_bytes),
                "format": "text",
                "license": "MIT",
                "license_text": "data/licenses/public/MIT.txt",
                "source_ids": ["authored"],
                "attribution": "fixture",
                "changes": "none",
                "generator": "tools/gen_public_pack.py@1.0.0",
            }],
            "related": [],
        }
        (pack / "manifest.json").write_text(
            json.dumps(manifest, indent=2) + "\n", encoding="utf-8"
        )
        return repo, pack

    def run_case(name: str, mutate, expected_substring: str | None) -> None:
        nonlocal cases
        with tempfile.TemporaryDirectory() as tmp:
            repo, pack = make_fixture(Path(tmp))
            mutate(repo, pack)
            errors, _stats = verify_pack(pack, repo)
            if expected_substring is None:
                ok = not errors
            else:
                ok = any(expected_substring in item for item in errors)
            if not ok:
                print(
                    f"[self-test] FAIL case={name} expected={expected_substring!r} "
                    f"errors={errors[:4]}",
                    file=sys.stderr,
                    flush=True,
                )
                raise AssertionError(name)
            cases.append((name, "PASS"))

    try:
        run_case("valid_fixture", lambda repo, pack: None, None)
        run_case("q6_absent_allowed", lambda repo, pack: None, None)

        def bad_hash(repo, pack):
            (pack / "foo.txt").write_bytes(b"changed\n")
        run_case("file_hash_mismatch", bad_hash, "file hash mismatch")

        def bad_missing_license(repo, pack):
            (repo / "data/licenses/public/MIT.txt").unlink()
        run_case("missing_license", bad_missing_license, "missing license")

        def bad_license(repo, pack):
            manifest = json.loads((pack / "manifest.json").read_text(encoding="utf-8"))
            manifest["sources"][0]["license"] = "CC-BY-SA-4.0"
            (pack / "manifest.json").write_text(json.dumps(manifest), encoding="utf-8")
        run_case("forbidden_license", bad_license, "not in allowlist")

        def bad_extra_file(repo, pack):
            (pack / "extra.txt").write_bytes(b"extra\n")
        run_case("unlisted_file", bad_extra_file, "file not listed in manifest")

        def bad_forbidden_name(repo, pack):
            (pack / "fleksy-emojis.json").write_text("{}\n", encoding="utf-8")
        run_case("forbidden_legacy_name", bad_forbidden_name, "forbidden legacy name")

        def bad_forbidden_content(repo, pack):
            data = b"this contains fleksy text\n"
            (pack / "foo.txt").write_bytes(data)
            manifest = json.loads((pack / "manifest.json").read_text(encoding="utf-8"))
            manifest["files"][0]["sha256"] = hashlib.sha256(data).hexdigest()
            manifest["files"][0]["bytes"] = len(data)
            (pack / "manifest.json").write_text(json.dumps(manifest), encoding="utf-8")
        run_case("forbidden_legacy_token", bad_forbidden_content, "forbidden legacy token")

        def bad_missing_manifest(repo, pack):
            (pack / "manifest.json").unlink()
        run_case("missing_manifest", bad_missing_manifest, "missing manifest")

        def bad_generator(repo, pack):
            (repo / "tools/gen_public_pack.py").write_bytes(b"changed\n")
        run_case("generator_hash_mismatch", bad_generator, "generator hash mismatch")

        def good_q6(repo, pack):
            q6 = pack / "q6"
            q6.mkdir(parents=True, exist_ok=True)
            data = b"q6 bytes\n"
            (q6 / "model.bin").write_bytes(data)
            (q6 / "manifest.json").write_text(json.dumps({
                "files": [{
                    "path": "model.bin",
                    "sha256": hashlib.sha256(data).hexdigest(),
                    "bytes": len(data),
                    "license": "MIT",
                }]
            }) + "\n", encoding="utf-8")
        run_case("q6_manifest_valid", good_q6, None)

        def bad_q6_missing_manifest(repo, pack):
            q6 = pack / "q6"
            q6.mkdir(parents=True, exist_ok=True)
            (q6 / "model.bin").write_bytes(b"x\n")
        run_case("q6_missing_manifest", bad_q6_missing_manifest, "q6 pack present without manifest")

        def bad_q6_unlisted(repo, pack):
            good_q6(repo, pack)
            q6 = pack / "q6"
            (q6 / "extra.bin").write_bytes(b"extra\n")
        run_case("q6_unlisted_file", bad_q6_unlisted, "q6 file not listed")
    except AssertionError:
        print(f"check_public_assets self-test: FAIL cases_completed={len(cases)}", file=sys.stderr, flush=True)
        return 1
    print(f"check_public_assets self-test: PASS cases={len(cases)}", flush=True)
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--verify", action="store_true", help="verify public pack manifest and files")
    parser.add_argument("--self-test", action="store_true", help="pure-Python self-test")
    parser.add_argument("--pack", type=Path, default=DEFAULT_PACK, help="public pack directory")
    parser.add_argument("--repo-root", type=Path, default=ROOT, help="repository root")
    args = parser.parse_args()
    if args.self_test and args.verify:
        parser.error("choose only one of --verify or --self-test")
    if args.self_test:
        return self_test()
    if args.verify:
        return verify_command(args.pack, args.repo_root)
    parser.error("choose --verify or --self-test")


if __name__ == "__main__":
    raise SystemExit(main())
