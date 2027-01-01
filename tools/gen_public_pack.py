#!/usr/bin/env python3
"""Generate the strict-permissive public data pack for betterkb.

Inputs are pinned by URL and SHA-256 and fetched into a cache directory
outside the repository. The generator never reads legacy data/ files or the
network. It writes data/public/*, data/licenses/public/* and the manifest.

Modes:
  --sources-dir DIR --out DIR   regenerate pack, licenses and manifest
  --self-test                   tiny pure-Python self-test (no sources)
"""

from __future__ import annotations

import argparse
import gzip
import hashlib
import json
import re
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_OUT = ROOT / "data" / "public"
DEFAULT_LICENSES_OUT = ROOT / "data" / "licenses" / "public"
GENERATOR_REL = "tools/gen_public_pack.py"
GENERATOR_VERSION = "1.0.0"
PACK_NAME = "betterkb-public-data"
PACK_VERSION = 1

AOSP_COMMIT = "127336e9f29d69607eab55982324b210279ae8c5"
AOSP_BASE = (
    "https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+"
    f"/{AOSP_COMMIT}/dictionaries"
)
UNICODE_VERSION = "18.0.0"
UNICODE_UCD_URL = (
    f"https://www.unicode.org/Public/{UNICODE_VERSION}/ucd/UnicodeData.txt"
)
UNICODE_EMOJI_URL = (
    f"https://www.unicode.org/Public/{UNICODE_VERSION}/emoji/emoji-test.txt"
)
UNICODE_LICENSE_URL = "https://www.unicode.org/license.txt"
EMOJILIB_COMMIT = "b4da69426d5dc6e8c8c02c09b163ff3e7160b316"
EMOJILIB_JSON_URL = (
    "https://raw.githubusercontent.com/muan/emojilib/"
    f"{EMOJILIB_COMMIT}/dist/emoji-en-US.json"
)
EMOJILIB_LICENSE_URL = (
    "https://raw.githubusercontent.com/muan/emojilib/"
    f"{EMOJILIB_COMMIT}/LICENSE"
)
REPO_URL = "https://github.com/gigvwvtt/betterkb"

ALLOWED_LICENSES = [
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
]

LICENSE_FILES = [
    {
        "path": "data/licenses/public/Apache-2.0.txt",
        "source_file": "Apache-2.0.txt",
        "sha256": "cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30",
        "description": "Apache License 2.0 full text",
        "url": "https://www.apache.org/licenses/LICENSE-2.0.txt",
    },
    {
        "path": "data/licenses/public/AOSP-LatinIME-NOTICE.txt",
        "source_file": "AOSP-NOTICE.txt",
        "sha256": "d04394c729fc9fda050d5733d8ee11663fb54fe54d94532de968cf85c1cc42fb",
        "description": "AOSP LatinIME NOTICE",
        "url": f"https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/{AOSP_COMMIT}/NOTICE",
    },
    {
        "path": "data/licenses/public/Unicode-3.0.txt",
        "source_file": "Unicode-3.0.txt",
        "sha256": "03a3b92269da0ea598414e4bd3a1684731ab824ee00c25069f1229c8df07210d",
        "description": "Unicode License V3",
        "url": UNICODE_LICENSE_URL,
    },
    {
        "path": "data/licenses/public/MIT-emojilib.txt",
        "source_file": "MIT-emojilib.txt",
        "sha256": "da00c2955742e85d06f80a34f5142f96a6167df2d8762b2dc5a998c9f919a715",
        "description": "emojilib MIT license text",
        "url": EMOJILIB_LICENSE_URL,
    },
    {
        "path": "data/licenses/public/MIT-betterkb.txt",
        "source_file": "MIT-betterkb.txt",
        "sha256": "cde7fddaa97a1ed0396e99407199a7a43bd65c872e0f09ee479c0a53d5a83106",
        "description": "betterkb MIT license text for authored tables and compilation",
        "url": REPO_URL,
    },
]

INPUT_FILES = [
    {
        "file": "ru_wordlist.combined.gz",
        "sha256": "8ef73a234018d23f5ca9ccc6cb65adecfd5667e87a8b6c6f1ed13ab86abad16e",
        "url": f"{AOSP_BASE}/ru_wordlist.combined.gz?format=TEXT",
    },
    {
        "file": "en_US_wordlist.combined.gz",
        "sha256": "0f78dd455b532be169a23f233227b811fabced4b5bd7fc9c40cc05839793bcbd",
        "url": f"{AOSP_BASE}/en_US_wordlist.combined.gz?format=TEXT",
    },
    {
        "file": "UnicodeData.txt",
        "sha256": "0736451de439ae7baf1425136617da495e09ee5afbe6e394374db7009ea08950",
        "url": UNICODE_UCD_URL,
    },
    {
        "file": "emoji-test.txt",
        "sha256": "8f3735cda1f92a779d78af67cf86066bb1f07143dc22f2ac29394d9bc57ab21a",
        "url": UNICODE_EMOJI_URL,
    },
    {
        "file": "emoji-en-US.json",
        "sha256": "7974e9162e1505aa1b02d07a04e4eefa5c51864d6c32e477121c635201e2eca2",
        "url": EMOJILIB_JSON_URL,
    },
] + [
    {"file": entry["source_file"], "sha256": entry["sha256"], "url": entry["url"]}
    for entry in LICENSE_FILES
]

