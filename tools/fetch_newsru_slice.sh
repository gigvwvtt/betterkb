#!/usr/bin/env bash
# Polite NEWSru.com archive slice fetcher for the manual Q6 corpus experiment.
# It downloads the yearly sitemaps, asks the Blood CLI to select a deterministic
# salted-hash slice per year, fetches each article with a polite delay, and
# writes a manifest with URL, HTTP status, byte size and SHA-256. No corpus text
# is committed; all fetched HTML stays under the build/cache output directory.
set -euo pipefail

usage() {
  cat <<'EOF'
usage: tools/fetch_newsru_slice.sh --out-dir DIR [options]

  --out-dir DIR       output directory (required)
  --years LIST        comma-separated yearly sitemap years (default 2000,2005,2010,2015,2021)
  --per-year N        maximum articles per year (default 200)
  --skip-per-year N   skip first N hash-ordered URLs per year (default 0; use N*batch for disjoint batches)
  --salt S            selection hash salt (default betterkb-q6-newsru-v1)
  --sleep S           delay between article requests in seconds (default 1.0)
  --run-date DATE     snapshot date recorded in logs/summary (default UTC today)
  --betterkb BIN      betterkb CLI binary (default build/betterkb)
  --user-agent UA     HTTP User-Agent for polite archive requests

Fetches https://www.newsru.com/sitemap/sitemapYYYY.xml, selects article URLs
(no blog/closure/query paths), fetches each URL once, and writes:
  DIR/sitemaps/sitemapYYYY.xml
  DIR/urls.tsv
  DIR/manifest.tsv   url<TAB>http_status<TAB>bytes<TAB>sha256<TAB>page_path
  DIR/sitemaps.tsv   year<TAB>url<TAB>bytes<TAB>sha256
  DIR/fetch-summary.txt
EOF
}

script_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
betterkb="${BETTERKB_BIN:-$script_dir/../build/betterkb}"
out_dir=""
years="2000,2005,2010,2015,2021"
per_year="200"
skip_per_year="0"
salt="betterkb-q6-newsru-v1"
sleep_s="1.0"
run_date=""
ua="betterkb-corpus-experiment/0.1 (https://github.com/gigvwvtt/betterkb)"

while [ $# -gt 0 ]; do
  case "$1" in
    --out-dir) out_dir=${2:-}; shift 2 ;;
    --years) years=${2:-}; shift 2 ;;
    --per-year) per_year=${2:-}; shift 2 ;;
    --skip-per-year) skip_per_year=${2:-}; shift 2 ;;
    --salt) salt=${2:-}; shift 2 ;;
    --sleep) sleep_s=${2:-}; shift 2 ;;
    --run-date) run_date=${2:-}; shift 2 ;;
    --betterkb) betterkb=${2:-}; shift 2 ;;
    --user-agent) ua=${2:-}; shift 2 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "fetch_newsru_slice: unknown argument: $1" >&2; usage >&2; exit 1 ;;
  esac
done

if [ -z "$out_dir" ]; then
  echo "fetch_newsru_slice: --out-dir is required" >&2
  usage >&2
  exit 1
fi
if [ ! -x "$betterkb" ]; then
  echo "fetch_newsru_slice: betterkb binary not found or not executable: $betterkb" >&2
  echo "build it with: (cd app/betterkb && blood build -o ../../build/betterkb)" >&2
  exit 1
fi
case "$per_year" in
  ''|*[!0-9]*) echo "fetch_newsru_slice: --per-year must be a positive integer" >&2; exit 1 ;;
esac
if [ "$per_year" -lt 1 ]; then
  echo "fetch_newsru_slice: --per-year must be a positive integer" >&2
  exit 1
fi
case "$skip_per_year" in
  ''|*[!0-9]*) echo "fetch_newsru_slice: --skip-per-year must be a non-negative integer" >&2; exit 1 ;;
