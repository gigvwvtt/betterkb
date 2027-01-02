#!/usr/bin/env python3
"""Report-only combinatorial autocorrect experiment matrix machine.

The machine reads a machine-readable spec (dimensions -> levels / plans),
generates reproducible experiment states (OFAT, pairwise, factorial with a
budget, stepwise chains, 1D/2D sweeps, guard leave-one-out and add-back
ablation), runs the production `eval external` path for each state, parses
counts-only outcome, activation and guard-decision lines, computes main
effects and pairwise/stepwise interaction contrasts, and writes CSV/TSV/JSON,
SVG charts and a self-contained HTML tuning dashboard.

No raw typed, expected or candidate text is stored or emitted. The machine
never runs a live engine in the dashboard; every state is precomputed and
reproducible via the printed `eval external --experiment-state` command.
"""

from __future__ import annotations

import argparse
import csv
import hashlib
import json
import math
import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path
from typing import Any, Dict, Iterable, List, Optional, Sequence, Tuple
from xml.sax.saxutils import escape as xml_escape

TOOL_DIR = Path(__file__).resolve().parent
DEFAULT_REGISTRY = TOOL_DIR / "eval_matrix_registry.json"
DEFAULT_PROVENANCE = TOOL_DIR / "eval_matrix_provenance.json"

TAP_SIM_MAX_RADIUS = 2.0
TAP_SIM_MAX_BIAS = 2.0
REGISTRY_DRIFT_FIELDS = (
    "name",
    "id",
    "kind",
    "default",
    "min",
    "max",
    "step",
    "levels",
    "description",
    "status",
    "provenance",
)

REPLAY_CLASS_REPLAYABLE = "replayable_if_facts_recorded"
REPLAY_CLASS_REQUIRES_RECORD = "requires_record"
REPLAY_CLASS_REQUIRES_SEPARATE_RUN = "requires_separate_run"
REPLAY_CLASS_CONTRACT_ARTIFACT = "contract_artifact"
REPLAY_CLASS_UNKNOWN = "unknown_requiring_review"
REPLAY_CLASSES = (
    REPLAY_CLASS_REPLAYABLE,
    REPLAY_CLASS_REQUIRES_RECORD,
    REPLAY_CLASS_REQUIRES_SEPARATE_RUN,
    REPLAY_CLASS_CONTRACT_ARTIFACT,
    REPLAY_CLASS_UNKNOWN,
)

_REPLAYABLE_KNOBS = frozenset({
    "scoring_variant",
    "feature_profile",
    "calibration_preset",
    "guard_preset",
    "safety_guard",
    "morphology_early_guard",
    "morphology_post_guard",
    "multiword_guard",
    "length_diff_guard",
    "cost_limit_guard",
    "rank_floor_guard",
    "freq_floor_guard",
    "distant_edits_guard",
    "calibration_confidence_guard",
    "calibration_evidence_guard",
    "rival_margin_guard",
    "unified_threshold_guard",
    "known_weak_kept",
    "verb_guard",
    "ru_yo_fold",
    "morphology_guard",
    "morph_lexicon",
    "morph_rules",
    "morph_yo",
    "word_shape_guard",
    "user_fixed_guard",
    "typo_guard",
    "url_guard",
    "spatial_gate",
    "phrase_guard",
    "prefix_guard",
    "known_guard",
    "known_common_guard",
    "known_morph_guard",
    "proper_like_guard",
    "short_length_guard",
    "evidence_guard",
    "context_guard",
    "blocked_guard",
    "tap_bias",
    "tap_geometry",
    "noise_habits",
    "ctx_weight",
    "ctx_prob_floor",
    "ctx_neg_floor",
    "ctx_aux_neutral",
    "short_oov_keep_len",
    "noctx_cost_min",
    "noctx_len_max",
    "shape_weight",
    "spatial_mode",
    "spatial_weight",
    "prior_rank_weight",
    "prior_log_weight",
    "prior_user_boost",
    "personal_cap",
    "personal_user_boost",
    "personal_learned_boost",
    "personal_next_boost",
    "multi_edit_penalty",
    "multi_edit_cap",
    "rival_margin_base",
    "rival_margin_known",
    "threshold_oov",
    "threshold_known",
    "class_scale",
    "typed_oov_prior",
})

_REQUIRES_RECORD_KNOBS = frozenset({
    "morph_variant",
    "deep_scan_trigger",
    "commit_scan_cap",
    "deep_on_empty",
    "deep_scan",
    "context_source",
    "context_mode",
    "feedback",
    "autolearn",
    "tap_profile",
})

_REQUIRES_SEPARATE_RUN_KNOBS = frozenset({
    "scoring_mode",
    "pool",
    "decision",
})

_CONTRACT_ARTIFACT_KNOBS = frozenset()


def knob_replay_class(knob_name: str) -> str:
    """Return the finite replay classification for a registry knob name."""
    if knob_name in _REPLAYABLE_KNOBS:
        return REPLAY_CLASS_REPLAYABLE
    if knob_name in _REQUIRES_RECORD_KNOBS:
        return REPLAY_CLASS_REQUIRES_RECORD
    if knob_name in _REQUIRES_SEPARATE_RUN_KNOBS:
        return REPLAY_CLASS_REQUIRES_SEPARATE_RUN
    if knob_name in _CONTRACT_ARTIFACT_KNOBS:
        return REPLAY_CLASS_CONTRACT_ARTIFACT
    return REPLAY_CLASS_UNKNOWN


def replay_class_counts(registry: Dict[str, Dict[str, Any]]) -> Dict[str, int]:
    counts: Dict[str, int] = {cls: 0 for cls in REPLAY_CLASSES}
    for name in registry:
        cls = knob_replay_class(name)
        counts[cls] = counts.get(cls, 0) + 1
    return counts


def format_replay_class_counts(counts: Dict[str, int]) -> str:
    return " ".join(f"{cls}={int(counts.get(cls, 0))}" for cls in REPLAY_CLASSES)

DERIVED_METRICS = [
    "target_delivered",
    "wrong_rewrite",
    "kept",
    "negative_preserved",
    "false_correction",
    "total_rows",
]

POSITIVE_OUTCOMES = ("exact", "folded", "folded_kept")


class SpecError(Exception):
    pass


def _default_knob_provenance(name: str) -> str:
    if name == "shape_weight":
        return "RE-J c61ee39 restored default-off; D7 text-only MECHANISM_NOT_ACTIVE; D8 tap-aware via RE-S d4ef9dd"
    if name == "deep_on_empty":
        return "RE-I 11f86b7..8f997e3 manual port; retained default-off; D2 staged and D3 deferred"
    if name in ("scoring_variant",):
        return "core unified variants plus RE-K combos merged in 0adbdc6 and RE-J shape variants"
    if name in ("tap_profile", "tap_bias", "tap_geometry", "noise_habits"):
        return "core tap state plus RE-S d4ef9dd adapter seam; tap-dependent rows require tap signal"
    if name == "morphology_guard" or name.startswith("morph_"):
        return "core morphology guard plus RE-Q a82c0af merged as f2984fc and RE-L oov_strict variant"
    if name.endswith("_guard") or name == "guard_preset" or name == "spatial_gate":
        return "RE-U guard audit; diagnostic default-on experiment toggle only, release default locked on"
    if name in ("scoring_mode", "pool", "decision"):
        return "core design axis"
    return "core dev base f2984fc"


def _default_knob_status(name: str, meta: Dict[str, Any]) -> str:
    if name == "shape_weight":
        return "rejected_invalid_eval_retained_default_off"
    if name == "deep_on_empty":
        return "rejected_tradeoff_retained_default_off"
    if meta.get("kind") == "bool" and meta.get("default") == "on":
        return "diagnostic_default_on_axis"
    if meta.get("kind") == "bool" and meta.get("default") == "off":
        return "default_off_axis"
    return "axis"


def load_registry(path: Path) -> Dict[str, Dict[str, Any]]:
    with open(path, "r", encoding="utf-8") as handle:
        data = json.load(handle)
    knobs = data.get("knobs")
    if not isinstance(knobs, list) or not knobs:
        raise SpecError("registry has no knobs")
    out: Dict[str, Dict[str, Any]] = {}
    for item in knobs:
        name = item.get("name")
        if not name or name in out:
            raise SpecError(f"invalid registry knob: {name!r}")
        enriched = dict(item)
        enriched.setdefault("id", f"knob.{name}")
        enriched.setdefault("status", _default_knob_status(name, enriched))
        enriched.setdefault("provenance", _default_knob_provenance(name))
        enriched.setdefault("replay_class", knob_replay_class(name))
        out[name] = enriched
    return out


def load_provenance(path: Path = DEFAULT_PROVENANCE) -> Dict[str, Any]:
    try:
        with open(path, "r", encoding="utf-8") as handle:
            data = json.load(handle)
        return data if isinstance(data, dict) else {"patches": [], "retired_arms": []}
    except (OSError, json.JSONDecodeError):
        return {"patches": [], "retired_arms": []}


def enumerate_arms(registry: Dict[str, Dict[str, Any]], provenance: Dict[str, Any]) -> List[Dict[str, Any]]:
    arms: List[Dict[str, Any]] = []
    for name, meta in registry.items():
        arms.append({
            "id": str(meta.get("id", f"knob.{name}")),
            "axis": name,
            "kind": meta.get("kind", "str"),
            "default": meta.get("default", ""),
            "values": meta.get("levels", "") if meta.get("kind") in ("bool", "enum") else f"{meta.get('min', '')}..{meta.get('max', '')} step {meta.get('step', '')}",
            "status": meta.get("status", "axis"),
            "provenance": meta.get("provenance", ""),
            "replay_class": knob_replay_class(name),
        })
        if meta.get("kind") == "enum":
            for level in [x for x in str(meta.get("levels", "")).split(",") if x]:
                if level == meta.get("default"):
                    continue
                arms.append({
                    "id": f"arm.{name}.{level}",
                    "axis": name,
                    "kind": "enum_level",
                    "default": level,
                    "values": level,
                    "status": "enum_arm_retained",
                    "provenance": meta.get("provenance", ""),
                    "replay_class": knob_replay_class(name),
                })
    for retired in provenance.get("retired_arms", []) if isinstance(provenance, dict) else []:
        if isinstance(retired, dict):
            arms.append({
                "id": retired.get("id", "arm.unknown"),
                "axis": retired.get("axis", ""),
                "kind": "retired_or_external_arm",
                "default": retired.get("default", ""),
                "values": retired.get("levels", ""),
                "status": retired.get("status", ""),
                "provenance": retired.get("provenance", ""),
                "disposition": retired.get("disposition", ""),
                "replay_class": knob_replay_class(str(retired.get("axis", ""))),
            })
    return arms


def _parse_tap_sim_f64(raw: str, lo: float, hi: float) -> Optional[float]:
    try:
        value = float(str(raw).strip())
    except (TypeError, ValueError):
        return None
    if math.isnan(value) or math.isinf(value) or value < lo or value > hi:
        return None
    return value


def normalize_tap_profile(raw: Any) -> str:
    s = str("none" if raw is None else raw).strip().lower()
    if s in ("", "none", "off"):
        return "none"
    if s == "center":
        return "center"
    parts = s.split(":")
    if len(parts) == 2 and parts[0] == "noise":
        radius = _parse_tap_sim_f64(parts[1], 0.0, TAP_SIM_MAX_RADIUS)
        if radius is None:
            raise SpecError(f"invalid tap_profile radius: {raw!r}")
        return f"noise:{format_number(radius)}"
    if len(parts) == 4 and parts[0] == "bias":
        bx = _parse_tap_sim_f64(parts[1], 0.0 - TAP_SIM_MAX_BIAS, TAP_SIM_MAX_BIAS)
        by = _parse_tap_sim_f64(parts[2], 0.0 - TAP_SIM_MAX_BIAS, TAP_SIM_MAX_BIAS)
        radius = _parse_tap_sim_f64(parts[3], 0.0, TAP_SIM_MAX_RADIUS)
        if bx is None or by is None or radius is None:
            raise SpecError(f"invalid tap_profile bias values: {raw!r}")
        return f"bias:{format_number(bx)}:{format_number(by)}:{format_number(radius)}"
    raise SpecError(
        f"unsupported tap_profile: {raw!r}; expected none|off|center|noise:<radius>|bias:<dx>:<dy>:<radius>"
    )


def tap_profile_is_on(profile: Any) -> bool:
    return normalize_tap_profile(profile) != "none"


def resolve_tap_profile(spec_profile: Any, assignments: Dict[str, str]) -> str:
    resolved = normalize_tap_profile(spec_profile)
    assignment_profile = normalize_tap_profile(assignments.get("tap_profile", "none"))
    if assignment_profile != "none":
        raise SpecError(
            "tap_profile experiment-state knob is supported only as none; use top-level spec tap_profile for --tap-sim"
        )
    return resolved


def build_eval_command(binary: str, data_dir: str, spec_str: str, tap_profile: Any = "none") -> List[str]:
    cmd = [binary, "eval", "external", "--data-dir", data_dir, "--experiment-state", spec_str]
    resolved = normalize_tap_profile(tap_profile)
    if resolved != "none":
        cmd.extend(["--tap-sim", resolved])
    return cmd


def _registry_doc_knobs(data: Any, label: str) -> Dict[str, Dict[str, Any]]:
    if not isinstance(data, dict) or not isinstance(data.get("knobs"), list):
        raise SpecError(f"{label} registry document must contain a knobs list")
    out: Dict[str, Dict[str, Any]] = {}
    for item in data["knobs"]:
        if not isinstance(item, dict) or not item.get("name"):
            raise SpecError(f"{label} registry has an invalid knob entry")
        name = str(item["name"])
        if name in out:
            raise SpecError(f"{label} registry has duplicate knob: {name}")
        out[name] = item
    if not out:
        raise SpecError(f"{label} registry has no knobs")
    return out


def check_registry_drift(committed_data: Any, blood_data: Any) -> List[Dict[str, str]]:
    committed = _registry_doc_knobs(committed_data, "committed")
    blood = _registry_doc_knobs(blood_data, "blood")
    drift: List[Dict[str, str]] = []
    for name in sorted(set(committed.keys()) | set(blood.keys())):
        if name not in blood:
            drift.append({"knob": name, "field": "missing_in_blood"})
            continue
        if name not in committed:
            drift.append({"knob": name, "field": "missing_in_committed"})
            continue
        for field in REGISTRY_DRIFT_FIELDS:
            if str(committed[name].get(field, "")) != str(blood[name].get(field, "")):
                drift.append({"knob": name, "field": field})
    return drift


def run_registry_check(blood_path: Path, committed_path: Path) -> int:
    try:
        with open(blood_path, "r", encoding="utf-8") as handle:
            blood_data = json.load(handle)
        with open(committed_path, "r", encoding="utf-8") as handle:
            committed_data = json.load(handle)
        drift = check_registry_drift(committed_data, blood_data)
    except (OSError, json.JSONDecodeError, SpecError) as exc:
        print(f"eval_matrix_registry_check error={exc}", file=sys.stderr)
        return 1
    knobs = len(_registry_doc_knobs(committed_data, "committed"))
    if drift:
        print(
            f"eval_matrix_registry_check status=DRIFT knobs={knobs} drift_fields={len(drift)} "
            f"blood={blood_path} committed={committed_path}",
            file=sys.stderr,
        )
        for entry in drift[:40]:
            print(f"registry_drift knob={entry['knob']} field={entry['field']}", file=sys.stderr)
        if len(drift) > 40:
            print(f"registry_drift truncated remaining={len(drift) - 40}", file=sys.stderr)
        return 1
    print(f"eval_matrix_registry_check status=OK knobs={knobs} drift_fields=0")
    return 0


def canonical_value(knob: str, meta: Dict[str, Any], value: Any) -> str:
    kind = meta.get("kind", "str")
    if kind == "bool":
        if isinstance(value, bool):
            return "on" if value else "off"
        if isinstance(value, (int, float)) and not isinstance(value, bool):
            if value == 1:
                return "on"
            if value == 0:
                return "off"
        s = str(value).strip().lower()
        if s in ("on", "true", "1", "yes"):
            return "on"
        if s in ("off", "false", "0", "no"):
            return "off"
        raise SpecError(f"invalid bool value for {knob}: {value!r}")
    if kind == "u64":
        try:
            n = int(value)
        except (TypeError, ValueError) as exc:
            raise SpecError(f"invalid u64 value for {knob}: {value!r}") from exc
        if isinstance(value, float) and value != int(value):
            raise SpecError(f"invalid u64 value for {knob}: {value!r}")
        if str(value).strip().lower() in ("true", "false", "on", "off"):
            raise SpecError(f"invalid u64 value for {knob}: {value!r}")
        _check_range(knob, meta, float(n))
        return str(n)
    if kind == "f64":
        try:
            f = float(value)
        except (TypeError, ValueError) as exc:
            raise SpecError(f"invalid f64 value for {knob}: {value!r}") from exc
        if math.isnan(f) or math.isinf(f):
            raise SpecError(f"invalid f64 value for {knob}: {value!r}")
        _check_range(knob, meta, f)
        return format_number(f)
    if kind == "enum":
        s = str(value).strip().lower()
        levels = [x for x in str(meta.get("levels", "")).split(",") if x]
        if levels and s not in levels:
            raise SpecError(f"invalid enum value for {knob}: {value!r}")
        return s
    s = str(value).strip()
    if meta.get("min") or meta.get("max"):
        _check_range(knob, meta, float(s))
    return s


def format_number(f: float) -> str:
    if f == int(f):
        return str(int(f))
    return ("%.12g" % f)


def _check_range(knob: str, meta: Dict[str, Any], value: float) -> None:
    lo = meta.get("min", "")
    hi = meta.get("max", "")
    try:
        if lo != "" and value < float(lo):
            raise SpecError(f"value for {knob} below min: {value}")
        if hi != "" and value > float(hi):
            raise SpecError(f"value for {knob} above max: {value}")
    except ValueError as exc:
        raise SpecError(f"bad registry bounds for {knob}") from exc


def normalize_assignments(registry: Dict[str, Dict[str, Any]], raw: Optional[Dict[str, Any]]) -> Dict[str, str]:
    out: Dict[str, str] = {}
    if not raw:
        return out
    for knob, value in raw.items():
        if knob not in registry:
            raise SpecError(f"unknown knob: {knob}")
        out[knob] = canonical_value(knob, registry[knob], value)
    return out


def spec_string(assignments: Dict[str, str], registry: Dict[str, Dict[str, Any]]) -> str:
    if not assignments:
        return "scoring_mode=legacy"
    order = {name: i for i, name in enumerate(registry.keys())}
    items = sorted(assignments.items(), key=lambda kv: (order.get(kv[0], 10**9), kv[0]))
    return ",".join(f"{k}={v}" for k, v in items)


def state_key(baseline: str, assignments: Dict[str, str], registry: Dict[str, Dict[str, Any]]) -> Tuple[str, str]:
    return (baseline, spec_string(assignments, registry))


def changed_knobs(base: Dict[str, str], assignments: Dict[str, str], registry: Dict[str, Dict[str, Any]]) -> Dict[str, str]:
    changed: Dict[str, str] = {}
    keys = set(base.keys()) | set(assignments.keys())
    for k in sorted(keys):
        left = base.get(k, canonical_default(registry, k))
        right = assignments.get(k, canonical_default(registry, k))
        if left != right:
            changed[k] = right
    return changed