AOSP_RU_SOURCE = {
    "id": "aosp_latinime_ru",
    "name": "AOSP LatinIME Russian combined wordlist",
    "url": f"{AOSP_BASE}/ru_wordlist.combined.gz?format=TEXT",
    "revision": AOSP_COMMIT,
    "sha256": "8ef73a234018d23f5ca9ccc6cb65adecfd5667e87a8b6c6f1ed13ab86abad16e",
    "license": "Apache-2.0",
    "license_text": "data/licenses/public/Apache-2.0.txt",
    "notice_text": "data/licenses/public/AOSP-LatinIME-NOTICE.txt",
    "attribution": "Android Open Source Project, LatinIME Russian wordlist",
    "changes": (
        "base64/gzip decoded, parsed word/f/flags fields, dropped abbreviation, "
        "shortcut and not-a-word flags, lowercased, filtered to Russian letters "
        "and hyphen, kept maximum f per word, sorted by descending f then word; "
        "f is the AOSP dictionary weight (0..255), not a raw corpus count"
    ),
}
AOSP_EN_SOURCE = {
    "id": "aosp_latinime_en",
    "name": "AOSP LatinIME English (US) combined wordlist",
    "url": f"{AOSP_BASE}/en_US_wordlist.combined.gz?format=TEXT",
    "revision": AOSP_COMMIT,
    "sha256": "0f78dd455b532be169a23f233227b811fabced4b5bd7fc9c40cc05839793bcbd",
    "license": "Apache-2.0",
    "license_text": "data/licenses/public/Apache-2.0.txt",
    "notice_text": "data/licenses/public/AOSP-LatinIME-NOTICE.txt",
    "attribution": "Android Open Source Project, LatinIME English (US) wordlist",
    "changes": (
        "base64/gzip decoded, parsed word/f/flags fields, dropped abbreviation, "
        "shortcut and not-a-word flags, lowercased, filtered to lowercase Latin "
        "letters, apostrophe and hyphen, kept maximum f per word, sorted by "
        "descending f then word; f is the AOSP dictionary weight (0..255), not "
        "a raw corpus count"
    ),
}
UNICODE_UCD_SOURCE = {
    "id": "unicode_ucd_18",
    "name": "Unicode Character Database 18.0.0 (UnicodeData.txt)",
    "url": UNICODE_UCD_URL,
    "revision": f"unicode-{UNICODE_VERSION}",
    "sha256": "0736451de439ae7baf1425136617da495e09ee5afbe6e394374db7009ea08950",
    "license": "Unicode-3.0",
    "license_text": "data/licenses/public/Unicode-3.0.txt",
    "attribution": "Unicode, Inc. Unicode Data Files",
    "changes": (
        "parsed canonical decompositions for Latin letters with ASCII base and "
        "combining marks; emitted only base-to-alternate accent mappings"
    ),
}
UNICODE_EMOJI_SOURCE = {
    "id": "unicode_emoji_test_18",
    "name": "Unicode Emoji 18.0 emoji-test.txt",
    "url": UNICODE_EMOJI_URL,
    "revision": f"unicode-{UNICODE_VERSION}",
    "sha256": "8f3735cda1f92a779d78af67cf86066bb1f07143dc22f2ac29394d9bc57ab21a",
    "license": "Unicode-3.0",
    "license_text": "data/licenses/public/Unicode-3.0.txt",
    "attribution": "Unicode, Inc. Emoji Keyboard/Display Test Data",
    "changes": (
        "kept fully-qualified status rows and group headings, mapped Unicode "
        "groups to betterkb catalog categories, kept CLDR order"
    ),
}
EMOJILIB_SOURCE = {
    "id": "emojilib",
    "name": "muan/emojilib emoji-en-US.json",
    "url": EMOJILIB_JSON_URL,
    "revision": EMOJILIB_COMMIT,
    "sha256": "7974e9162e1505aa1b02d07a04e4eefa5c51864d6c32e477121c635201e2eca2",
    "license": "MIT",
    "license_text": "data/licenses/public/MIT-emojilib.txt",
    "attribution": "Copyright (c) 2014 Mu-An Chiou",
    "changes": (
        "lowercased keywords, split whitespace-containing keywords into search "
        "tokens, deduplicated tokens preserving source order, emitted one TSV "
        "row per emoji in Unicode emoji-test order then codepoint order"
    ),
}
AUTHORED_SOURCE = {
    "id": "authored_betterkb",
    "name": "betterkb authored public pack tables",
    "url": REPO_URL,
    "revision": f"generator-{GENERATOR_VERSION}",
    "sha256": "",  # filled with the pinned generator file hash
    "license": "MIT",
    "license_text": "data/licenses/public/MIT-betterkb.txt",
    "attribution": "Copyright (c) 2026 betterkb contributors",
    "changes": "authored from scratch for the public pack; no legacy data copied",
}

# ---------------------------------------------------------------------------
# Authored tables (MIT). Keep these clean-room and reproducible.
# ---------------------------------------------------------------------------

