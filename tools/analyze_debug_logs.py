#!/usr/bin/env python3
"""Summarize merged betterkb debug logs into a compact report and JSON.

Reads the merged log produced by tools/pull_debug_logs.py (or a debug export
directory containing logs plus metrics.txt/core-metrics.txt), aggregates
sessions, structured events, gate reasons, timings, counters and errors, and
flags anomalies such as dropped logs, repeated crashes and missing session
headers.

`--self-test` runs fully offline against a synthetic merged log.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
from collections import Counter, OrderedDict

ANDROID_LINE_RE = re.compile(
    r"^(?:(\d{4}-\d{2}-\d{2}[ T]\d{2}:\d{2}:\d{2}(?:\.\d+)?)\s+)?([DIWE])/([^:]+):\s?(.*)$"
)
LIFECYCLE_RE = re.compile(r"^(session\.(?:start|stop)|ime\.[a-z_]+|engine\.ready)\b")
FREEFORM_RULES = [
    ("engine.cold_open", re.compile(r"EngineHolder open (\d+)ms"), ["engine_cold_open_ms"]),
    (
        "engine.init",
        re.compile(r"engine init native=(\d+)ms state=(\d+)ms refresh=(\d+)ms"),
        ["engine_init_native_ms", "engine_init_state_ms", "engine_init_refresh_ms"],
    ),
    (
        "engine.tap",
        re.compile(r"engine\.(?:tap|slideTap)=\S+ native=(\d+)ms act=(\d+)ms"),
        ["engine_tap_native_ms", "engine_tap_act_ms"],
    ),
    ("candidates.refresh", re.compile(r"candidates bg=(\d+)ms refresh=(\d+)ms"), ["candidates_bg_ms", "candidates_refresh_ms"]),
    ("engine.save", re.compile(r"saveState \d+ chars (\d+)ms"), ["engine_save_ms"]),
    ("ui.refresh", re.compile(r"refresh \d+ chars (\d+)ms"), ["refresh_ms"]),
    ("ui.refresh_fast", re.compile(r"refreshFast \d+ chars (\d+)ms"), ["refresh_fast_ms"]),
    ("gesture.two_finger.start", re.compile(r"^twoFingerStart\b"), []),
    ("gesture.two_finger.recovered", re.compile(r"^twoFinger recovered\b"), []),
    ("gesture.two_finger.action", re.compile(r"^twoFinger action=(\w+).*dur=(\d+)"), [None, "two_finger_duration_ms"]),
    ("gesture.two_finger.cmd", re.compile(r"^twoFinger (tap|shift|caps|hide)\b.*?(\d+)ms$"), [None, "two_finger_cmd_ms"]),
    ("gesture.hold_panel", re.compile(r"^hold panel key=(\d+).*options=(\d+)"), [None, "hold_panel_options"]),
    ("gesture.hold_pick", re.compile(r"^hold pick key=\d+ value=(\S+) punct=(true|false)"), []),
    ("panel.quick_actions.open", re.compile(r"^magic hold tracking=.*"), []),
    ("panel.space_menu.open", re.compile(r"^space hold menu$"), []),
    ("gesture.swipe", re.compile(r"^swipe trace=(\d+) dur=(\d+) done=(\w+) (\d+)ms$"), ["swipe_points", "swipe_duration_ms", None, "swipe_ms"]),
    ("gesture.swipe.match", re.compile(r"^swipe match ok=(\w+) (\d+)ms$"), [None, "swipe_match_ms"]),
    ("gesture.swipe.match_stale", re.compile(r"^swipe match stale (\d+)ms$"), ["swipe_match_ms"]),
    ("gesture.side_delete", re.compile(r"^sideDelete ok=(\w+) (\d+)ms$"), [None, "side_delete_ms"]),
    ("gesture.flick", re.compile(r"^flick delta=(-?\d+) dur=(\d+) .*?(\d+)ms$"), [None, "flick_duration_ms", "flick_ms"]),
    ("gesture.candidate_flick", re.compile(r"^candFlick delta=(-?\d+)"), []),
    ("symbol.punct_flick", re.compile(r"^punctFlick delta=(-?\d+) sign=(\S+)"), []),
    ("gesture.slide", re.compile(r"^slide mod=\S+ kind=(-?\d+) target=(\S+)"), []),
    ("tap.drop", re.compile(r"^tapDrop start=(-?\d+)"), []),
    ("tap.symbol", re.compile(r"^tap punct=(\S+) ok=(\w+) (\d+)ms$"), [None, None, "tap_ms"]),
    ("tap.key", re.compile(r"^tap=(\S+) ok=(\w+) (\d+)ms"), [None, None, "tap_ms"]),
    ("action.quick", re.compile(r"^quickAction=(\S+)"), []),
    ("ui.action", re.compile(r"^action=(\S+)"), []),
    ("state.one_handed", re.compile(r"^oneHanded side=(\S+)"), []),
    ("ui.keyboard_ready", re.compile(r"^keyboard ready (\d+) keys"), []),
    ("ui.after_change", re.compile(r"^afterChange (\d+)ms$"), ["after_change_ms"]),
    ("ui.draw", re.compile(r"^draw (\d+)x(\d+) (\d+)ms$"), [None, None, "draw_ms"]),
    ("candidate.popover", re.compile(r"^candidate popover\b"), []),
    ("candidate.forgotten", re.compile(r"^candidate forgotten\b"), []),
    ("context_fix.accepted", re.compile(r"^context fix accepted$"), []),
    ("touch.ignored_not_ready", re.compile(r"^touchIgnored notReady$"), []),
]
ERROR_SIGNATURE_RE = re.compile(r"\s+")


def parse_fields(text):
    """Parse `key=value key2="quoted value"` tokens into a dict."""
    fields = {}
    i = 0
    n = len(text)
    while i < n:
        while i < n and text[i] in " \t":
            i += 1
        if i >= n:
            break
        start = i
        while i < n and text[i] not in " \t=":
            i += 1
        key = text[start:i]
        if i >= n or text[i] != "=":
            continue
        i += 1
        if i < n and text[i] == '"':
            i += 1
            buf = []
            while i < n:
                ch = text[i]
                if ch == "\\" and i + 1 < n:
                    nxt = text[i + 1]
                    buf.append({"n": "\n", "r": "\r", "t": "\t", '"': '"', "\\": "\\"}.get(nxt, nxt))
                    i += 2
                    continue
                if ch == '"':
                    i += 1
                    break
                buf.append(ch)
                i += 1
            fields[key] = "".join(buf)
        else:
            start = i
            while i < n and text[i] not in " \t":
                i += 1
            fields[key] = text[start:i]
    return fields


def as_int(value, default=0):
    try:
        return int(value)
    except (TypeError, ValueError):
        return default


def observe(bucket, name, value):
    value = int(value)
    entry = bucket.get(name)
    if entry is None:
        bucket[name] = {"count": 1, "min": value, "max": value, "sum": value}
        return
    entry["count"] += 1
    if value < entry["min"]:
        entry["min"] = value
    if value > entry["max"]:
        entry["max"] = value
    entry["sum"] += value


def merge_metric(metrics, name, count, vmin, vmax, vsum):
    entry = metrics.get(name)
    if entry is None:
        metrics[name] = {
            "count": count,
            "min": vmin,
            "max": vmax,
            "sum": vsum,
            "avg": (vsum // count) if count > 0 else 0,
        }
        return
    entry["count"] += count
    entry["min"] = min(entry["min"], vmin)
    entry["max"] = max(entry["max"], vmax)
    entry["sum"] += vsum
    entry["avg"] = (entry["sum"] // entry["count"]) if entry["count"] > 0 else 0


def error_signature(message):
    text = ERROR_SIGNATURE_RE.sub(" ", message.strip())
    text = re.sub(r"0x[0-9a-fA-F]+", "#", text)
    text = re.sub(r"\b\d+\b", "#", text)
    return text[:160]


def new_analysis():
    return {
        "summary": {
            "lines": 0,
            "events": 0,
            "warnings": 0,
            "errors": 0,
            "fatal_crashes": 0,
            "sessions": 0,
            "anomalies": 0,
        },
        "sessions": [],
        "events": {},
        "gates": {},
        "metrics": {},
        "timings": {},
        "errors": {},
        "anomalies": [],
    }


class Accumulator:
    def __init__(self, input_label=""):
        self.result = new_analysis()
        self.result["input"] = input_label
        self.events = Counter()
        self.gates = Counter()
        self.errors = {}
        self.metrics = {}
        self.timings = {}
        self.sessions = []
        self.current_session = None
        self.dropped_logs = 0
        self.explicit_session_starts = 0
        self.ime_events = 0
        self.raw_lines = 0
        self.lines_with_content = 0

    def session(self, label="session"):
        entry = {"index": len(self.sessions) + 1, "label": label, "events": 0, "errors": 0, "warnings": 0}
        self.sessions.append(entry)
        return entry

    def count_event(self, name, amount=1):
        self.events[name] += amount
        if self.current_session is not None:
            self.current_session["events"] += amount

    def count_gate(self, reason):
        if reason:
            self.gates[reason] += 1

    def record_metric_fields(self, fields):
        name = fields.get("name")
        if not name:
            return
        count = as_int(fields.get("count"))
        vmin = as_int(fields.get("min"))
        vmax = as_int(fields.get("max"))
        vsum = as_int(fields.get("sum"))
        merge_metric(self.metrics, name, count, vmin, vmax, vsum)

    def record_error(self, level, message, timestamp=""):
        if not message:
            return
        sig = error_signature(message)
        entry = self.errors.get(sig)
        if entry is None:
            entry = {"signature": sig, "count": 0, "level": level, "example": message[:200]}
            self.errors[sig] = entry
        entry["count"] += 1

    def parse_line(self, raw_line):
        line = raw_line.rstrip("\r\n")
        self.result["summary"]["lines"] += 1
        if not line.strip():
            return
        self.lines_with_content += 1
        timestamp = ""
        level = None
        tag = ""
        message = line
        android = ANDROID_LINE_RE.match(line)
        if android:
            timestamp, level, tag, message = android.groups()
            timestamp = timestamp or ""
        if message.startswith("lvl=") or " lvl=debug " in message or " lvl=info " in message or " lvl=warn " in message or " lvl=error " in message:
            self.parse_structured(message)
            return
        if message.startswith("metric name="):
            self.record_metric_fields(parse_fields(message))
            return
        if "FATAL EXCEPTION" in message:
            self.result["summary"]["fatal_crashes"] += 1
            self.result["summary"]["errors"] += 1
            if self.current_session is not None:
                self.current_session["errors"] += 1
            self.count_event("crash.fatal")
            self.record_error("E", message)
            return
        if level in ("W", "E"):
            self.result["summary"]["warnings" if level == "W" else "errors"] += 1
            if self.current_session is not None:
                self.current_session["warnings" if level == "W" else "errors"] += 1
            self.record_error(level, message)
            self.count_event("log." + ("warn" if level == "W" else "error"))
        if tag == "betterkb.session":
            if message.startswith("session.start"):
                self.explicit_session_starts += 1
                fields = parse_fields(message)
                label = fields.get("timestamp", timestamp) or "session"
                self.current_session = self.session("session.start@" + str(label))
                self.current_session["start"] = label
                self.count_event("session.start")
                return
            if message.startswith("session.stop"):
                if self.current_session is not None:
                    self.current_session["stopped"] = True
                self.count_event("session.stop")
                return
            if message.startswith("engine.ready"):
                self.count_event("engine.ready")
                return
            self.count_event("session.event")
            return
        if tag == "betterkb.state" and " ev=" in (" " + message):
            fields = parse_fields(message)
            ev = fields.get("ev", "state.change")
            self.count_event("state." + ev)
            self.count_gate(fields.get("gate"))
            return
        if tag == "betterkb.panel" and " ev=" in (" " + message):
            fields = parse_fields(message)
            self.count_event("panel." + fields.get("ev", "change"))
            return
        if " ev=" in (" " + message):
            fields = parse_fields(message)
            ev = fields.get("ev", "event")
            if ev == "dropped":
                self.dropped_logs += as_int(fields.get("count"), 1)
            self.count_event(tag.replace("betterkb.", "") + "." + ev)
            self.count_gate(fields.get("gate"))
            return
        lifecycle = LIFECYCLE_RE.match(message)
        if lifecycle:
            token = message.split(" ", 1)[0]
            if token.startswith("ime."):
                self.ime_events += 1
            self.count_event(token)
            if self.current_session is None and self.explicit_session_starts == 0:
                self.current_session = self.session("implicit")
            return
        for name, pattern, timing_keys in FREEFORM_RULES:
            match = pattern.search(message)
            if not match:
                continue
            suffix = ""
            if name == "gesture.two_finger.action":
                suffix = "." + match.group(1).lower()
            elif name == "gesture.two_finger.cmd":
                suffix = "." + match.group(1).lower()
                self.count_event("gesture.two_finger.action." + match.group(1).lower())
            elif name == "gesture.hold_pick":
                suffix = ".punct" if match.group(2) == "true" else ".accent"
            elif name == "gesture.swipe":
                suffix = ".ok" if match.group(3) == "true" else ".miss"
            elif name == "gesture.swipe.match":
                suffix = ".ok" if match.group(1) == "true" else ".miss"
            self.count_event(name + suffix)
            for key, value in zip(timing_keys, match.groups()):
                if key is None or value is None:
                    continue
                if value.lstrip("-").isdigit():
                    observe(self.timings, key, as_int(value))
            if name == "gesture.hold_pick":
                self.count_event("symbol.pick" if match.group(2) == "true" else "accent.pick")
            return
        self.raw_lines += 1
        if "Exception" in message or "Error" in message:
            self.record_error(level or "W", message, timestamp)

    def parse_structured(self, text):
        fields = parse_fields(text)
        src = fields.get("src", "core")
        ev = fields.get("ev", "event")
        level = fields.get("lvl", "")
        self.count_event(src + "." + ev)
        self.count_gate(fields.get("gate"))
        if ev == "dropped":
            self.dropped_logs += as_int(fields.get("count"), 1)
        if level == "warn":
            self.result["summary"]["warnings"] += 1
        elif level == "error":
            self.result["summary"]["errors"] += 1
        if self.current_session is None:
            self.current_session = self.session("implicit")
            if level in ("warn", "error"):
                self.current_session["warnings" if level == "warn" else "errors"] += 1

    def finish(self):
        result = self.result
        result["sessions"] = self.sessions
        result["events"] = dict(self.events.most_common())
        result["gates"] = dict(self.gates.most_common())
        for entry in self.metrics.values():
            entry["avg"] = (entry["sum"] // entry["count"]) if entry["count"] > 0 else 0
        result["metrics"] = dict(sorted(self.metrics.items()))
        for entry in self.timings.values():
            entry["avg"] = (entry["sum"] // entry["count"]) if entry["count"] > 0 else 0
        result["timings"] = dict(sorted(self.timings.items()))
        result["errors"] = dict(sorted(self.errors.items(), key=lambda kv: -kv[1]["count"]))
        result["summary"]["events"] = sum(self.events.values())
        result["summary"]["sessions"] = len(self.sessions)

        anomalies = []
        metric_drops = 0
        for key in ("logging.dropped", "logging.queue_dropped", "metrics.dropped", "logging.file_write_fail"):
            metric_drops += self.metrics.get(key, {}).get("count", 0)
        dropped_total = self.dropped_logs + metric_drops
        if dropped_total > 0:
            anomalies.append({
                "code": "dropped_logs",
                "severity": "warn",
                "detail": "dropped=%d (log ring=%d metric=%d)" % (dropped_total, self.dropped_logs, metric_drops),
            })
        fatal = result["summary"]["fatal_crashes"]
        if fatal >= 2:
            anomalies.append({"code": "repeated_crash", "severity": "error", "detail": "fatal_crashes=%d" % fatal})
        elif fatal == 1:
            anomalies.append({"code": "crash", "severity": "error", "detail": "fatal_crashes=1"})
        worst_error = None
        for entry in result["errors"].values():
            if entry["count"] >= 3 and (worst_error is None or entry["count"] > worst_error["count"]):
                worst_error = entry
        if worst_error is not None:
            anomalies.append({
                "code": "repeated_errors",
                "severity": "warn",
                "detail": "count=%d signature=%s" % (worst_error["count"], worst_error["signature"]),
            })
        if self.explicit_session_starts == 0 and (self.lines_with_content > 0 or result["summary"]["events"] > 0):
            anomalies.append({
                "code": "missing_sessions",
                "severity": "warn",
                "detail": "events=%d but no session.start header" % result["summary"]["events"],
            })
        elif self.ime_events > 0 and self.explicit_session_starts == 0:
            anomalies.append({"code": "missing_sessions", "severity": "warn", "detail": "ime events without session.start"})
        result["anomalies"] = anomalies
        result["summary"]["anomalies"] = len(anomalies)
        return result


def analyze_text(text, input_label=""):
    acc = Accumulator(input_label)
    for line in text.splitlines():
        acc.parse_line(line)
    return acc.finish()


def analyze_path(path):
    if os.path.isdir(path):
        files = []
        merged = os.path.join(path, "betterkb-perf-merged.log")
        if os.path.isfile(merged):
            files.append(merged)
        else:
            for name in sorted(os.listdir(path)):
                if name.endswith(".log") and os.path.isfile(os.path.join(path, name)):
                    files.append(os.path.join(path, name))
        metrics_files = []
        for name in ("metrics.txt", "core-metrics.txt"):
            p = os.path.join(path, name)
            if os.path.isfile(p):
                metrics_files.append(p)
        chunks = []
        for file_path in files + metrics_files:
            with open(file_path, "r", encoding="utf-8", errors="replace") as handle:
                chunks.append(handle.read())
        return analyze_text("\n".join(chunks), path)
    with open(path, "r", encoding="utf-8", errors="replace") as handle:
        return analyze_text(handle.read(), path)


def format_report(analysis):
    s = analysis["summary"]
    lines = []
    lines.append("betterkb debug log analysis")
    lines.append("input: %s" % analysis.get("input", ""))
    lines.append(
        "lines=%d events=%d sessions=%d warnings=%d errors=%d crashes=%d"
        % (s["lines"], s["events"], s["sessions"], s["warnings"], s["errors"], s["fatal_crashes"])
    )
    lines.append("")
    lines.append("Sessions (%d)" % len(analysis["sessions"]))
    for session in analysis["sessions"][:12]:
        lines.append(
            "  #%d %s events=%d warnings=%d errors=%d"
            % (session["index"], session["label"], session["events"], session["warnings"], session["errors"])
        )
    if len(analysis["sessions"]) > 12:
        lines.append("  ... %d more" % (len(analysis["sessions"]) - 12))
    lines.append("")
    lines.append("Anomalies (%d)" % len(analysis["anomalies"]))
    if not analysis["anomalies"]:
        lines.append("  none")
    for item in analysis["anomalies"]:
        lines.append("  - [%s] %s" % (item["code"], item["detail"]))
    lines.append("")
    lines.append("Events (top 15)")
    for name, count in list(analysis["events"].items())[:15]:
        lines.append("  %-36s %d" % (name, count))
    if not analysis["events"]:
        lines.append("  none")
    lines.append("")
    lines.append("Gate reasons")
    if analysis["gates"]:
        for name, count in analysis["gates"].items():
            lines.append("  %-28s %d" % (name, count))
    else:
        lines.append("  none")
    lines.append("")
    lines.append("Timings (count/avg/min/max ms)")
    if analysis["timings"]:
        for name, entry in list(analysis["timings"].items())[:20]:
            lines.append(
                "  %-28s %d / %d / %d / %d"
                % (name, entry["count"], entry["avg"], entry["min"], entry["max"])
            )
    else:
        lines.append("  none")
    lines.append("")
    lines.append("Metrics")
    if analysis["metrics"]:
        for name, entry in list(analysis["metrics"].items())[:20]:
            lines.append(
                "  %-28s count=%d min=%d max=%d sum=%d avg=%d"
                % (name, entry["count"], entry["min"], entry["max"], entry["sum"], entry["avg"])
            )
    else:
        lines.append("  none")
    lines.append("")
    lines.append("Errors (top 8)")
    if analysis["errors"]:
        for entry in list(analysis["errors"].values())[:8]:
            lines.append("  x%d [%s] %s" % (entry["count"], entry["level"], entry["signature"]))
    else:
        lines.append("  none")
    return "\n".join(lines) + "\n"


def self_test():
    sample = "\n".join([
        "2026-12-31 10:00:00.000 I/betterkb.session: session.start timestamp=1767175200000 version=\"0.1.0\"",
        "2026-12-31 10:00:00.100 D/betterkb.core: lvl=debug src=typing ev=tap label=\"п\" ms=3",
        "2026-12-31 10:00:00.200 D/betterkb.core: lvl=debug src=autocorrect ev=decision typed=\"веером\" gate=\"known_rare\" accepted=true",
        "2026-12-31 10:00:00.300 D/betterkb.core: lvl=debug src=autocorrect ev=decision typed=\"зуб\" gate=\"confidence_gate\" accepted=false",
        "2026-12-31 10:00:00.400 D/betterkb.core: lvl=warn src=logging ev=dropped count=2",
        "2026-12-31 10:00:00.500 D/betterkb.perf: engine.tap=space native=2ms act=1ms",
        "2026-12-31 10:00:00.600 D/betterkb.perf: draw 100x200 12ms",
        "2026-12-31 10:00:00.700 D/betterkb.perf: twoFinger action=TAP dx=0 dy=0 dur=120 keys=1/2",
        "2026-12-31 10:00:00.800 I/betterkb.state: ev=setting.change key=language value=ru",
        "2026-12-31 10:00:00.900 D/betterkb.core: metric name=typing.tap count=4 min=1 max=1 sum=4 avg=1",
        "2026-12-31 10:00:01.000 E/AndroidRuntime: FATAL EXCEPTION: main",
        "2026-12-31 10:00:01.100 E/AndroidRuntime: FATAL EXCEPTION: main",
        "2026-12-31 10:00:01.200 I/betterkb.session: session.stop",
    ])
    analysis = analyze_text(sample, "synthetic")
    summary = analysis["summary"]
    assert summary["lines"] == 13, summary
    assert summary["fatal_crashes"] == 2, summary
    assert len(analysis["sessions"]) == 1, analysis["sessions"]
    assert analysis["events"].get("typing.tap") == 1, analysis["events"]
    assert analysis["events"].get("autocorrect.decision") == 2
    assert analysis["events"].get("gesture.two_finger.action.tap") == 1
    assert analysis["gates"].get("known_rare") == 1 and analysis["gates"].get("confidence_gate") == 1
    assert analysis["metrics"]["typing.tap"]["count"] == 4
    assert analysis["timings"]["engine_tap_native_ms"]["max"] == 2
    assert analysis["timings"]["draw_ms"]["count"] == 1
    codes = {item["code"] for item in analysis["anomalies"]}
    assert "dropped_logs" in codes, analysis["anomalies"]
    assert "repeated_crash" in codes, analysis["anomalies"]
    assert "missing_sessions" not in codes
    report = format_report(analysis)
    assert "betterkb debug log analysis" in report
    assert "Gate reasons" in report
    json.dumps(analysis)

    no_session = analyze_text("D/betterkb.core: lvl=debug src=typing ev=tap label=\"a\"\n")
    assert any(item["code"] == "missing_sessions" for item in no_session["anomalies"]), no_session["anomalies"]
    empty = analyze_text("")
    assert empty["summary"]["events"] == 0 and empty["anomalies"] == []
    print("self-test ok")
    return 0


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", default="betterkb-logs/betterkb-perf-merged.log",
                        help="merged log file or directory containing logs/metrics.txt")
    parser.add_argument("--json", action="store_true", help="print machine JSON instead of text report")
    parser.add_argument("--json-out", help="write machine JSON to this path")
    parser.add_argument("--report-out", help="write text report to this path")
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    if args.self_test:
        return self_test()
    if not os.path.exists(args.input):
        print("ERROR: input not found: %s" % args.input, file=sys.stderr)
        return 2
    analysis = analyze_path(args.input)
    report = format_report(analysis)
    payload = json.dumps(analysis, indent=2, sort_keys=True) + "\n"
    if args.json_out:
        with open(args.json_out, "w", encoding="utf-8") as handle:
            handle.write(payload)
    if args.report_out:
        with open(args.report_out, "w", encoding="utf-8") as handle:
            handle.write(report)
    if args.json:
        sys.stdout.write(payload)
    else:
        sys.stdout.write(report)
    return 0


if __name__ == "__main__":
    sys.exit(main())