def canonical_default(registry: Dict[str, Dict[str, Any]], knob: str) -> str:
    meta = registry.get(knob, {})
    kind = meta.get("kind", "str")
    default = str(meta.get("default", ""))
    if kind == "bool":
        return "on" if default.lower() in ("on", "true", "1") else "off"
    if kind in ("u64", "f64"):
        try:
            return canonical_value(knob, meta, default)
        except SpecError:
            return default
    return default.lower() if kind == "enum" else default


def build_baselines(spec: Dict[str, Any], registry: Dict[str, Dict[str, Any]]) -> Tuple[Dict[str, Dict[str, str]], str]:
    if "baselines" in spec:
        raw = spec["baselines"]
        if not isinstance(raw, dict) or not raw:
            raise SpecError("baselines must be a non-empty object")
        out = {name: normalize_assignments(registry, val) for name, val in raw.items()}
        default = str(spec.get("default_baseline", next(iter(out.keys()))))
        if default not in out:
            raise SpecError(f"unknown default_baseline: {default}")
        return out, default
    base = normalize_assignments(registry, spec.get("base", {}))
    return {"base": base}, "base"


def parse_dimensions(plan: Dict[str, Any], spec: Dict[str, Any], registry: Dict[str, Dict[str, Any]]) -> List[Tuple[str, List[str]]]:
    raw = plan.get("dimensions", spec.get("dimensions", {}))
    if raw is None:
        raw = {}
    if not isinstance(raw, dict):
        raise SpecError("dimensions must be an object")
    out: List[Tuple[str, List[str]]] = []
    for knob, levels in raw.items():
        if knob not in registry:
            raise SpecError(f"unknown dimension knob: {knob}")
        if not isinstance(levels, list) or not levels:
            raise SpecError(f"dimension {knob} needs a non-empty levels list")
        vals: List[str] = []
        for level in levels:
            vals.append(canonical_value(knob, registry[knob], level))
        out.append((knob, vals))
    return out


def make_state(
    baseline_name: str,
    baseline_assignments: Dict[str, str],
    overrides: Dict[str, str],
    registry: Dict[str, Dict[str, Any]],
    plan_name: str,
    metadata: Optional[Dict[str, Any]] = None,
) -> Dict[str, Any]:
    merged = dict(baseline_assignments)
    merged.update(overrides)
    changed = changed_knobs(baseline_assignments, merged, registry)
    meta = dict(metadata or {})
    meta.update({
        "baseline": baseline_name,
        "plan": plan_name,
        "plan_refs": [plan_name],
        "assignments": merged,
        "overrides": dict(overrides),
        "knobs_changed": changed,
    })
    return meta


def _add_state(
    states: List[Dict[str, Any]],
    seen: Dict[Tuple[str, str], int],
    registry: Dict[str, Dict[str, Any]],
    state: Dict[str, Any],
) -> None:
    key = state_key(state["baseline"], state["assignments"], registry)
    if key in seen:
        idx = seen[key]
        refs = states[idx]["plan_refs"]
        if state.get("plan") and state["plan"] not in refs:
            refs.append(state["plan"])
        # merge ablation metadata from the duplicate reference
        for extra_key in ("ablation", "chain_id", "chain_step", "grid_x", "grid_y", "loo_guard", "added_guard"):
            if extra_key in state and extra_key not in states[idx]:
                states[idx][extra_key] = state[extra_key]
        return
    seen[key] = len(states)
    states.append(state)


def generate_states(
    spec: Dict[str, Any],
    registry: Dict[str, Dict[str, Any]],
) -> Tuple[List[Dict[str, Any]], Dict[str, Any]]:
    baselines, default_baseline = build_baselines(spec, registry)
    plans_raw = spec.get("plans")
    if plans_raw is None:
        plans_raw = [{"mode": spec.get("mode", "ofat")}]
    if not isinstance(plans_raw, list) or not plans_raw:
        raise SpecError("plans must be a non-empty list")

    max_states = int(spec.get("max_states", 64))
    if max_states <= 0:
        raise SpecError("max_states must be > 0")
    states: List[Dict[str, Any]] = []
    seen: Dict[Tuple[str, str], int] = {}
    skipped: List[Dict[str, Any]] = []
    chains: List[Dict[str, Any]] = []
    total_requested = 0
    invalid_skipped = 0
    budget_denied = 0
    plan_cap_denied = 0

    # Always register baseline states first as explicit matrix points.
    for bname in baselines:
        total_requested += 1
        st = make_state(bname, baselines[bname], {}, registry, "baseline", {"is_baseline": True, "label": f"{bname}:baseline"})
        _add_state(states, seen, registry, st)

    def budget_ok() -> bool:
        return len(states) < max_states

    def push(plan_name: str, state: Dict[str, Any]) -> bool:
        nonlocal total_requested, budget_denied
        total_requested += 1
        if not budget_ok():
            budget_denied += 1
            skipped.append({
                "reason": "budget",
                "baseline": state["baseline"],
                "plan": plan_name,
                "overrides": state["overrides"],
                "spec": spec_string(state["assignments"], registry),
            })
            return False
        _add_state(states, seen, registry, state)
        return True

    for plan in plans_raw:
        if not isinstance(plan, dict):
            raise SpecError("each plan must be an object")
        mode = str(plan.get("mode", "ofat")).strip().lower()
        targets_raw = plan.get("baseline", default_baseline)
        if targets_raw == "all":
            target_names = list(baselines.keys())
        elif isinstance(targets_raw, list):
            target_names = []
            for name in targets_raw:
                if name not in baselines:
                    raise SpecError(f"unknown baseline in plan: {name}")
                target_names.append(name)
        else:
            if str(targets_raw) not in baselines:
                raise SpecError(f"unknown baseline in plan: {targets_raw}")
            target_names = [str(targets_raw)]
        dims = parse_dimensions(plan, spec, registry)
        plan_name = str(plan.get("name", mode))

        for bname in target_names:
            base = baselines[bname]
            label_prefix = f"{bname}:{plan_name}"

            def base_value(knob: str) -> str:
                return base.get(knob, canonical_default(registry, knob))

            if mode == "ofat":
                for knob, levels in dims:
                    for level in levels:
                        if level == base_value(knob):
                            continue
                        st = make_state(bname, base, {knob: level}, registry, plan_name, {"label": f"{label_prefix}:{knob}={level}", "change": {knob: level}})
                        push(plan_name, st)

            elif mode in ("grid1d", "sweep1d"):
                knob = plan.get("knob")
                levels_raw = plan.get("levels")
                if not knob:
                    if len(dims) != 1:
                        raise SpecError("grid1d needs knob+levels or exactly one dimension")
                    knob, levels = dims[0]
                else:
                    if knob not in registry:
                        raise SpecError(f"unknown knob: {knob}")
                    if not isinstance(levels_raw, list) or not levels_raw:
                        raise SpecError("grid1d needs levels")
                    levels = [canonical_value(knob, registry[knob], v) for v in levels_raw]
                for level in levels:
                    if level == base_value(knob):
                        continue
                    st = make_state(bname, base, {knob: level}, registry, plan_name, {"label": f"{label_prefix}:{knob}={level}", "change": {knob: level}})
                    push(plan_name, st)

            elif mode in ("grid2d", "sweep2d"):
                x_knob = plan.get("x_knob") or plan.get("knob_x")
                y_knob = plan.get("y_knob") or plan.get("knob_y")
                x_raw = plan.get("x_levels") or plan.get("levels_x")
                y_raw = plan.get("y_levels") or plan.get("levels_y")
                if not (x_knob and y_knob):
                    if len(dims) != 2:
                        raise SpecError("grid2d needs x/y knobs or exactly two dimensions")
                    (x_knob, x_levels), (y_knob, y_levels) = dims
                else:
                    if x_knob not in registry or y_knob not in registry:
                        raise SpecError(f"unknown grid2d knob: {x_knob}/{y_knob}")
                    if x_knob == y_knob:
                        raise SpecError("grid2d knobs must differ")
                    if not isinstance(x_raw, list) or not x_raw or not isinstance(y_raw, list) or not y_raw:
                        raise SpecError("grid2d needs x_levels and y_levels")
                    x_levels = [canonical_value(x_knob, registry[x_knob], v) for v in x_raw]
                    y_levels = [canonical_value(y_knob, registry[y_knob], v) for v in y_raw]
                if base_value(x_knob) not in x_levels:
                    x_levels = [base_value(x_knob)] + x_levels
                if base_value(y_knob) not in y_levels:
                    y_levels = [base_value(y_knob)] + y_levels
                for xv in x_levels:
                    for yv in y_levels:
                        ov = {}
                        if xv != base_value(x_knob):
                            ov[x_knob] = xv
                        if yv != base_value(y_knob):
                            ov[y_knob] = yv
                        st = make_state(bname, base, ov, registry, plan_name, {
                            "label": f"{label_prefix}:{x_knob}={xv},{y_knob}={yv}",
                            "grid_x": x_knob,
                            "grid_y": y_knob,
                            "change": dict(ov),
                        })
                        push(plan_name, st)

            elif mode == "pairwise":
                all_pairs = plan.get("knobs")
                if all_pairs:
                    dim_map = dict(dims)
                    pair_dims: List[Tuple[str, List[str]]] = []
                    for knob in all_pairs:
                        if knob not in dim_map:
                            raise SpecError(f"pairwise knob missing from dimensions: {knob}")
                        pair_dims.append((knob, dim_map[knob]))
                else:
                    pair_dims = dims
                # Preserve singles first for clean main effects.
                for knob, levels in pair_dims:
                    for level in levels:
                        if level == base_value(knob):
                            continue
                        st = make_state(bname, base, {knob: level}, registry, plan_name, {"label": f"{label_prefix}:{knob}={level}"})
                        push(plan_name, st)
                for i in range(len(pair_dims)):
                    for j in range(i + 1, len(pair_dims)):
                        ka, la = pair_dims[i]
                        kb, lb = pair_dims[j]
                        for va in la:
                            for vb in lb:
                                if va == base_value(ka) and vb == base_value(kb):
                                    continue
                                ov = {}
                                if va != base_value(ka):
                                    ov[ka] = va
                                if vb != base_value(kb):
                                    ov[kb] = vb
                                st = make_state(bname, base, ov, registry, plan_name, {
                                    "label": f"{label_prefix}:{ka}={va},{kb}={vb}",
                                    "pair": [ka, va, kb, vb],
                                })
                                push(plan_name, st)

            elif mode == "factorial":
                if not dims:
                    raise SpecError("factorial needs dimensions")
                plan_cap = int(plan.get("max_states", max_states))
                total_combos = 1
                for _, levels in dims:
                    total_combos *= len(levels)
                emitted = 0
                skipped_budget = 0
                for combo in _product_levels(dims):
                    ov = {}
                    for knob, level in zip([d[0] for d in dims], combo):
                        if level != base_value(knob):
                            ov[knob] = level
                    st = make_state(bname, base, ov, registry, plan_name, {"label": f"{label_prefix}:" + ",".join(f"{k}={v}" for k, v in ov.items())})
                    if emitted >= plan_cap:
                        plan_cap_denied += 1
                        skipped_budget += 1
                        total_requested += 1
                        if len(skipped) < 200:
                            skipped.append({"reason": "budget", "baseline": bname, "plan": plan_name, "spec": spec_string(st["assignments"], registry), "cause": "plan_max_states"})
                        continue
                    if not budget_ok():
                        budget_denied += 1
                        skipped_budget += 1
                        total_requested += 1
                        if len(skipped) < 200:
                            skipped.append({"reason": "budget", "baseline": bname, "plan": plan_name, "spec": spec_string(st["assignments"], registry), "cause": "max_states"})
                        continue
                    if push(plan_name, st):
                        emitted += 1
                skipped.append({
                    "reason": "factorial_summary",
                    "baseline": bname,
                    "plan": plan_name,
                    "total_combinations": total_combos,
                    "emitted": emitted,
                    "skipped_budget": skipped_budget,
                })

            elif mode == "stepwise":
                steps_raw = plan.get("steps")
                steps: List[Dict[str, str]] = []
                if steps_raw:
                    if not isinstance(steps_raw, list):
                        raise SpecError("stepwise steps must be a list")
                    for step in steps_raw:
                        if isinstance(step, dict):
                            steps.append(normalize_assignments(registry, step))
                        elif isinstance(step, list) and len(step) == 2:
                            steps.append({str(step[0]): canonical_value(str(step[0]), registry[str(step[0])], step[1])})
                        else:
                            raise SpecError(f"invalid stepwise step: {step!r}")
                else:
                    for knob, levels in dims:
                        chosen = None
                        for level in levels:
                            if level != base_value(knob):
                                chosen = level
                                break
                        if chosen is not None:
                            steps.append({knob: chosen})
                cumulative: Dict[str, str] = {}
                chain_states: List[Dict[str, Any]] = []
                for idx, step in enumerate(steps):
                    cumulative.update(step)
                    st = make_state(bname, base, dict(cumulative), registry, plan_name, {
                        "label": f"{label_prefix}:step{idx + 1}",
                        "chain_id": f"{bname}:{plan_name}",
                        "chain_step": idx + 1,
                        "added": dict(step),
                    })
                    chain_states.append(st)
                    push(plan_name, st)
                chains.append({
                    "baseline": bname,
                    "plan": plan_name,
                    "chain_id": f"{bname}:{plan_name}",
                    "steps": [
                        {"step": idx + 1, "added": st["added"], "spec": spec_string(st["assignments"], registry), "state_key": state_key(bname, st["assignments"], registry)}
                        for idx, st in enumerate(chain_states)
                    ],
                })

            elif mode in ("guard_ablation", "ablation"):
                guards_raw = plan.get("guards")
                if guards_raw is None:
                    guards = []
                    for name, meta in registry.items():
                        if meta.get("kind") != "bool":
                            continue
                        default = canonical_default(registry, name)
                        if default != "on":
                            continue
                        if "guard" in name or name in ("spatial_gate",):
                            guards.append(name)
                else:
                    if not isinstance(guards_raw, list) or not guards_raw:
                        raise SpecError("guard_ablation guards must be a non-empty list")
                    guards = []
                    for name in guards_raw:
                        if name not in registry:
                            raise SpecError(f"unknown guard knob: {name}")
                        if registry[name].get("kind") != "bool":
                            raise SpecError(f"guard knob is not bool: {name}")
                        guards.append(name)
                active_guards = [g for g in guards if base_value(g) == "on"]
                # leave-one-guard-out from the baseline
                for g in active_guards:
                    st = make_state(bname, base, {g: "off"}, registry, plan_name, {
                        "label": f"{label_prefix}:loo_{g}",
                        "loo_guard": g,
                        "ablation": "leave_one_out",
                        "change": {g: "off"},
                    })
                    push(plan_name, st)
                # all guards off
                all_off = {g: "off" for g in active_guards}
                base_all_off = make_state(bname, base, dict(all_off), registry, plan_name, {
                    "label": f"{label_prefix}:all_off",
                    "ablation": "all_off",
                    "chain_id": f"{bname}:{plan_name}:add_back",
                    "chain_step": 0,
                })
                push(plan_name, base_all_off)
                chain_states: List[Dict[str, Any]] = [base_all_off]
                cumulative = dict(all_off)
                for idx, g in enumerate(active_guards):
                    cumulative = dict(cumulative)
                    cumulative[g] = "on"
                    st = make_state(bname, base, dict(cumulative), registry, plan_name, {
                        "label": f"{label_prefix}:add_{g}",
                        "added_guard": g,
                        "ablation": "add_back",
                        "chain_id": f"{bname}:{plan_name}:add_back",
                        "chain_step": idx + 1,
                    })
                    push(plan_name, st)
                    chain_states.append(st)
                chains.append({
                    "baseline": bname,
                    "plan": plan_name,
                    "chain_id": f"{bname}:{plan_name}:add_back",
                    "steps": [
                        {
                            "step": idx,
                            "label": st.get("label", ""),
                            "added_guard": st.get("added_guard", "all_off"),
                            "spec": spec_string(st["assignments"], registry),
                            "state_key": state_key(bname, st["assignments"], registry),
                        }
                        for idx, st in enumerate(chain_states)
                    ],
                })

            elif mode == "selected":
                raw_states = plan.get("states")
                if not isinstance(raw_states, list) or not raw_states:
                    raise SpecError("selected plan needs states")
                for idx, raw_state in enumerate(raw_states):
                    if not isinstance(raw_state, dict):
                        raise SpecError("selected state must be an object")
                    raw_label = raw_state.get("label")
                    overrides_raw = {k: v for k, v in raw_state.items() if k != "label"}
                    overrides = normalize_assignments(registry, overrides_raw)
                    st = make_state(bname, base, overrides, registry, plan_name, {
                        "label": raw_label if isinstance(raw_label, str) else f"{label_prefix}:selected{idx}",
                        "change": overrides,
                    })
                    push(plan_name, st)

            else:
                raise SpecError(f"unknown plan mode: {mode}")

    # Drop any internal label key from raw state dicts and assign deterministic ids.
    for idx, st in enumerate(states):
        st["id"] = f"s{idx:03d}"
        st["spec_string"] = spec_string(st["assignments"], registry)
        st["order"] = idx
    # Resolve chain state ids
    resolved_chains: List[Dict[str, Any]] = []
    for chain in chains:
        steps = []
        for step in chain["steps"]:
            entry = dict(step)
            key = entry.pop("state_key", None)
            if key in seen:
                entry["state_id"] = states[seen[key]]["id"]
            steps.append(entry)
        resolved_chains.append({
            "baseline": chain["baseline"],
            "plan": chain["plan"],
            "chain_id": chain["chain_id"],
            "steps": steps,
        })
    partial_reasons: List[str] = []
    if plan_cap_denied > 0:
        partial_reasons.append("plan_max_states_truncated")
    if budget_denied > 0:
        partial_reasons.append("max_states_budget_truncated")
    partial = bool(partial_reasons)
    gen_summary = {
        "requested": total_requested,
        "generated": len(states),
        "skipped_budget_or_invalid": len([s for s in skipped if s.get("reason") in ("budget",)]),
        "budget_denied": budget_denied,
        "plan_cap_denied": plan_cap_denied,
        "invalid_skipped": invalid_skipped,
        "max_states": max_states,
        "partial": partial,
        "partial_reason": ",".join(partial_reasons),
        "status": "PARTIAL_BUDGET_TRUNCATED" if partial else "COMPLETE_REQUESTED_PLANS",
        "plan_coverage": "partial_budget_truncated" if partial else "requested_plans_complete",
        "exhaustive_over_knob_space": False,
        "global_optimum_claim": False,
        "skipped": skipped[:200],
        "skipped_total_entries": len(skipped),
        "deduped": max(0, total_requested - len(states) - len(skipped)),
        "chains": resolved_chains,
        "baselines": list(baselines.keys()),
    }
    return states, gen_summary


def _product_levels(dims: List[Tuple[str, List[str]]]) -> Iterable[Tuple[str, ...]]:
    if not dims:
        yield ()
        return
    rest = dims[1:]
    for level in dims[0][1]:
        for tail in _product_levels(rest):
            yield (level,) + tail


