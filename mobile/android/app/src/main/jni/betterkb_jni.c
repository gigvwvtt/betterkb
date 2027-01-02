/*
 * JNI bridge between the Android Java/UI layer and the Blood engine
 * (libbetterkb_core.so, built from app/betterkb-mobile).
 */
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

#if defined(__ANDROID__) || defined(__GLIBC__)
#include <malloc.h>
#endif
#ifndef M_PURGE
#define M_PURGE (-101)
#endif

#include <android/log.h>

#define LOG_TAG "betterkb-jni"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

extern uint64_t bkb_open(const uint8_t *data_dir, size_t data_dir_len,
                         const uint8_t *lang, size_t lang_len);
extern uint64_t bkb_ensure_q6(uint64_t handle);
extern void bkb_close(uint64_t handle);
extern uint64_t bkb_trim_memory(uint64_t handle);

/* Return freed native heap pages to the OS after teardown paths. */
static void trim_native_heap(void) {
#if defined(__ANDROID__)
    (void)mallopt(M_PURGE, 0);
#elif defined(__GLIBC__)
    (void)malloc_trim(0);
#endif
}
extern uint64_t bkb_state(uint64_t handle, uint8_t *out, size_t out_len);
extern uint64_t bkb_fast_state(uint64_t handle, uint8_t *out, size_t out_len);
extern uint64_t bkb_fast_delta(uint64_t handle, uint8_t *out, size_t out_len);
extern uint64_t bkb_layout(uint64_t handle, uint8_t *out, size_t out_len);
extern uint64_t bkb_tap(uint64_t handle, const uint8_t *label, size_t label_len);
extern uint64_t bkb_slide_tap(uint64_t handle, const uint8_t *label, size_t label_len, uint32_t from_shift);
extern uint64_t bkb_tap_at(uint64_t handle, const uint8_t *label, size_t label_len, double dx, double dy);
extern uint64_t bkb_tap_deferred(uint64_t handle, const uint8_t *label, size_t label_len, double dx, double dy);
extern uint64_t bkb_enter_newline(uint64_t handle);
extern uint64_t bkb_enter_action(uint64_t handle);
extern uint64_t bkb_delete_word(uint64_t handle);
extern uint64_t bkb_side_flick(uint64_t handle, uint32_t left);
extern uint64_t bkb_swipe(uint64_t handle, const double *xs, size_t xs_len,
                          const double *ys, size_t ys_len, int64_t duration_ms);
extern uint64_t bkb_set_defer(uint64_t handle, uint32_t on);
extern uint64_t bkb_refresh_candidates(uint64_t handle);
extern uint64_t bkb_expand_candidates(uint64_t handle);
extern uint64_t bkb_choose(uint64_t handle, uint64_t index);
extern uint64_t bkb_choose_text(uint64_t handle, const uint8_t *text, size_t text_len);
extern uint64_t bkb_cycle(uint64_t handle, int32_t delta);
extern uint64_t bkb_toggle_word(uint64_t handle, const uint8_t *word, size_t word_len);
extern uint64_t bkb_toggle_current_word(uint64_t handle);
extern uint64_t bkb_toggle_candidate_word(uint64_t handle);
extern uint64_t bkb_revert(uint64_t handle);
extern uint64_t bkb_accept_context_fix(uint64_t handle);
extern uint64_t bkb_set_lang(uint64_t handle, const uint8_t *lang, size_t lang_len);
extern uint64_t bkb_toggle_lang(uint64_t handle);
extern uint64_t bkb_set_text(uint64_t handle, const uint8_t *text, size_t text_len);
extern uint64_t bkb_set_text_deferred(uint64_t handle, const uint8_t *text, size_t text_len);
extern uint64_t bkb_set_theme(uint64_t handle, const uint8_t *name, size_t name_len);
extern uint64_t bkb_export_state(uint64_t handle, uint8_t *out, size_t out_len);
extern uint64_t bkb_import_state(uint64_t handle, const uint8_t *text, size_t text_len);
extern uint64_t bkb_import_state_at(uint64_t handle, const uint8_t *text, size_t text_len, int64_t now_ms);
extern uint64_t bkb_themes(uint64_t handle, uint8_t *out, size_t out_len);
extern uint64_t bkb_undo(uint64_t handle);
extern uint64_t bkb_redo(uint64_t handle);
extern uint64_t bkb_copy(uint64_t handle);
extern uint64_t bkb_cut(uint64_t handle);
extern uint64_t bkb_paste(uint64_t handle);
extern uint64_t bkb_insert_text(uint64_t handle, const uint8_t *text, size_t text_len);
extern uint64_t bkb_insert_accent(uint64_t handle, const uint8_t *text, size_t text_len);
extern uint64_t bkb_select_all(uint64_t handle);
extern uint64_t bkb_trackpad_toggle(uint64_t handle);
extern uint64_t bkb_trackpad_move(uint64_t handle, int32_t delta);
extern uint64_t bkb_cursor(uint64_t handle, const uint8_t *action, size_t action_len);
extern uint64_t bkb_set_mode(uint64_t handle, const uint8_t *mode, size_t mode_len);
extern uint64_t bkb_set_shift(uint64_t handle, const uint8_t *shift, size_t shift_len);
extern uint64_t bkb_set_variant(uint64_t handle, const uint8_t *variant, size_t variant_len);
extern uint64_t bkb_set_input(uint64_t handle, uint32_t input_type, uint32_t caps_mode, uint32_t ime_options);
extern uint64_t bkb_set_input_for_field(uint64_t handle, uint32_t input_type, uint32_t caps_mode,
                                        uint32_t ime_options, uint32_t new_field);
