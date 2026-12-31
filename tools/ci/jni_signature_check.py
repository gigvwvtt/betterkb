#!/usr/bin/env python3
"""Check that Java native declarations match the JNI C function signatures.

The Android engine binds Java to Blood through hand-written JNI. A mismatch
between a Java `native` method declaration and the C `JNI_FN(...)` function
(such as passing `byte[]` to a C function declared with `jstring`) compiles
cleanly and crashes at runtime under CheckJNI. This tool compares every
declaration against its C implementation and fails on any drift.
"""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DEFAULT_JAVA = (
    ROOT
    / "mobile/android/app/src/main/java/ru/betterkb/mobile/engine/NativeEngine.java"
)
DEFAULT_C = ROOT / "mobile/android/app/src/main/jni/betterkb_jni.c"

JAVA_TO_JNI = {
    "void": "void",
    "boolean": "jboolean",
    "byte": "jbyte",
    "char": "jchar",
    "short": "jshort",
    "int": "jint",
    "long": "jlong",
    "float": "jfloat",
    "double": "jdouble",
    "String": "jstring",
    "byte[]": "jbyteArray",
    "char[]": "jcharArray",
    "short[]": "jshortArray",
    "int[]": "jintArray",
    "long[]": "jlongArray",
    "float[]": "jfloatArray",
    "double[]": "jdoubleArray",
    "boolean[]": "jbooleanArray",
    "String[]": "jobjectArray",
    "Object[]": "jobjectArray",
}


def normalize_java_type(raw: str) -> str:
    return re.sub(r"\s+", "", raw)


def java_native_decls(java_text: str) -> dict[str, dict]:
    decls: dict[str, dict] = {}
    pattern = re.compile(
        r"\bnative\s+([A-Za-z0-9_.\[\]]+)\s+(\w+)\s*\(([^)]*)\)\s*;"
    )
    for match in pattern.finditer(java_text):
        ret_raw, name, params_raw = match.groups()
        ret_java = normalize_java_type(ret_raw)
        params_java = [
            normalize_java_type(part.rsplit(" ", 1)[0])
            for part in (p.strip() for p in params_raw.split(","))
            if part
        ]
        decls[name] = {
            "ret": JAVA_TO_JNI.get(ret_java, ret_java),
            "params": [JAVA_TO_JNI.get(p, p) for p in params_java],
        }
    return decls


def c_param_type(raw: str) -> str:
    raw = re.sub(r"\s+", " ", raw.strip())
    match = re.match(r"^(.*?)\s*\b(\w+)$", raw)
    type_part = match.group(1) if match else raw
    return re.sub(r"\s*\*\s*", "*", type_part.strip())


def c_impls(c_text: str) -> dict[str, dict]:
    impls: dict[str, dict] = {}
    pattern = re.compile(
        r"JNIEXPORT\s+([A-Za-z0-9_]+)\s+JNICALL\s+JNI_FN\((\w+)\)\s*\(([^)]*)\)\s*\{"
    )
    for match in pattern.finditer(c_text):
        ret_c, name, params_raw = match.groups()
        params = [
            c_param_type(raw)
            for raw in params_raw.split(",")
            if raw.strip()
        ]
        if len(params) < 2 or params[0] != "JNIEnv*" or params[1] != "jclass":
            impls.setdefault("__errors__", {})
            impls["__errors__"][name] = "unexpected JNI preamble: " + params_raw
            continue
        impls[name] = {"ret": ret_c, "params": params[2:]}
    return impls


def compare(java_text: str, c_text: str) -> list[str]:
    errors: list[str] = []
    java_decls = java_native_decls(java_text)
    c_impl = c_impls(c_text)
    for name, info in c_impl.items():
        if name == "__errors__":
            continue
        if name not in java_decls:
            errors.append(f"{name}: C implementation has no Java native declaration")
    prelude = c_impl.get("__errors__")
    if prelude:
        for name, message in prelude.items():
            errors.append(f"{name}: {message}")
    for name, jinfo in sorted(java_decls.items()):
        if name not in c_impl or name == "__errors__":
            errors.append(f"{name}: Java native declaration has no JNI C implementation")
            continue
        cinfo = c_impl[name]
        if cinfo["ret"] != jinfo["ret"]:
            errors.append(
                f"{name}: return type mismatch: Java {jinfo['ret']} vs C {cinfo['ret']}"
            )
        if cinfo["params"] != jinfo["params"]:
            errors.append(
                f"{name}: params mismatch: Java {jinfo['params']} vs C {cinfo['params']}"
            )
    return errors


VALID_JAVA = """
public final class NativeEngine {
    private static native long nativeOpen(byte[] dataDir, byte[] lang);
    private static native int nativeSetLog(long handle, byte[] level, long capacity);
    private static native void nativeSetTextDeferredUtf8(long handle, String text);
    private static native void nativeSwipe(long handle, double[] xs, double[] ys, long ms);
}
"""

VALID_C = """
JNIEXPORT jlong JNICALL JNI_FN(nativeOpen)(JNIEnv *env, jclass cls,
                                           jbyteArray data_dir, jbyteArray lang) {
}
JNIEXPORT jint JNICALL JNI_FN(nativeSetLog)(JNIEnv *env, jclass cls,
                                            jlong handle, jbyteArray level, jlong capacity) {
}
JNIEXPORT void JNICALL JNI_FN(nativeSetTextDeferredUtf8)(JNIEnv *env, jclass cls,
                                                         jlong handle, jstring text) {
}
JNIEXPORT void JNICALL JNI_FN(nativeSwipe)(JNIEnv *env, jclass cls, jlong handle,
                                           jdoubleArray xs, jdoubleArray ys, jlong ms) {
}
"""

MISMATCH_C = VALID_C.replace(
    "jbyteArray level, jlong capacity", "jstring level, jlong capacity"
)
MISSING_C = VALID_C.replace(
    "JNIEXPORT jint JNICALL JNI_FN(nativeSetLog)(JNIEnv *env, jclass cls,\n"
    "                                            jlong handle, jbyteArray level, jlong capacity) {\n}\n",
    "",
)


def self_test() -> int:
    failures: list[str] = []
    if compare(VALID_JAVA, VALID_C):
        failures.append("valid fixture reported errors: " + "; ".join(compare(VALID_JAVA, VALID_C)))
    mismatch = compare(VALID_JAVA, MISMATCH_C)
    if not any("nativeSetLog" in e and "params mismatch" in e for e in mismatch):
        failures.append("mismatch fixture not detected: " + "; ".join(mismatch))
    missing = compare(VALID_JAVA, MISSING_C)
    if not any("nativeSetLog" in e and "no JNI C implementation" in e for e in missing):
        failures.append("missing fixture not detected: " + "; ".join(missing))
    if failures:
        for failure in failures:
            print("FAIL: " + failure)
        return 1
    print("jni_signature_check: self-test ok")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java", type=Path, default=DEFAULT_JAVA)
    parser.add_argument("--c", type=Path, default=DEFAULT_C)
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    if args.self_test:
        return self_test()
    errors = compare(args.java.read_text(), args.c.read_text())
    if errors:
        for error in errors:
            print("FAIL: " + error)
        return 1
    print(
        f"jni_signature_check: {len(java_native_decls(args.java.read_text()))} native methods match"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