# Russian emoji suggestion rules. Parser accepts exact and stem rows.
EMOJI_RULES = [
    ("exact", "привет", "👋"), ("exact", "здравствуй", "👋"), ("exact", "пока", "👋"),
    ("exact", "спасибо", "🙏"), ("exact", "пожалуйста", "🙏"), ("exact", "извини", "🙇"),
    ("exact", "прости", "🙇"), ("exact", "да", "✅"), ("exact", "нет", "❌"),
    ("exact", "ок", "👌"), ("exact", "окей", "👌"), ("exact", "хорошо", "👍"),
    ("exact", "отлично", "🌟"), ("exact", "плохо", "👎"), ("exact", "супер", "🎉"),
    ("exact", "ура", "🎉"), ("exact", "поздравляю", "🎉"), ("exact", "с днем рождения", "🎂"),
    ("exact", "любовь", "❤️"), ("exact", "люблю", "❤️"), ("exact", "сердце", "❤️"),
    ("exact", "поцелуй", "😘"), ("exact", "обнимаю", "🤗"), ("exact", "скучаю", "🥺"),
    ("exact", "смешно", "😂"), ("exact", "смех", "😂"), ("exact", "лол", "😂"),
    ("exact", "хаха", "😄"), ("exact", "улыбка", "😊"), ("exact", "улыбаюсь", "😊"),
    ("exact", "рад", "😊"), ("exact", "рада", "😊"), ("exact", "грустно", "😢"),
    ("exact", "плачу", "😭"), ("exact", "слезы", "😢"), ("exact", "злой", "😠"),
    ("exact", "злюсь", "😠"), ("exact", "сердит", "😠"), ("exact", "устал", "😴"),
    ("exact", "устала", "😴"), ("exact", "сон", "😴"), ("exact", "сплю", "😴"),
    ("exact", "ночь", "🌙"), ("exact", "луна", "🌙"), ("exact", "звезды", "✨"),
    ("exact", "солнце", "☀️"), ("exact", "лето", "☀️"), ("exact", "жара", "🔥"),
    ("exact", "зима", "❄️"), ("exact", "снег", "❄️"), ("exact", "холод", "🥶"),
    ("exact", "дождь", "🌧️"), ("exact", "гроза", "⛈️"), ("exact", "ветер", "💨"),
    ("exact", "вода", "💧"), ("exact", "море", "🌊"), ("exact", "волна", "🌊"),
    ("exact", "огонь", "🔥"), ("exact", "пламя", "🔥"), ("exact", "дым", "💨"),
    ("exact", "кот", "🐱"), ("exact", "кошка", "🐱"), ("exact", "котенок", "🐱"),
    ("exact", "котик", "🐱"), ("exact", "пес", "🐶"), ("exact", "пёс", "🐶"),
    ("exact", "собака", "🐶"), ("exact", "щенок", "🐶"), ("exact", "мышь", "🐭"),
    ("exact", "лиса", "🦊"), ("exact", "заяц", "🐰"), ("exact", "медведь", "🐻"),
    ("exact", "волк", "🐺"), ("exact", "тигр", "🐯"), ("exact", "лев", "🦁"),
    ("exact", "корова", "🐮"), ("exact", "свинья", "🐷"), ("exact", "лошадь", "🐴"),
    ("exact", "птица", "🐦"), ("exact", "рыба", "🐟"), ("exact", "акула", "🦈"),
    ("exact", "бабочка", "🦋"), ("exact", "пчела", "🐝"), ("exact", "паук", "🕷️"),
    ("exact", "цветок", "🌸"), ("exact", "роза", "🌹"), ("exact", "ромашка", "🌼"),
    ("exact", "дерево", "🌳"), ("exact", "лес", "🌲"), ("exact", "лист", "🍃"),
    ("exact", "еда", "🍽️"), ("exact", "голод", "🍽️"), ("exact", "завтрак", "🍳"),
    ("exact", "обед", "🍲"), ("exact", "ужин", "🍲"), ("exact", "хлеб", "🍞"),
    ("exact", "сыр", "🧀"), ("exact", "мясо", "🍖"), ("exact", "пицца", "🍕"),
    ("exact", "суши", "🍣"), ("exact", "яблоко", "🍎"), ("exact", "банан", "🍌"),
    ("exact", "ягода", "🍓"), ("exact", "торт", "🎂"), ("exact", "праздник", "🎉"),
    ("exact", "чай", "🍵"), ("exact", "кофе", "☕"), ("exact", "вода", "💧"),
    ("exact", "напиток", "🥤"), ("exact", "дом", "🏠"), ("exact", "дома", "🏠"),
    ("exact", "работа", "💼"), ("exact", "офис", "🏢"), ("exact", "школа", "🏫"),
    ("exact", "университет", "🎓"), ("exact", "книга", "📚"), ("exact", "читать", "📖"),
    ("exact", "писать", "✍️"), ("exact", "письмо", "✉️"), ("exact", "телефон", "📱"),
    ("exact", "компьютер", "💻"), ("exact", "интернет", "🌐"), ("exact", "музыка", "🎵"),
    ("exact", "песня", "🎵"), ("exact", "танцы", "💃"), ("exact", "кино", "🎬"),
    ("exact", "фото", "📷"), ("exact", "камера", "📷"), ("exact", "видео", "🎥"),
    ("exact", "игра", "🎮"), ("exact", "спорт", "🏅"), ("exact", "футбол", "⚽"),
    ("exact", "баскетбол", "🏀"), ("exact", "теннис", "🎾"), ("exact", "бег", "🏃"),
    ("exact", "машина", "🚗"), ("exact", "авто", "🚗"), ("exact", "автобус", "🚌"),
    ("exact", "поезд", "🚆"), ("exact", "самолет", "✈️"), ("exact", "корабль", "🚢"),
    ("exact", "велосипед", "🚲"), ("exact", "дорога", "🛣️"), ("exact", "город", "🏙️"),
    ("exact", "страна", "🌍"), ("exact", "мир", "🌍"), ("exact", "путешествие", "🧳"),
    ("exact", "подарок", "🎁"), ("exact", "деньги", "💰"), ("exact", "покупка", "🛒"),
    ("exact", "время", "⏰"), ("exact", "час", "⏰"), ("exact", "минута", "⏱️"),
    ("exact", "день", "📅"), ("exact", "неделя", "📅"), ("exact", "месяц", "📅"),
    ("exact", "успех", "🏆"), ("exact", "победа", "🏆"), ("exact", "сила", "💪"),
    ("exact", "идея", "💡"), ("exact", "вопрос", "❓"), ("exact", "ответ", "💬"),
    ("exact", "секрет", "🤫"), ("exact", "шок", "😱"), ("exact", "вау", "😮"),
    ("exact", "хм", "🤔"), ("exact", "думаю", "🤔"), ("exact", "может", "🤔"),
    ("exact", "врач", "🩺"), ("exact", "больница", "🏥"), ("exact", "лекарство", "💊"),
    ("exact", "погода", "🌤️"), ("exact", "утро", "🌅"), ("exact", "вечер", "🌆"),
    ("stem", "кот", "🐱"), ("stem", "кошк", "🐱"), ("stem", "собак", "🐶"),
    ("stem", "щен", "🐶"), ("stem", "цвет", "🌸"), ("stem", "роз", "🌹"),
    ("stem", "люб", "❤️"), ("stem", "смеш", "😂"), ("stem", "груст", "😢"),
    ("stem", "радос", "😊"), ("stem", "злост", "😠"), ("stem", "устал", "😴"),
    ("stem", "спать", "😴"), ("stem", "сон", "😴"), ("stem", "дом", "🏠"),
    ("stem", "работ", "💼"), ("stem", "уч", "📚"), ("stem", "книг", "📚"),
    ("stem", "музык", "🎵"), ("stem", "праздн", "🎉"), ("stem", "подар", "🎁"),
    ("stem", "денег", "💰"), ("stem", "деньг", "💰"), ("stem", "путеш", "🧳"),
    ("stem", "машин", "🚗"), ("stem", "самолет", "✈️"), ("stem", "поезд", "🚆"),
    ("stem", "футбол", "⚽"), ("stem", "спорт", "🏅"), ("stem", "игр", "🎮"),
    ("stem", "кино", "🎬"), ("stem", "фот", "📷"), ("stem", "ед", "🍽️"),
    ("stem", "чай", "🍵"), ("stem", "кофе", "☕"), ("stem", "торт", "🎂"),
    ("stem", "пицц", "🍕"), ("stem", "яблок", "🍎"), ("stem", "солнц", "☀️"),
    ("stem", "лун", "🌙"), ("stem", "снег", "❄️"), ("stem", "дожд", "🌧️"),
    ("stem", "мор", "🌊"), ("stem", "огон", "🔥"), ("stem", "сил", "💪"),
    ("stem", "успех", "🏆"), ("stem", "побед", "🏆"), ("stem", "идей", "💡"),
    ("stem", "вопрос", "❓"), ("stem", "секрет", "🤫"), ("stem", "шок", "😱"),
    ("stem", "врач", "🩺"), ("stem", "больн", "🏥"), ("stem", "погод", "🌤️"),
]