extern uint64_t bkb_set_setting(uint64_t handle, const uint8_t *key, size_t key_len, uint32_t on);
extern uint64_t bkb_set_phonetic(uint64_t handle, uint32_t on);
extern uint64_t bkb_set_incognito(uint64_t handle, uint32_t on);
extern uint64_t bkb_add_word(uint64_t handle, const uint8_t *word, size_t word_len);
extern uint64_t bkb_remove_word(uint64_t handle, const uint8_t *word, size_t word_len);
extern uint64_t bkb_remove_learned_word(uint64_t handle, const uint8_t *word, size_t word_len);
extern uint64_t bkb_clear_learned_words(uint64_t handle);
extern uint64_t bkb_block_word(uint64_t handle, const uint8_t *word, size_t word_len);
extern uint64_t bkb_unblock_word(uint64_t handle, const uint8_t *word, size_t word_len);
extern uint64_t bkb_remember_clip(uint64_t handle, const uint8_t *text, size_t text_len, int64_t time);
extern uint64_t bkb_set_clipboard_text(uint64_t handle, const uint8_t *text, size_t text_len);
extern uint64_t bkb_clipboard_delete(uint64_t handle, const uint8_t *text, size_t text_len);
extern uint64_t bkb_clipboard_clear(uint64_t handle);
extern uint64_t bkb_clipboard_clear_unpinned(uint64_t handle);
extern uint64_t bkb_set_clipboard_pin(uint64_t handle, const uint8_t *text, size_t text_len, uint32_t pinned);
extern uint64_t bkb_emoji_search(uint64_t handle, const uint8_t *query, size_t query_len,
                                 uint64_t limit, uint8_t *out, size_t out_len);
extern uint64_t bkb_launcher_add(uint64_t handle, const uint8_t *component, size_t component_len,
                                 const uint8_t *label, size_t label_len, uint32_t floating);
extern uint64_t bkb_launcher_remove(uint64_t handle, const uint8_t *component, size_t component_len);
extern uint64_t bkb_toggle_extension(uint64_t handle, const uint8_t *key, size_t key_len, uint32_t on);
extern uint64_t bkb_transfer_export(uint64_t handle, uint32_t as_json, uint8_t *out, size_t out_len);
extern uint64_t bkb_transfer_import(uint64_t handle, const uint8_t *text, size_t text_len);
extern uint64_t bkb_set_log(uint64_t handle, const uint8_t *level, size_t level_len, uint64_t capacity);
extern uint64_t bkb_log_pending(uint64_t handle);
extern uint64_t bkb_log_drain(uint64_t handle, uint8_t *out, size_t out_len);
extern uint64_t bkb_metrics_enable(uint64_t handle, uint64_t capacity);
extern uint64_t bkb_metrics_clear(uint64_t handle);
extern uint64_t bkb_metrics_snapshot(uint64_t handle, uint8_t *out, size_t out_len);
extern uint64_t bkb_tuning_catalog(uint64_t handle, uint8_t *out, size_t out_len);
extern uint64_t bkb_tuning_status(uint64_t handle, uint8_t *out, size_t out_len);
extern uint64_t bkb_tuner_status(uint64_t handle, uint8_t *out, size_t out_len);
extern uint64_t bkb_set_tuning(uint64_t handle, const uint8_t *key, size_t key_len, double value);
extern uint64_t bkb_set_autocorrect_feature(uint64_t handle, const uint8_t *key, size_t key_len, uint32_t on);
extern uint64_t bkb_apply_autocorrect_profile(uint64_t handle, const uint8_t *id, size_t id_len);
extern uint64_t bkb_set_autocorrect_scoring_mode(uint64_t handle, const uint8_t *mode, size_t mode_len);
extern uint64_t bkb_set_autocorrect_scoring_variant(uint64_t handle, const uint8_t *variant, size_t variant_len);
extern uint64_t bkb_set_autocorrect_guard(uint64_t handle, const uint8_t *guard, size_t guard_len);
extern uint64_t bkb_reset_autocorrect_runtime_config(uint64_t handle);
extern uint64_t bkb_apply_tuning_preset(uint64_t handle, const uint8_t *id, size_t id_len);
extern uint64_t bkb_reset_tuning(uint64_t handle);
extern uint64_t bkb_set_tuner_enabled(uint64_t handle, uint32_t on);
extern uint64_t bkb_tuner_apply(uint64_t handle);
extern uint64_t bkb_tuner_reset(uint64_t handle);

extern int32_t blood_thread_enter(void);
extern int32_t blood_last_trap_code(void);
extern const char *blood_last_trap_msg(void);

static __thread int tls_entered = 0;

static void ensure_thread(void) {
    if (!tls_entered) {
        blood_thread_enter();
        tls_entered = 1;
    }
}

static void check_trap(const char *where) {
    int32_t code = blood_last_trap_code();
    if (code != 0) {
        const char *msg = blood_last_trap_msg();
        LOGE("blood trap %d in %s: %s", (int)code, where, msg ? msg : "(none)");
    }
}

/* Copy a Java byte[] into a freshly allocated C buffer.
 * Returns NULL for an empty array; *out_len receives the byte count. */
static uint8_t *copy_bytes(JNIEnv *env, jbyteArray arr, size_t *out_len) {
    *out_len = 0;
    if (arr == NULL) return NULL;
    jsize n = (*env)->GetArrayLength(env, arr);
    if (n <= 0) return NULL;
    uint8_t *buf = (uint8_t *)malloc((size_t)n);
    if (!buf) return NULL;
    (*env)->GetByteArrayRegion(env, arr, 0, n, (jbyte *)buf);
    *out_len = (size_t)n;
    return buf;
}

/* Encode a Java UTF-16 string as standard UTF-8, using a caller stack buffer
 * for short strings. *to_free receives a malloc'd buffer when allocation was
 * needed. Returns NULL only when allocation failed. */
static uint8_t *java_string_utf8(JNIEnv *env, jstring str,
                                 uint8_t *stack, size_t stack_cap,
                                 size_t *out_len, uint8_t **to_free) {
    *out_len = 0;
    *to_free = NULL;
    if (str == NULL) return stack;
    jsize n = (*env)->GetStringLength(env, str);
    if (n <= 0) return stack;
    const jchar *chars = (*env)->GetStringChars(env, str, NULL);
    if (chars == NULL) return NULL;
    size_t need = (size_t)n * 3u;
    uint8_t *buf = stack;
    if (need > stack_cap) {
        buf = (uint8_t *)malloc(need);
        if (buf == NULL) {
            (*env)->ReleaseStringChars(env, str, chars);
            return NULL;
        }
        *to_free = buf;
    }
    size_t pos = 0;
    for (jsize i = 0; i < n; i++) {
        uint32_t c = chars[i];
        if (c < 0x80) {
            buf[pos++] = (uint8_t)c;
        } else if (c < 0x800) {
            buf[pos++] = (uint8_t)(0xC0u | (c >> 6));
            buf[pos++] = (uint8_t)(0x80u | (c & 0x3Fu));
        } else if (c >= 0xD800u && c <= 0xDBFFu && i + 1 < n
                   && chars[i + 1] >= 0xDC00u && chars[i + 1] <= 0xDFFFu) {
            uint32_t cp = 0x10000u + ((c - 0xD800u) << 10) + (chars[++i] - 0xDC00u);
            buf[pos++] = (uint8_t)(0xF0u | (cp >> 18));
            buf[pos++] = (uint8_t)(0x80u | ((cp >> 12) & 0x3Fu));
            buf[pos++] = (uint8_t)(0x80u | ((cp >> 6) & 0x3Fu));
            buf[pos++] = (uint8_t)(0x80u | (cp & 0x3Fu));
        } else if (c >= 0xD800u && c <= 0xDFFFu) {
            buf[pos++] = '?';
        } else {
            buf[pos++] = (uint8_t)(0xE0u | (c >> 12));
            buf[pos++] = (uint8_t)(0x80u | ((c >> 6) & 0x3Fu));
            buf[pos++] = (uint8_t)(0x80u | (c & 0x3Fu));
        }
    }
    (*env)->ReleaseStringChars(env, str, chars);
    *out_len = pos;
    return buf;
}

