# Expected-change verifier specs

Machine-readable hypothesis specs for `tools/ci/eval_verifier.py` and
counts-only traces written by `betterkb eval external --verifier-trace PATH`.
Each spec declares the baseline/candidate variant config, mechanism activation
constraints, expected per-row outcome transitions, hard invariants and allowed
unexpected flips. See `docs/eval.md` for the full schema, verdict classes and
exit codes.

| Spec | Purpose |
|---|---|
| `unified_raw_s035_vs_default.json` | Real trace pair from `evals.yml` scoring; expects recall gains and checks whether per-scope wrong/false-correction invariants hold (measured run rejects with `REJECT_TRADEOFF`). |
| `unified_evshort2_vs_default.json` | Real trace pair from `evals.yml` scoring; expects short-OOV evidence guard to resolve at least 20 false corrections without recall regression, allowing guard wrong-to-kept prevention. |
| `shape_rank_vs_raw_s035.json` | Shape/tap likelihood hypothesis; activation requires `taps > 0`, `shape_status = ok` and `shape_active > 0`. Reproduced no-tap trace pair rejects with `REJECT_MECHANISM_NOT_ACTIVE`. |
| `unified_deep_on_empty_vs_default.json` | Deep-on-empty recovery hypothesis; activation requires `deep_on_empty_attempted` and `deep_on_empty_found`. Reproduced trace pair rejects with `REJECT_TRADEOFF`. |

`reproduced/` holds small synthetic fixture traces that reproduce the
text-synced shape failure (`taps=0`, `shape_status=length_mismatch`) and the
deep-on-empty tradeoff (`kept` long typo rows recovered, wrong and negative
false-correction counts increased). They are not live measurements. When
tap-aware eval simulation supplies real synthetic taps, regenerate traces with
`--verifier-trace` on the same specs so shape/spatial activation is proven on
real tap counts.

RE-R adds verifier infrastructure, trace output and specs only. It adds no
engine knob, guard or variant and changes no production default; variant
parameters referenced by the specs remain owned by the scoring modules and
their default-off registry entries.