def parse_kv_line(line: str) -> Dict[str, str]:
    out: Dict[str, str] = {}
    for token in line.strip().split():
        if "=" not in token:
            continue
        key, value = token.split("=", 1)
        if value.startswith('"') and value.endswith('"') and len(value) >= 2:
            value = value[1:-1]
        out[key] = value
    return out


def parse_eval_output(text: str) -> Dict[str, Any]:
    outcomes: Dict[str, Dict[str, int]] = {}
    activation: Dict[str, int] = {}
    gates: Dict[str, int] = {}
    crosses: Dict[str, int] = {}
    effective: Dict[str, str] = {}
    for line in text.splitlines():
        line = line.strip()
        if not line:
            continue
        if line.startswith("autocorrect_experiment_state "):
            effective = parse_kv_line(line)
            continue
        if line.startswith("ext_candidate_score_audit_total "):
            kv = parse_kv_line(line)
            if kv.get("family") != "all":
                continue
            split = kv.get("split", "")
            if split not in ("dev", "val", "devval"):
                continue
            scope = kv.get("scope", "unknown")
            lang = kv.get("lang", "unknown")
            outcome = kv.get("outcome", "unknown")
            try:
                rows = int(kv.get("rows", "0"))
            except ValueError:
                continue
            key = f"{scope}|{lang}|{split}"
            bucket = outcomes.setdefault(key, {})
            bucket[outcome] = bucket.get(outcome, 0) + rows
            continue
        if line.startswith("ext_activation_total "):
            kv = parse_kv_line(line)
            if kv.get("split") != "devval":
                continue
            try:
                count = int(kv.get("count", "0"))
            except ValueError:
                continue
            key = "|".join([
                kv.get("scope", "unknown"),
                kv.get("lang", "unknown"),
                kv.get("split", "devval"),
                kv.get("mechanism", "unknown"),
                kv.get("state", "unknown"),
            ])
            activation[key] = activation.get(key, 0) + count
            continue
        if line.startswith("ext_candidate_score_audit "):
            kv = parse_kv_line(line)
            if kv.get("family") != "all" or kv.get("split") != "devval":
                continue
            dimension = kv.get("dimension", "")
            if dimension not in ("gate_family", "final_gate", "target_state", "typed_length", "source"):
                continue
            try:
                count = int(kv.get("count", "0"))
            except ValueError:
                continue
            key = "|".join([
                kv.get("scope", "unknown"),
                kv.get("lang", "unknown"),
                dimension,
                kv.get("bucket", "unknown"),
            ])
            gates[key] = gates.get(key, 0) + count
            continue
        if line.startswith("ext_candidate_score_audit_cross "):
            kv = parse_kv_line(line)
            if kv.get("family") != "all" or kv.get("split") != "devval":
                continue
            try:
                count = int(kv.get("count", "0"))
            except ValueError:
                continue
            key = "|".join([
                kv.get("scope", "unknown"),
                kv.get("lang", "unknown"),
                kv.get("dimension", "unknown"),
                kv.get("a", "unknown"),
                kv.get("b", "unknown"),
            ])
            crosses[key] = crosses.get(key, 0) + count
            continue
    if not outcomes and not effective:
        return {"parse_error": "no_counts_lines"}
    derived: Dict[str, Dict[str, int]] = {}
    for key, raw in outcomes.items():
        pos = sum(raw.get(name, 0) for name in POSITIVE_OUTCOMES)
        derived[key] = {
            "target_delivered": pos,
            "wrong_rewrite": raw.get("wrong", 0),
            "kept": raw.get("kept", 0),
            "negative_preserved": raw.get("negative_safe", 0),
            "false_correction": raw.get("negative_false_correction", 0),
            "total_rows": sum(raw.values()),
        }
    return {
        "effective_state": effective,
        "outcomes": outcomes,
        "derived": derived,
        "activation": activation,
        "gates": gates,
        "crosses": crosses,
    }


def _binary_tag(binary: str) -> str:
    path = Path(binary)
    try:
        stat = path.stat()
        return f"{path}:{stat.st_size}:{int(stat.st_mtime)}"
    except OSError:
        return binary


def _cache_key(binary: str, data_dir: str, spec: str, tap_profile: str = "none") -> str:
    payload = json.dumps(
        {"bin": _binary_tag(binary), "data": data_dir, "spec": spec, "tap": normalize_tap_profile(tap_profile)},
        sort_keys=True,
    )
    return hashlib.sha256(payload.encode("utf-8")).hexdigest()


def run_state(
    binary: str,
    data_dir: str,
    assignments: Dict[str, str],
    registry: Dict[str, Dict[str, Any]],
    timeout_s: int,
    retries: int,
    cache_dir: Optional[Path],
    tap_profile: str = "none",
) -> Dict[str, Any]:
    spec_str = spec_string(assignments, registry)
    resolved_tap = normalize_tap_profile(tap_profile)
    key = _cache_key(binary, data_dir, spec_str, resolved_tap) if cache_dir else None
    if cache_dir and key:
        cache_file = cache_dir / f"{key}.json"
        if cache_file.exists():
            try:
                with open(cache_file, "r", encoding="utf-8") as handle:
                    cached = json.load(handle)
                if isinstance(cached, dict) and cached.get("spec_string") == spec_str:
                    cached = dict(cached)
                    cached["cached"] = True
                    return cached
            except (OSError, json.JSONDecodeError):
                pass
    cmd = build_eval_command(binary, data_dir, spec_str, resolved_tap)
    last_error = ""
    for attempt in range(max(0, retries) + 1):
        started = _now_ms()
        try:
            proc = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout_s)
            wall_ms = _now_ms() - started
            if proc.returncode != 0:
                last_error = f"exit_{proc.returncode}:{(proc.stderr or '').strip()[:160]}"
                continue
            parsed = parse_eval_output(proc.stdout)
            parsed["status"] = "ok" if "parse_error" not in parsed else "error"
            parsed["error"] = parsed.get("parse_error", "")
            parsed["wall_ms"] = wall_ms
            parsed["attempts"] = attempt + 1
            parsed["spec_string"] = spec_str
            parsed["state_key"] = spec_string(assignments, registry)
            parsed["cached"] = False
            if cache_dir and key and parsed["status"] == "ok":
                cache_dir.mkdir(parents=True, exist_ok=True)
                try:
                    with open(cache_dir / f"{key}.json", "w", encoding="utf-8") as handle:
                        json.dump(parsed, handle, sort_keys=True)
                except OSError:
                    pass
            return parsed
        except subprocess.TimeoutExpired:
            last_error = f"timeout_{timeout_s}s"
        except OSError as exc:
            last_error = f"exec_error:{exc}"
    return {
        "status": "error",
        "error": last_error or "unknown_error",
        "wall_ms": 0,
        "attempts": max(0, retries) + 1,
        "spec_string": spec_str,
        "effective_state": {},
        "outcomes": {},
        "derived": {},
        "activation": {},
        "gates": {},
        "crosses": {},
        "cached": False,
    }


def _now_ms() -> int:
    import time
    return int(time.monotonic() * 1000)


def tristate_from_effective(effective: Dict[str, str], key: str, default: str = "off") -> bool:
    value = effective.get(key, default)
    return str(value).lower() in ("on", "true", "1")


def _num(effective: Dict[str, str], key: str, default: float = 0.0) -> float:
    try:
        return float(effective.get(key, default))
    except (TypeError, ValueError):
        return default


def activation_count(state: Dict[str, Any], mechanism: str, state_name: str = "active") -> int:
    total = 0
    for key, count in state.get("activation", {}).items():
        parts = key.split("|")
        if len(parts) == 5 and parts[3] == mechanism and parts[4] == state_name:
            total += int(count)
    return total


def activation_states(state: Dict[str, Any], mechanism: str) -> Dict[str, int]:
    out: Dict[str, int] = {}
    for key, count in state.get("activation", {}).items():
        parts = key.split("|")
        if len(parts) == 5 and parts[3] == mechanism:
            out[parts[4]] = out.get(parts[4], 0) + int(count)
    return out


def evaluate_activation(state: Dict[str, Any], tap_profile: str) -> List[Dict[str, Any]]:
    eff = state.get("effective_state") or {}
    if not eff:
        return []
    out: List[Dict[str, Any]] = []
    scoring = str(eff.get("scoring", "legacy")).lower()

    def add(mechanism: str, expected: bool, count: int, status: str, reason: str, details: Optional[Dict[str, int]] = None) -> None:
        out.append({
            "mechanism": mechanism,
            "expected": expected,
            "activation_count": count,
            "status": status,
            "reason": reason,
            "details": details or {},
        })

    shape_w = _num(eff, "shape_weight", 0.0)
    if scoring == "unified" and shape_w > 0.0:
        count = activation_count(state, "shape", "active")
        statuses = activation_states(state, "shape_status")
        if count > 0:
            add("shape", True, count, "ACTIVE", "ok", statuses)
        else:
            reason = "taps_absent_length_mismatch" if statuses.get("length_mismatch", 0) > 0 else "no_shape_terms"
            add("shape", True, 0, "MECHANISM_NOT_ACTIVE", reason, statuses)
    else:
        add("shape", False, 0, "NOT_APPLICABLE", "shape_disabled_or_legacy")

    if tristate_from_effective(eff, "deep_on_empty"):
        att = activation_count(state, "deep_on_empty", "attempted")
        sel = activation_count(state, "deep_on_empty", "selected")
        if att > 0:
            add("deep_on_empty", True, att, "ACTIVE", f"selected={sel}", {"attempted": att, "selected": sel})
        else:
            add("deep_on_empty", True, 0, "MECHANISM_NOT_ACTIVE", "no_eligible_rows_observed")

    morph_variant = str(eff.get("morph_variant", "default")).lower()
    if morph_variant == "oov_strict":
        checked = activation_count(state, "morph_oov_strict", "checked")
        allowed = activation_count(state, "morph_oov_strict", "allowed")
        blocked = activation_count(state, "morph_oov_strict", "blocked")
        if checked > 0:
            add("morph_oov_strict", True, checked, "ACTIVE", f"allowed={allowed},blocked={blocked}", {"checked": checked, "allowed": allowed, "blocked": blocked})
        else:
            add("morph_oov_strict", True, 0, "MECHANISM_NOT_ACTIVE", "no_oov_strict_checked_rows")
    else:
        add("morph_oov_strict", False, 0, "NOT_APPLICABLE", "variant_default")

    if tristate_from_effective(eff, "deep_scan_trigger", "off"):
        fired = activation_count(state, "deep_scan_trigger", "fired")
        if fired > 0:
            add("deep_scan_trigger", True, fired, "ACTIVE", f"fired={fired}", {"fired": fired})
        else:
            add("deep_scan_trigger", True, 0, "MECHANISM_NOT_ACTIVE", "no_no_shallow_candidate_rows")
    else:
        add("deep_scan_trigger", False, 0, "NOT_APPLICABLE", "disabled")

    if tristate_from_effective(eff, "commit_scan_cap", "off"):
        active = activation_count(state, "commit_scan_cap", "active")
        if active > 0:
            add("commit_scan_cap", True, active, "ACTIVE", f"active={active}", {"active": active})
        else:
            add("commit_scan_cap", True, 0, "MECHANISM_NOT_ACTIVE", "no_commit_scan_events")
    else:
        add("commit_scan_cap", False, 0, "NOT_APPLICABLE", "disabled")

    spatial_on = tristate_from_effective(eff, "spatial_gate", "on")
    if spatial_on:
        if not tap_profile_is_on(tap_profile):
            add("spatial_gate", True, 0, "MECHANISM_NOT_ACTIVE", "tap_profile_none")
        else:
            active = activation_count(state, "spatial_gate", "active")
            blocked = activation_count(state, "spatial_gate", "blocked")
            if active > 0:
                add("spatial_gate", True, active, "ACTIVE", f"blocked={blocked}", {"active": active, "blocked": blocked})
            else:
                add("spatial_gate", True, 0, "MECHANISM_NOT_ACTIVE", "no_tap_measurements")
    else:
        add("spatial_gate", False, 0, "NOT_APPLICABLE", "disabled")

    for knob, mechanism in (("tap_bias", "tap_bias"), ("tap_geometry", "tap_geometry"), ("noise_habits", "noise_habits")):
        if tristate_from_effective(eff, knob, "off"):
            count = activation_count(state, mechanism, "active")
            if not tap_profile_is_on(tap_profile):
                add(mechanism, True, 0, "MECHANISM_NOT_ACTIVE", "tap_profile_none")
            elif count > 0:
                add(mechanism, True, count, "ACTIVE", "ok")
            else:
                add(mechanism, True, 0, "MECHANISM_NOT_ACTIVE", "no_activated_rows")
        else:
            add(mechanism, False, 0, "NOT_APPLICABLE", "disabled")

    evidence_enabled = tristate_from_effective(eff, "evidence_guard", "on") and scoring == "unified" and (
        _num(eff, "short_oov_keep_len", 0.0) > 0.0 or _num(eff, "noctx_cost_min", 0.0) > 0.0
    )
    if evidence_enabled:
        checked = activation_count(state, "evidence_guard", "checked")
        rejected = activation_count(state, "evidence_guard", "rejected")
        if checked > 0:
            add("evidence_guard", True, checked, "ACTIVE", f"rejected={rejected}", {"checked": checked, "rejected": rejected})
        else:
            add("evidence_guard", True, 0, "MECHANISM_NOT_ACTIVE", "no_checked_candidates")
    else:
        add("evidence_guard", False, 0, "NOT_APPLICABLE", "disabled_or_inactive_params")

    preset = str(eff.get("guard_preset", "off")).lower()
    safety_enabled = tristate_from_effective(eff, "safety_guard", "on") and preset not in ("off", "")
    if safety_enabled:
        checked = activation_count(state, "safety_guard", "checked")
        rejected = activation_count(state, "safety_guard", "rejected")
        if checked > 0:
            add("safety_guard", True, checked, "ACTIVE", f"rejected={rejected}", {"checked": checked, "rejected": rejected})
        else:
            add("safety_guard", True, 0, "MECHANISM_NOT_ACTIVE", "no_checked_candidates")
    else:
        add("safety_guard", False, 0, "NOT_APPLICABLE", "preset_off_or_disabled")

    if scoring == "unified" and tristate_from_effective(eff, "context_guard", "on"):
        count = activation_count(state, "context", "active")
        if count > 0:
            add("context", True, count, "ACTIVE", "ok")
        else:
            add("context", True, 0, "MECHANISM_NOT_ACTIVE", "no_context_terms_active")
    else:
        add("context", False, 0, "NOT_APPLICABLE", "legacy_or_disabled")

    gate_aliases = {
        "known_common_guard": ("known_common", "known_user", "known_zero", "known_short_kept", "known_weak_kept", "known_rare_kept"),
        "known_guard": ("known_valid", "known_common", "known_user", "known_zero", "known_short_kept", "known_weak_kept", "known_rare_kept"),
        "proper_like_guard": ("proper_like_oov",),
        "short_length_guard": ("short_length_edit",),
        "rival_margin_guard": ("rival_margin", "unified_rival_margin"),
        "unified_threshold_guard": ("unified_below_margin", "unified_rival_margin"),
        "calibration_confidence_guard": ("confidence_gate",),
        "calibration_evidence_guard": ("evidence_gate", "evidence_guard"),
        "length_diff_guard": ("length_diff",),
        "cost_limit_guard": ("cost_limit",),
        "rank_floor_guard": ("rank_gate",),
        "freq_floor_guard": ("freq_gate",),
        "distant_edits_guard": ("distant_edits",),
    }
    for mechanism in (
        "morphology_guard",
        "morphology_early_guard",
        "morphology_post_guard",
        "phrase_guard",
        "prefix_guard",
        "known_guard",
        "multiword_guard",
        "known_morph_guard",
        "known_common_guard",
        "proper_like_guard",
        "short_length_guard",
        "blocked_guard",
        "length_diff_guard",
        "cost_limit_guard",
        "rank_floor_guard",
        "freq_floor_guard",
        "distant_edits_guard",
        "calibration_confidence_guard",
        "calibration_evidence_guard",
        "rival_margin_guard",
        "unified_threshold_guard",
    ):
        enabled = tristate_from_effective(eff, mechanism, "on")
        if not enabled:
            add(mechanism, False, 0, "NOT_APPLICABLE", "disabled")
            continue
        blocked = activation_count(state, mechanism, "blocked")
        if blocked > 0:
            add(mechanism, True, blocked, "ACTIVE", f"blocked={blocked}", {"blocked": blocked})
        else:
            gate_count = 0
            buckets = gate_aliases.get(mechanism, (mechanism,))
            for key, count in state.get("gates", {}).items():
                parts = key.split("|")
                if len(parts) != 4 or parts[2] != "final_gate":
                    continue
                bucket = parts[3]
                if bucket in buckets:
                    gate_count += int(count)
            if gate_count > 0:
                add(mechanism, True, gate_count, "ACTIVE", f"gate_blocks={gate_count}", {"gate_blocks": gate_count})
            else:
                add(mechanism, True, 0, "MECHANISM_NOT_ACTIVE", "guard_enabled_but_no_blocks")
    for mechanism, gates in (
        ("word_shape_guard", ("digit", "non_letter", "mixed_case", "all_caps_abbrev")),
        ("user_fixed_guard", ("user_kept",)),
        ("typo_guard", ("typo_guard",)),
        ("url_guard", ("url_or_path",)),
    ):
        enabled = tristate_from_effective(eff, mechanism, "on")
        if not enabled:
            add(mechanism, False, 0, "NOT_APPLICABLE", "disabled")
            continue
        gate_count = 0
        for key, count in state.get("gates", {}).items():
            parts = key.split("|")
            if len(parts) == 4 and parts[2] == "final_gate" and parts[3] in gates:
                gate_count += int(count)
        if gate_count > 0:
            add(mechanism, True, gate_count, "ACTIVE", f"gate_blocks={gate_count}", {"gate_blocks": gate_count})
        else:
            add(mechanism, True, 0, "MECHANISM_NOT_ACTIVE", "guard_enabled_but_no_blocks")
    return out


def derived_map(state: Dict[str, Any]) -> Dict[str, int]:
    out: Dict[str, int] = {}
    for key, vals in state.get("derived", {}).items():
        for metric, value in vals.items():
            out[f"{key}|{metric}"] = int(value)
    return out


def primary_metrics(state: Dict[str, Any]) -> Dict[str, int]:
    """Sum devval derived metrics across languages for compact tables."""
    out = {m: 0 for m in DERIVED_METRICS}
    for key, vals in state.get("derived", {}).items():
        scope, lang, split = key.split("|")
        if split != "devval":
            continue
        for metric in DERIVED_METRICS:
            out[metric] += int(vals.get(metric, 0))
    return out


UNIFIED_ONLY_KNOBS = {
    "scoring_variant",
    "context_mode",
    "ctx_weight",
    "ctx_prob_floor",
    "ctx_neg_floor",
    "ctx_aux_neutral",
    "short_oov_keep_len",
    "noctx_cost_min",
    "noctx_len_max",
    "shape_weight",
    "spatial_mode",
    "spatial_weight",
    "prior_rank_weight",
    "prior_log_weight",
    "prior_user_boost",
    "personal_cap",
    "personal_user_boost",
    "personal_learned_boost",
    "personal_next_boost",
    "multi_edit_penalty",
    "multi_edit_cap",
    "rival_margin_base",
    "rival_margin_known",
    "threshold_oov",
    "threshold_known",
    "class_scale",
    "typed_oov_prior",
    "evidence_guard",
    "context_guard",
}