LANGUAGE_TABLE = [
    ("ar-AR", "ar", "Arabic", "ابتثجحخدذر/زسشصضطظعغف/قكلمنهوي", True, "-"),
    ("bg-BG", "bg", "Bulgarian", "йцукенгшщзхъ/фивапролдж/бмстчьюя", False, "-"),
    ("ca-ES", "ca", "Catalan", "qwertyuiopàèéíòóúü/asdfghjklçï/zxcvbnm", False, "-"),
    ("cs-CZ", "cs", "Czech", "qwertzuiopú/asdfghjklů/yxcvbnmáčďéěíňóřšťýž", False, "-"),
    ("da-DK", "da", "Danish", "qwertyuiopå/asdfghjklæø/zxcvbnm", False, "-"),
    ("de-DE", "de", "German (Germany)", "qwertzuiopü/asdfghjklöä/yxcvbnmß", False, "-"),
    ("el-GR", "el", "Greek", "ςερτυθιοπάέ/ασδφγηξκλήίόύ/ζχψωβνμώϊΐϋ", False, "-"),
    ("en-AU", "en", "English (Australia)", "qwertyuiop/asdfghjkl/zxcvbnm", False, "en_frequency.txt"),
    ("en-CA", "en", "English (Canada)", "qwertyuiop/asdfghjkl/zxcvbnm", False, "en_frequency.txt"),
    ("en-IN", "en", "English (India)", "qwertyuiop/asdfghjkl/zxcvbnm", False, "en_frequency.txt"),
    ("en-UK", "en", "English (United Kingdom)", "qwertyuiop/asdfghjkl/zxcvbnm", False, "en_frequency.txt"),
    ("en-US", "en", "English (United States)", "qwertyuiop/asdfghjkl/zxcvbnm", False, "en_frequency.txt"),
    ("es-ES", "es", "Spanish (Spain)", "qwertyuiopáéíóú/asdfghjklñ/zxcvbnmü", False, "-"),
    ("es-LA", "es", "Spanish (Latin America)", "qwertyuiopáéíóú/asdfghjklñ/zxcvbnmü", False, "-"),
    ("es-US", "es", "Spanish (United States)", "qwertyuiopáéíóú/asdfghjklñ/zxcvbnmü", False, "-"),
    ("es-MX", "es", "Spanish (Mexico)", "qwertyuiopáéíóú/asdfghjklñ/zxcvbnmü", False, "-"),
    ("et-EE", "et", "Estonian", "qwertyuiopõ/asdfghjklöä/zxcvbnmüšž", False, "-"),
    ("eu-ES", "eu", "Basque", "qwertyuiop/asdfghjklñ/zxcvbnm", False, "-"),
    ("fi-FI", "fi", "Finnish", "qwertyuiopå/asdfghjklöä/zxcvbnm", False, "-"),
    ("fr-CA", "fr", "French (Canada)", "azertyuiopàâæçéèêë/qsdfghjklmùûüÿîïôœ/wxcvbn", False, "-"),
    ("fr-FR", "fr", "French (France)", "azertyuiopàâæçéèêë/qsdfghjklmùûüÿîïôœ/wxcvbn", False, "-"),
    ("gl-ES", "gl", "Galician", "qwertyuiopáéíóú/asdfghjklñ/zxcvbnmü", False, "-"),
    ("he-IL", "he", "Hebrew", "קראטוןםפ/שדגכעיחלךף/זסהנמצתץ", True, "-"),
    ("hr-HR", "hr", "Croatian", "qwertzuiopšđ/asdfghjklčć/yxcvbnmž", False, "-"),
    ("hu-HU", "hu", "Hungarian", "qwertzuiopőú/asdfghjkléáű/yxcvbnmüóöí", False, "-"),
    ("id-ID", "id", "Indonesian", "qwertyuiop/asdfghjkl/zxcvbnm", False, "-"),
    ("it-IT", "it", "Italian", "qwertyuiopàèéìíòù/asdfghjkl/zxcvbnm", False, "-"),
    ("ja-JP", "ja", "Japanese", "qwertyuiop/asdfghjkl/zxcvbnm", False, "-"),
    ("ko-KR", "ko", "Korean", "qwertyuiop/asdfghjkl/zxcvbnm", False, "-"),
    ("lt-LT", "lt", "Lithuanian", "qwertyuiopąčęėį/asdfghjklšųūž/zxcvbnm", False, "-"),
    ("lv-LV", "lv", "Latvian", "qwertyuiopāčēģī/asdfghjklķļņšūž/zxcvbnm", False, "-"),
    ("mk-MK", "mk", "Macedonian", "љњертѕуиопш/асдфгхјклчѓ/жзќцџвбнм", False, "-"),
    ("ms-MY", "ms", "Malay", "qwertyuiop/asdfghjkl/zxcvbnm", False, "-"),
    ("nb-NO", "nb", "Norwegian Bokmal", "qwertyuiopå/asdfghjkløæ/zxcvbnm", False, "-"),
    ("nl-NL", "nl", "Dutch", "qwertyuiopé/asdfghjklë/zxcvbnmïè", False, "-"),
    ("pl-PL", "pl", "Polish", "qwertyuiop/asdfghjkl/zxcvbnmłąęćńóśźż", False, "-"),
    ("pt-BR", "pt", "Portuguese (Brazil)", "qwertyuiopáâãàçéê/asdfghjklíóôõúü/zxcvbnm", False, "-"),
    ("pt-PT", "pt", "Portuguese (Portugal)", "qwertyuiopáâãàçéê/asdfghjklíóôõúü/zxcvbnm", False, "-"),
    ("ro-RO", "ro", "Romanian", "qwertyuiopăâî/asdfghjklșțşţ/zxcvbnm", False, "-"),
    ("ru-RU", "ru", "Russian", "йцукенгшщзхъ/фывапролджэ/ячсмитьбюё", False, "ru_frequency.txt"),
    ("sk-SK", "sk", "Slovak", "qwertzuiopúáč/asdfghjklôéí/yxcvbnmäďĺľňóŕšťýž", False, "-"),
    ("sl-SI", "sl", "Slovenian", "qwertzuiop/asdfghjklčšž/yxcvbnm", False, "-"),
    ("sq-AL", "sq", "Albanian", "qwertyuiop/asdfghjklç/zxcvbnmë", False, "-"),
    ("sr-RS", "sr", "Serbian", "qwertzuiopšđ/asdfghjklčć/yxcvbnmž", False, "-"),
    ("sv-SE", "sv", "Swedish", "qwertyuiopå/asdfghjklöä/zxcvbnm", False, "-"),
    ("tl-PH", "tl", "Tagalog", "qwertyuiop/asdfghjklñ/zxcvbnm", False, "-"),
    ("tr-TR", "tr", "Turkish", "qwertyuıopğü/asdfghjklşi/zxcvbnmöçâ", False, "-"),
    ("uk-UA", "uk", "Ukrainian", "йцукенгшщзхї/фівапролджє/ячсмитьбюґ", False, "-"),
    ("vi-VN", "vi", "Vietnamese", "qwertyuiop/asdfghjkl/zxcvbnm", False, "-"),
]
WILDCARD_LANGUAGES = {"ar", "he", "ja", "ko", "vi"}

EXTENSIONS_ROWS = [
    ("extension_key_numbers", "Numbers row", "Show a number row above the letters",
     "numbers", "#2A9D8F", "1", "1", "0", "0"),
    ("extension_key_hotkeys", "Hotkeys", "Quick actions for clipboard and editing",
     "hotkeys", "#E9C46A", "1", "1", "0", "1"),
    ("extension_key_shortcuts", "Shortcuts", "Open app shortcuts while typing",
     "shortcuts", "#4FA3C7", "0", "1", "0", "1"),
    ("extension_key_editor", "Editor", "Cursor movement and selection controls",
     "editor", "#7FB069", "1", "1", "0", "0"),
    ("extension_key_launcher", "Launcher", "Launch apps without leaving the keyboard",
     "launcher", "#8E7CC3", "1", "1", "0", "0"),
    ("extension_key_highlights", "Highlights", "Optional extra styling controls",
     "highlights", "#D96C6C", "0", "1", "0", "0"),
]

JUNK_TOKENS = ["ффф", "ыыы", "ъъъ", "ььь", "щщщ", "эээ", "ююю"]

GROUP_TO_CATEGORY = {
    "Smileys & Emotion": "face",
    "People & Body": "face",
    "Animals & Nature": "flower",
    "Food & Drink": "cake",
    "Travel & Places": "car",
    "Activities": "ball",
    "Objects": "crown",
    "Symbols": "triangle",
    "Flags": "flag",
}
CATEGORY_ORDER = ["face", "flower", "cake", "car", "ball", "crown", "triangle", "flag"]


def log(message: str) -> None:
    print(message, flush=True)


def fatal(message: str) -> "NoReturn":
    print(f"ERROR: {message}", file=sys.stderr, flush=True)
    raise SystemExit(1)


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 16), b""):
            h.update(chunk)
    return h.hexdigest()


def check_inputs(sources_dir: Path) -> None:
    log(f"[inputs] dir={sources_dir} count={len(INPUT_FILES)}")
    failures = []
    for entry in INPUT_FILES:
        path = sources_dir / entry["file"]
        if not path.is_file():
            failures.append(
                f"missing input path={path} expected_sha256={entry['sha256']} "
                f"url={entry['url']}"
            )
            continue
        actual = sha256_file(path)
        if actual != entry["sha256"]:
            failures.append(
                f"hash mismatch path={path} expected_sha256={entry['sha256']} "
                f"actual_sha256={actual} url={entry['url']}"
            )
            continue
        log(f"[input] ok path={path.name} sha256={actual}")
    if failures:
        for failure in failures:
            print(f"[FAIL] {failure}", file=sys.stderr, flush=True)
        fatal(f"input verification failed failures={len(failures)}")