#define JNI_FN(name) Java_ru_betterkb_mobile_engine_NativeEngine_##name

JNIEXPORT jlong JNICALL JNI_FN(nativeOpen)(JNIEnv *env, jclass cls,
                                           jbyteArray data_dir, jbyteArray lang) {
    (void)cls;
    ensure_thread();
    size_t dlen = 0, llen = 0;
    uint8_t *d = copy_bytes(env, data_dir, &dlen);
    uint8_t *l = copy_bytes(env, lang, &llen);
    uint64_t h = bkb_open(d, dlen, l, llen);
    free(d);
    free(l);
    check_trap("bkb_open");
    return (jlong)h;
}

JNIEXPORT jint JNICALL JNI_FN(nativeEnsureQ6)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    if (handle == 0) return 0;
    uint64_t ok = bkb_ensure_q6((uint64_t)handle);
    check_trap("bkb_ensure_q6");
    return ok != 0 ? 1 : 0;
}

JNIEXPORT void JNICALL JNI_FN(nativeClose)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    if (handle != 0) {
        bkb_close((uint64_t)handle);
        trim_native_heap();
    }
    check_trap("bkb_close");
}

JNIEXPORT void JNICALL JNI_FN(nativeTrimMemory)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    if (handle != 0) {
        bkb_trim_memory((uint64_t)handle);
        trim_native_heap();
    }
    check_trap("bkb_trim_memory");
}

JNIEXPORT jint JNICALL JNI_FN(nativeAcceptContextFix)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    uint64_t ok = 0;
    if (handle != 0) ok = bkb_accept_context_fix((uint64_t)handle);
    check_trap("bkb_accept_context_fix");
    return (jint)ok;
}

static __thread uint8_t *tls_json_buf = NULL;
static __thread size_t tls_json_cap = 0;

static uint64_t read_state_mode(int mode, uint64_t handle, uint8_t *buf, size_t cap) {
    if (mode == 1) return bkb_layout(handle, buf, cap);
    if (mode == 2) return bkb_fast_state(handle, buf, cap);
    if (mode == 3) return bkb_fast_delta(handle, buf, cap);
    return bkb_state(handle, buf, cap);
}

static jbyteArray read_json(JNIEnv *env, jlong handle, int mode) {
    ensure_thread();
    if (handle == 0) return (*env)->NewByteArray(env, 0);
    const size_t cap0 = 65536;
    if (tls_json_cap < cap0) {
        free(tls_json_buf);
        tls_json_buf = (uint8_t *)malloc(cap0);
        tls_json_cap = tls_json_buf ? cap0 : 0;
    }
    if (!tls_json_buf) return (*env)->NewByteArray(env, 0);
    uint8_t *buf = tls_json_buf;
    size_t cap = tls_json_cap;
    uint64_t n = read_state_mode(mode, (uint64_t)handle, buf, cap);
    if (n > cap) {
        size_t ncap = (size_t)n + 16;
        uint8_t *bigger = (uint8_t *)realloc(buf, ncap);
        if (!bigger) return (*env)->NewByteArray(env, 0);
        tls_json_buf = bigger;
        tls_json_cap = ncap;
        buf = bigger;
        cap = ncap;
        n = read_state_mode(mode, (uint64_t)handle, buf, cap);
    }
    if (n > cap) n = cap;
    jbyteArray out = (*env)->NewByteArray(env, (jsize)n);
    if (out && n > 0) {
        (*env)->SetByteArrayRegion(env, out, 0, (jsize)n, (jbyte *)buf);
    }
    check_trap(mode == 1 ? "bkb_layout" : mode == 2 ? "bkb_fast_state"
               : mode == 3 ? "bkb_fast_delta" : "bkb_state");
    return out;
}

typedef uint64_t (*out_fn)(uint64_t, uint8_t *, size_t);
typedef uint64_t (*out_query_fn)(uint64_t, const uint8_t *, size_t, uint64_t, uint8_t *, size_t);

static jlong with_bytes(JNIEnv *env, jlong handle, jbyteArray arg,
                        uint64_t (*fn)(uint64_t, const uint8_t *, size_t),
                        const char *where);

static jbyteArray read_out_buffer(JNIEnv *env, jlong handle, out_fn fn, const char *where) {
    ensure_thread();
    if (handle == 0) return (*env)->NewByteArray(env, 0);
    const size_t base = 262144;
    if (tls_json_cap < base) {
        free(tls_json_buf);
        tls_json_buf = (uint8_t *)malloc(base);
        tls_json_cap = tls_json_buf ? base : 0;
    }
    if (!tls_json_buf) return (*env)->NewByteArray(env, 0);
    size_t cap = tls_json_cap;
    uint8_t *buf = tls_json_buf;
    uint64_t n = fn((uint64_t)handle, buf, cap);
    if (n > cap) {
        cap = (size_t)n + 16;
        uint8_t *bigger = (uint8_t *)realloc(buf, cap);
        if (!bigger) return (*env)->NewByteArray(env, 0);
        tls_json_buf = bigger;
        tls_json_cap = cap;
        buf = bigger;
        n = fn((uint64_t)handle, buf, cap);
    }
    if (n > cap) n = cap;
    jbyteArray out = (*env)->NewByteArray(env, (jsize)n);
    if (out && n > 0) {
        (*env)->SetByteArrayRegion(env, out, 0, (jsize)n, (jbyte *)buf);
    }
    check_trap(where);
    return out;
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetTextDeferred)(JNIEnv *env, jclass cls,
                                                     jlong handle, jbyteArray text) {
    (void)cls;
    return (jint)with_bytes(env, handle, text, bkb_set_text_deferred, "bkb_set_text_deferred");
}