esac
if [ -z "$run_date" ]; then
  run_date=$(date -u +%F)
fi

mkdir -p "$out_dir/sitemaps" "$out_dir/pages"
sitemaps_tsv="$out_dir/sitemaps.tsv"
urls_tsv="$out_dir/urls.tsv"
manifest_tsv="$out_dir/manifest.tsv"
summary_txt="$out_dir/fetch-summary.txt"
: > "$sitemaps_tsv"
: > "$manifest_tsv"

for year in $(printf '%s' "$years" | tr ',' ' '); do
  sitemap_url="https://www.newsru.com/sitemap/sitemap${year}.xml"
  target="$out_dir/sitemaps/sitemap${year}.xml"
  if [ ! -s "$target" ]; then
    tmp="$target.tmp.$$"
    curl -fsSL --retry 3 --retry-delay 2 --max-time 120 -A "$ua" -o "$tmp" "$sitemap_url"
    mv "$tmp" "$target"
  fi
  bytes=$(wc -c < "$target" | tr -d ' ')
  sha=$(sha256sum "$target" | awk '{ print $1 }')
  printf '%s\t%s\t%s\t%s\n' "$year" "$sitemap_url" "$bytes" "$sha" >> "$sitemaps_tsv"
  echo "ev=newsru.sitemap year=${year} url=${sitemap_url} bytes=${bytes} sha256=${sha}"
done

"$betterkb" select-newsru \
  --sitemap-dir "$out_dir/sitemaps" \
  --years "$years" \
  --per-year "$per_year" \
  --skip-per-year "$skip_per_year" \
  --salt "$salt" \
  --out "$urls_tsv"

attempted=0
ok=0
failed=0
bytes_total=0
while IFS=$'\t' read -r url year section hash; do
  if [ -z "${url:-}" ]; then
    continue
  fi
  attempted=$((attempted + 1))
  key=$(printf '%s' "$url" | sha256sum | awk '{ print $1 }')
  page_path="$out_dir/pages/${key}.html"
  tmp="$out_dir/pages/${key}.html.tmp.$$"
  code=$(curl -sS -L --retry 2 --retry-delay 2 --max-time 30 -A "$ua" -o "$tmp" -w '%{http_code}' "$url" || printf '000')
  if [ "$code" = "200" ] && [ -s "$tmp" ]; then
    mv "$tmp" "$page_path"
    bytes=$(wc -c < "$page_path" | tr -d ' ')
    sha=$(sha256sum "$page_path" | awk '{ print $1 }')
    printf '%s\t%s\t%s\t%s\t%s\n' "$url" "$code" "$bytes" "$sha" "$page_path" >> "$manifest_tsv"
    ok=$((ok + 1))
    bytes_total=$((bytes_total + bytes))
    echo "ev=newsru.page url=${url} status=200 bytes=${bytes} sha256=${sha}"
  else
    rm -f "$tmp"
    printf '%s\t%s\t0\t\t\n' "$url" "$code" >> "$manifest_tsv"
    failed=$((failed + 1))
    echo "ev=newsru.page url=${url} status=${code} result=failed" >&2
  fi
  if [ "$attempted" -eq 1 ] || [ $((attempted % 50)) -eq 0 ]; then
    echo "ev=newsru.fetch_progress attempted=${attempted} ok=${ok} failed=${failed}"
  fi
  sleep "$sleep_s"
done < "$urls_tsv"

{
  printf 'ev=newsru.fetch_done attempted=%s ok=%s failed=%s bytes=%s years=%s per_year=%s skip_per_year=%s sleep_s=%s salt=%s run_date=%s\n' \
    "$attempted" "$ok" "$failed" "$bytes_total" "$years" "$per_year" "$skip_per_year" "$sleep_s" "$salt" "$run_date"
} | tee "$summary_txt"

if [ "$ok" -eq 0 ]; then
  echo "fetch_newsru_slice: no pages fetched successfully" >&2
  exit 1
fi