TAP_REQUIRED_KNOBS = ("shape_weight", "tap_geometry", "noise_habits")


def classify_compatibility(state: Dict[str, Any], registry: Dict[str, Dict[str, Any]], tap_profile: str) -> Dict[str, Any]:
    assignments = state.get("assignments", {})
    changed = state.get("knobs_changed", {})
    scoring = str(assignments.get("scoring_mode", canonical_default(registry, "scoring_mode"))).lower()
    reasons: List[str] = []
    status = "compatible"
    exclusive_group = "mode:unified" if scoring == "unified" else "mode:legacy"
    if scoring == "legacy":
        unified_hits = sorted(k for k in changed if k in UNIFIED_ONLY_KNOBS)
        # Explicit default-valued entries are noise; only count values that differ
        # from canonical defaults as an incompatible unified-only request.
        real_hits = []
        for knob in unified_hits:
            val = str(assignments.get(knob, ""))
            if val != canonical_default(registry, knob):
                real_hits.append(knob)
        if real_hits:
            reasons.append("unified_only_knob_in_legacy:" + ",".join(real_hits))
            status = "incompatible"
    eff = state.get("effective_state") or {}
    shape_w = _num(eff, "shape_weight", 0.0)
    if scoring == "unified" and shape_w > 0.0 and not tap_profile_is_on(tap_profile):
        reasons.append("shape_weight_requires_tap_source_text_only_inactive")
        if status == "compatible":
            status = "activation_not_active"
    if scoring == "unified" and tristate_from_effective(eff, "tap_geometry", "off") and not tap_profile_is_on(tap_profile):
        reasons.append("tap_geometry_requires_tap_source")
        if status == "compatible":
            status = "activation_not_active"
    if scoring == "unified" and tristate_from_effective(eff, "noise_habits", "off") and not tap_profile_is_on(tap_profile):
        reasons.append("noise_habits_requires_tap_source")
        if status == "compatible":
            status = "activation_not_active"
    return {"status": status, "reasons": reasons, "exclusive_group": exclusive_group}


def state_replay_commands(state: Dict[str, Any], data_dir: str = "build/data") -> Tuple[str, str]:
    spec = state.get("spec_string", "")
    tap_profile = state.get("tap_profile", "none")
    tap_arg = ""
    if tap_profile_is_on(tap_profile):
        tap_arg = f' --tap-sim "{normalize_tap_profile(tap_profile)}"'
    replay = f'./build/betterkb eval external --data-dir {data_dir} --experiment-state "{spec}"{tap_arg}'
    debug = f'./build/betterkb --log debug --log-file /tmp/betterkb-arm-{state.get("id", "state")}.log eval external --data-dir {data_dir} --experiment-state "{spec}"{tap_arg}'
    return replay, debug


def compute_pareto(states: List[Dict[str, Any]], baselines: Dict[str, Dict[str, str]]) -> List[Dict[str, Any]]:
    rows: List[Dict[str, Any]] = []
    for bname in baselines:
        ok = [st for st in states if st.get("baseline") == bname and st.get("status") == "ok"]
        if not ok:
            continue
        base = next((st for st in ok if not st.get("knobs_changed")), None)
        base_pm = primary_metrics(base) if base else {}
        vectors: Dict[str, Tuple[int, int, int, int, int]] = {}
        for st in ok:
            pm = primary_metrics(st)
            vectors[st["id"]] = (
                int(pm.get("target_delivered", 0)),
                -int(pm.get("wrong_rewrite", 0)),
                -int(pm.get("false_correction", 0)),
                int(pm.get("negative_preserved", 0)),
                -int(st.get("wall_ms", 0)),
            )
        for st in ok:
            vec = vectors[st["id"]]
            dominated_by: List[str] = []
            for other_id, other_vec in vectors.items():
                if other_id == st["id"]:
                    continue
                all_ge = all(o >= v for o, v in zip(other_vec, vec))
                any_gt = any(o > v for o, v in zip(other_vec, vec))
                if all_ge and any_gt:
                    dominated_by.append(other_id)
            pm = primary_metrics(st)
            active = sum(1 for a in st.get("activation_status", []) if a.get("status") == "ACTIVE")
            better: List[str] = []
            worse: List[str] = []
            if base:
                pairs = (
                    ("target_delivered", pm.get("target_delivered", 0) - base_pm.get("target_delivered", 0), 1),
                    ("wrong_rewrite", pm.get("wrong_rewrite", 0) - base_pm.get("wrong_rewrite", 0), -1),
                    ("false_correction", pm.get("false_correction", 0) - base_pm.get("false_correction", 0), -1),
                    ("negative_preserved", pm.get("negative_preserved", 0) - base_pm.get("negative_preserved", 0), 1),
                    ("latency_ms", st.get("wall_ms", 0) - base.get("wall_ms", 0), -1),
                )
                for name, delta, sign in pairs:
                    if delta * sign > 0:
                        better.append(name)
                    elif delta * sign < 0:
                        worse.append(name)
            if st is base:
                profile = "baseline"
            elif dominated_by:
                profile = "dominated"
            elif better and not worse:
                profile = "dominant_vs_baseline"
            elif better and worse:
                profile = "tradeoff:" + ",".join(sorted(set([f"+{x}" for x in better] + [f"-{x}" for x in worse])))
            else:
                profile = "pareto_frontier"
            rows.append({
                "baseline": bname,
                "state_id": st["id"],
                "label": st.get("label", ""),
                "spec": st.get("spec_string", ""),
                "target_delivered": pm.get("target_delivered", 0),
                "wrong_rewrite": pm.get("wrong_rewrite", 0),
                "false_correction": pm.get("false_correction", 0),
                "negative_preserved": pm.get("negative_preserved", 0),
                "kept": pm.get("kept", 0),
                "wall_ms": st.get("wall_ms", 0),
                "active_mechanisms": active,
                "pareto_frontier": len(dominated_by) == 0,
                "dominated_by": dominated_by[:8],
                "dominates_baseline": bool(base) and st is not base and not worse and bool(better),
                "tradeoff": bool(better and worse) or (bool(worse) and not better),
                "better_outcomes": better,
                "worse_outcomes": worse,
                "profile": profile,
            })
    rows.sort(key=lambda r: (r["baseline"], -int(r["pareto_frontier"]), -int(r["dominates_baseline"]), r["state_id"]))
    return rows


def compute_conflicts(
    states: List[Dict[str, Any]],
    interactions: List[Dict[str, Any]],
    baselines: Dict[str, Dict[str, str]],
) -> List[Dict[str, Any]]:
    rows: List[Dict[str, Any]] = []
    rows.append({
        "conflict_type": "exclusive_modes",
        "baseline": "all",
        "item": "legacy_vs_unified",
        "classification": "exclusive",
        "reason": "Legacy and Unified use different guard/score paths; compare only within one baseline and add back explicitly.",
        "interaction_target": 0,
        "interaction_wrong": 0,
        "interaction_false": 0,
    })
    for st in states:
        comp = st.get("compatibility") or {}
        status = comp.get("status", "compatible")
        if status in ("incompatible", "activation_not_active"):
            rows.append({
                "conflict_type": "incompatible" if status == "incompatible" else "exclusive_mode",
                "baseline": st.get("baseline", ""),
                "item": f"{st['id']}:{st.get('label', '')}",
                "classification": status,
                "reason": ";".join(comp.get("reasons", [])),
                "interaction_target": 0,
                "interaction_wrong": 0,
                "interaction_false": 0,
            })
    agg: Dict[Tuple[str, str, str, str, str], Dict[str, int]] = {}
    for row in interactions:
        metric = row.get("metric", "").split("|")
        if len(metric) != 4 or metric[2] != "devval":
            continue
        name = metric[3]
        if name not in ("target_delivered", "wrong_rewrite", "false_correction", "negative_preserved"):
            continue
        key = (row["baseline"], row["knob_a"], row["level_a"], row["knob_b"], row["level_b"])
        bucket = agg.setdefault(key, {"target_delivered": 0, "wrong_rewrite": 0, "false_correction": 0, "negative_preserved": 0})
        bucket[name] += int(row["interaction"])
    for (b, ka, va, kb, vb), vals in sorted(agg.items()):
        it = vals["target_delivered"]
        iw = vals["wrong_rewrite"]
        ifc = vals["false_correction"]
        if it > 0 and iw <= 0 and ifc <= 0:
            cls = "synergy"
        elif it < 0 or iw > 0 or ifc > 0:
            if it > 0:
                cls = "tradeoff_interaction"
            else:
                cls = "conflict"
        else:
            cls = "neutral"
        rows.append({
            "conflict_type": "interaction",
            "baseline": b,
            "item": f"{ka}={va} x {kb}={vb}",
            "classification": cls,
            "reason": "pairwise interaction contrast (delta_ab - delta_a - delta_b) summed over devval",
            "interaction_target": it,
            "interaction_wrong": iw,
            "interaction_false": ifc,
        })
    return rows


def compute_effects(
    states: List[Dict[str, Any]],
    registry: Dict[str, Dict[str, Any]],
    baselines: Dict[str, Dict[str, str]],
) -> Tuple[List[Dict[str, Any]], List[Dict[str, Any]], List[Dict[str, Any]], List[Dict[str, Any]], List[Dict[str, Any]]]:
    by_baseline: Dict[str, List[Dict[str, Any]]] = {name: [] for name in baselines}
    state_lookup: Dict[Tuple[str, Tuple[Tuple[str, str], ...]], Dict[str, Any]] = {}
    baseline_state: Dict[str, Dict[str, Any]] = {}
    for st in states:
        if st.get("status") != "ok":
            continue
        b = st["baseline"]
        by_baseline.setdefault(b, []).append(st)
        changed_tuple = tuple(sorted(st["knobs_changed"].items()))
        state_lookup[(b, changed_tuple)] = st
        if not changed_tuple:
            baseline_state[b] = st

    effects: List[Dict[str, Any]] = []
    interactions: List[Dict[str, Any]] = []
    stepwise: List[Dict[str, Any]] = []
    winners: List[Dict[str, Any]] = []
    invariants: List[Dict[str, Any]] = []

    for b, items in by_baseline.items():
        base = baseline_state.get(b)
        if base is None:
            continue
        base_metrics = derived_map(base)
        ranked: List[Tuple[float, Dict[str, Any], Dict[str, int]]] = []
        for st in items:
            if st is base:
                continue
            metrics = derived_map(st)
            changed = st["knobs_changed"]
            delta = {k: metrics.get(k, 0) - base_metrics.get(k, 0) for k in set(metrics) | set(base_metrics)}
            if len(changed) == 1:
                knob, level = next(iter(changed.items()))
                for mk, dv in delta.items():
                    effects.append({
                        "kind": "ofat",
                        "baseline": b,
                        "state_id": st["id"],
                        "knob": knob,
                        "level": level,
                        "metric": mk,
                        "base": base_metrics.get(mk, 0),
                        "value": metrics.get(mk, 0),
                        "delta": dv,
                    })
            if len(changed) == 2:
                items_changed = sorted(changed.items())
                (ka, va), (kb, vb) = items_changed
                sa = state_lookup.get((b, ((ka, va),)))
                sb = state_lookup.get((b, ((kb, vb),)))
                if sa is not None and sb is not None and sa.get("status") == "ok" and sb.get("status") == "ok":
                    ma = derived_map(sa)
                    mb = derived_map(sb)
                    for mk in sorted(set(delta.keys())):
                        da = ma.get(mk, 0) - base_metrics.get(mk, 0)
                        db = mb.get(mk, 0) - base_metrics.get(mk, 0)
                        dab = delta.get(mk, 0)
                        interactions.append({
                            "baseline": b,
                            "state_id": st["id"],
                            "knob_a": ka,
                            "level_a": va,
                            "knob_b": kb,
                            "level_b": vb,
                            "metric": mk,
                            "base": base_metrics.get(mk, 0),
                            "delta_a": da,
                            "delta_b": db,
                            "delta_ab": dab,
                            "interaction": dab - da - db,
                        })
            # invariant checks on devval derived metrics
            regressions = []
            for scope_key in sorted(set(base.get("derived", {}).keys()) | set(st.get("derived", {}).keys())):
                bm = base.get("derived", {}).get(scope_key, {})
                sm = st.get("derived", {}).get(scope_key, {})
                if sm.get("false_correction", 0) > bm.get("false_correction", 0):
                    regressions.append(f"false_correction_up:{scope_key}")
                if sm.get("wrong_rewrite", 0) > bm.get("wrong_rewrite", 0):
                    regressions.append(f"wrong_rewrite_up:{scope_key}")
                if sm.get("target_delivered", 0) < bm.get("target_delivered", 0):
                    regressions.append(f"target_delivered_down:{scope_key}")
            if regressions:
                invariants.append({
                    "baseline": b,
                    "state_id": st["id"],
                    "label": st.get("label", ""),
                    "spec": st["spec_string"],
                    "regressions": regressions,
                })
            primary = primary_metrics(st)
            base_primary = primary_metrics(base)
            score = positive_delta(primary, base_primary)
            ranked.append((score, st, {k: primary[k] - base_primary[k] for k in DERIVED_METRICS}))
        ranked.sort(key=lambda item: (-item[0], item[1]["id"]))
        top = ranked[:5]
        bottom = ranked[-5:] if len(ranked) > 5 else ranked
        winners.append({
            "baseline": b,
            "baseline_state_id": base["id"],
            "top": [{"state_id": st["id"], "label": st.get("label", ""), "spec": st["spec_string"], "score": score, "delta": delta, "internal": True} for score, st, delta in top],
            "bottom": [{"state_id": st["id"], "label": st.get("label", ""), "spec": st["spec_string"], "score": score, "delta": delta, "internal": True} for score, st, delta in bottom],
        })

    # Marginals over all executed states per baseline/knob level
    for b, items in by_baseline.items():
        base = baseline_state.get(b)
        if base is None:
            continue
        base_metrics = derived_map(base)
        for knob in registry:
            levels: Dict[str, List[Dict[str, Any]]] = {}
            for st in items:
                if knob in st.get("overrides", {}):
                    levels.setdefault(st["overrides"][knob], []).append(st)
            for level, group in levels.items():
                metric_sums: Dict[str, List[int]] = {}
                for st in group:
                    for mk, val in derived_map(st).items():
                        metric_sums.setdefault(mk, []).append(val)
                for mk, vals in metric_sums.items():
                    base_val = base_metrics.get(mk, 0)
                    avg = sum(vals) / float(len(vals))
                    effects.append({
                        "kind": "marginal",
                        "baseline": b,
                        "state_id": ",".join(st["id"] for st in group[:12]),
                        "knob": knob,
                        "level": level,
                        "metric": mk,
                        "base": base_val,
                        "value": round(avg, 4),
                        "delta": round(avg - base_val, 4),
                    })

    # Stepwise chains (add-back): incremental effect relative to previous step
    chains = []
    state_by_id = {st["id"]: st for st in states if st.get("status") == "ok"}
    for st in states:
        if st.get("chain_id"):
            cid = st["chain_id"]
            if not any(c["chain_id"] == cid for c in chains):
                chains.append({"chain_id": cid, "baseline": st["baseline"], "steps": []})
            for c in chains:
                if c["chain_id"] == cid:
                    c["steps"].append(st)
    for chain in chains:
        chain["steps"].sort(key=lambda s: int(s.get("chain_step", 0)))
        prev = None
        for st in chain["steps"]:
            if st.get("status") != "ok":
                continue
            cur = derived_map(st)
            if prev is not None:
                prev_m = derived_map(prev)
                for mk in sorted(set(cur) | set(prev_m)):
                    stepwise.append({
                        "chain_id": chain["chain_id"],
                        "baseline": chain["baseline"],
                        "from_state": prev["id"],
                        "to_state": st["id"],
                        "step": st.get("chain_step", 0),
                        "added_guard": st.get("added_guard", ""),
                        "metric": mk,
                        "before": prev_m.get(mk, 0),
                        "after": cur.get(mk, 0),
                        "delta": cur.get(mk, 0) - prev_m.get(mk, 0),
                    })
            prev = st
    return effects, interactions, stepwise, winners, invariants


def positive_delta(primary: Dict[str, int], base: Dict[str, int]) -> float:
    return (
        (primary["target_delivered"] - base["target_delivered"])
        - 2.0 * (primary["wrong_rewrite"] - base["wrong_rewrite"])
        - 3.0 * (primary["false_correction"] - base["false_correction"])
        + 0.5 * (primary["negative_preserved"] - base["negative_preserved"])
    )


def write_csv(path: Path, rows: List[Dict[str, Any]], fieldnames: Optional[List[str]] = None) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    if fieldnames is None:
        keys: List[str] = []
        for row in rows:
            for key in row.keys():
                if key not in keys:
                    keys.append(key)
        fieldnames = keys
    with open(path, "w", encoding="utf-8", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=fieldnames, extrasaction="ignore")
        writer.writeheader()
        for row in rows:
            writer.writerow({k: _csv_value(row.get(k, "")) for k in fieldnames})


def _csv_value(value: Any) -> Any:
    if isinstance(value, (dict, list)):
        return json.dumps(value, sort_keys=True, ensure_ascii=False)
    return value


def write_tsv(path: Path, rows: List[Dict[str, Any]], fieldnames: Optional[List[str]] = None) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    if fieldnames is None:
        keys: List[str] = []
        for row in rows:
            for key in row.keys():
                if key not in keys:
                    keys.append(key)
        fieldnames = keys
    with open(path, "w", encoding="utf-8", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=fieldnames, delimiter="\t", extrasaction="ignore")
        writer.writeheader()
        for row in rows:
            writer.writerow({k: _csv_value(row.get(k, "")) for k in fieldnames})


