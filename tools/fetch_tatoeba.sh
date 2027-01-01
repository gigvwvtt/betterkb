#!/usr/bin/env bash
# Thin Tatoeba fetch/decompress wrapper for the pinned per-language detailed
# exports. It does network fetch, size/SHA-256 verification of the compressed
# artifact, and pipes `bzip2 -dc` into `betterkb prepare-corpus`; all TSV
# parsing/filtering/validation happens in Blood.
set -euo pipefail

usage() {
  cat <<'EOF'
usage: tools/fetch_tatoeba.sh --lang ru|en --out <sentences.txt>
       [--attribution <file>] [--meta <json>] [--cache-dir <dir>]
       [--betterkb <binary>] [--lock <tatoeba.lock>]

Downloads the locked Tatoeba per-language detailed export into the cache,
verifies its pinned byte size and compressed SHA-256, then streams it through
`bzip2 -dc` into `betterkb prepare-corpus` with the same lock (which verifies
the decompressed SHA-256 and sentence count). A mismatch fails without
rewriting the lock. See docs/context-lm-data.md for manual refresh steps.
EOF
}

script_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
lock="$script_dir/../pkg/kb/corpus_prep/tatoeba.lock"
betterkb="${BETTERKB_BIN:-$script_dir/../build/betterkb}"
cache_dir="${XDG_CACHE_HOME:-$HOME/.cache}/betterkb/tatoeba"
lang=""
out=""
attr=""
meta=""

while [ $# -gt 0 ]; do
  case "$1" in
    --lang) lang=${2:-}; shift 2 ;;
    --out) out=${2:-}; shift 2 ;;
    --attribution) attr=${2:-}; shift 2 ;;
    --meta) meta=${2:-}; shift 2 ;;
    --cache-dir) cache_dir=${2:-}; shift 2 ;;
    --betterkb) betterkb=${2:-}; shift 2 ;;
    --lock) lock=${2:-}; shift 2 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "fetch_tatoeba: unknown argument: $1" >&2; usage >&2; exit 1 ;;
  esac
done

case "$lang" in
  ru|en) ;;
  *) echo "fetch_tatoeba: --lang must be ru or en" >&2; usage >&2; exit 1 ;;
esac
if [ -z "$out" ]; then
  echo "fetch_tatoeba: --out is required" >&2
  usage >&2
  exit 1
fi
if [ ! -f "$lock" ]; then
  echo "fetch_tatoeba: lock file not found: $lock" >&2
  exit 1
fi

lock_get() {
  awk -F '\t' -v key="$1" '$1 == key { print $2; exit }' "$lock"
}

snapshot=$(lock_get snapshot)
url=$(lock_get "${lang}.url")
want_bytes=$(lock_get "${lang}.compressed_bytes")
want_sha=$(lock_get "${lang}.compressed_sha256")
for name in snapshot url want_bytes want_sha; do
  if [ -z "${!name}" ]; then
    echo "fetch_tatoeba: lock is missing ${name} for ${lang}" >&2
    exit 1
  fi
done

if [ ! -x "$betterkb" ]; then
  echo "fetch_tatoeba: betterkb binary not found or not executable: $betterkb" >&2
  echo "build it with: (cd app/betterkb && blood build -o ../../build/betterkb)" >&2
  exit 1
fi

sha256_check() {
  if command -v sha256sum >/dev/null 2>&1; then
    printf '%s  %s\n' "$2" "$1" | sha256sum -c - >/dev/null
  else
    printf '%s  %s\n' "$2" "$1" | shasum -a 256 -c - >/dev/null
  fi
}

mkdir -p "$cache_dir"
cached="$cache_dir/${snapshot}_${lang}_sentences_detailed.tsv.bz2"
if [ ! -f "$cached" ]; then
  tmp="$cached.tmp.$$"
  trap 'rm -f "$tmp"' EXIT
  curl -fSL --retry 3 --retry-delay 2 -o "$tmp" "$url"
  got_bytes=$(wc -c < "$tmp" | tr -d ' ')
  if [ "$got_bytes" != "$want_bytes" ]; then
    echo "fetch_tatoeba: compressed size mismatch: expected $want_bytes, got $got_bytes" >&2
    exit 1
  fi
  if ! sha256_check "$tmp" "$want_sha"; then
    echo "fetch_tatoeba: compressed SHA-256 mismatch for $url (expected $want_sha)" >&2
    exit 1
  fi
  mv "$tmp" "$cached"
  trap - EXIT
fi

got_bytes=$(wc -c < "$cached" | tr -d ' ')
if [ "$got_bytes" != "$want_bytes" ]; then
  echo "fetch_tatoeba: cached size mismatch: expected $want_bytes, got $got_bytes ($cached)" >&2
  exit 1
fi
if ! sha256_check "$cached" "$want_sha"; then
  echo "fetch_tatoeba: cached compressed SHA-256 mismatch for $cached" >&2
  echo "delete the cached file to refetch the pinned artifact; do not edit the lock for a mismatch" >&2
  exit 1
fi

mkdir -p "$(dirname -- "$out")"
if [ -n "$attr" ]; then mkdir -p "$(dirname -- "$attr")"; fi
if [ -n "$meta" ]; then mkdir -p "$(dirname -- "$meta")"; fi

prepare_args=(prepare-corpus --lang "$lang" --in - --out "$out" --lock "$lock")
if [ -n "$attr" ]; then prepare_args+=(--attribution "$attr"); fi
if [ -n "$meta" ]; then prepare_args+=(--meta "$meta"); fi

bzip2 -dc "$cached" | "$betterkb" "${prepare_args[@]}"