AOSP_LINE_RE = re.compile(r"\s*word=([^,]+),f=(\d+),flags=([^,]*),")
RU_WORD_RE = re.compile(r"[а-яё-]+")
EN_WORD_RE = re.compile(r"[a-z'-]+")
SKIP_FLAGS = ("shortcut", "not_a_word", "abbreviation")


def parse_aosp_lines(lines, lang: str) -> dict[str, int]:
    regex = RU_WORD_RE if lang == "ru" else EN_WORD_RE
    words: dict[str, int] = {}
    for line in lines:
        match = AOSP_LINE_RE.match(line)
        if not match:
            continue
        word = match.group(1).lower()
        flags = match.group(3)
        if any(flag in flags for flag in SKIP_FLAGS):
            continue
        if not regex.fullmatch(word):
            continue
        weight = int(match.group(2))
        if weight > words.get(word, -1):
            words[word] = weight
    return words


def read_aosp_gzip(path: Path, lang: str) -> dict[str, int]:
    with gzip.open(path, "rt", encoding="utf-8") as f:
        return parse_aosp_lines(f, lang)


def render_frequency(words: dict[str, int]) -> tuple[bytes, int, int]:
    ordered = sorted(words.items(), key=lambda item: (-item[1], item[0]))
    min_f = min((f for _, f in ordered), default=0)
    max_f = max((f for _, f in ordered), default=0)
    text = "".join(f"{word}\t{f}\n" for word, f in ordered)
    return text.encode("utf-8"), len(ordered), min_f, max_f


def parse_unicode_accents(lines) -> tuple[dict[str, list[str]], int]:
    categories: dict[int, str] = {}
    decomp: dict[int, list[int]] = {}
    for line in lines:
        fields = line.rstrip("\n").split(";")
        if len(fields) < 6:
            continue
        try:
            cp = int(fields[0], 16)
        except ValueError:
            continue
        categories[cp] = fields[2]
        raw = fields[5].strip()
        if raw and not raw.startswith("<"):
            try:
                decomp[cp] = [int(part, 16) for part in raw.split()]
            except ValueError:
                continue
    memo: dict[int, list[int]] = {}

    def expand(cp: int, trail=frozenset()) -> list[int]:
        if cp in memo:
            return memo[cp]
        if cp not in decomp or cp in trail:
            return [cp]
        out: list[int] = []
        for part in decomp[cp]:
            out.extend(expand(part, trail | {cp}))
        memo[cp] = out
        return out

    alts: dict[str, list[str]] = {}
    for cp in sorted(decomp):
        expanded = expand(cp)
        if len(expanded) < 2:
            continue
        base_cp = expanded[0]
        if not (65 <= base_cp <= 90 or 97 <= base_cp <= 122):
            continue
        rest = expanded[1:]
        if not all(categories.get(part, "").startswith("M") for part in rest):
            continue
        alt = chr(cp)
        base = chr(base_cp)
        if alt == base:
            continue
        bucket = alts.setdefault(base, [])
        if alt not in bucket:
            bucket.append(alt)
    return alts, len(decomp)


def render_accents(alts: dict[str, list[str]]) -> tuple[bytes, int]:
    lines = [
        "# betterkb public accent alternatives (MIT-authored table).",
        "# Latin entries derived from UnicodeData 18.0.0 (Unicode-3.0); ru entries authored.",
        "# Columns: lang<TAB>base<TAB>alt...",
    ]
    rows = 0
    for base in sorted(alts, key=ord):
        values = alts[base]
        if not values:
            continue
        lines.append("en\t" + base + "\t" + "\t".join(values))
        rows += 1
    lines.append("ru\tЕ\tЁ")
    rows += 1
    lines.append("ru\tе\tё")
    rows += 1
    return ("\n".join(lines) + "\n").encode("utf-8"), rows


def parse_emoji_test_lines(lines) -> list[tuple[str, str]]:
    group = ""
    out: list[tuple[str, str]] = []
    for line in lines:
        if line.startswith("# group: "):
            group = line[len("# group: "):].strip()
            continue
        if line.startswith("#"):
            continue
        if ";" not in line or "#" not in line:
            continue
        left, rest = line.split(";", 1)
        fields = rest.strip().split(None, 1)
        if not fields or fields[0] != "fully-qualified":
            continue
        comment = line.split("#", 1)[1].strip()
        if not comment:
            continue
        emoji = comment.split(None, 1)[0]
        category = GROUP_TO_CATEGORY.get(group)
        if category:
            out.append((category, emoji))
    return out


def render_emojis(entries: list[tuple[str, str]]) -> tuple[bytes, int]:
    buckets = {category: [] for category in CATEGORY_ORDER}
    seen: set[tuple[str, str]] = set()
    for category, emoji in entries:
        key = (category, emoji)
        if key in seen:
            continue
        seen.add(key)
        buckets[category].append(emoji)
    data = {category: buckets[category] for category in CATEGORY_ORDER}
    text = json.dumps(data, ensure_ascii=False, indent=2) + "\n"
    return text.encode("utf-8"), sum(len(v) for v in data.values())


def normalize_emojilib_keywords(data: dict) -> list[tuple[str, str]]:
    rows: list[tuple[str, str]] = []
    for emoji in sorted(data, key=lambda value: value):
        raw_keywords = data[emoji]
        tokens: list[str] = []
        seen: set[str] = set()
        for raw in raw_keywords if isinstance(raw_keywords, list) else []:
            for token in str(raw).lower().split():
                token = token.strip()
                if token and token not in seen:
                    seen.add(token)
                    tokens.append(token)
        if tokens:
            rows.append((emoji, " ".join(tokens)))
    return rows


def render_emoji_keywords(data: dict, emoji_order: list[str]) -> tuple[bytes, int]:
    order_index = {emoji: index for index, emoji in enumerate(emoji_order)}
    rows = normalize_emojilib_keywords(data)
    rows.sort(key=lambda row: (order_index.get(row[0], len(order_index)), row[0]))
    text = "".join(emoji + "\t" + keywords + "\n" for emoji, keywords in rows)
    return text.encode("utf-8"), len(rows)


def render_emoji_rules() -> tuple[bytes, int]:
    exact: dict[str, str] = {}
    stems: dict[str, str] = {}
    for kind, word, emoji in EMOJI_RULES:
        if kind == "exact":
            exact[word] = emoji
        elif kind == "stem":
            stems[word] = emoji
        else:
            fatal(f"unknown emoji rule kind={kind!r}")
    rows = [f"exact\t{word}\t{exact[word]}" for word in sorted(exact)]
    rows.extend(
        f"stem\t{stem}\t{stems[stem]}"
        for stem in sorted(stems, key=lambda value: (-len(value), value))
    )
    return ("\n".join(rows) + "\n").encode("utf-8"), len(rows)