def build_output_rows(
    states: List[Dict[str, Any]],
    effects: List[Dict[str, Any]],
    interactions: List[Dict[str, Any]],
    stepwise: List[Dict[str, Any]],
    invariants: List[Dict[str, Any]],
    pareto_rows: List[Dict[str, Any]],
    conflict_rows: List[Dict[str, Any]],
) -> Dict[str, List[Dict[str, Any]]]:
    state_rows: List[Dict[str, Any]] = []
    outcome_rows: List[Dict[str, Any]] = []
    activation_rows: List[Dict[str, Any]] = []
    gating_rows: List[Dict[str, Any]] = []
    cross_rows: List[Dict[str, Any]] = []
    for st in states:
        primary = primary_metrics(st)
        failed_mechanisms = [a["mechanism"] for a in st.get("activation_status", []) if a.get("status") == "MECHANISM_NOT_ACTIVE"]
        comp = st.get("compatibility") or {}
        replay, debug_replay = state_replay_commands(st)
        trace = ";".join(f"{a['mechanism']}:{a['status']}:{a['reason']}" for a in st.get("activation_status", []))
        state_rows.append({
            "state_id": st["id"],
            "label": st.get("label", ""),
            "baseline": st["baseline"],
            "plan": st.get("plan", ""),
            "plan_refs": ",".join(st.get("plan_refs", [])),
            "status": st.get("status", ""),
            "error": st.get("error", ""),
            "compatibility_status": comp.get("status", ""),
            "compatibility_reasons": ";".join(comp.get("reasons", [])),
            "exclusive_group": comp.get("exclusive_group", ""),
            "wall_ms": st.get("wall_ms", 0),
            "cached": st.get("cached", False),
            "spec": st["spec_string"],
            "knobs_changed": json.dumps(st["knobs_changed"], sort_keys=True),
            "target_delivered": primary["target_delivered"],
            "wrong_rewrite": primary["wrong_rewrite"],
            "kept": primary["kept"],
            "negative_preserved": primary["negative_preserved"],
            "false_correction": primary["false_correction"],
            "total_rows": primary["total_rows"],
            "mechanism_not_active": ",".join(failed_mechanisms),
            "activation_trace": trace,
            "replay_command": replay,
            "debug_replay_command": debug_replay,
        })
        for skey, raw in sorted(st.get("outcomes", {}).items()):
            scope, lang, split = skey.split("|")
            for outcome, rows in sorted(raw.items()):
                outcome_rows.append({
                    "state_id": st["id"],
                    "baseline": st["baseline"],
                    "scope": scope,
                    "lang": lang,
                    "split": split,
                    "metric": f"outcome_{outcome}",
                    "value": rows,
                })
        for skey, vals in sorted(st.get("derived", {}).items()):
            scope, lang, split = skey.split("|")
            for metric, value in sorted(vals.items()):
                outcome_rows.append({
                    "state_id": st["id"],
                    "baseline": st["baseline"],
                    "scope": scope,
                    "lang": lang,
                    "split": split,
                    "metric": metric,
                    "value": value,
                })
        for key, count in sorted(st.get("activation", {}).items()):
            parts = key.split("|")
            if len(parts) == 5:
                activation_rows.append({
                    "state_id": st["id"],
                    "baseline": st["baseline"],
                    "scope": parts[0],
                    "lang": parts[1],
                    "split": parts[2],
                    "mechanism": parts[3],
                    "state": parts[4],
                    "count": count,
                })
        for key, count in sorted(st.get("gates", {}).items()):
            parts = key.split("|")
            if len(parts) == 4:
                gating_rows.append({
                    "state_id": st["id"],
                    "baseline": st["baseline"],
                    "scope": parts[0],
                    "lang": parts[1],
                    "dimension": parts[2],
                    "bucket": parts[3],
                    "count": count,
                })
        for key, count in sorted(st.get("crosses", {}).items()):
            parts = key.split("|")
            if len(parts) == 5:
                cross_rows.append({
                    "state_id": st["id"],
                    "baseline": st["baseline"],
                    "scope": parts[0],
                    "lang": parts[1],
                    "dimension": parts[2],
                    "a": parts[3],
                    "b": parts[4],
                    "count": count,
                })
    effect_rows = [{k: v for k, v in row.items() if k != "internal"} for row in effects]
    interaction_rows = [{k: v for k, v in row.items() if k != "internal"} for row in interactions]
    invariant_rows = [{k: v for k, v in row.items() if k != "internal"} for row in invariants]
    return {
        "states": state_rows,
        "outcomes": outcome_rows,
        "activation": activation_rows,
        "gating": gating_rows,
        "crosses": cross_rows,
        "effects": effect_rows,
        "interactions": interaction_rows,
        "stepwise": stepwise,
        "invariants": invariant_rows,
        "pareto": pareto_rows,
        "conflicts": conflict_rows,
    }


def _svg_header(width: int, height: int, title: str) -> str:
    return (
        f'<svg width="{width}" height="{height}" '
        f'viewBox="0 0 {width} {height}" role="img" aria-label="{xml_escape(title)}">'
        f'<rect width="{width}" height="{height}" fill="#ffffff"/>'
        f'<text x="16" y="24" font-family="system-ui,sans-serif" font-size="16" font-weight="600" fill="#111827">{xml_escape(title)}</text>'
    )


def _metric_primary_delta(state: Dict[str, Any], base_state: Optional[Dict[str, Any]], metric: str) -> int:
    if base_state is None:
        return 0
    return primary_metrics(state).get(metric, 0) - primary_metrics(base_state).get(metric, 0)


def render_tornado_svg(states: List[Dict[str, Any]], baselines: Dict[str, Dict[str, str]], metric: str = "target_delivered") -> str:
    base_by_id: Dict[str, Dict[str, Any]] = {}
    for st in states:
        if st.get("status") == "ok" and not st.get("knobs_changed"):
            base_by_id.setdefault(st["baseline"], st)
    rows: List[Tuple[str, int, int]] = []
    for st in sorted(states, key=lambda s: s.get("order", 0)):
        if st.get("status") != "ok" or len(st.get("knobs_changed", {})) != 1:
            continue
        base = base_by_id.get(st["baseline"])
        if base is None:
            continue
        knob, level = next(iter(st["knobs_changed"].items()))
        delta = _metric_primary_delta(st, base, metric)
        rows.append((f"{st['baseline']}:{knob}={level}", delta, st.get("order", 0)))
    rows.sort(key=lambda r: (-abs(r[1]), r[2]))
    rows = rows[:24]
    width = 960
    row_h = 24
    height = max(120, 64 + row_h * len(rows))
    parts = [_svg_header(width, height, f"Main effects ({metric}) vs baseline: OFAT levels")]
    if not rows:
        parts.append('<text x="16" y="64" font-family="system-ui,sans-serif" font-size="13" fill="#6b7280">no OFAT states</text>')
    max_abs = max([abs(r[1]) for r in rows] or [1])
    center = 520
    scale = 330.0 / float(max_abs)
    for i, (label, delta, _order) in enumerate(rows):
        y = 48 + i * row_h
        bar_w = abs(delta) * scale
        color = "#16a34a" if delta > 0 else ("#dc2626" if delta < 0 else "#9ca3af")
        x = center if delta >= 0 else center - bar_w
        parts.append(f'<text x="16" y="{y + 15}" font-family="system-ui,sans-serif" font-size="11" fill="#111827">{xml_escape(label[:58])}</text>')
        parts.append(f'<rect x="{x:.1f}" y="{y + 3}" width="{bar_w:.1f}" height="15" fill="{color}" opacity="0.85"/>')
        tx = center + 4 if delta >= 0 else center - bar_w - 42
        parts.append(f'<text x="{tx:.1f}" y="{y + 15}" font-family="monospace" font-size="11" fill="#111827">{delta:+d}</text>')
    parts.append(f'<line x1="{center}" y1="34" x2="{center}" y2="{height - 12}" stroke="#6b7280" stroke-width="1"/>')
    parts.append("</svg>")
    return "".join(parts)


def render_heatmap_svg(states: List[Dict[str, Any]], registry: Dict[str, Dict[str, Any]], baseline: str, x_knob: str, y_knob: str, x_levels: List[str], y_levels: List[str], metric: str = "target_delivered") -> str:
    base = None
    grid: Dict[Tuple[str, str], Dict[str, Any]] = {}
    for st in states:
        if st.get("status") != "ok" or st["baseline"] != baseline:
            continue
        if not st.get("knobs_changed"):
            base = st
        gx = st.get("grid_x")
        gy = st.get("grid_y")
        if gx != x_knob or gy != y_knob:
            continue
        if len(st.get("knobs_changed", {})) > 2:
            continue
        assignments = st.get("assignments", {})
        xv = assignments.get(x_knob, canonical_default(registry, x_knob))
        yv = assignments.get(y_knob, canonical_default(registry, y_knob))
        grid[(xv, yv)] = st
    width = max(420, 180 + 120 * len(x_levels))
    height = max(260, 150 + 54 * len(y_levels))
    parts = [_svg_header(width, height, f"Interaction heatmap {x_knob} x {y_knob} ({metric} delta, {baseline})")]
    base_val = primary_metrics(base).get(metric, 0) if base else 0
    max_abs = 1
    values: Dict[Tuple[str, str], int] = {}
    for xv in x_levels:
        for yv in y_levels:
            st = grid.get((xv, yv))
            if st is None:
                continue
            d = primary_metrics(st).get(metric, 0) - base_val
            values[(xv, yv)] = d
            max_abs = max(max_abs, abs(d))
    for xi, xv in enumerate(x_levels):
        x = 160 + xi * 120
        parts.append(f'<text x="{x + 50}" y="50" text-anchor="middle" font-family="monospace" font-size="11" fill="#111827">{xml_escape(xv)}</text>')
    for yi, yv in enumerate(y_levels):
        y = 60 + yi * 54
        parts.append(f'<text x="152" y="{y + 30}" text-anchor="end" font-family="monospace" font-size="11" fill="#111827">{xml_escape(yv)}</text>')
        for xi, xv in enumerate(x_levels):
            x = 160 + xi * 120
            if (xv, yv) in values:
                d = values[(xv, yv)]
                t = 0.5 + 0.5 * (float(d) / float(max_abs))
                if d >= 0:
                    color = f"rgb({int(255 - 100 * t)},{int(255 - 10 * t)},{int(255 - 100 * t)})"
                else:
                    color = f"rgb({int(255 - 10 * (1 - t))},{int(255 - 110 * (1 - t))},{int(255 - 110 * (1 - t))})"
                    color = f"rgb({int(255 - 110 * (1 - t))},{int(255 - 140 * (1 - t))},{int(255 - 140 * (1 - t))})"
                parts.append(f'<rect x="{x}" y="{y}" width="100" height="42" fill="{color}" stroke="#e5e7eb"/>')
                parts.append(f'<text x="{x + 50}" y="{y + 26}" text-anchor="middle" font-family="monospace" font-size="12" fill="#111827">{d:+d}</text>')
            else:
                parts.append(f'<rect x="{x}" y="{y}" width="100" height="42" fill="#f3f4f6" stroke="#e5e7eb"/>')
                parts.append(f'<text x="{x + 50}" y="{y + 26}" text-anchor="middle" font-family="system-ui,sans-serif" font-size="10" fill="#6b7280">n/a</text>')
    parts.append("</svg>")
    return "".join(parts)


def render_conflict_svg(conflicts: List[Dict[str, Any]]) -> str:
    rows = conflicts[:28]
    width, height = 1000, max(140, 70 + 26 * len(rows))
    parts = [_svg_header(width, height, "Interaction and mode-conflict matrix (counts-only contrasts)")]
    parts.append('<text x="16" y="44" font-family="system-ui,sans-serif" font-size="10" fill="#374151">type / baseline / item / classification</text>')
    parts.append('<text x="650" y="44" font-family="system-ui,sans-serif" font-size="10" fill="#374151">d_target</text>')
    parts.append('<text x="760" y="44" font-family="system-ui,sans-serif" font-size="10" fill="#374151">d_wrong</text>')
    parts.append('<text x="870" y="44" font-family="system-ui,sans-serif" font-size="10" fill="#374151">d_false</text>')
    color_map = {
        "synergy": "#dcfce7",
        "conflict": "#fee2e2",
        "tradeoff_interaction": "#fef3c7",
        "exclusive": "#ede9fe",
        "incompatible": "#fecaca",
        "activation_not_active": "#fef3c7",
        "neutral": "#f3f4f6",
    }
    for i, row in enumerate(rows):
        y = 52 + i * 26
        cls = str(row.get("classification", "neutral"))
        fill = color_map.get(cls, "#f3f4f6")
        label = f"{row.get('conflict_type', '')} | {row.get('baseline', '')} | {row.get('item', '')}"
        parts.append(f'<rect x="16" y="{y}" width="968" height="22" fill="{fill}" opacity="0.75"/>')
        parts.append(f'<text x="22" y="{y + 15}" font-family="system-ui,sans-serif" font-size="10" fill="#111827">{xml_escape(label[:118])}</text>')
        parts.append(f'<text x="650" y="{y + 15}" font-family="monospace" font-size="10" fill="#111827">{int(row.get("interaction_target", 0)):+d}</text>')
        parts.append(f'<text x="760" y="{y + 15}" font-family="monospace" font-size="10" fill="#111827">{int(row.get("interaction_wrong", 0)):+d}</text>')
        parts.append(f'<text x="870" y="{y + 15}" font-family="monospace" font-size="10" fill="#111827">{int(row.get("interaction_false", 0)):+d}</text>')
    parts.append("</svg>")
    return "".join(parts)


def render_ablation_svg(states: List[Dict[str, Any]], chain: Dict[str, Any], metric: str = "target_delivered") -> str:
    by_id = {st["id"]: st for st in states if st.get("status") == "ok"}
    baseline = chain.get("baseline", "")
    base = None
    for st in states:
        if st.get("status") == "ok" and st["baseline"] == baseline and not st.get("knobs_changed"):
            base = st
            break
    steps: List[Tuple[str, Dict[str, Any]]] = []
    for entry in chain.get("steps", []):
        sid = entry.get("state_id")
        if sid in by_id:
            label = entry.get("added_guard") or entry.get("label") or f"step{entry.get('step', 0)}"
            steps.append((str(label), by_id[sid]))
    width = max(720, 100 + 110 * max(1, len(steps)))
    height = 360
    parts = [_svg_header(width, height, f"Guard ablation add-back ({baseline}): cumulative delta {metric} and wrong_rewrite")]
    if not steps or base is None:
        parts.append('<text x="16" y="64" font-family="system-ui,sans-serif" font-size="13" fill="#6b7280">no chain states</text>')
        parts.append("</svg>")
        return "".join(parts)
    base_target = primary_metrics(base)["target_delivered"]
    base_wrong = primary_metrics(base)["wrong_rewrite"]
    deltas = []
    for label, st in steps:
        pm = primary_metrics(st)
        deltas.append((label, pm["target_delivered"] - base_target, pm["wrong_rewrite"] - base_wrong))
    max_abs = max([abs(d[1]) for d in deltas] + [abs(d[2]) for d in deltas] + [1])
    zero_y = 190
    scale = 110.0 / float(max_abs)
    for i, (label, dt, dw) in enumerate(deltas):
        x = 40 + i * 110
        # target bar
        h1 = abs(dt) * scale
        y1 = zero_y - h1 if dt >= 0 else zero_y
        parts.append(f'<rect x="{x}" y="{y1:.1f}" width="38" height="{h1:.1f}" fill="#16a34a" opacity="0.85"/>')
        # wrong bar
        h2 = abs(dw) * scale
        y2 = zero_y - h2 if dw >= 0 else zero_y
        parts.append(f'<rect x="{x + 42}" y="{y2:.1f}" width="38" height="{h2:.1f}" fill="#dc2626" opacity="0.85"/>')
        parts.append(f'<text x="{x + 40}" y="{zero_y + 12}" text-anchor="middle" font-family="monospace" font-size="10" fill="#111827">{dt:+d}/{dw:+d}</text>')
        parts.append(f'<text x="{x + 40}" y="{zero_y + 28}" text-anchor="middle" font-family="system-ui,sans-serif" font-size="9" fill="#374151">{xml_escape(label[:16])}</text>')
    parts.append(f'<line x1="20" y1="{zero_y}" x2="{width - 20}" y2="{zero_y}" stroke="#6b7280" stroke-width="1"/>')
    parts.append(f'<text x="24" y="{height - 12}" font-family="system-ui,sans-serif" font-size="10" fill="#374151">green = target_delivered delta vs baseline, red = wrong_rewrite delta</text>')
    parts.append("</svg>")
    return "".join(parts)


def render_tradeoff_svg(states: List[Dict[str, Any]], baselines: Dict[str, Dict[str, str]], pareto_rows: Optional[List[Dict[str, Any]]] = None) -> str:
    ok = [st for st in states if st.get("status") == "ok"]
    frontier = {row["state_id"] for row in (pareto_rows or []) if row.get("pareto_frontier")}
    width, height = 760, 440
    parts = [_svg_header(width, height, "Tradeoff scatter: target_delivered vs wrong_rewrite + false_correction (devval); ring = Pareto frontier")]
    if not ok:
        parts.append("</svg>")
        return "".join(parts)
    points = []
    for st in ok:
        pm = primary_metrics(st)
        x = pm["target_delivered"]
        y = pm["wrong_rewrite"] + pm["false_correction"]
        points.append((x, y, st))
    xs = [p[0] for p in points]
    ys = [p[1] for p in points]
    xmin, xmax = min(xs), max(xs)
    ymin, ymax = min(ys), max(ys)
    if xmax == xmin:
        xmax += 1
    if ymax == ymin:
        ymax += 1
    plot_x, plot_y, plot_w, plot_h = 70, 50, 640, 300
    colors = ["#2563eb", "#dc2626", "#16a34a", "#9333ea", "#ea580c"]
    bnames = list(baselines.keys())
    for i, (x, y, st) in enumerate(points):
        px = plot_x + (x - xmin) / float(xmax - xmin) * plot_w
        py = plot_y + plot_h - (y - ymin) / float(ymax - ymin) * plot_h
        color = colors[bnames.index(st["baseline"]) % len(colors)] if st["baseline"] in bnames else "#374151"
        r = 5 if st.get("knobs_changed") else 7
        on_front = st["id"] in frontier
        parts.append(f'<circle cx="{px:.1f}" cy="{py:.1f}" r="{r}" fill="{color}" opacity="0.75"><title>{xml_escape(st["id"])} {xml_escape(st.get("label", ""))} target={x} wrong+false={y}</title></circle>')
        if on_front:
            parts.append(f'<circle cx="{px:.1f}" cy="{py:.1f}" r="{r + 4}" fill="none" stroke="#111827" stroke-width="2"/>')
            parts.append(f'<text x="{px + 8:.1f}" y="{py - 7:.1f}" font-family="monospace" font-size="9" fill="#111827">{xml_escape(st["id"])}</text>')
    for i, bname in enumerate(bnames):
        lx = 70 + i * 170
        color = colors[i % len(colors)]
        parts.append(f'<circle cx="{lx}" cy="{plot_y + plot_h + 46}" r="5" fill="{color}"/>')
        parts.append(f'<text x="{lx + 12}" y="{plot_y + plot_h + 50}" font-family="system-ui,sans-serif" font-size="10" fill="#111827">{xml_escape(bname)}</text>')
    parts.append(f'<line x1="{plot_x}" y1="{plot_y + plot_h}" x2="{plot_x + plot_w}" y2="{plot_y + plot_h}" stroke="#6b7280"/>')
    parts.append(f'<line x1="{plot_x}" y1="{plot_y}" x2="{plot_x}" y2="{plot_y + plot_h}" stroke="#6b7280"/>')
    parts.append(f'<text x="{plot_x + plot_w / 2}" y="{height - 24}" text-anchor="middle" font-family="system-ui,sans-serif" font-size="12" fill="#111827">target_delivered</text>')
    parts.append(f'<text x="16" y="{plot_y + plot_h / 2}" text-anchor="middle" font-family="system-ui,sans-serif" font-size="12" fill="#111827" transform="rotate(-90 16 {plot_y + plot_h / 2})">wrong_rewrite + false_correction</text>')
    parts.append(f'<text x="{plot_x}" y="{height - 44}" font-family="monospace" font-size="10" fill="#374151">x: {xmin}..{xmax} y: {ymin}..{ymax}</text>')
    parts.append("</svg>")
    return "".join(parts)


