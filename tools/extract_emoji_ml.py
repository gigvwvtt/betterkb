#!/usr/bin/env python3
"""Extract the emoji ML assets from Fleksy's en-US.jet archive.

The `.jet` file is a plain FLsa container (not encrypted). This script:

1. Reads `assets/encrypted/resourceArchive-en-US.jet` from the APK.
2. Locates and writes the raw emoji assets into `data/ml/`:
   - emoji_dictionary.cereal  (1338 emoji + suggestion keywords)
   - emoji_keywords.cereal    (1649 emoji + search/suggestions keyword lists)
   - emoji_net.mlmodel        (original CoreML model, kept for reference)
   - emoji_net.pt             (original TorchScript zip, kept for reference)
   - main_char_dictionary.txt (184-character input vocabulary)
3. Converts the raw float32 tensors from `emoji_net.pt` into a flat
   little-endian binary `data/ml/emoji_net_weights.bin` that Blood can read
   without a zip/pickle parser.

`emoji_net_weights.bin` layout (all little-endian):
  magic        [4]  b"BKEM"
  version      u32  1
  vocab_size   u32  184
  embed_dim    u32  10
  seq_len      u32  50
  max_chars    u32  25
  fc1_out      u32  20
  hidden       u32  64
  classes      u32  200
  reserved     u32  0
  followed by f32 arrays in this order:
  embeddings   [vocab_size][embed_dim]
  fc1_weight   [fc1_out][max_chars]
  fc1_bias     [fc1_out]
  gru_wih      [3*hidden][embed_dim*fc1_out]
  gru_whh      [3*hidden][hidden]
  gru_bih      [3*hidden]
  gru_bhh      [3*hidden]
  fc_out_w     [classes][hidden]
  fc_out_b     [classes]
"""

from __future__ import annotations

import argparse
import hashlib
import io
import struct
import sys
import zipfile
from pathlib import Path

DEFAULT_APK = "Fleksy-11.2.1-3672-RU.apk"
DEFAULT_OUT = "data/ml"
JET_MEMBER = "assets/encrypted/resourceArchive-en-US.jet"

# The four emoji files plus the input vocabulary file, with directory sizes
# recorded in the FLsa directory.
ASSET_SIZES = {
    "emoji_dictionary.cereal": 59376,
    "emoji_keywords.cereal": 206339,
    "emoji_net.mlmodel": 266802,
    "emoji_net.pt": 286872,
    "main_char_dictionary.txt": 1132,
}

ASSET_SHA256 = {
    "emoji_dictionary.cereal": "f73ef6ca84f4e24f7c86f92b5cde053a1c5d669e5ec754cac55fabe1e981c740",
    "emoji_keywords.cereal": "907ec96a0226c086f87ce9264e6556a36b016a58940fd6f4e95038b307013df0",
    "emoji_net.mlmodel": "04e061bf47ecc3b4872fddff3029e8d41b27db16e3d4b6a59b404cfd13091e91",
    "emoji_net.pt": "fcadc46034b36032aaff98f1361b751bdc66df8fc407b4bdff3e0f26d9b9f2a9",
    "main_char_dictionary.txt": "36569d0f387a8d59e52e67fa8c3491086dd45e607dc44c12f0357749c8154f48",
}

# First-entry anchors used to find each asset inside the FLsa payload.
# (The directory sizes are authoritative; the payload has a few tiny
# inter-file marker/padding bytes, so offsets are found from content.)
ANCHOR_DICT = (
    b"\x01"
    + struct.pack("<Q", 1338)
    + struct.pack("<Q", 4)
    + "\U0001f602".encode("utf-8")
)
ANCHOR_KEYWORDS = (
    b"\x01"
    + struct.pack("<Q", 1649)
    + struct.pack("<Q", 7)
    + "*\ufe0f\u20e3".encode("utf-8")
)
ANCHOR_MLMODEL = b"\x12L\n\x14\n\x05input"
ANCHOR_VOCAB = b"_\t0\n'\t1\n-\t2\n"