def render_languages() -> tuple[bytes, bytes, dict]:
    tags = []
    rows = [
        "# betterkb public language registry (authored, MIT).",
        "# Columns: tag<TAB>code<TAB>name<TAB>alphabet<TAB>rows<TAB>rtl<TAB>dict<TAB>source",
        "# dict '-' means no public frequency list is bundled yet.",
    ]
    primary = ["en-US", "ru-RU"]
    ordered_languages = [
        entry for entry in LANGUAGE_TABLE if entry[0] in primary
    ] + [
        entry for entry in LANGUAGE_TABLE if entry[0] not in primary
    ]
    ordered_languages.sort(key=lambda entry: primary.index(entry[0]) if entry[0] in primary else len(primary))
    for tag, code, name, layout, rtl, dict_path in ordered_languages:
        parts = layout.split("/")
        if len(parts) != 3 or any(not part for part in parts):
            fatal(f"language layout error tag={tag} parts={len(parts)}")
        alphabet = "*" if code in WILDCARD_LANGUAGES else layout.replace("/", "")
        if alphabet != "*":
            all_chars = layout.replace("/", "")
            if any(char != char.lower() for char in all_chars):
                fatal(f"language layout not lowercase tag={tag}")
            if len(set(all_chars)) != len(all_chars):
                fatal(f"language layout has duplicate letters tag={tag}")
        rows.append(
            "\t".join([
                tag, code, name, alphabet, layout,
                "1" if rtl else "0", dict_path, "public",
            ])
        )
        tags.append(tag)
    if len(LANGUAGE_TABLE) != 49 or len(set(tags)) != 49:
        fatal(f"language table must contain 49 unique tags, got {len(LANGUAGE_TABLE)}/{len(set(tags))}")
    lang_bytes = ("\n".join(rows) + "\n").encode("utf-8")
    packs_bytes = ("\n".join(tags) + "\n").encode("utf-8")
    return lang_bytes, packs_bytes, {"languages": len(LANGUAGE_TABLE), "tags": tags}


def render_extensions() -> tuple[bytes, int]:
    text = "".join("\t".join(row) + "\n" for row in EXTENSIONS_ROWS)
    return text.encode("utf-8"), len(EXTENSIONS_ROWS)


def render_junk() -> tuple[bytes, int]:
    lines = [
        "# Authored clean-room junk tokens for the public Russian pack (MIT).",
        "# One token per line; engine removes them from dictionary candidates at start.",
    ]
    lines.extend(JUNK_TOKENS)
    return ("\n".join(lines) + "\n").encode("utf-8"), len(JUNK_TOKENS)


def render_notice() -> bytes:
    lines = [
        "betterkb public data pack notices",
        "",
        "This pack contains strict-permissive data only. Provenance, source",
        "hashes, file hashes and license mappings are in manifest.json and",
        "data/licenses/public/.",
        "",
        "Sources and licenses:",
        "- AOSP LatinIME Russian and English (US) wordlists, Apache-2.0,",
        "  with AOSP NOTICE.",
        "- Unicode Character Database 18.0.0 and Emoji 18.0 emoji-test.txt,",
        "  Unicode-3.0.",
        "- muan/emojilib emoji-en-US.json, MIT, commit",
        f"  {EMOJILIB_COMMIT}.",
        "- betterkb authored tables and compilation, MIT.",
        "",
        "No proprietary, share-alike, non-commercial or no-derivatives data is",
        "included. See docs/public-data-pack.md for regeneration and attribution.",
    ]
    return ("\n".join(lines) + "\n").encode("utf-8")


def output_entry(path: str, data: bytes, rows: int | None, *, fmt: str,
                 license_id: str, license_text: str, source_ids: list[str],
                 attribution: str, changes: str,
                 notice_text: str | None = None) -> dict:
    entry = {
        "path": path,
        "sha256": sha256_bytes(data),
        "bytes": len(data),
        "format": fmt,
        "license": license_id,
        "license_text": license_text,
        "source_ids": source_ids,
        "attribution": attribution,
        "changes": changes,
        "generator": f"{GENERATOR_REL}@{GENERATOR_VERSION}",
    }
    if rows is not None:
        entry["rows"] = rows
    if notice_text:
        entry["notice_text"] = notice_text
    return entry