def render_activation_svg(states: List[Dict[str, Any]]) -> str:
    mechanisms: Dict[str, Dict[str, int]] = {}
    for st in states:
        for entry in st.get("activation_status", []):
            mech = entry["mechanism"]
            bucket = mechanisms.setdefault(mech, {"ACTIVE": 0, "MECHANISM_NOT_ACTIVE": 0, "NOT_APPLICABLE": 0, "NO_OBSERVED_BLOCKS": 0})
            bucket[entry["status"]] = bucket.get(entry["status"], 0) + 1
    items = sorted(mechanisms.items(), key=lambda kv: kv[0])
    width = 900
    height = max(160, 70 + 28 * len(items))
    parts = [_svg_header(width, height, "Activation coverage by mechanism across generated states")]
    for i, (mech, counts) in enumerate(items):
        y = 48 + i * 28
        parts.append(f'<text x="16" y="{y + 14}" font-family="system-ui,sans-serif" font-size="11" fill="#111827">{xml_escape(mech)}</text>')
        x = 170
        total = sum(counts.values()) or 1
        for key, color in (("ACTIVE", "#16a34a"), ("MECHANISM_NOT_ACTIVE", "#dc2626"), ("NO_OBSERVED_BLOCKS", "#f59e0b"), ("NOT_APPLICABLE", "#d1d5db")):
            w = 600.0 * counts.get(key, 0) / float(total)
            if w > 0:
                parts.append(f'<rect x="{x:.1f}" y="{y}" width="{w:.1f}" height="18" fill="{color}" opacity="0.85"/>')
            x += w
        parts.append(f'<text x="780" y="{y + 13}" font-family="monospace" font-size="10" fill="#111827">A={counts.get("ACTIVE", 0)} N={counts.get("MECHANISM_NOT_ACTIVE", 0)}</text>')
    parts.append("</svg>")
    return "".join(parts)


def build_dashboard_html(
    registry: Dict[str, Dict[str, Any]],
    states: List[Dict[str, Any]],
    summary_md: str,
    charts: Dict[str, str],
    gen_summary: Dict[str, Any],
) -> str:
    payload_states = []
    for st in states:
        payload_states.append({
            "id": st["id"],
            "label": st.get("label", ""),
            "baseline": st["baseline"],
            "plan": st.get("plan", ""),
            "plan_refs": st.get("plan_refs", []),
            "status": st.get("status", ""),
            "error": st.get("error", ""),
            "wall_ms": st.get("wall_ms", 0),
            "spec": st["spec_string"],
            "assignments": st["assignments"],
            "knobs_changed": st["knobs_changed"],
            "effective_state": st.get("effective_state", {}),
            "compatibility": st.get("compatibility", {}),
            "replay_command": state_replay_commands(st)[0],
            "debug_replay_command": state_replay_commands(st)[1],
            "primary": primary_metrics(st) if st.get("status") == "ok" else {},
            "derived": st.get("derived", {}),
            "activation_status": st.get("activation_status", []),
            "activation": st.get("activation", {}),
            "gates": st.get("gates", {}),
        })
    payload = {
        "states": payload_states,
        "registry": registry,
        "charts": charts,
        "generation": gen_summary,
    }
    data_json = json.dumps(payload, ensure_ascii=False, sort_keys=True).replace("</", "<\\/")
    html = f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>betterkb autocorrect tuning dashboard</title>