JNIEXPORT jbyteArray JNICALL JNI_FN(nativeState)(JNIEnv *env, jclass cls, jlong handle) {
    (void)cls;
    return read_json(env, handle, 0);
}

JNIEXPORT jbyteArray JNICALL JNI_FN(nativeLayout)(JNIEnv *env, jclass cls, jlong handle) {
    (void)cls;
    return read_json(env, handle, 1);
}

JNIEXPORT jbyteArray JNICALL JNI_FN(nativeFastState)(JNIEnv *env, jclass cls, jlong handle) {
    (void)cls;
    return read_json(env, handle, 2);
}

JNIEXPORT jbyteArray JNICALL JNI_FN(nativeFastDeltaState)(JNIEnv *env, jclass cls, jlong handle) {
    (void)cls;
    return read_json(env, handle, 3);
}

JNIEXPORT jbyteArray JNICALL JNI_FN(nativeExportState)(JNIEnv *env, jclass cls, jlong handle) {
    (void)cls;
    return read_out_buffer(env, handle, bkb_export_state, "bkb_export_state");
}

JNIEXPORT jbyteArray JNICALL JNI_FN(nativeThemes)(JNIEnv *env, jclass cls, jlong handle) {
    (void)cls;
    return read_out_buffer(env, handle, bkb_themes, "bkb_themes");
}

JNIEXPORT jbyteArray JNICALL JNI_FN(nativeTransferExport)(JNIEnv *env, jclass cls, jlong handle, jint asJson) {
    (void)cls;
    ensure_thread();
    if (handle == 0) return (*env)->NewByteArray(env, 0);
    size_t cap = 262144;
    uint8_t *buf = (uint8_t *)malloc(cap);
    if (!buf) return (*env)->NewByteArray(env, 0);
    uint64_t n = bkb_transfer_export((uint64_t)handle, asJson ? 1u : 0u, buf, cap);
    if (n > cap) {
        cap = (size_t)n + 16;
        uint8_t *bigger = (uint8_t *)realloc(buf, cap);
        if (!bigger) {
            free(buf);
            return (*env)->NewByteArray(env, 0);
        }
        buf = bigger;
        n = bkb_transfer_export((uint64_t)handle, asJson ? 1u : 0u, buf, cap);
    }
    if (n > cap) n = cap;
    jbyteArray out = (*env)->NewByteArray(env, (jsize)n);
    if (out && n > 0) {
        (*env)->SetByteArrayRegion(env, out, 0, (jsize)n, (jbyte *)buf);
    }
    free(buf);
    check_trap("bkb_transfer_export");
    return out;
}

JNIEXPORT jbyteArray JNICALL JNI_FN(nativeEmojiSearch)(JNIEnv *env, jclass cls, jlong handle, jbyteArray query, jlong limit) {
    (void)cls;
    ensure_thread();
    if (handle == 0) return (*env)->NewByteArray(env, 0);
    size_t qlen = 0;
    uint8_t *q = copy_bytes(env, query, &qlen);
    const size_t base = 65536;
    if (tls_json_cap < base) {
        free(tls_json_buf);
        tls_json_buf = (uint8_t *)malloc(base);
        tls_json_cap = tls_json_buf ? base : 0;
    }
    if (!tls_json_buf) {
        free(q);
        return (*env)->NewByteArray(env, 0);
    }
    size_t cap = tls_json_cap;
    uint8_t *buf = tls_json_buf;
    uint64_t n = bkb_emoji_search((uint64_t)handle, q, qlen, (uint64_t)limit, buf, cap);
    if (n > cap) {
        cap = (size_t)n + 16;
        uint8_t *bigger = (uint8_t *)realloc(buf, cap);
        if (!bigger) {
            free(q);
            return (*env)->NewByteArray(env, 0);
        }
        tls_json_buf = bigger;
        tls_json_cap = cap;
        buf = bigger;
        n = bkb_emoji_search((uint64_t)handle, q, qlen, (uint64_t)limit, buf, cap);
    }
    free(q);
    if (n > cap) n = cap;
    jbyteArray out = (*env)->NewByteArray(env, (jsize)n);
    if (out && n > 0) {
        (*env)->SetByteArrayRegion(env, out, 0, (jsize)n, (jbyte *)buf);
    }
    check_trap("bkb_emoji_search");
    return out;
}

JNIEXPORT jint JNICALL JNI_FN(nativeImportState)(JNIEnv *env, jclass cls, jlong handle, jbyteArray text) {
    (void)cls;
    return (jint)with_bytes(env, handle, text, bkb_import_state, "bkb_import_state");
}

JNIEXPORT jint JNICALL JNI_FN(nativeImportStateAt)(JNIEnv *env, jclass cls, jlong handle, jbyteArray text, jlong nowMs) {
    (void)cls;
    ensure_thread();
    size_t len = 0;
    uint8_t *b = copy_bytes(env, text, &len);
    uint64_t r = bkb_import_state_at((uint64_t)handle, b, len, (int64_t)nowMs);
    free(b);
    check_trap("bkb_import_state_at");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeUndo)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env; (void)cls; ensure_thread();
    uint64_t r = bkb_undo((uint64_t)handle); check_trap("bkb_undo"); return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeRedo)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env; (void)cls; ensure_thread();
    uint64_t r = bkb_redo((uint64_t)handle); check_trap("bkb_redo"); return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeCopy)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env; (void)cls; ensure_thread();
    uint64_t r = bkb_copy((uint64_t)handle); check_trap("bkb_copy"); return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeCut)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env; (void)cls; ensure_thread();
    uint64_t r = bkb_cut((uint64_t)handle); check_trap("bkb_cut"); return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativePaste)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env; (void)cls; ensure_thread();
    uint64_t r = bkb_paste((uint64_t)handle); check_trap("bkb_paste"); return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeChooseText)(JNIEnv *env, jclass cls, jlong handle, jbyteArray text) {
    (void)cls;
    return (jint)with_bytes(env, handle, text, bkb_choose_text, "bkb_choose_text");
}