def write_outputs(out_dir: Path, licenses_out: Path, sources_dir: Path) -> dict:
    if not out_dir.is_absolute():
        out_dir = (ROOT / out_dir).resolve()
    if not licenses_out.is_absolute():
        licenses_out = (ROOT / licenses_out).resolve()
    try:
        out_rel = out_dir.relative_to(ROOT)
        lic_rel = licenses_out.relative_to(ROOT)
    except ValueError:
        fatal(
            f"output directories must be inside repository root={ROOT} "
            f"out={out_dir} licenses={licenses_out}"
        )
    check_inputs(sources_dir)
    generator_path = ROOT / GENERATOR_REL
    generator_sha = sha256_file(generator_path)
    log(f"[generator] path={GENERATOR_REL} version={GENERATOR_VERSION} sha256={generator_sha}")

    out_dir.mkdir(parents=True, exist_ok=True)
    licenses_out.mkdir(parents=True, exist_ok=True)

    license_entries = []
    for entry in LICENSE_FILES:
        src = sources_dir / entry["source_file"]
        data = src.read_bytes()
        actual = sha256_bytes(data)
        if actual != entry["sha256"]:
            fatal(
                f"license hash mismatch path={src} expected_sha256={entry['sha256']} "
                f"actual_sha256={actual}"
            )
        dest = ROOT / entry["path"]
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_bytes(data)
        license_entries.append({
            "path": entry["path"],
            "description": entry["description"],
            "url": entry["url"],
            "sha256": actual,
            "bytes": len(data),
        })
        log(
            f"[license] written path={entry['path']} bytes={len(data)} "
            f"sha256={actual}"
        )

    authored_source = dict(AUTHORED_SOURCE)
    authored_source["sha256"] = generator_sha
    sources = [
        AOSP_RU_SOURCE,
        AOSP_EN_SOURCE,
        UNICODE_UCD_SOURCE,
        UNICODE_EMOJI_SOURCE,
        EMOJILIB_SOURCE,
        authored_source,
    ]

    ru_words = read_aosp_gzip(sources_dir / "ru_wordlist.combined.gz", "ru")
    ru_bytes, ru_rows, ru_min_f, ru_max_f = render_frequency(ru_words)
    log(
        f"[freq] lang=ru filtered_words={ru_rows} min_f={ru_min_f} "
        f"max_f={ru_max_f}"
    )
    en_words = read_aosp_gzip(sources_dir / "en_US_wordlist.combined.gz", "en")
    en_bytes, en_rows, en_min_f, en_max_f = render_frequency(en_words)
    log(
        f"[freq] lang=en filtered_words={en_rows} min_f={en_min_f} "
        f"max_f={en_max_f}"
    )

    with (sources_dir / "UnicodeData.txt").open("r", encoding="utf-8") as f:
        accent_map, decomp_count = parse_unicode_accents(f)
    accents_bytes, accents_rows = render_accents(accent_map)
    log(
        f"[accents] decomposition_entries={decomp_count} "
        f"base_letters={len(accent_map)} rows={accents_rows}"
    )

    with (sources_dir / "emoji-test.txt").open("r", encoding="utf-8") as f:
        emoji_entries = parse_emoji_test_lines(f)
    emojis_bytes, emoji_count = render_emojis(emoji_entries)
    log(f"[emoji] fully_qualified_mapped={emoji_count}")

    emojilib_data = json.loads((sources_dir / "emoji-en-US.json").read_text(encoding="utf-8"))
    if not isinstance(emojilib_data, dict):
        fatal(f"emojilib JSON must be an object path={sources_dir / 'emoji-en-US.json'}")
    keyword_order = [emoji for _, emoji in emoji_entries]
    keywords_bytes, keywords_rows = render_emoji_keywords(emojilib_data, keyword_order)
    log(
        f"[emoji] emojilib_emojis={len(emojilib_data)} keyword_rows={keywords_rows}"
    )

    rules_bytes, rules_rows = render_emoji_rules()
    languages_bytes, packs_bytes, lang_stats = render_languages()
    extensions_bytes, extensions_rows = render_extensions()
    junk_bytes, junk_rows = render_junk()
    notice_bytes = render_notice()

    outputs = [
        output_entry(
            str(out_rel / "ru_frequency.txt"), ru_bytes, ru_rows,
            fmt="TSV word<TAB>f, sorted by f desc then word; AOSP f is 0..255 dictionary weight, not raw count",
            license_id="Apache-2.0",
            license_text="data/licenses/public/Apache-2.0.txt",
            notice_text="data/licenses/public/AOSP-LatinIME-NOTICE.txt",
            source_ids=["aosp_latinime_ru"],
            attribution="AOSP LatinIME Russian combined wordlist, Apache-2.0",
            changes=AOSP_RU_SOURCE["changes"],
        ),
        output_entry(
            str(out_rel / "en_frequency.txt"), en_bytes, en_rows,
            fmt="TSV word<TAB>f, sorted by f desc then word; AOSP f is 0..255 dictionary weight, not raw count",
            license_id="Apache-2.0",
            license_text="data/licenses/public/Apache-2.0.txt",
            notice_text="data/licenses/public/AOSP-LatinIME-NOTICE.txt",
            source_ids=["aosp_latinime_en"],
            attribution="AOSP LatinIME English (US) combined wordlist, Apache-2.0",
            changes=AOSP_EN_SOURCE["changes"],
        ),
        output_entry(
            str(out_rel / "accents.tsv"), accents_bytes, accents_rows,
            fmt="TSV lang<TAB>base<TAB>alt...; comment lines start with #",
            license_id="Unicode-3.0",
            license_text="data/licenses/public/Unicode-3.0.txt",
            source_ids=["unicode_ucd_18", "authored_betterkb"],
            attribution="UnicodeData 18.0.0 (Unicode, Inc.); Russian е/ё authored for betterkb",
            changes="canonical Latin decompositions mapped to ASCII base letters; authored ru е/ё entries",
        ),
        output_entry(
            str(out_rel / "emojis.json"), emojis_bytes, emoji_count,
            fmt="JSON object mapping 8 catalog keys to arrays of fully-qualified emoji in CLDR order",
            license_id="Unicode-3.0",
            license_text="data/licenses/public/Unicode-3.0.txt",
            source_ids=["unicode_emoji_test_18"],
            attribution="Unicode Emoji 18.0 emoji-test.txt (Unicode, Inc.)",
            changes="fully-qualified rows grouped by Unicode group mapped to betterkb catalog keys",
        ),
        output_entry(
            str(out_rel / "emoji_keywords.tsv"), keywords_bytes, keywords_rows,
            fmt="TSV emoji<TAB>space-separated lowercase keyword tokens",
            license_id="MIT",
            license_text="data/licenses/public/MIT-emojilib.txt",
            source_ids=["emojilib"],
            attribution="muan/emojilib, Copyright (c) 2014 Mu-An Chiou, commit " + EMOJILIB_COMMIT,
            changes=EMOJILIB_SOURCE["changes"],
        ),
        output_entry(
            str(out_rel / "emoji_rules.tsv"), rules_bytes, rules_rows,
            fmt="TSV exact|stem<TAB>word-or-prefix<TAB>emoji",
            license_id="MIT",
            license_text="data/licenses/public/MIT-betterkb.txt",
            source_ids=["authored_betterkb"],
            attribution="betterkb contributors",
            changes="authored Russian word/prefix emoji suggestion rules",
        ),
        output_entry(
            str(out_rel / "extensions.tsv"), extensions_bytes, extensions_rows,
            fmt="TSV key<TAB>title<TAB>description<TAB>kind<TAB>color<TAB>bar<TAB>slot_cost<TAB>has_settings<TAB>allows_multiples",
            license_id="MIT",
            license_text="data/licenses/public/MIT-betterkb.txt",
            source_ids=["authored_betterkb"],
            attribution="betterkb contributors",
            changes="authored extension metadata rows",
        ),
        output_entry(
            str(out_rel / "ru_engine_junk.txt"), junk_bytes, junk_rows,
            fmt="text; comment lines start with #, one junk token per line",
            license_id="MIT",
            license_text="data/licenses/public/MIT-betterkb.txt",
            source_ids=["authored_betterkb"],
            attribution="betterkb contributors",
            changes="authored clean-room Russian junk tokens",
        ),
        output_entry(
            str(out_rel / "languages.tsv"), languages_bytes, len(LANGUAGE_TABLE),
            fmt="TSV tag<TAB>code<TAB>name<TAB>alphabet<TAB>rows<TAB>rtl<TAB>dict<TAB>source; comment lines start with #",
            license_id="MIT",
            license_text="data/licenses/public/MIT-betterkb.txt",
            source_ids=["authored_betterkb"],
            attribution="betterkb contributors",
            changes="authored 49-tag language registry and layouts; '-' marks non-bundled frequency lists",
        ),
        output_entry(
            str(out_rel / "lang_packs.txt"), packs_bytes, len(LANGUAGE_TABLE),
            fmt="text; one BCP47 language tag per line",
            license_id="MIT",
            license_text="data/licenses/public/MIT-betterkb.txt",
            source_ids=["authored_betterkb"],
            attribution="betterkb contributors",
            changes="authored tag order matching languages.tsv",
        ),
        output_entry(
            str(out_rel / "NOTICE.txt"), notice_bytes, None,
            fmt="text; human-readable attribution summary",
            license_id="MIT",
            license_text="data/licenses/public/MIT-betterkb.txt",
            source_ids=["authored_betterkb"],
            attribution="betterkb contributors",
            changes="authored notice summary referencing manifest and license texts",
        ),
    ]

    for entry in outputs:
        data = {
            "ru_frequency.txt": ru_bytes,
            "en_frequency.txt": en_bytes,
            "accents.tsv": accents_bytes,
            "emojis.json": emojis_bytes,
            "emoji_keywords.tsv": keywords_bytes,
            "emoji_rules.tsv": rules_bytes,
            "extensions.tsv": extensions_bytes,
            "ru_engine_junk.txt": junk_bytes,
            "languages.tsv": languages_bytes,
            "lang_packs.txt": packs_bytes,
            "NOTICE.txt": notice_bytes,
        }[Path(entry["path"]).name]
        dest = ROOT / entry["path"]
        dest.write_bytes(data)
        log(
            f"[output] path={entry['path']} bytes={len(data)} "
            f"rows={entry.get('rows', '-')} sha256={entry['sha256']}"
        )

    related_manifest = ROOT / "data" / "open_morphology" / "manifest.json"
    related = []
    if related_manifest.is_file():
        related.append({
            "pack": "betterkb-open-morphology",
            "manifest": "data/open_morphology/manifest.json",
            "sha256": sha256_file(related_manifest),
            "role": "morphology lexicon and rules consumed alongside this pack; not duplicated",
        })
        log(f"[related] manifest={related[0]['manifest']} sha256={related[0]['sha256']}")

    manifest = {
        "pack": PACK_NAME,
        "version": PACK_VERSION,
        "path_base": "repo_root",
        "generated_by": GENERATOR_REL,
        "generated_for": "betterkb",
        "public_sources_only": True,
        "license_policy": {
            "mode": "allowlist",
            "allowed_licenses": ALLOWED_LICENSES,
            "rejected_examples": [
                "CC-BY-SA", "MPL", "GPL", "LGPL", "AGPL",
                "CC-BY-NC", "CC-BY-ND", "proprietary", "unknown",
            ],
        },
        "policy": (
            "Strict permissive public inputs only: MIT, Apache-2.0, BSD, ISC, "
            "Unicode-3.0, CC0, CC-BY 2.0 FR/3.0/4.0 and OFL. No proprietary, "
            "share-alike, non-commercial, no-derivatives or unknown-license "
            "inputs. Authored tables are MIT."
        ),
        "generator": {
            "path": GENERATOR_REL,
            "version": GENERATOR_VERSION,
            "sha256": generator_sha,
            "stdlib_only": True,
        },
        "sources": sources,
        "licenses": license_entries,
        "files": sorted(outputs, key=lambda entry: entry["path"]),
        "related": related,
        "stats": {
            "ru_frequency_rows": ru_rows,
            "ru_frequency_f_range": [ru_min_f, ru_max_f],
            "en_frequency_rows": en_rows,
            "en_frequency_f_range": [en_min_f, en_max_f],
            "accents_rows": accents_rows,
            "emoji_catalog_count": emoji_count,
            "emoji_keywords_rows": keywords_rows,
            "emoji_rules_rows": rules_rows,
            "extensions_rows": extensions_rows,
            "junk_rows": junk_rows,
            "languages": lang_stats["languages"],
            "output_files": len(outputs),
            "output_bytes": sum(entry["bytes"] for entry in outputs),
            "license_files": len(license_entries),
            "license_bytes": sum(entry["bytes"] for entry in license_entries),
        },
        "commands": [
            "fetch pinned inputs into a cache directory (see sources and tools/check_public_assets.py)",
            "python3 tools/gen_public_pack.py --sources-dir <cache>",
            "python3 tools/check_public_assets.py --verify",
        ],
    }
    manifest_bytes = (
        json.dumps(manifest, indent=2, ensure_ascii=False, sort_keys=False) + "\n"
    ).encode("utf-8")
    manifest_path = out_dir / "manifest.json"
    manifest_path.write_bytes(manifest_bytes)
    log(
        f"[manifest] path={manifest_path.relative_to(ROOT)} "
        f"bytes={len(manifest_bytes)} sha256={sha256_bytes(manifest_bytes)} "
        f"files={len(outputs)} licenses={len(license_entries)} sources={len(sources)}"
    )
    return manifest