<style>
body {{ font-family: system-ui, sans-serif; margin: 0; padding: 18px; color: #111827; background: #f9fafb; }}
h1 {{ font-size: 20px; margin: 0 0 6px; }}
h2 {{ font-size: 15px; margin: 18px 0 8px; }}
.card {{ background: #fff; border: 1px solid #e5e7eb; border-radius: 8px; padding: 12px; margin-bottom: 14px; }}
.row {{ display: flex; gap: 14px; flex-wrap: wrap; align-items: flex-start; }}
.col {{ flex: 1 1 320px; min-width: 280px; }}
select, input {{ font: inherit; padding: 4px 6px; border: 1px solid #d1d5db; border-radius: 5px; }}
table {{ border-collapse: collapse; font-size: 12px; width: 100%; }}
td, th {{ border-bottom: 1px solid #e5e7eb; padding: 4px 6px; text-align: left; }}
th {{ background: #f3f4f6; }}
.metric {{ display: inline-block; margin: 4px 10px 4px 0; padding: 6px 10px; background: #f3f4f6; border-radius: 6px; font-size: 13px; }}
.metric b {{ font-size: 15px; }}
.mono {{ font-family: ui-monospace, monospace; font-size: 11px; word-break: break-all; }}
.knob {{ display: inline-block; margin: 4px 8px 4px 0; font-size: 11px; }}
.note {{ color: #4b5563; font-size: 12px; }}
.badge {{ display: inline-block; padding: 1px 6px; border-radius: 4px; font-size: 11px; }}
.ok {{ background: #dcfce7; color: #166534; }}
.bad {{ background: #fee2e2; color: #991b1b; }}
.warn {{ background: #fef3c7; color: #92400e; }}
svg {{ max-width: 100%; height: auto; }}
.chart svg {{ border: 1px solid #e5e7eb; border-radius: 6px; background: #fff; }}
</style>
</head>
<body>
<h1>betterkb autocorrect tuning dashboard</h1>
<div class="note">Precomputed counts-only matrix. No raw typed, expected or candidate text. Selected state prints a reproducible eval external command; no live engine runs on this page.</div>
<div class="card">
  <div class="row">
    <div class="col">
      <label>State <select id="stateSelect"></select></label>
      <div class="note" id="stateMeta"></div>
    </div>
    <div class="col">
      <label>Filter plan/baseline <input id="filterText" placeholder="substring filter" /></label>
      <div class="note">Knob selectors below show the precomputed state matching the selected knobs (or nearest matches).</div>
    </div>
  </div>
</div>
<div class="row">
  <div class="col card">
    <h2>Outcome metrics (devval summed)</h2>
    <div id="metrics"></div>
    <h2>Reproducible command</h2>
    <div class="mono" id="repro"></div>
    <h2>Knobs</h2>
    <div id="knobControls"></div>
    <div class="note" id="matchNote"></div>
  </div>
  <div class="col card">
    <h2>Activation</h2>
    <div id="activation"></div>
  </div>
</div>
<div class="card">
  <h2>Charts</h2>
  <div class="chart" id="chartTornado"></div>
  <div class="chart" id="chartAblation"></div>
  <div class="chart" id="chartHeatmaps"></div>
  <div class="chart" id="chartTradeoff"></div>
  <div class="chart" id="chartInteraction"></div>
  <div class="chart" id="chartActivation"></div>
</div>
<div class="card">
  <h2>Summary</h2>
  <pre class="mono" id="summaryText"></pre>
</div>
<script id="matrix-data" type="application/json">{data_json}</script>
<script>
(function() {{
  const DATA = JSON.parse(document.getElementById('matrix-data').textContent);
  const states = DATA.states;
  const registry = DATA.registry;
  const select = document.getElementById('stateSelect');
  const filterText = document.getElementById('filterText');
  let currentId = (states[0] && states[0].id) || '';
  function escapeHtml(s) {{ return String(s).replace(/[&<>]/g, c => ({{'&':'&amp;','<':'&lt;','>':'&gt;'}}[c])); }}
  function buildOptions() {{
    const filter = filterText.value.trim().toLowerCase();
    select.innerHTML = '';
    for (const st of states) {{
      const hay = (st.id + ' ' + st.label + ' ' + st.baseline + ' ' + st.plan + ' ' + st.spec).toLowerCase();
      if (filter && !hay.includes(filter)) continue;
      const opt = document.createElement('option');
      opt.value = st.id;
      opt.textContent = st.id + ' | ' + st.baseline + ' | ' + (st.label || st.spec);
      select.appendChild(opt);
    }}
    if (!Array.from(select.options).some(o => o.value === currentId) && select.options.length) {{
      currentId = select.options[0].value;
    }}
    select.value = currentId;
    render();
  }}
  function stateById(id) {{ return states.find(s => s.id === id); }}
  function render() {{
    const st = stateById(currentId);
    if (!st) return;
    document.getElementById('stateMeta').textContent = st.status + ' | plan=' + st.plan + ' | baseline=' + st.baseline + ' | wall_ms=' + st.wall_ms + (st.compatibility && st.compatibility.status ? ' | compatibility=' + st.compatibility.status : '') + (st.error ? ' | ' + st.error : '');
    const primary = st.primary || {{}};
    document.getElementById('metrics').innerHTML = ['target_delivered','wrong_rewrite','kept','negative_preserved','false_correction','total_rows'].map(k =>
      '<span class="metric">' + k + ': <b>' + (primary[k] !== undefined ? primary[k] : 'n/a') + '</b></span>').join('');
    document.getElementById('repro').textContent = st.replay_command + ' | DEBUG: ' + st.debug_replay_command;
    const act = st.activation_status || [];
    document.getElementById('activation').innerHTML = '<table><tr><th>mechanism</th><th>status</th><th>count</th><th>reason</th></tr>' +
      act.map(a => '<tr><td>' + escapeHtml(a.mechanism) + '</td><td><span class="badge ' + (a.status === 'ACTIVE' ? 'ok' : (a.status === 'MECHANISM_NOT_ACTIVE' ? 'bad' : 'warn')) + '">' + escapeHtml(a.status) + '</span></td><td>' + a.activation_count + '</td><td>' + escapeHtml(a.reason) + '</td></tr>').join('') + '</table>';
    const controls = document.getElementById('knobControls');
    const knobNames = Array.from(new Set(states.flatMap(s => Object.keys(s.knobs_changed || {{}}))));
    controls.innerHTML = '';
    for (const knob of knobNames) {{
      const meta = registry[knob] || {{kind:'str'}};
      const wrap = document.createElement('span');
      wrap.className = 'knob';
      const label = document.createElement('label');
      label.textContent = knob + ' ';
      const input = document.createElement('input');
      input.dataset.knob = knob;
      if (meta.kind === 'bool' || meta.kind === 'enum') {{
        const sel = document.createElement('select');
        const levels = meta.kind === 'bool' ? ['off','on'] : String(meta.levels || '').split(',').filter(Boolean);
        for (const lv of levels) {{
          const opt = document.createElement('option');
          opt.value = lv; opt.textContent = lv;
          sel.appendChild(opt);
        }}
        sel.dataset.knob = knob;
        const cur = (st.knobs_changed || {{}})[knob];
        if (cur !== undefined) sel.value = cur;
        sel.addEventListener('change', onKnobChange);
        wrap.appendChild(label); wrap.appendChild(sel);
      }} else {{
        input.type = 'number';
        if (meta.min !== '') input.min = meta.min;
        if (meta.max !== '') input.max = meta.max;
        if (meta.step !== '') input.step = meta.step;
        const cur = (st.knobs_changed || {{}})[knob];
        if (cur !== undefined) input.value = cur;
        input.addEventListener('change', onKnobChange);
        wrap.appendChild(label); wrap.appendChild(input);
      }}
      controls.appendChild(wrap);
    }}
    const charts = DATA.charts || {{}};
    document.getElementById('chartTornado').innerHTML = charts.tornado || '';
    document.getElementById('chartAblation').innerHTML = Object.keys(charts).filter(k => k.startsWith('ablation_')).map(k => charts[k]).join('') || '';
    document.getElementById('chartHeatmaps').innerHTML = Object.keys(charts).filter(k => k.startsWith('heatmap_')).map(k => charts[k]).join('') || '';
    document.getElementById('chartTradeoff').innerHTML = charts.tradeoff || '';
    document.getElementById('chartInteraction').innerHTML = charts.interaction_conflicts || '';
    document.getElementById('chartActivation').innerHTML = charts.activation || '';
    let match = states.find(s => {{
      const ch = s.knobs_changed || {{}};
      for (const el of controls.querySelectorAll('[data-knob]')) {{
        const knob = el.dataset.knob;
        if (ch[knob] !== undefined && String(ch[knob]) !== String(el.value)) return false;
      }}
      return true;
    }});
    document.getElementById('matchNote').textContent = match ? ('Precomputed match: ' + match.id + ' — ' + match.spec) : 'No exact precomputed state for these knob values; choose a listed state or add the state to a new matrix spec.';
    if (match && match.id !== currentId) {{
      currentId = match.id;
      select.value = currentId;
    }}
  }}
  function onKnobChange() {{ render(); }}
  select.addEventListener('change', () => {{ currentId = select.value; render(); }});
  filterText.addEventListener('input', buildOptions);
  document.getElementById('summaryText').textContent = {json.dumps(summary_md)};
  buildOptions();
}})();
</script>
</body>
</html>
"""
    return html


def render_summary_md(
    spec: Dict[str, Any],
    states: List[Dict[str, Any]],
    gen_summary: Dict[str, Any],
    effects: List[Dict[str, Any]],
    interactions: List[Dict[str, Any]],
    stepwise: List[Dict[str, Any]],
    winners: List[Dict[str, Any]],
    invariants: List[Dict[str, Any]],
    baselines: Dict[str, Dict[str, str]],
    pareto_rows: List[Dict[str, Any]],
    conflict_rows: List[Dict[str, Any]],
    registry: Dict[str, Dict[str, Any]],
    provenance: Optional[Dict[str, Any]] = None,
) -> str:
    lines: List[str] = []
    lines.append("# Autocorrect combinatorial matrix summary")
    lines.append("")
    lines.append("Counts-only precomputed evaluation. This is an offline eval matrix, not a claim about live UI experience.")
    lines.append("")
    lines.append("## Generation")
    lines.append("")
    lines.append(f"- baselines: {', '.join(baselines.keys())}")
    lines.append(f"- states generated: {gen_summary['generated']} / requested {gen_summary['requested']} (budget={gen_summary['max_states']})")
    lines.append(f"- budget/invalid skipped: {gen_summary['skipped_budget_or_invalid']} (total skipped entries {gen_summary['skipped_total_entries']})")
    lines.append(f"- tap_sim profile: {gen_summary.get('tap_profile', 'none')} (synthetic tap rows only; not real-user proof)")
    lines.append(f"- replay classes: {format_replay_class_counts(replay_class_counts(registry))} (classification only; facts tape and replay are not implemented)")
    if gen_summary.get("partial"):
        lines.append(
            f"- coverage status: {gen_summary.get('status')} partial=true reason={gen_summary.get('partial_reason')}; "
            "results cover generated states only and are not exhaustive or a global optimum"
        )
    else:
        lines.append(
            f"- coverage status: {gen_summary.get('status')} partial=false; declared plans are complete, "
            "but the run is not exhaustive over the full knob space and is not a global optimum"
        )
    for skip in gen_summary.get("skipped", [])[:12]:
        lines.append(f"  - skipped reason={skip.get('reason')} baseline={skip.get('baseline')} spec={skip.get('spec', '')}")
    lines.append("")
    lines.append("## States and primary outcomes (devval summed across languages)")
    lines.append("")
    lines.append("| state | baseline | plan | status | target | wrong | kept | neg_preserved | false_corr | ms | activation_notes |")
    lines.append("|---|---|---|---|---:|---:|---:|---:|---:|---:|---|")
    for st in sorted(states, key=lambda s: s.get("order", 0)):
        pm = primary_metrics(st)
        inactive = [a["mechanism"] + ":" + a["reason"] for a in st.get("activation_status", []) if a.get("status") == "MECHANISM_NOT_ACTIVE"]
        note = ",".join(inactive[:4])
        lines.append(
            f"| {st['id']} {st.get('label', '')} | {st['baseline']} | {st.get('plan', '')} | {st.get('status', '')} | "
            f"{pm.get('target_delivered', 0)} | {pm.get('wrong_rewrite', 0)} | {pm.get('kept', 0)} | "
            f"{pm.get('negative_preserved', 0)} | {pm.get('false_correction', 0)} | {st.get('wall_ms', 0)} | {note} |"
        )
    lines.append("")
    # OFAT main effects on primary devval aggregated metrics
    lines.append("## OFAT main effects (devval summed metrics, state - baseline)")
    lines.append("")
    effect_map: Dict[Tuple[str, str, str], Dict[str, int]] = {}
    for row in effects:
        if row["kind"] != "ofat":
            continue
        metric = row["metric"].split("|")
        if len(metric) != 4 or metric[2] != "devval":
            continue
        key = (row["baseline"], row["knob"], row["level"])
        mname = metric[3]
        if mname not in DERIVED_METRICS:
            continue
        effect_map.setdefault(key, {})[mname] = effect_map.setdefault(key, {}).get(mname, 0) + int(row["delta"])
    lines.append("| baseline | knob | level | d_target | d_wrong | d_false | d_neg_preserved | d_kept |")
    lines.append("|---|---|---|---:|---:|---:|---:|---:|")
    for (b, knob, level), vals in sorted(effect_map.items()):
        lines.append(
            f"| {b} | {knob} | {level} | {vals.get('target_delivered', 0):+d} | {vals.get('wrong_rewrite', 0):+d} | "
            f"{vals.get('false_correction', 0):+d} | {vals.get('negative_preserved', 0):+d} | {vals.get('kept', 0):+d} |"
        )
    lines.append("")
    # Guard ablation tables: LOO and add-back per baseline
    lines.append("## Guard ablation: leave-one-out and incremental add-back")
    lines.append("")
    base_by_id = {st["id"]: st for st in states if st.get("status") == "ok"}
    for b in baselines:
        base = None
        for st in states:
            if st.get("status") == "ok" and st["baseline"] == b and not st.get("knobs_changed"):
                base = st
                break
        if base is None:
            continue
        bpm = primary_metrics(base)
        lines.append(f"### Baseline {b}")
        lines.append("")
        lines.append("Leave-one-guard-out (one guard off vs baseline):")
        lines.append("")
        lines.append("| state | guard_off | target | wrong | kept | neg_preserved | false_corr | d_target | d_wrong | d_false |")
        lines.append("|---|---|---:|---:|---:|---:|---:|---:|---:|---:|")
        for st in states:
            if st.get("status") != "ok" or st["baseline"] != b or not st.get("loo_guard"):
                continue
            pm = primary_metrics(st)
            lines.append(
                f"| {st['id']} | {st['loo_guard']} | {pm['target_delivered']} | {pm['wrong_rewrite']} | {pm['kept']} | "
                f"{pm['negative_preserved']} | {pm['false_correction']} | {pm['target_delivered'] - bpm['target_delivered']:+d} | "
                f"{pm['wrong_rewrite'] - bpm['wrong_rewrite']:+d} | {pm['false_correction'] - bpm['false_correction']:+d} |"
            )
        lines.append("")
        lines.append("Incremental add-back chain (all guards off -> add one guard at a time; final all-on equals baseline):")
        lines.append("")
        lines.append("| step | added_guard | state | target | wrong | d_target_vs_prev | d_wrong_vs_prev | target_delta_vs_baseline |")
        lines.append("|---:|---|---|---:|---:|---:|---:|---:|")
        for row in stepwise:
            if row["baseline"] != b:
                continue
            mk = row["metric"].split("|")
            if len(mk) != 4 or mk[2] != "devval":
                continue
            if mk[3] not in ("target_delivered", "wrong_rewrite"):
                continue
            # aggregate is printed in a separate compact table below
        chain_ids = sorted({row["chain_id"] for row in stepwise if row["baseline"] == b})
        for cid in chain_ids:
            steps_rows: Dict[int, Dict[str, Any]] = {}
            for row in stepwise:
                if row["chain_id"] != cid:
                    continue
                mk = row["metric"].split("|")
                if len(mk) != 4 or mk[2] != "devval":
                    continue
                if mk[3] != "target_delivered":
                    continue
                step = int(row["step"])
                entry = steps_rows.setdefault(step, {"step": step, "added": row.get("added_guard", ""), "to": row["to_state"], "dt": 0, "dw": 0})
                entry["dt"] += int(row["delta"])
            wrong_deltas: Dict[int, int] = {}
            for row in stepwise:
                if row["chain_id"] != cid:
                    continue
                mk = row["metric"].split("|")
                if len(mk) == 4 and mk[2] == "devval" and mk[3] == "wrong_rewrite":
                    wrong_deltas[int(row["step"])] = wrong_deltas.get(int(row["step"]), 0) + int(row["delta"])
            for step in sorted(steps_rows):
                entry = steps_rows[step]
                st = base_by_id.get(entry["to"])
                pm = primary_metrics(st) if st else {}
                lines.append(
                    f"| {step} | {entry['added']} | {entry['to']} | {pm.get('target_delivered', 0)} | {pm.get('wrong_rewrite', 0)} | "
                    f"{entry['dt']:+d} | {wrong_deltas.get(step, 0):+d} | {pm.get('target_delivered', 0) - bpm['target_delivered']:+d} |"
                )
        lines.append("")
    lines.append("## Top pairwise interaction contrasts (devval summed metrics)")
    lines.append("")
    inter_agg: Dict[Tuple[str, str, str, str, str], int] = {}
    for row in interactions:
        mk = row["metric"].split("|")
        if len(mk) != 4 or mk[2] != "devval" or mk[3] not in DERIVED_METRICS:
            continue
        key = (row["baseline"], row["knob_a"], row["level_a"], row["knob_b"], row["level_b"])
        inter_agg[(key, mk[3])] = inter_agg.get((key, mk[3]), 0) + int(row["interaction"])
    # regroup
    grouped: Dict[Tuple[str, str, str, str, str], Dict[str, int]] = {}
    for (key, metric), val in inter_agg.items():
        grouped.setdefault(key, {})[metric] = grouped.setdefault(key, {}).get(metric, 0) + val
    lines.append("| baseline | A | level_a | B | level_b | interaction_target | interaction_wrong | interaction_false |")
    lines.append("|---|---|---|---|---|---:|---:|---:|")
    ranked_inter = sorted(grouped.items(), key=lambda kv: (-abs(kv[1].get("target_delivered", 0)), str(kv[0])))
    for (b, ka, va, kb, vb), vals in ranked_inter[:20]:
        lines.append(
            f"| {b} | {ka} | {va} | {kb} | {vb} | {vals.get('target_delivered', 0):+d} | "
            f"{vals.get('wrong_rewrite', 0):+d} | {vals.get('false_correction', 0):+d} |"
        )
    lines.append("")
    lines.append("## Pareto frontier and tradeoff profiles (devval summed)")
    lines.append("")
    lines.append("No single winner is selected. Rows retain rejected and losing arms as default-off matrix data.")
    lines.append("Frontier/tradeoff rows are computed only over the generated states above; partial runs are not exhaustive or a global optimum.")
    lines.append("")
    lines.append("| baseline | state | profile | frontier | dominates_base | target | wrong | false | neg_preserved | ms | active_mech | better | worse |")
    lines.append("|---|---|---|---|---|---:|---:|---:|---:|---:|---:|---|---|")
    for row in pareto_rows:
        if row["profile"] == "dominated":
            continue
        lines.append(
            f"| {row['baseline']} | {row['state_id']} {row['label']} | {row['profile']} | {row['pareto_frontier']} | "
            f"{row['dominates_baseline']} | {row['target_delivered']} | {row['wrong_rewrite']} | {row['false_correction']} | "
            f"{row['negative_preserved']} | {row['wall_ms']} | {row['active_mechanisms']} | "
            f"{','.join(row['better_outcomes'])} | {','.join(row['worse_outcomes'])} |"
        )
    lines.append("")
    lines.append("## Conflict, exclusivity and incompatible-mode table")
    lines.append("")
    lines.append("| type | baseline | item | classification | interaction_target | interaction_wrong | interaction_false | reason |")
    lines.append("|---|---|---|---|---:|---:|---:|---|")
    for row in conflict_rows:
        lines.append(
            f"| {row['conflict_type']} | {row['baseline']} | {row['item']} | {row['classification']} | "
            f"{row['interaction_target']:+d} | {row['interaction_wrong']:+d} | {row['interaction_false']:+d} | {row['reason']} |"
        )
    lines.append("")
    lines.append("## Activation status summary")
    lines.append("")
    mech_stats: Dict[str, Dict[str, int]] = {}
    for st in states:
        for entry in st.get("activation_status", []):
            bucket = mech_stats.setdefault(entry["mechanism"], {})
            bucket[entry["status"]] = bucket.get(entry["status"], 0) + 1
    lines.append("| mechanism | ACTIVE | MECHANISM_NOT_ACTIVE | NOT_APPLICABLE | NO_OBSERVED_BLOCKS |")
    lines.append("|---|---:|---:|---:|---:|")
    for mech, counts in sorted(mech_stats.items()):
        lines.append(f"| {mech} | {counts.get('ACTIVE', 0)} | {counts.get('MECHANISM_NOT_ACTIVE', 0)} | {counts.get('NOT_APPLICABLE', 0)} | {counts.get('NO_OBSERVED_BLOCKS', 0)} |")
    lines.append("")
    lines.append("## Registry snapshot: arms, status and provenance")
    lines.append("")
    lines.append("| id | knob | kind | default | min | max | step | levels | status | replay_class | provenance |")
    lines.append("|---|---|---|---|---|---|---|---|---|---|---|")
    for name, meta in registry.items():
        lines.append(
            f"| {meta.get('id', 'knob.' + name)} | {name} | {meta.get('kind', '')} | {meta.get('default', '')} | "
            f"{meta.get('min', '')} | {meta.get('max', '')} | {meta.get('step', '')} | {meta.get('levels', '')} | "
            f"{meta.get('status', '')} | {knob_replay_class(name)} | {meta.get('provenance', '')} |"
        )
    lines.append("")
    prov = provenance or {}
    patches = prov.get("patches", [])
    if patches:
        lines.append("## Retired patch receipts (no dangling-object dependency)")
        lines.append("")
        lines.append("| id | lane | status | provenance | rows | activation |")
        lines.append("|---|---|---|---|---|---|")
        for patch in patches:
            if not isinstance(patch, dict):
                continue
            lines.append(
                f"| {patch.get('id', '')} | {patch.get('lane', '')} | {patch.get('status', '')} | "
                f"{patch.get('provenance', '')} | {patch.get('rows', '')} | {patch.get('activation', '')} |"
            )
        lines.append("")
    retired = prov.get("retired_arms", [])
    if retired:
        lines.append("## Retained non-matrix / report-only arms and provenance gaps")
        lines.append("")
        lines.append("| id | axis | default | levels | status | provenance | disposition |")
        lines.append("|---|---|---|---|---|---|---|")
        for arm in retired:
            if not isinstance(arm, dict):
                continue
            lines.append(
                f"| {arm.get('id', '')} | {arm.get('axis', '')} | {arm.get('default', '')} | "
                f"{arm.get('levels', '')} | {arm.get('status', '')} | {arm.get('provenance', '')} | {arm.get('disposition', '')} |"
            )
        lines.append("")
    return "\n".join(lines)


def build_charts(
    states: List[Dict[str, Any]],
    registry: Dict[str, Dict[str, Any]],
    baselines: Dict[str, Dict[str, str]],
    chains: List[Dict[str, Any]],
    pareto_rows: Optional[List[Dict[str, Any]]] = None,
    conflict_rows: Optional[List[Dict[str, Any]]] = None,
) -> Dict[str, str]:
    charts: Dict[str, str] = {}
    charts["tornado"] = render_tornado_svg(states, baselines, "target_delivered")
    for chain in chains:
        if chain.get("chain_id", "").endswith(":add_back"):
            key = "ablation_" + re.sub(r"[^a-zA-Z0-9_]+", "_", chain.get("baseline", "base"))
            charts[key] = render_ablation_svg(states, chain, "target_delivered")
    # discover 2D grid pairs from state metadata
    grid_pairs: List[Tuple[str, str]] = []
    for st in states:
        gx = st.get("grid_x")
        gy = st.get("grid_y")
        if gx and gy and (gx, gy) not in grid_pairs:
            grid_pairs.append((gx, gy))
    for idx, (x_knob, y_knob) in enumerate(grid_pairs[:2]):
        for bname in baselines:
            base = None
            xlevels: List[str] = []
            ylevels: List[str] = []
            for st in states:
                if st["baseline"] != bname:
                    continue
                if not st.get("knobs_changed"):
                    base = st
                if st.get("grid_x") == x_knob and st.get("grid_y") == y_knob:
                    assignments = st.get("assignments", {})
                    xv = assignments.get(x_knob, canonical_default(registry, x_knob))
                    yv = assignments.get(y_knob, canonical_default(registry, y_knob))
                    if xv not in xlevels:
                        xlevels.append(xv)
                    if yv not in ylevels:
                        ylevels.append(yv)
            if len(xlevels) >= 2 and len(ylevels) >= 2:
                key = f"heatmap_{idx}_{re.sub(r'[^a-zA-Z0-9_]+', '_', bname)}"
                charts[key] = render_heatmap_svg(states, registry, bname, x_knob, y_knob, xlevels, ylevels, "target_delivered")
    charts["tradeoff"] = render_tradeoff_svg(states, baselines, pareto_rows)
    charts["interaction_conflicts"] = render_conflict_svg(conflict_rows or [])
    charts["activation"] = render_activation_svg(states)
    return charts


def run_matrix(
    spec: Dict[str, Any],
    registry: Dict[str, Dict[str, Any]],
    binary: Optional[str],
    data_dir: Optional[str],
    out_dir: Path,
    cache_dir: Optional[Path],
    timeout_s: int,
    retries: int,
) -> Dict[str, Any]:
    tap_profile = normalize_tap_profile(spec.get("tap_profile", "none"))
    states, gen_summary = generate_states(spec, registry)
    gen_summary["tap_profile"] = tap_profile
    baselines, default_baseline = build_baselines(spec, registry)
    for st in states:
        state_tap = resolve_tap_profile(tap_profile, st["assignments"])
        st["tap_profile"] = state_tap
        st["compatibility"] = classify_compatibility(st, registry, state_tap)
        for key, default in (("status", ""), ("wall_ms", 0), ("error", ""), ("cached", False), ("effective_state", {}), ("outcomes", {}), ("derived", {}), ("activation", {}), ("gates", {}), ("crosses", {}), ("activation_status", [])):
            st.setdefault(key, default)
        if st["compatibility"].get("status") == "incompatible":
            st["status"] = "incompatible"
            st["error"] = ";".join(st["compatibility"].get("reasons", []))
            st["wall_ms"] = 0
            st["cached"] = False
            st["effective_state"] = {}
            st["outcomes"] = {}
            st["derived"] = {}
            st["activation"] = {}
            st["gates"] = {}
            st["crosses"] = {}
            st["activation_status"] = []
        elif binary is None or data_dir is None:
            st["status"] = "dry_run"
            st["error"] = ""
            st["wall_ms"] = 0
            st["cached"] = False
            st["effective_state"] = {}
            st["outcomes"] = {}
            st["derived"] = {}
            st["activation"] = {}
            st["gates"] = {}
            st["crosses"] = {}
            st["activation_status"] = []
    if binary is not None and data_dir is not None:
        for st in states:
            if st.get("status") == "incompatible":
                continue
            state_tap = st.get("tap_profile", tap_profile)
            result = run_state(binary, data_dir, st["assignments"], registry, timeout_s, retries, cache_dir, tap_profile=state_tap)
            for key in ("status", "error", "wall_ms", "attempts", "cached", "effective_state", "outcomes", "derived", "activation", "gates", "crosses", "spec_string"):
                if key in result:
                    st[key] = result[key]
            # effective state fallback to assignments when parse omitted state line
            if not st.get("effective_state"):
                eff = {}
                for knob in registry:
                    eff[knob] = st["assignments"].get(knob, canonical_default(registry, knob))
                eff["scoring"] = eff.get("scoring_mode", "legacy")
                eff["scoring_variant"] = eff.get("scoring_variant", "default")
                st["effective_state"] = eff
            st["compatibility"] = classify_compatibility(st, registry, state_tap)
            st["activation_status"] = evaluate_activation(st, state_tap) if st.get("status") == "ok" else []
    effects, interactions, stepwise, winners, invariants = compute_effects(states, registry, baselines)
    pareto_rows = compute_pareto(states, baselines)
    conflict_rows = compute_conflicts(states, interactions, baselines)
    provenance = load_provenance()
    summary_md = render_summary_md(spec, states, gen_summary, effects, interactions, stepwise, winners, invariants, baselines, pareto_rows, conflict_rows, registry, provenance)
    charts = build_charts(states, registry, baselines, gen_summary.get("chains", []), pareto_rows, conflict_rows)
    rows = build_output_rows(states, effects, interactions, stepwise, invariants, pareto_rows, conflict_rows)
    out_dir.mkdir(parents=True, exist_ok=True)
    write_csv(out_dir / "states.csv", rows["states"])
    write_tsv(out_dir / "states.tsv", rows["states"])
    write_csv(out_dir / "outcomes.csv", rows["outcomes"])
    write_csv(out_dir / "activation.csv", rows["activation"])
    write_csv(out_dir / "gating.csv", rows["gating"])
    write_csv(out_dir / "crosses.csv", rows["crosses"])
    write_csv(out_dir / "effects.csv", rows["effects"])
    write_csv(out_dir / "interactions.csv", rows["interactions"])
    write_csv(out_dir / "stepwise.csv", rows["stepwise"])
    write_csv(out_dir / "invariants.csv", rows["invariants"])
    write_csv(out_dir / "pareto.csv", rows["pareto"])
    write_csv(out_dir / "conflicts.csv", rows["conflicts"])
    arms_rows = enumerate_arms(registry, provenance)
    write_csv(out_dir / "arms.csv", arms_rows)
    for key, svg in charts.items():
        (out_dir / f"{key}.svg").write_text(svg, encoding="utf-8")
    (out_dir / "summary.md").write_text(summary_md, encoding="utf-8")
    html = build_dashboard_html(registry, states, summary_md, charts, gen_summary)
    (out_dir / "dashboard.html").write_text(html, encoding="utf-8")
    matrix = {
        "spec_name": spec.get("name", "matrix"),
        "baselines": baselines,
        "default_baseline": default_baseline,
        "registry": {
            name: {**meta, "replay_class": knob_replay_class(name)}
            for name, meta in registry.items()
        },
        "arms": arms_rows,
        "replay_class_counts": replay_class_counts(registry),
        "provenance": provenance,
        "generation": gen_summary,
        "tap_profile": tap_profile,
        "run_status": gen_summary.get("status", ""),
        "partial": gen_summary.get("partial", False),
        "partial_reason": gen_summary.get("partial_reason", ""),
        "exhaustive_over_knob_space": False,
        "global_optimum_claim": False,
        "states": [
            {k: v for k, v in st.items() if k not in ("effective_state",)}
            for st in states
        ],
        "effects": rows["effects"],
        "interactions": rows["interactions"],
        "stepwise": stepwise,
        "invariants": invariants,
        "pareto": rows["pareto"],
        "conflicts": rows["conflicts"],
        "winners_losers": [
            {"baseline": w["baseline"], "baseline_state_id": w["baseline_state_id"], "top": [{k: v for k, v in x.items() if k != "internal"} for x in w["top"]], "bottom": [{k: v for k, v in x.items() if k != "internal"} for x in w["bottom"]]}
            for w in winners
        ],
        "charts": sorted(charts.keys()),
    }
    (out_dir / "matrix.json").write_text(json.dumps(matrix, indent=2, sort_keys=True), encoding="utf-8")
    return matrix


def load_spec_file(path: Path) -> Dict[str, Any]:
    with open(path, "r", encoding="utf-8") as handle:
        spec = json.load(handle)
    if not isinstance(spec, dict):
        raise SpecError("spec must be a JSON object")
    return spec


def _run_self_test() -> int:
    registry = load_registry(DEFAULT_REGISTRY)
    assert "ctx_weight" in registry and registry["ctx_weight"]["kind"] == "f64"
    assert "morphology_guard" in registry and registry["morphology_guard"]["kind"] == "bool"
    assert canonical_value("ctx_weight", registry["ctx_weight"], 0.5) == "0.5"
    assert canonical_value("morphology_guard", registry["morphology_guard"], "off") == "off"
    try:
        canonical_value("ctx_weight", registry["ctx_weight"], 99)
        raise AssertionError("out of range accepted")
    except SpecError:
        pass
    try:
        normalize_assignments(registry, {"nope_knob": 1})
        raise AssertionError("unknown knob accepted")
    except SpecError:
        pass
    try:
        canonical_value("scoring_mode", registry["scoring_mode"], "nope")
        raise AssertionError("bad enum accepted")
    except SpecError:
        pass

    # replay classification contract: finite, deterministic, explicit, counts-only
    assert set(REPLAY_CLASSES) == {
        REPLAY_CLASS_REPLAYABLE,
        REPLAY_CLASS_REQUIRES_RECORD,
        REPLAY_CLASS_REQUIRES_SEPARATE_RUN,
        REPLAY_CLASS_CONTRACT_ARTIFACT,
        REPLAY_CLASS_UNKNOWN,
    }
    replay_groups = (_REPLAYABLE_KNOBS, _REQUIRES_RECORD_KNOBS, _REQUIRES_SEPARATE_RUN_KNOBS, _CONTRACT_ARTIFACT_KNOBS)
    assert sum(len(group) for group in replay_groups) == len(set().union(*replay_groups))
    assert set().union(*replay_groups) == set(registry.keys())
    first_classes = {name: knob_replay_class(name) for name in registry}
    second_classes = {name: knob_replay_class(name) for name in registry}
    assert first_classes == second_classes
    for knob_name, cls in first_classes.items():
        assert cls in REPLAY_CLASSES and cls != REPLAY_CLASS_UNKNOWN
        assert registry[knob_name].get("replay_class") == cls
    assert knob_replay_class("selftest_unknown_knob") == REPLAY_CLASS_UNKNOWN
    assert knob_replay_class("morphology_guard") == REPLAY_CLASS_REPLAYABLE
    assert knob_replay_class("threshold_oov") == REPLAY_CLASS_REPLAYABLE
    assert knob_replay_class("deep_on_empty") == REPLAY_CLASS_REQUIRES_RECORD
    assert knob_replay_class("tap_profile") == REPLAY_CLASS_REQUIRES_RECORD
    assert knob_replay_class("morph_variant") == REPLAY_CLASS_REQUIRES_RECORD
    assert knob_replay_class("context_source") == REPLAY_CLASS_REQUIRES_RECORD
    assert knob_replay_class("pool") == REPLAY_CLASS_REQUIRES_SEPARATE_RUN
    assert knob_replay_class("scoring_mode") == REPLAY_CLASS_REQUIRES_SEPARATE_RUN
    counts = replay_class_counts(registry)
    assert set(counts) == set(REPLAY_CLASSES)
    assert sum(counts.values()) == len(registry)
    assert counts[REPLAY_CLASS_UNKNOWN] == 0
    assert all(cls in REPLAY_CLASSES and isinstance(value, int) for cls, value in counts.items())
    assert json.loads(json.dumps(counts)) == counts
    replay_line = format_replay_class_counts(counts)
    replay_tokens = replay_line.split(" ")
    assert len(replay_tokens) == len(REPLAY_CLASSES)
    assert all(token.split("=")[0] in REPLAY_CLASSES and token.split("=")[1].isdigit() for token in replay_tokens)
    arms = enumerate_arms(registry, load_provenance())
    knob_arms = [a for a in arms if a["kind"] != "enum_level" and a["kind"] != "retired_or_external_arm"]
    assert {a["axis"] for a in knob_arms} == set(registry)
    assert all(a.get("replay_class") in REPLAY_CLASSES and a.get("replay_class") != REPLAY_CLASS_UNKNOWN for a in knob_arms)
    enum_arms = [a for a in arms if a["kind"] == "enum_level"]
    assert all(a.get("replay_class") == knob_replay_class(a["axis"]) for a in enum_arms)
    prov_doc = load_provenance()
    assert prov_doc.get("schema") == "betterkb-eval-matrix-provenance-v2"
    contract = prov_doc.get("replay_contract", {})
    assert contract.get("version") and isinstance(contract.get("classes"), dict)
    assert set(contract["classes"]) == set(REPLAY_CLASSES)
    assert all(isinstance(contract["classes"][cls], str) and contract["classes"][cls] for cls in REPLAY_CLASSES)

    spec = {
        "name": "selftest",
        "baselines": {
            "legacy": {"scoring_mode": "legacy"},
            "unified-default": {"scoring_mode": "unified", "scoring_variant": "default"},
        },
        "dimensions": {
            "ctx_weight": [0.55, 0.30],
            "spatial_weight": [0.20, 0.50],
            "morphology_guard": ["on", "off"],
        },
        "plans": [
            {"name": "ofat", "mode": "ofat", "baseline": "legacy"},
            {"name": "grid2d", "mode": "grid2d", "baseline": "legacy", "x_knob": "ctx_weight", "y_knob": "spatial_weight", "x_levels": [0.55, 0.30], "y_levels": [0.20, 0.50]},
            {"name": "ablate", "mode": "guard_ablation", "baseline": "all", "guards": ["morphology_guard", "phrase_guard"]},
            {"name": "step", "mode": "stepwise", "baseline": "legacy", "steps": [{"ctx_weight": 0.30}, {"spatial_weight": 0.50}]},
            {"name": "fact", "mode": "factorial", "baseline": "legacy", "max_states": 3},
        ],
        "max_states": 40,
    }
    states, gen = generate_states(spec, registry)
    ids = [st["id"] for st in states]
    assert ids == [f"s{i:03d}" for i in range(len(states))]
    assert gen["generated"] == len(states)
    assert gen["skipped_total_entries"] > 0
    assert any(s.get("reason") == "budget" for s in gen["skipped"]) or any(s.get("reason") == "factorial_summary" for s in gen["skipped"])
    # deterministic regeneration
    states2, _ = generate_states(spec, registry)
    assert [s["spec_string"] for s in states] == [s["spec_string"] for s in states2]
    selected_spec = {
        "name": "selftest-selected",
        "baselines": {"legacy": {"scoring_mode": "legacy"}},
        "max_states": 4,
        "plans": [
            {"name": "sel", "mode": "selected", "baseline": "legacy", "states": [{"ctx_weight": 0.5, "label": "custom-label"}]},
        ],
    }
    selected_states, _ = generate_states(selected_spec, registry)
    selected = [st for st in selected_states if st.get("label") == "custom-label"]
    assert len(selected) == 1
    assert selected[0]["assignments"] == {"scoring_mode": "legacy", "ctx_weight": "0.5"}
    # guard ablation includes loo and add-back chain
    assert any(st.get("loo_guard") == "morphology_guard" for st in states)
    assert any(st.get("ablation") == "all_off" for st in states)
    assert any(c["chain_id"].endswith(":add_back") for c in gen["chains"])
    # OFAT states include single changed knob
    ofat = [st for st in states if len(st["knobs_changed"]) == 1]
    assert len(ofat) >= 3
    # factorial budget skip reason present
    assert any(s.get("reason") == "factorial_summary" for s in gen["skipped"])

    fake_output = "\n".join([
        "autocorrect_experiment_state state=selftest scoring=unified variant=default pool=legacy decision=staged deep_on_empty=0 guard_preset=off params_override=1 context_mode=lift ctx_weight=0.3000 ctx_prob_floor=0.000000001 ctx_neg_floor=0.0000 ctx_aux_neutral=0 short_oov_keep_len=0 noctx_cost_min=0 noctx_len_max=0 shape_weight=0.2500 spatial_mode=normalized spatial_weight=0.5000 prior_rank_weight=1.1500 prior_log_weight=0.8500 prior_user_boost=0.2500 personal_cap=0.6500 personal_user_boost=0.4000 personal_learned_boost=0.3000 personal_next_boost=0.1500 multi_edit_penalty=0.1000 multi_edit_cap=0.3000 rival_margin_base=0.0500 rival_margin_known=0.0800 threshold_oov=0.2800 threshold_known=0.5000 class_scale=1.0000 typed_oov_prior=0.0000 deep_scan=1 known_weak_kept=1 verb_guard=1 ru_yo_fold=1 morphology_guard=0 guard_extra=1",
        "ext_candidate_score_audit_total lang=ru scope=typo split=devval family=all scoring=unified pool=legacy outcome=exact rows=10 accepted=10",
        "ext_candidate_score_audit_total lang=ru scope=typo split=devval family=all scoring=unified pool=legacy outcome=wrong rows=2 accepted=2",
        "ext_candidate_score_audit_total lang=ru scope=typo split=test family=all scoring=unified pool=legacy outcome=exact rows=999 accepted=999",
        "ext_candidate_score_audit_total lang=ru scope=negative split=devval family=all scoring=unified pool=legacy outcome=negative_safe rows=5 accepted=0",
        "ext_candidate_score_audit_total lang=ru scope=negative split=devval family=all scoring=unified pool=legacy outcome=negative_false_correction rows=1 accepted=1",
        "ext_activation_total lang=ru scope=typo split=devval scoring=unified pool=legacy mechanism=shape_status state=length_mismatch count=10",
        "ext_activation_total lang=ru scope=typo split=devval scoring=unified pool=legacy mechanism=shape state=not_active count=10",
        "ext_candidate_score_audit lang=ru scope=typo split=devval family=all scoring=unified pool=legacy outcome=exact dimension=gate_family bucket=accepted rows=10 accepted=10 count=3",
        "ext_candidate_score_audit_cross lang=ru scope=typo split=devval family=all scoring=unified pool=legacy outcome=exact dimension=gate_family_x_typed_length a=accepted b=len_6_7 count=2",
    ])
    parsed = parse_eval_output(fake_output)
    assert "parse_error" not in parsed
    assert parsed["derived"]["typo|ru|devval"]["target_delivered"] == 10
    assert parsed["derived"]["typo|ru|devval"]["wrong_rewrite"] == 2
    assert "typo|ru|test" not in parsed["derived"]
    assert parsed["derived"]["negative|ru|devval"]["false_correction"] == 1
    assert parsed["activation"]["typo|ru|devval|shape|not_active"] == 10
    assert parsed["gates"]["typo|ru|gate_family|accepted"] == 3
    assert parsed["crosses"]["typo|ru|gate_family_x_typed_length|accepted|len_6_7"] == 2
    assert "raw_secret" not in json.dumps(parsed)
    # activation MECHANISM_NOT_ACTIVE for shape without taps
    fake_state = {"id": "s000", "baseline": "unified-default", "label": "shape", "spec_string": "shape_weight=0.25", "status": "ok", "knobs_changed": {"shape_weight": "0.25"}, "assignments": {"scoring_mode": "unified", "shape_weight": "0.25"}, "effective_state": parsed["effective_state"], "derived": parsed["derived"], "outcomes": parsed["outcomes"], "activation": parsed["activation"], "gates": parsed["gates"], "crosses": parsed["crosses"], "wall_ms": 1, "plan": "ofat"}
    act = evaluate_activation(fake_state, "none")
    shape_entry = [a for a in act if a["mechanism"] == "shape"][0]
    assert shape_entry["status"] == "MECHANISM_NOT_ACTIVE" and shape_entry["reason"] == "taps_absent_length_mismatch"
    spatial_entry = [a for a in act if a["mechanism"] == "spatial_gate"]
    # spatial_gate defaults on in registry -> MECHANISM_NOT_ACTIVE without taps
    assert spatial_entry and spatial_entry[0]["status"] == "MECHANISM_NOT_ACTIVE"
    # interactions and effects with synthetic states
    bspec = {"baselines": {"b": {"scoring_mode": "unified"}}, "dimensions": {"threshold_oov": [0.28, 0.24], "spatial_weight": [0.2, 0.5]}, "plan": {"mode": "ofat"}}
    reg2 = load_registry(DEFAULT_REGISTRY)
    baselines, _ = build_baselines(bspec, reg2)
    base = {"id": "s0", "baseline": "b", "status": "ok", "knobs_changed": {}, "assignments": {}, "derived": {"typo|ru|devval": {"target_delivered": 10, "wrong_rewrite": 2, "kept": 1, "negative_preserved": 5, "false_correction": 1, "total_rows": 18}}, "outcomes": {}, "activation": {}, "gates": {}, "spec_string": "scoring_mode=unified", "order": 0}
    sa = {"id": "s1", "baseline": "b", "status": "ok", "knobs_changed": {"threshold_oov": "0.24"}, "assignments": {"scoring_mode": "unified", "threshold_oov": "0.24"}, "derived": {"typo|ru|devval": {"target_delivered": 11, "wrong_rewrite": 2, "kept": 0, "negative_preserved": 5, "false_correction": 1, "total_rows": 18}}, "outcomes": {}, "activation": {}, "gates": {}, "spec_string": "scoring_mode=unified,threshold_oov=0.24", "order": 1}
    sb = {"id": "s2", "baseline": "b", "status": "ok", "knobs_changed": {"spatial_weight": "0.5"}, "assignments": {"scoring_mode": "unified", "spatial_weight": "0.5"}, "derived": {"typo|ru|devval": {"target_delivered": 9, "wrong_rewrite": 2, "kept": 2, "negative_preserved": 5, "false_correction": 1, "total_rows": 18}}, "outcomes": {}, "activation": {}, "gates": {}, "spec_string": "scoring_mode=unified,spatial_weight=0.5", "order": 2}
    sab = {"id": "s3", "baseline": "b", "status": "ok", "knobs_changed": {"threshold_oov": "0.24", "spatial_weight": "0.5"}, "assignments": {"scoring_mode": "unified", "threshold_oov": "0.24", "spatial_weight": "0.5"}, "derived": {"typo|ru|devval": {"target_delivered": 12, "wrong_rewrite": 2, "kept": 0, "negative_preserved": 5, "false_correction": 1, "total_rows": 18}}, "outcomes": {}, "activation": {}, "gates": {}, "spec_string": "scoring_mode=unified,threshold_oov=0.24,spatial_weight=0.5", "order": 3}
    effects, interactions, stepwise, winners, invariants = compute_effects([base, sa, sb, sab], reg2, baselines)
    assert any(e["kind"] == "ofat" and e["knob"] == "threshold_oov" and e["delta"] == 1 for e in effects if e["metric"] == "typo|ru|devval|target_delivered")
    inter = [r for r in interactions if r["metric"] == "typo|ru|devval|target_delivered"]
    assert inter and inter[0]["interaction"] == (12 - 10) - (11 - 10) - (9 - 10)
    # charts and dashboard are self-contained and counts-only
    charts = build_charts([base, sa, sb, sab], reg2, baselines, [])
    assert "tornado" in charts and "tradeoff" in charts and "activation" in charts
    html = build_dashboard_html(reg2, [base, sa, sb, sab], "# summary", charts, {"generated": 1})
    assert "<svg" in html
    assert "http://" not in html and "https://" not in html
    assert "<script src" not in html and "<link" not in html
    assert "raw_secret" not in html
    # spec error handling
    try:
        generate_states({"dimensions": {"nope": [1]}}, reg2)
        raise AssertionError("unknown dimension accepted")
    except SpecError:
        pass
    # tap profile seam: only Blood --tap-sim grammar is accepted
    assert normalize_tap_profile("none") == "none"
    assert normalize_tap_profile("off") == "none"
    assert normalize_tap_profile("center") == "center"
    assert normalize_tap_profile("noise:0.5") == "noise:0.5"
    assert normalize_tap_profile("bias:0.2:-0.1:1.5") == "bias:0.2:-0.1:1.5"
    for bad_profile in ("noise:2.5", "noise:nan", "noise:-0.1", "bias:0.2:0.1", "bias:3.0:0.0:0.1", "tap-profile", "unknown"):
        try:
            normalize_tap_profile(bad_profile)
            raise AssertionError(f"bad tap profile accepted: {bad_profile}")
        except SpecError:
            pass
    tap_cmd = build_eval_command("./build/betterkb", "build/data", "scoring_mode=legacy", "center")
    assert "--tap-profile" not in tap_cmd
    assert "--tap-sim" in tap_cmd and tap_cmd[tap_cmd.index("--tap-sim") + 1] == "center"
    plain_cmd = build_eval_command("./build/betterkb", "build/data", "scoring_mode=legacy", "none")
    assert "--tap-sim" not in plain_cmd and "--tap-profile" not in plain_cmd
    assert resolve_tap_profile("center", {"scoring_mode": "legacy"}) == "center"
    try:
        resolve_tap_profile("none", {"scoring_mode": "legacy", "tap_profile": "center"})
        raise AssertionError("experiment-state tap_profile non-none accepted")
    except SpecError:
        pass
    assert _cache_key("./bin", "data", "spec", "none") != _cache_key("./bin", "data", "spec", "center")
    # partial budget semantics are explicit and never claim global optimum
    assert gen["partial"] is True
    assert gen["status"] == "PARTIAL_BUDGET_TRUNCATED"
    assert "truncated" in gen["partial_reason"]
    assert (gen["plan_cap_denied"] + gen["budget_denied"]) >= 1
    assert gen["exhaustive_over_knob_space"] is False and gen["global_optimum_claim"] is False
    budget_spec = {
        "name": "selftest-budget",
        "baselines": {"legacy": {"scoring_mode": "legacy"}},
        "max_states": 2,
        "plans": [{"name": "ofat", "mode": "ofat", "baseline": "legacy", "dimensions": {"ctx_weight": [0.75, 0.35], "threshold_oov": [0.24, 0.32]}}],
    }
    _, budget_gen = generate_states(budget_spec, registry)
    assert budget_gen["partial"] is True
    assert budget_gen["budget_denied"] >= 1
    assert "max_states_budget_truncated" in budget_gen["partial_reason"]
    assert budget_gen["status"] == "PARTIAL_BUDGET_TRUNCATED"
    assert budget_gen["exhaustive_over_knob_space"] is False and budget_gen["global_optimum_claim"] is False
    complete_spec = {
        "name": "selftest-complete",
        "baselines": {"legacy": {"scoring_mode": "legacy"}},
        "max_states": 4,
        "plans": [{"name": "sel", "mode": "selected", "baseline": "legacy", "states": [{"ctx_weight": 0.5}]}],
    }
    _, complete_gen = generate_states(complete_spec, registry)
    assert complete_gen["partial"] is False
    assert complete_gen["status"] == "COMPLETE_REQUESTED_PLANS"
    assert complete_gen["partial_reason"] == ""
    assert complete_gen["exhaustive_over_knob_space"] is False and complete_gen["global_optimum_claim"] is False
    # registry drift check against a Blood-shaped dump
    with open(DEFAULT_REGISTRY, "r", encoding="utf-8") as handle:
        committed_doc = json.load(handle)
    blood_doc = json.loads(json.dumps(committed_doc))
    assert check_registry_drift(committed_doc, blood_doc) == []
    blood_doc["knobs"][0]["levels"] = str(blood_doc["knobs"][0].get("levels", "")) + ",drift_level"
    drift = check_registry_drift(committed_doc, blood_doc)
    assert {"knob": blood_doc["knobs"][0]["name"], "field": "levels"} in drift
    blood_missing = json.loads(json.dumps(committed_doc))
    blood_missing["knobs"].append({"name": "selftest_new_knob", "kind": "bool", "default": "off"})
    assert {"knob": "selftest_new_knob", "field": "missing_in_committed"} in check_registry_drift(committed_doc, blood_missing)
    print("eval_matrix self-test ok")
    return 0


def main(argv: Optional[List[str]] = None) -> int:
    parser = argparse.ArgumentParser(description="Combinatorial autocorrect eval matrix machine")
    parser.add_argument("--binary", default=None, help="betterkb CLI binary")
    parser.add_argument("--data-dir", default=None, help="public data directory")
    parser.add_argument("--spec", default=None, help="matrix spec JSON file")
    parser.add_argument("--registry", default=str(DEFAULT_REGISTRY), help="knob registry JSON file")
    parser.add_argument("--out-dir", default="matrix-out", help="artifact output directory")
    parser.add_argument("--cache-dir", default=None, help="optional state result cache directory")
    parser.add_argument("--timeout", type=int, default=180, help="per-state timeout seconds")
    parser.add_argument("--retries", type=int, default=1, help="retries after first attempt")
    parser.add_argument("--self-test", action="store_true", help="run built-in self-test")
    parser.add_argument("--check-registry", default=None, help="compare a Blood registry JSON dump against --registry")
    args = parser.parse_args(argv)
    if args.self_test:
        return _run_self_test()
    if args.check_registry:
        return run_registry_check(Path(args.check_registry), Path(args.registry))
    try:
        registry = load_registry(Path(args.registry))
        if not args.spec:
            raise SpecError("--spec is required")
        spec = load_spec_file(Path(args.spec))
        timeout_s = int(spec.get("timeout_s", args.timeout))
        retries = int(spec.get("retries", args.retries))
        matrix = run_matrix(
            spec,
            registry,
            args.binary,
            args.data_dir,
            Path(args.out_dir),
            Path(args.cache_dir) if args.cache_dir else None,
            timeout_s,
            retries,
        )
        states = matrix["states"]
        ok = sum(1 for st in states if st.get("status") == "ok")
        failed = sum(1 for st in states if st.get("status") == "error")
        print(f"eval_matrix states={len(states)} ok={ok} error={failed} out_dir={args.out_dir}")
        print(
            f"eval_matrix status={matrix.get('run_status', '')} partial={matrix.get('partial', False)} "
            f"partial_reason={matrix.get('partial_reason', '')} tap_profile={matrix.get('tap_profile', 'none')}"
        )
        print(f"eval_matrix artifacts=dashboard.html,summary.md,matrix.json,states.csv,outcomes.csv,activation.csv,gating.csv,crosses.csv,effects.csv,interactions.csv,stepwise.csv,invariants.csv,pareto.csv,conflicts.csv,arms.csv")
        return 0 if failed == 0 else 1
    except SpecError as exc:
        print(f"eval_matrix spec_error: {exc}", file=sys.stderr)
        return 2
    except (OSError, json.JSONDecodeError) as exc:
        print(f"eval_matrix io_error: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