JNIEXPORT jint JNICALL JNI_FN(nativeInsertText)(JNIEnv *env, jclass cls, jlong handle, jbyteArray text) {
    (void)cls;
    return (jint)with_bytes(env, handle, text, bkb_insert_text, "bkb_insert_text");
}

JNIEXPORT jint JNICALL JNI_FN(nativeInsertAccent)(JNIEnv *env, jclass cls, jlong handle, jbyteArray text) {
    (void)cls;
    return (jint)with_bytes(env, handle, text, bkb_insert_accent, "bkb_insert_accent");
}

JNIEXPORT jint JNICALL JNI_FN(nativeSelectAll)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env; (void)cls; ensure_thread();
    uint64_t r = bkb_select_all((uint64_t)handle); check_trap("bkb_select_all"); return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeTrackpadToggle)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env; (void)cls; ensure_thread();
    uint64_t r = bkb_trackpad_toggle((uint64_t)handle); check_trap("bkb_trackpad_toggle"); return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeTrackpadMove)(JNIEnv *env, jclass cls, jlong handle, jint delta) {
    (void)env; (void)cls; ensure_thread();
    uint64_t r = bkb_trackpad_move((uint64_t)handle, (int32_t)delta); check_trap("bkb_trackpad_move"); return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeCursor)(JNIEnv *env, jclass cls, jlong handle, jbyteArray action) {
    (void)cls;
    return (jint)with_bytes(env, handle, action, bkb_cursor, "bkb_cursor");
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetMode)(JNIEnv *env, jclass cls, jlong handle, jbyteArray mode) {
    (void)cls;
    return (jint)with_bytes(env, handle, mode, bkb_set_mode, "bkb_set_mode");
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetShift)(JNIEnv *env, jclass cls, jlong handle, jbyteArray shift) {
    (void)cls;
    return (jint)with_bytes(env, handle, shift, bkb_set_shift, "bkb_set_shift");
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetVariant)(JNIEnv *env, jclass cls, jlong handle, jbyteArray variant) {
    (void)cls;
    return (jint)with_bytes(env, handle, variant, bkb_set_variant, "bkb_set_variant");
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetInput)(JNIEnv *env, jclass cls, jlong handle, jint inputType, jint capsMode, jint imeOptions) {
    (void)env; (void)cls; ensure_thread();
    uint64_t r = bkb_set_input((uint64_t)handle, (uint32_t)inputType, (uint32_t)capsMode, (uint32_t)imeOptions);
    check_trap("bkb_set_input");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetInputForField)(JNIEnv *env, jclass cls, jlong handle,
                                                      jint inputType, jint capsMode,
                                                      jint imeOptions, jint newField) {
    (void)env; (void)cls; ensure_thread();
    uint64_t r = bkb_set_input_for_field((uint64_t)handle, (uint32_t)inputType,
                                         (uint32_t)capsMode, (uint32_t)imeOptions,
                                         (uint32_t)newField);
    check_trap("bkb_set_input_for_field");
    return (jint)r;
}

static jint with_bytes_u32(JNIEnv *env, jlong handle, jbyteArray arg, jint flag,
                           uint64_t (*fn)(uint64_t, const uint8_t *, size_t, uint32_t), const char *where) {
    ensure_thread();
    size_t len = 0;
    uint8_t *b = copy_bytes(env, arg, &len);
    uint64_t r = fn((uint64_t)handle, b, len, (uint32_t)flag);
    free(b);
    check_trap(where);
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetSetting)(JNIEnv *env, jclass cls, jlong handle, jbyteArray key, jint on) {
    (void)cls;
    return with_bytes_u32(env, handle, key, on, bkb_set_setting, "bkb_set_setting");
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetPhonetic)(JNIEnv *env, jclass cls, jlong handle, jint on) {
    (void)env; (void)cls; ensure_thread();
    uint64_t r = bkb_set_phonetic((uint64_t)handle, on ? 1u : 0u);
    check_trap("bkb_set_phonetic");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetIncognito)(JNIEnv *env, jclass cls, jlong handle, jint on) {
    (void)env; (void)cls; ensure_thread();
    uint64_t r = bkb_set_incognito((uint64_t)handle, on ? 1u : 0u);
    check_trap("bkb_set_incognito");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeAddWord)(JNIEnv *env, jclass cls, jlong handle, jbyteArray word) {
    (void)cls; return (jint)with_bytes(env, handle, word, bkb_add_word, "bkb_add_word");
}

JNIEXPORT jint JNICALL JNI_FN(nativeRemoveWord)(JNIEnv *env, jclass cls, jlong handle, jbyteArray word) {
    (void)cls; return (jint)with_bytes(env, handle, word, bkb_remove_word, "bkb_remove_word");
}

JNIEXPORT jint JNICALL JNI_FN(nativeRemoveLearnedWord)(JNIEnv *env, jclass cls, jlong handle, jbyteArray word) {
    (void)cls; return (jint)with_bytes(env, handle, word, bkb_remove_learned_word, "bkb_remove_learned_word");
}

JNIEXPORT jint JNICALL JNI_FN(nativeClearLearnedWords)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env; (void)cls; ensure_thread();
    uint64_t r = bkb_clear_learned_words((uint64_t)handle);
    check_trap("bkb_clear_learned_words");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeBlockWord)(JNIEnv *env, jclass cls, jlong handle, jbyteArray word) {
    (void)cls; return (jint)with_bytes(env, handle, word, bkb_block_word, "bkb_block_word");
}

JNIEXPORT jint JNICALL JNI_FN(nativeUnblockWord)(JNIEnv *env, jclass cls, jlong handle, jbyteArray word) {
    (void)cls; return (jint)with_bytes(env, handle, word, bkb_unblock_word, "bkb_unblock_word");
}

JNIEXPORT jint JNICALL JNI_FN(nativeRememberClip)(JNIEnv *env, jclass cls, jlong handle, jbyteArray text, jlong time) {
    (void)cls;
    ensure_thread();
    size_t len = 0;
    uint8_t *b = copy_bytes(env, text, &len);
    uint64_t r = bkb_remember_clip((uint64_t)handle, b, len, (int64_t)time);
    free(b);
    check_trap("bkb_remember_clip");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetClipboardText)(JNIEnv *env, jclass cls, jlong handle, jbyteArray text) {
    (void)cls; return (jint)with_bytes(env, handle, text, bkb_set_clipboard_text, "bkb_set_clipboard_text");
}