# TorchScript zip tensor order: data/0 .. data/8.
WEIGHT_TENSORS = [
    ("embeddings", (184, 10)),
    ("fc1_weight", (20, 25)),
    ("fc1_bias", (20,)),
    ("gru_wih", (192, 200)),
    ("gru_whh", (192, 64)),
    ("gru_bih", (192,)),
    ("gru_bhh", (192,)),
    ("fc_out_w", (200, 64)),
    ("fc_out_b", (200,)),
]
WEIGHTS_MAGIC = b"BKEM"
WEIGHTS_HEADER = struct.pack(
    "<4s9I",
    WEIGHTS_MAGIC,
    1,  # version
    184,  # vocab_size
    10,  # embed_dim
    50,  # seq_len
    25,  # max_chars
    20,  # fc1_out
    64,  # hidden
    200,  # classes
    0,  # reserved
)


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def parse_flsa_directory(jet: bytes) -> dict[str, int]:
    """Parse the FLsa header/directory and return {name: size}."""
    if jet[:4] != b"FLsa":
        raise ValueError("not an FLsa archive")
    dir_size = struct.unpack_from("<I", jet, 8)[0]
    dir_end = 16 + dir_size
    pos = 16
    # Directory header: u32 kind/flags, u32 file-table size, u32 file count.
    _kind, _table_size, count = struct.unpack_from("<III", jet, pos)
    pos += 12
    files: dict[str, int] = {}
    for _ in range(count):
        size = struct.unpack_from("<I", jet, pos)[0]
        pos += 4
        end = jet.index(0, pos, dir_end)
        name = jet[pos:end].decode("utf-8")
        files[name] = size
        pos = end + 1
    return files


def find_one(jet: bytes, needle: bytes, what: str) -> int:
    start = jet.find(needle)
    if start < 0:
        raise ValueError(f"anchor not found for {what}")
    if jet.find(needle, start + 1) >= 0:
        raise ValueError(f"ambiguous anchor for {what}")
    return start


def extract_assets(jet: bytes) -> dict[str, bytes]:
    files = parse_flsa_directory(jet)
    missing = [
        name
        for name, size in ASSET_SIZES.items()
        if not any(k.endswith("/" + name) and v == size for k, v in files.items())
    ]
    if missing:
        raise ValueError(f"directory does not list expected files: {missing}")

    off_dict = find_one(jet, ANCHOR_DICT, "emoji_dictionary.cereal")
    off_kw = find_one(jet, ANCHOR_KEYWORDS, "emoji_keywords.cereal")
    off_ml = find_one(jet, ANCHOR_MLMODEL, "emoji_net.mlmodel")
    off_pt = off_ml + ASSET_SIZES["emoji_net.mlmodel"]
    off_vocab = find_one(jet, ANCHOR_VOCAB, "main_char_dictionary.txt")

    # Sanity: the TorchScript archive must be a zip at the derived offset.
    if jet[off_pt : off_pt + 4] != b"PK\x03\x04":
        raise ValueError("emoji_net.pt does not start at expected offset")

    offsets = {
        "emoji_dictionary.cereal": off_dict,
        "emoji_keywords.cereal": off_kw,
        "emoji_net.mlmodel": off_ml,
        "emoji_net.pt": off_pt,
        "main_char_dictionary.txt": off_vocab,
    }
    out: dict[str, bytes] = {}
    for name, off in offsets.items():
        size = ASSET_SIZES[name]
        blob = jet[off : off + size]
        if len(blob) != size:
            raise ValueError(f"truncated extraction for {name}")
        if sha256(blob) != ASSET_SHA256[name]:
            raise ValueError(f"sha256 mismatch for {name}")
        out[name] = blob
    return out


def build_weights(pt_bytes: bytes) -> bytes:
    z = zipfile.ZipFile(io.BytesIO(pt_bytes))
    names = z.namelist()
    prefix = next(n[: -len("/data/0")] for n in names if n.endswith("/data/0"))
    parts = [WEIGHTS_HEADER]
    total_floats = 0
    for index, (label, shape) in enumerate(WEIGHT_TENSORS):
        raw = z.read(f"{prefix}/data/{index}")
        count = 1
        for dim in shape:
            count *= dim
        expected = count * 4
        if len(raw) != expected:
            raise ValueError(
                f"tensor {label}: expected {expected} bytes, got {len(raw)}"
            )
        # Validate finite float32 values (no NaN/Inf expected in an export).
        vals = struct.unpack(f"<{count}f", raw)
        if any(v != v or v in (float("inf"), float("-inf")) for v in vals):
            raise ValueError(f"tensor {label} contains non-finite values")
        parts.append(raw)
        total_floats += count
    return b"".join(parts)


def main(argv: list[str]) -> int:
    ap = argparse.ArgumentParser(
        description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter
    )
    ap.add_argument("--apk", default=DEFAULT_APK)
    ap.add_argument("--out", default=DEFAULT_OUT)
    args = ap.parse_args(argv)

    out_dir = Path(args.out)
    out_dir.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(args.apk) as apk:
        jet = apk.read(JET_MEMBER)

    assets = extract_assets(jet)
    for name, blob in assets.items():
        (out_dir / name).write_bytes(blob)
        print(f"{name}: {len(blob)} bytes sha256={sha256(blob)}")

    weights = build_weights(assets["emoji_net.pt"])
    (out_dir / "emoji_net_weights.bin").write_bytes(weights)
    print(f"emoji_net_weights.bin: {len(weights)} bytes sha256={sha256(weights)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