def self_test() -> int:
    checks = 0
    try:
        words = parse_aosp_lines([
            "dictionary=main:ru\n",
            " word=Кошка,f=120,flags=,originalFreq=120\n",
            " word=кошка,f=150,flags=,originalFreq=150\n",
            " word=сок,f=200,flags=shortcut,originalFreq=200\n",
            " word=дом,f=40,flags=not_a_word,originalFreq=40\n",
            " word=тест,f=10,flags=abbreviation,originalFreq=10\n",
            " word=ёж,f=30,flags=,originalFreq=30\n",
        ], "ru")
        assert words == {"кошка": 150, "ёж": 30}, words
        checks += 1
        data, rows, min_f, max_f = render_frequency({"b": 2, "a": 2, "c": 10})
        assert data == b"c\t10\na\t2\nb\t2\n" and rows == 3 and (min_f, max_f) == (2, 10)
        checks += 1

        accents, decomp_count = parse_unicode_accents([
            "0041;LATIN CAPITAL LETTER A;Lu;0;L;;;;;N;;;;0061;\n",
            "00C0;LATIN CAPITAL LETTER A WITH GRAVE;Lu;0;L;0041 0300;;;;N;;;;00E0;\n",
            "0300;COMBINING GRAVE ACCENT;Mn;230;NSM;;;;;N;;;;;\n",
            "FB00;LATIN SMALL LIGATURE FF;Ll;0;L;<compat> 0066 0066;;;;N;;;;;\n",
        ])
        assert accents == {"A": ["À"]} and decomp_count == 1, (accents, decomp_count)
        accent_bytes, accent_rows = render_accents(accents)
        assert b"en\tA\t\xc3\x80\n" in accent_bytes and accent_rows == 3
        checks += 1

        emoji_entries = parse_emoji_test_lines([
            "# group: Smileys & Emotion\n",
            "1F600 ; fully-qualified # 😀 E1.0 grinning face\n",
            "1F601 ; minimally-qualified # 😁 E1.0 beaming face\n",
            "# group: Flags\n",
            "1F1FA 1F1F8 ; fully-qualified # 🇺🇸 E2.0 flag: United States\n",
        ])
        assert emoji_entries == [("face", "😀"), ("flag", "🇺🇸")], emoji_entries
        emoji_bytes, emoji_count = render_emojis(emoji_entries)
        assert emoji_count == 2 and b'"face"' in emoji_bytes
        checks += 1

        keywords, keyword_rows = render_emoji_keywords(
            {"😀": ["Face", "happy face", "face"], "😁": ["Joy"]},
            ["😁", "😀"],
        )
        assert keyword_rows == 2
        assert keywords == "😁\tjoy\n😀\tface happy\n".encode("utf-8"), keywords
        checks += 1

        rules_bytes, rule_rows = render_emoji_rules()
        assert rule_rows == len({(k, w) for k, w, _ in EMOJI_RULES})
        assert b"exact\t\xd0\xba\xd0\xbe\xd1\x82\t" in rules_bytes
        checks += 1

        lang_bytes, packs_bytes, lang_stats = render_languages()
        assert lang_stats["languages"] == 49 and len(packs_bytes.splitlines()) == 49
        assert b"ru-RU\tru\tRussian\t" in lang_bytes
        checks += 1

        ext_bytes, ext_rows = render_extensions()
        assert ext_rows == 6 and b"extension_key_launcher" in ext_bytes
        junk_bytes, junk_rows = render_junk()
        assert junk_rows == len(JUNK_TOKENS) and b"# Authored" in junk_bytes
        notice = render_notice()
        assert b"manifest.json" in notice
        checks += 1

        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            sample = root / "input.txt"
            sample.write_bytes(b"abc")
            assert sha256_bytes(sample.read_bytes()) == sha256_file(sample)
            checks += 1
    except AssertionError as exc:
        print(f"gen_public_pack self-test: FAIL {exc}", file=sys.stderr, flush=True)
        return 1
    print(f"gen_public_pack self-test: PASS checks={checks}", flush=True)
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sources-dir", type=Path, help="cache directory with pinned source inputs")
    parser.add_argument("--out", type=Path, default=DEFAULT_OUT, help="output pack directory")
    parser.add_argument("--licenses-out", type=Path, default=DEFAULT_LICENSES_OUT,
                        help="public license text output directory")
    parser.add_argument("--self-test", action="store_true", help="pure-Python self-test")
    args = parser.parse_args()
    if args.self_test:
        return self_test()
    if not args.sources_dir:
        parser.error("--sources-dir is required when generating; use --self-test")
    manifest = write_outputs(args.out, args.licenses_out, args.sources_dir)
    log(
        f"SUMMARY: gen_public_pack status=OK files={manifest['stats']['output_files']} "
        f"bytes={manifest['stats']['output_bytes']} "
        f"licenses={manifest['stats']['license_files']} "
        f"sources={len(manifest['sources'])}"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