JNIEXPORT jint JNICALL JNI_FN(nativeClipboardDelete)(JNIEnv *env, jclass cls, jlong handle, jbyteArray text) {
    (void)cls; return (jint)with_bytes(env, handle, text, bkb_clipboard_delete, "bkb_clipboard_delete");
}

JNIEXPORT jint JNICALL JNI_FN(nativeClipboardClear)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env; (void)cls; ensure_thread();
    uint64_t r = bkb_clipboard_clear((uint64_t)handle); check_trap("bkb_clipboard_clear"); return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeClipboardClearUnpinned)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env; (void)cls; ensure_thread();
    uint64_t r = bkb_clipboard_clear_unpinned((uint64_t)handle); check_trap("bkb_clipboard_clear_unpinned"); return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeClipboardSetPinned)(JNIEnv *env, jclass cls, jlong handle, jbyteArray text, jint pinned) {
    (void)cls;
    ensure_thread();
    size_t len = 0;
    uint8_t *b = copy_bytes(env, text, &len);
    uint64_t r = bkb_set_clipboard_pin((uint64_t)handle, b, len, pinned ? 1u : 0u);
    free(b);
    check_trap("bkb_set_clipboard_pin");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeLauncherAdd)(JNIEnv *env, jclass cls, jlong handle, jbyteArray component, jbyteArray label, jint floating) {
    (void)cls;
    ensure_thread();
    size_t clen = 0, llen = 0;
    uint8_t *c = copy_bytes(env, component, &clen);
    uint8_t *l = copy_bytes(env, label, &llen);
    uint64_t r = bkb_launcher_add((uint64_t)handle, c, clen, l, llen, floating ? 1u : 0u);
    free(c); free(l);
    check_trap("bkb_launcher_add");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeLauncherRemove)(JNIEnv *env, jclass cls, jlong handle, jbyteArray component) {
    (void)cls; return (jint)with_bytes(env, handle, component, bkb_launcher_remove, "bkb_launcher_remove");
}

JNIEXPORT jint JNICALL JNI_FN(nativeToggleExtension)(JNIEnv *env, jclass cls, jlong handle, jbyteArray key, jint on) {
    (void)cls;
    return with_bytes_u32(env, handle, key, on, bkb_toggle_extension, "bkb_toggle_extension");
}

JNIEXPORT jint JNICALL JNI_FN(nativeTransferImport)(JNIEnv *env, jclass cls, jlong handle, jbyteArray text) {
    (void)cls; return (jint)with_bytes(env, handle, text, bkb_transfer_import, "bkb_transfer_import");
}

static jlong with_bytes(JNIEnv *env, jlong handle, jbyteArray arg,
                        uint64_t (*fn)(uint64_t, const uint8_t *, size_t),
                        const char *where) {
    ensure_thread();
    if (handle == 0) return 0;
    size_t len = 0;
    uint8_t *b = copy_bytes(env, arg, &len);
    uint64_t r = fn((uint64_t)handle, b, len);
    free(b);
    check_trap(where);
    return (jlong)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeTap)(JNIEnv *env, jclass cls,
                                         jlong handle, jbyteArray label) {
    (void)cls;
    return (jint)with_bytes(env, handle, label, bkb_tap, "bkb_tap");
}

JNIEXPORT jint JNICALL JNI_FN(nativeSlideTap)(JNIEnv *env, jclass cls,
                                              jlong handle, jbyteArray label,
                                              jint fromShift) {
    (void)cls;
    return with_bytes_u32(env, handle, label, fromShift, bkb_slide_tap, "bkb_slide_tap");
}

JNIEXPORT jint JNICALL JNI_FN(nativeTapAt)(JNIEnv *env, jclass cls,
                                           jlong handle, jbyteArray label,
                                           jdouble dx, jdouble dy) {
    (void)cls;
    ensure_thread();
    size_t len = 0;
    uint8_t *buf = copy_bytes(env, label, &len);
    uint64_t r = bkb_tap_at((uint64_t)handle, buf, len, (double)dx, (double)dy);
    free(buf);
    check_trap("bkb_tap_at");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeTapDeferred)(JNIEnv *env, jclass cls,
                                                 jlong handle, jbyteArray label,
                                                 jdouble dx, jdouble dy) {
    (void)cls;
    ensure_thread();
    size_t len = 0;
    uint8_t *buf = copy_bytes(env, label, &len);
    uint64_t r = bkb_tap_deferred((uint64_t)handle, buf, len, (double)dx, (double)dy);
    free(buf);
    check_trap("bkb_tap_deferred");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeEnterNewline)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    uint64_t r = bkb_enter_newline((uint64_t)handle);
    check_trap("bkb_enter_newline");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeEnterAction)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    uint64_t r = bkb_enter_action((uint64_t)handle);
    check_trap("bkb_enter_action");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeDeleteWord)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    uint64_t r = bkb_delete_word((uint64_t)handle);
    check_trap("bkb_delete_word");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeSideFlick)(JNIEnv *env, jclass cls, jlong handle, jint left) {
    (void)env;
    (void)cls;
    ensure_thread();
    uint64_t r = bkb_side_flick((uint64_t)handle, (uint32_t)(left != 0));
    check_trap("bkb_side_flick");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeSwipe)(JNIEnv *env, jclass cls, jlong handle,
                                           jdoubleArray xs, jdoubleArray ys,
                                           jlong duration_ms) {
    (void)cls;
    ensure_thread();
    if (handle == 0) return 0;
    jsize nx = xs ? (*env)->GetArrayLength(env, xs) : 0;
    jsize ny = ys ? (*env)->GetArrayLength(env, ys) : 0;
    if (nx <= 0 || nx != ny) return 0;
    jdouble *bx = (jdouble *)malloc(sizeof(jdouble) * (size_t)nx);
    jdouble *by = (jdouble *)malloc(sizeof(jdouble) * (size_t)ny);
    if (!bx || !by) {
        free(bx);
        free(by);
        return 0;
    }
    (*env)->GetDoubleArrayRegion(env, xs, 0, nx, bx);
    (*env)->GetDoubleArrayRegion(env, ys, 0, ny, by);
    uint64_t r = bkb_swipe((uint64_t)handle, bx, (size_t)nx, by, (size_t)ny,
                           (int64_t)duration_ms);
    free(bx);
    free(by);
    check_trap("bkb_swipe");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetDefer)(JNIEnv *env, jclass cls,
                                              jlong handle, jint on) {
    (void)env;
    (void)cls;
    ensure_thread();
    uint64_t r = bkb_set_defer((uint64_t)handle, (uint32_t)on);
    check_trap("bkb_set_defer");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeRefreshCandidates)(JNIEnv *env, jclass cls,
                                                       jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    uint64_t r = bkb_refresh_candidates((uint64_t)handle);
    check_trap("bkb_refresh_candidates");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeExpandCandidates)(JNIEnv *env, jclass cls,
                                                      jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    uint64_t r = bkb_expand_candidates((uint64_t)handle);
    check_trap("bkb_expand_candidates");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeChoose)(JNIEnv *env, jclass cls,
                                            jlong handle, jlong index) {
    (void)env;
    (void)cls;
    ensure_thread();
    uint64_t r = bkb_choose((uint64_t)handle, (uint64_t)index);
    check_trap("bkb_choose");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeCycle)(JNIEnv *env, jclass cls,
                                           jlong handle, jint delta) {
    (void)env;
    (void)cls;
    ensure_thread();
    uint64_t r = bkb_cycle((uint64_t)handle, (int32_t)delta);
    check_trap("bkb_cycle");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeToggleWord)(JNIEnv *env, jclass cls, jlong handle, jbyteArray word) {
    (void)cls;
    return (jint)with_bytes(env, handle, word, bkb_toggle_word, "bkb_toggle_word");
}

JNIEXPORT jint JNICALL JNI_FN(nativeToggleCurrentWord)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    uint64_t r = bkb_toggle_current_word((uint64_t)handle);
    check_trap("bkb_toggle_current_word");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeToggleCandidateWord)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    uint64_t r = bkb_toggle_candidate_word((uint64_t)handle);
    check_trap("bkb_toggle_candidate_word");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeRevert)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    uint64_t r = bkb_revert((uint64_t)handle);
    check_trap("bkb_revert");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetLang)(JNIEnv *env, jclass cls,
                                             jlong handle, jbyteArray lang) {
    (void)cls;
    return (jint)with_bytes(env, handle, lang, bkb_set_lang, "bkb_set_lang");
}

JNIEXPORT jint JNICALL JNI_FN(nativeToggleLang)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    uint64_t r = bkb_toggle_lang((uint64_t)handle);
    check_trap("bkb_toggle_lang");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetText)(JNIEnv *env, jclass cls,
                                             jlong handle, jbyteArray text) {
    (void)cls;
    return (jint)with_bytes(env, handle, text, bkb_set_text, "bkb_set_text");
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetTheme)(JNIEnv *env, jclass cls,
                                              jlong handle, jbyteArray name) {
    (void)cls;
    return (jint)with_bytes(env, handle, name, bkb_set_theme, "bkb_set_theme");
}

static jint with_string(JNIEnv *env, jlong handle, jstring arg,
                        uint64_t (*fn)(uint64_t, const uint8_t *, size_t),
                        const char *where) {
    ensure_thread();
    if (handle == 0) return 0;
    uint8_t stack[256];
    size_t len = 0;
    uint8_t *to_free = NULL;
    uint8_t *b = java_string_utf8(env, arg, stack, sizeof(stack), &len, &to_free);
    if (!b) return 0;
    uint64_t r = fn((uint64_t)handle, b, len);
    free(to_free);
    check_trap(where);
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeTapUtf8)(JNIEnv *env, jclass cls,
                                             jlong handle, jstring label) {
    (void)cls;
    return with_string(env, handle, label, bkb_tap, "bkb_tap");
}

JNIEXPORT jint JNICALL JNI_FN(nativeSlideTapUtf8)(JNIEnv *env, jclass cls,
                                                  jlong handle, jstring label,
                                                  jint fromShift) {
    (void)cls;
    ensure_thread();
    uint8_t stack[256];
    size_t len = 0;
    uint8_t *to_free = NULL;
    uint8_t *b = java_string_utf8(env, label, stack, sizeof(stack), &len, &to_free);
    if (!b) return 0;
    uint64_t r = bkb_slide_tap((uint64_t)handle, b, len, fromShift ? 1u : 0u);
    free(to_free);
    check_trap("bkb_slide_tap");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeTapDeferredUtf8)(JNIEnv *env, jclass cls,
                                                     jlong handle, jstring label,
                                                     jdouble dx, jdouble dy) {
    (void)cls;
    ensure_thread();
    uint8_t stack[128];
    size_t len = 0;
    uint8_t *to_free = NULL;
    uint8_t *b = java_string_utf8(env, label, stack, sizeof(stack), &len, &to_free);
    if (!b) return 0;
    uint64_t r = bkb_tap_deferred((uint64_t)handle, b, len, (double)dx, (double)dy);
    free(to_free);
    check_trap("bkb_tap_deferred");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetTextDeferredUtf8)(JNIEnv *env, jclass cls,
                                                         jlong handle, jstring text) {
    (void)cls;
    return with_string(env, handle, text, bkb_set_text_deferred, "bkb_set_text_deferred");
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetLog)(JNIEnv *env, jclass cls,
                                            jlong handle, jbyteArray level, jlong capacity) {
    (void)cls;
    ensure_thread();
    if (handle == 0) return 0;
    size_t len = 0;
    uint8_t *b = copy_bytes(env, level, &len);
    uint64_t r = bkb_set_log((uint64_t)handle, b, len, (uint64_t)capacity);
    free(b);
    check_trap("bkb_set_log");
    return (jint)r;
}

JNIEXPORT jlong JNICALL JNI_FN(nativeLogPending)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    if (handle == 0) return 0;
    uint64_t n = bkb_log_pending((uint64_t)handle);
    check_trap("bkb_log_pending");
    return (jlong)n;
}

JNIEXPORT jbyteArray JNICALL JNI_FN(nativeLogDrain)(JNIEnv *env, jclass cls, jlong handle) {
    (void)cls;
    ensure_thread();
    if (handle == 0) return (*env)->NewByteArray(env, 0);
    const size_t cap = 65536;
    uint8_t *buf = (uint8_t *)malloc(cap);
    if (!buf) return (*env)->NewByteArray(env, 0);
    uint64_t n = bkb_log_drain((uint64_t)handle, buf, cap);
    if (n > cap) n = cap;
    jbyteArray out = (*env)->NewByteArray(env, (jsize)n);
    if (out && n > 0) {
        (*env)->SetByteArrayRegion(env, out, 0, (jsize)n, (jbyte *)buf);
    }
    free(buf);
    check_trap("bkb_log_drain");
    return out;
}

JNIEXPORT jint JNICALL JNI_FN(nativeMetricsEnable)(JNIEnv *env, jclass cls,
                                                   jlong handle, jlong capacity) {
    (void)env;
    (void)cls;
    ensure_thread();
    if (handle == 0) return 0;
    uint64_t r = bkb_metrics_enable((uint64_t)handle, (uint64_t)capacity);
    check_trap("bkb_metrics_enable");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeMetricsClear)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    if (handle == 0) return 0;
    uint64_t r = bkb_metrics_clear((uint64_t)handle);
    check_trap("bkb_metrics_clear");
    return (jint)r;
}

JNIEXPORT jbyteArray JNICALL JNI_FN(nativeMetricsSnapshot)(JNIEnv *env, jclass cls,
                                                           jlong handle) {
    (void)cls;
    ensure_thread();
    if (handle == 0) return (*env)->NewByteArray(env, 0);
    const size_t cap = 65536;
    uint8_t *buf = (uint8_t *)malloc(cap);
    if (!buf) return (*env)->NewByteArray(env, 0);
    uint64_t n = bkb_metrics_snapshot((uint64_t)handle, buf, cap);
    if (n > cap) n = cap;
    jbyteArray out = (*env)->NewByteArray(env, (jsize)n);
    if (out && n > 0) {
        (*env)->SetByteArrayRegion(env, out, 0, (jsize)n, (jbyte *)buf);
    }
    free(buf);
    check_trap("bkb_metrics_snapshot");
    return out;
}

JNIEXPORT jbyteArray JNICALL JNI_FN(nativeTuningCatalog)(JNIEnv *env, jclass cls,
                                                         jlong handle) {
    (void)cls;
    return read_out_buffer(env, handle, bkb_tuning_catalog, "bkb_tuning_catalog");
}

JNIEXPORT jbyteArray JNICALL JNI_FN(nativeTuningStatus)(JNIEnv *env, jclass cls,
                                                        jlong handle) {
    (void)cls;
    return read_out_buffer(env, handle, bkb_tuning_status, "bkb_tuning_status");
}

JNIEXPORT jbyteArray JNICALL JNI_FN(nativeTunerStatus)(JNIEnv *env, jclass cls,
                                                       jlong handle) {
    (void)cls;
    return read_out_buffer(env, handle, bkb_tuner_status, "bkb_tuner_status");
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetTuning)(JNIEnv *env, jclass cls, jlong handle,
                                               jbyteArray key, jdouble value) {
    (void)cls;
    ensure_thread();
    if (handle == 0) return 0;
    size_t len = 0;
    uint8_t *b = copy_bytes(env, key, &len);
    uint64_t r = bkb_set_tuning((uint64_t)handle, b, len, (double)value);
    free(b);
    check_trap("bkb_set_tuning");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeApplyTuningPreset)(JNIEnv *env, jclass cls,
                                                       jlong handle, jbyteArray preset) {
    (void)cls;
    return (jint)with_bytes(env, handle, preset, bkb_apply_tuning_preset,
                            "bkb_apply_tuning_preset");
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetAutocorrectFeature)(JNIEnv *env, jclass cls,
                                                            jlong handle, jbyteArray key,
                                                            jint on) {
    (void)cls;
    return with_bytes_u32(env, handle, key, on, bkb_set_autocorrect_feature,
                          "bkb_set_autocorrect_feature");
}

JNIEXPORT jint JNICALL JNI_FN(nativeApplyAutocorrectProfile)(JNIEnv *env, jclass cls,
                                                             jlong handle, jbyteArray id) {
    (void)cls;
    return (jint)with_bytes(env, handle, id, bkb_apply_autocorrect_profile,
                            "bkb_apply_autocorrect_profile");
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetAutocorrectScoringMode)(JNIEnv *env, jclass cls,
                                                               jlong handle, jbyteArray mode) {
    (void)cls;
    return (jint)with_bytes(env, handle, mode, bkb_set_autocorrect_scoring_mode,
                            "bkb_set_autocorrect_scoring_mode");
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetAutocorrectScoringVariant)(JNIEnv *env, jclass cls,
                                                                  jlong handle,
                                                                  jbyteArray variant) {
    (void)cls;
    return (jint)with_bytes(env, handle, variant, bkb_set_autocorrect_scoring_variant,
                            "bkb_set_autocorrect_scoring_variant");
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetAutocorrectGuard)(JNIEnv *env, jclass cls,
                                                         jlong handle, jbyteArray guard) {
    (void)cls;
    return (jint)with_bytes(env, handle, guard, bkb_set_autocorrect_guard,
                            "bkb_set_autocorrect_guard");
}

JNIEXPORT jint JNICALL JNI_FN(nativeResetAutocorrectRuntime)(JNIEnv *env, jclass cls,
                                                             jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    if (handle == 0) return 0;
    uint64_t r = bkb_reset_autocorrect_runtime_config((uint64_t)handle);
    check_trap("bkb_reset_autocorrect_runtime_config");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeResetTuning)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    if (handle == 0) return 0;
    uint64_t r = bkb_reset_tuning((uint64_t)handle);
    check_trap("bkb_reset_tuning");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeSetTunerEnabled)(JNIEnv *env, jclass cls, jlong handle,
                                                     jint on) {
    (void)env;
    (void)cls;
    ensure_thread();
    if (handle == 0) return 0;
    uint64_t r = bkb_set_tuner_enabled((uint64_t)handle, on ? 1u : 0u);
    check_trap("bkb_set_tuner_enabled");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeTunerApply)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    if (handle == 0) return 0;
    uint64_t r = bkb_tuner_apply((uint64_t)handle);
    check_trap("bkb_tuner_apply");
    return (jint)r;
}

JNIEXPORT jint JNICALL JNI_FN(nativeResetTuner)(JNIEnv *env, jclass cls, jlong handle) {
    (void)env;
    (void)cls;
    ensure_thread();
    if (handle == 0) return 0;
    uint64_t r = bkb_tuner_reset((uint64_t)handle);
    check_trap("bkb_tuner_reset");
    return (jint)r;
}
