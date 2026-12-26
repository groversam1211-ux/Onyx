#!/usr/bin/env python3
"""Automated Gemini-powered Android string resource translator for Onyx.

Uses only the Python 3 standard library. Translates app/src/main/res/values/strings.xml
into Onyx's 14 non-English LTR locales while caching source SHA-256 hashes in
.github/l10n-manifest.json to avoid unnecessary re-translation.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from collections import Counter
from pathlib import Path
from typing import Dict, List, Optional, Set, Tuple

REPO_ROOT = Path(__file__).resolve().parent.parent
BASE_STRINGS_PATH = REPO_ROOT / "app" / "src" / "main" / "res" / "values" / "strings.xml"
RES_DIR = REPO_ROOT / "app" / "src" / "main" / "res"
MANIFEST_PATH = REPO_ROOT / ".github" / "l10n-manifest.json"

DEFAULT_MODEL_CANDIDATES: List[str] = [
    "gemini-3.5-flash-lite",
    "gemini-flash-lite-latest",
    "gemini-3.8-flash",
    "gemini-4-hydrogen",
]
EXCLUDED_MODEL_SUBSTRINGS: Tuple[str, ...] = (
    "embedding",
    "imagen",
    "veo",
    "tts",
    "live",
    "audio",
    "image",
    "robotics",
    "transcribe",
    "lyria",
    "aqa",
)
MAX_DISCOVERED_RETRIES = 8
GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta"

BATCH_SIZE = 160
HTTP_TIMEOUT_SECONDS = 60
REQUEST_DELAY_SECONDS = 4.2
RETRY_BACKOFF_SECONDS: Tuple[float, ...] = (5.0, 10.0)
MAX_RUNTIME_SECONDS = 720

TARGET_LOCALES: List[Tuple[str, str, str]] = [
    ("hi", "values-hi", "Hindi"),
    ("es", "values-es", "Spanish"),
    ("pt-BR", "values-pt-rBR", "Portuguese (Brazil)"),
    ("id", "values-in", "Indonesian"),
    ("ru", "values-ru", "Russian"),
    ("fr", "values-fr", "French"),
    ("de", "values-de", "German"),
    ("tr", "values-tr", "Turkish"),
    ("vi", "values-vi", "Vietnamese"),
    ("it", "values-it", "Italian"),
    ("pl", "values-pl", "Polish"),
    ("zh-CN", "values-zh-rCN", "Chinese (Simplified)"),
    ("ja", "values-ja", "Japanese"),
    ("ko", "values-ko", "Korean"),
]

PROTECTED_TOKENS = [
    "Onyx", "PiP", "HDR", "SRT", "PGS", "ASS",
    "MKV", "MP4", "AV1", "HEVC", "HUD", "A–B",
]

# Required CLDR plural quantity categories per target locale.
CLDR_PLURAL_CATEGORIES: Dict[str, Tuple[str, ...]] = {
    "hi": ("one", "other"),
    "es": ("one", "other"),
    "pt-BR": ("one", "other"),
    "id": ("other",),
    "ru": ("one", "few", "many", "other"),
    "fr": ("one", "other"),
    "de": ("one", "other"),
    "tr": ("one", "other"),
    "vi": ("other",),
    "it": ("one", "other"),
    "pl": ("one", "few", "many", "other"),
    "zh-CN": ("other",),
    "ja": ("other",),
    "ko": ("other",),
}

# Short universal cognates, media acronyms, and proper names commonly kept in English.
ENGLISH_IDENTICAL_SKIP_EXACT: Set[str] = {
    "ok", "pip", "hdr", "hud", "srt", "ass", "ssa", "pgs", "mkv", "mp4", "av1", "hevc",
    "aac", "ac3", "eac3", "dts", "flac", "opus", "hw", "hw+", "sw", "auto", "off", "on",
    "sys", "fps", "hz", "khz", "db", "kb", "mb", "gb", "tb", "ms", "audio", "video",
    "menu", "normal", "standard", "mono", "stereo", "zoom", "beta", "alpha", "format",
    "codec", "url", "http", "https", "hls", "dash", "rtsp", "ffmpeg", "media3", "nextlib",
    "haze", "compose", "opensubtitles", "github", "onyx", "onyx dune", "roboto", "inter",
    "sora", "space grotesk", "plus jakarta sans", "jetbrains mono", "pin", "info", "pro",
    "original", "cinema", "vivid", "warm", "cool", "night", "noir", "amethyst", "cobalt",
    "emerald", "crimson", "amber", "violet", "indigo", "cyan", "slate", "wireframe",
    "folio", "mini", "unbound", "sleeve", "frosted", "fanned", "glass", "minimal",
    "classic", "compact", "comfortable", "spacious", "flat", "rock", "pop", "jazz",
    "vocal", "bass", "treble", "loudness", "volume", "equalizer", "playlist", "playlists",
    "cache", "buffer", "decoder", "encoder", "bitrate", "subtitles", "subtitle", "online",
    "offline", "streaming", "stream", "sync", "loop", "a–b", "a-b", "4k", "8k", "1080p",
    "720p", "480p", "hd", "fhd", "uhd", "sdr", "dolby", "atmos", "surround", "stereo 2.0",
    "5.1", "7.1", "utf-8", "gpl", "gnu gpl v3.0", "apache 2.0", "sil ofl 1.1", "mit",
    "android", "google", "material 3", "material", "exo", "exoplayer", "sha-256",
}
LATIN_LETTER_RE = re.compile(r"[A-Za-z]")
NON_LATIN_SCRIPT_LOCALES: Set[str] = {"hi", "ru", "zh-CN", "ja", "ko"}
SHORT_COGNATE_MAX_LEN = 12
TECHNICAL_TOKEN_RE = re.compile(
    r"^(?:[\d\s.%+\-–—×xX/:•,()°#\[\]]+|%[1-9]?\d?\$?[sdfoxXeEgGc]|\.[a-z0-9]{2,5}|https?://\S+|assets/\S+|v\d+(?:\.\d+)*)$"
)


def is_suspicious_english_identical(source: str, translated: str, locale: str) -> bool:
    """Returns True when a translated value looks suspiciously untranslated."""
    src_plain = unescape_xml_entities_once(source.replace("\\'", "'").replace('\\"', '"')).strip()
    dst_plain = unescape_xml_entities_once(translated.replace("\\'", "'").replace('\\"', '"')).strip()
    if not src_plain or src_plain != dst_plain:
        return False
    # Ignore pure numbers, units, placeholders, URLs, extensions, or symbols.
    stripped = PLACEHOLDER_RE.sub("", src_plain).strip()
    if not stripped or not LATIN_LETTER_RE.search(stripped):
        return False
    if TECHNICAL_TOKEN_RE.fullmatch(src_plain):
        return False
    lowered = src_plain.lower()
    if lowered in ENGLISH_IDENTICAL_SKIP_EXACT:
        return False
    # Allow font/brand-only strings (contain Onyx or only protected tokens/punctuation).
    if "onyx" in lowered and len(src_plain.split()) <= 2:
        return False
    # For Latin-script locales, single short words are frequently true cognates (e.g., Filter, Pause, Fade).
    if locale not in NON_LATIN_SCRIPT_LOCALES and " " not in src_plain and len(src_plain) <= SHORT_COGNATE_MAX_LEN:
        return False
    return True

# Strictly match genuine Android/Java Formatter specifiers (no space flag, no %b/%a).
PLACEHOLDER_RE = re.compile(r"%(?:[1-9]\d*\$)?[-#+0,(]*\d*(?:\.\d+)?[sdfoxXeEgGc]")
UNESCAPED_APOSTROPHE_RE = re.compile(r"(?<!\\)'")
JSON_ESCAPE_PAIR_RE = re.compile(r'\\(u[0-9a-fA-F]{4}|["\\/bfnrt]|.)', re.DOTALL)
CODE_FENCE_RE = re.compile(r"^```(?:json)?\s*|\s*```$", re.IGNORECASE)


def log(message: str) -> None:
    print(message, flush=True)


def warn(message: str) -> None:
    print(f"::warning::{message}", file=sys.stderr, flush=True)


def sha256_text(text: str) -> str:
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def element_inner_text(elem: ET.Element) -> str:
    parts: List[str] = []
    if elem.text:
        parts.append(elem.text)
    for child in elem:
        parts.append(ET.tostring(child, encoding="unicode"))
    return "".join(parts).strip()


def extract_comments_by_key(xml_text: str) -> Dict[str, str]:
    comments: Dict[str, str] = {}
    pending_comments: List[str] = []
    token_re = re.compile(
        r"<!--(?P<comment>.*?)-->|<(?:string|plurals)\b[^>]*\bname=\"(?P<name>[^\"]+)\"",
        re.DOTALL,
    )
    for match in token_re.finditer(xml_text):
        if match.group("comment") is not None:
            text = " ".join(match.group("comment").strip().split())
            if text:
                pending_comments.append(text)
        elif match.group("name") is not None:
            if pending_comments:
                comments[match.group("name")] = " | ".join(pending_comments)
                pending_comments.clear()
    return comments


def parse_base_strings(path: Path) -> Tuple[List[dict], Dict[str, dict]]:
    raw_xml = path.read_text(encoding="utf-8")
    comments = extract_comments_by_key(raw_xml)
    root = ET.fromstring(raw_xml)

    ordered: List[dict] = []
    by_key: Dict[str, dict] = {}

    for child in root:
        if child.tag == "string":
            name = child.attrib.get("name", "").strip()
            if not name or child.attrib.get("translatable", "true").lower() == "false":
                continue
            value = element_inner_text(child)
            entry = {
                "kind": "string",
                "name": name,
                "value": value,
                "comment": comments.get(name, ""),
                "hash": sha256_text(f"string:{value}"),
            }
            ordered.append(entry)
            by_key[name] = entry
        elif child.tag == "plurals":
            name = child.attrib.get("name", "").strip()
            if not name or child.attrib.get("translatable", "true").lower() == "false":
                continue
            items: Dict[str, str] = {}
            for item in child.findall("item"):
                qty = item.attrib.get("quantity", "").strip()
                if qty:
                    items[qty] = element_inner_text(item)
            canonical = json.dumps(items, ensure_ascii=False, sort_keys=True)
            entry = {
                "kind": "plurals",
                "name": name,
                "items": items,
                "comment": comments.get(name, ""),
                "hash": sha256_text(f"plurals:{canonical}"),
            }
            ordered.append(entry)
            by_key[name] = entry

    return ordered, by_key


def parse_existing_locale(path: Path) -> Tuple[Dict[str, str], Dict[str, Dict[str, str]]]:
    strings: Dict[str, str] = {}
    plurals: Dict[str, Dict[str, str]] = {}
    if not path.is_file():
        return strings, plurals
    root = ET.fromstring(path.read_text(encoding="utf-8"))
    for child in root:
        name = child.attrib.get("name", "").strip()
        if not name:
            continue
        if child.tag == "string":
            strings[name] = element_inner_text(child)
        elif child.tag == "plurals":
            items: Dict[str, str] = {}
            for item in child.findall("item"):
                qty = item.attrib.get("quantity", "").strip()
                if qty:
                    items[qty] = element_inner_text(item)
            plurals[name] = items
    return strings, plurals


def placeholder_signature(text: str) -> Counter:
    cleaned = text.replace("%%", "")
    return Counter(PLACEHOLDER_RE.findall(cleaned))


def normalize_android_apostrophes(text: str) -> str:
    # Unescape then re-escape cleanly so we never double-escape \'.
    text = text.replace("\\'", "'")
    return text.replace("'", "\\'")


def unescape_xml_entities_once(text: str) -> str:
    # Decode standard named entities once (with &amp; last to avoid collapsing &amp;lt;).
    return (
        text.replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", '"')
        .replace("&apos;", "'")
        .replace("&amp;", "&")
    )


def escape_xml_text(text: str) -> str:
    # Start from plain unescaped text to guarantee deterministic, non-double-escaped output.
    text = text.replace("\\'", "'").replace('\\"', '"')
    text = unescape_xml_entities_once(text)
    text = text.replace("\r\n", "\n").replace("\r", "\n").replace("\n", "\\n")
    text = text.replace("&", "&amp;")
    text = text.replace("<", "&lt;").replace(">", "&gt;")
    text = text.replace('"', "&quot;")
    text = text.replace("'", "\\'")
    return text


def repair_json_escapes(raw_text: str) -> str:
    """Repair illegal JSON backslash escapes (such as \\' or stray \\x) before json.loads()."""
    text = raw_text.strip()
    if text.startswith("```"):
        text = CODE_FENCE_RE.sub("", text).strip()

    def _replace(match: re.Match[str]) -> str:
        seq = match.group(1)
        if seq == "'":
            return "'"
        if len(seq) == 1 and seq in '"\\/bfnrt':
            return match.group(0)
        if len(seq) == 5 and seq.startswith("u"):
            return match.group(0)
        return "\\\\" + seq

    return JSON_ESCAPE_PAIR_RE.sub(_replace, text)


def validate_single_translation(base_val: str, translated_val: str, key: str, locale: str) -> List[str]:
    errors: List[str] = []
    if not translated_val or not translated_val.strip():
        errors.append(f"[{locale}] {key}: empty translation")
        return errors
    if placeholder_signature(base_val) != placeholder_signature(translated_val):
        errors.append(
            f"[{locale}] {key}: placeholder mismatch "
            f"(base={dict(placeholder_signature(base_val))}, "
            f"translated={dict(placeholder_signature(translated_val))})"
        )
    if UNESCAPED_APOSTROPHE_RE.search(translated_val):
        errors.append(f"[{locale}] {key}: contains unescaped apostrophe")
    return errors


def validate_base_entry(entry: dict) -> List[str]:
    errors: List[str] = []
    name = entry["name"]
    if entry["kind"] == "string":
        val = entry["value"]
        if not val or not val.strip():
            errors.append(f"[base] {name}: empty string")
        if UNESCAPED_APOSTROPHE_RE.search(val):
            errors.append(f"[base] {name}: contains unescaped apostrophe")
    else:
        items = entry.get("items", {})
        if not items:
            errors.append(f"[base] {name}: empty plurals resource")
        for qty, val in items.items():
            if not val or not val.strip():
                errors.append(f"[base] {name}[{qty}]: empty plural item")
            if UNESCAPED_APOSTROPHE_RE.search(val):
                errors.append(f"[base] {name}[{qty}]: contains unescaped apostrophe")
    return errors


def load_manifest() -> dict:
    if not MANIFEST_PATH.is_file():
        return {"locales": {}}
    try:
        data = json.loads(MANIFEST_PATH.read_text(encoding="utf-8"))
        if isinstance(data, dict) and isinstance(data.get("locales"), dict):
            return data
    except Exception as exc:
        warn(f"Failed to read {MANIFEST_PATH}: {exc}; starting fresh manifest.")
    return {"locales": {}}


def save_manifest(manifest: dict) -> None:
    MANIFEST_PATH.parent.mkdir(parents=True, exist_ok=True)
    MANIFEST_PATH.write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2, sort_keys=True) + "\n",
        encoding="utf-8",
    )


def normalize_model_name(name: str) -> str:
    cleaned = name.strip()
    if cleaned.startswith("models/"):
        cleaned = cleaned[len("models/") :]
    return cleaned


def build_candidate_models() -> List[str]:
    candidates: List[str] = []
    env_model = normalize_model_name(os.environ.get("GEMINI_MODEL", ""))
    if env_model:
        candidates.append(env_model)
    for model in DEFAULT_MODEL_CANDIDATES:
        if model not in candidates:
            candidates.append(model)
    return candidates


def rank_discovered_model(name: str) -> Tuple[int, int, int, int, int, int, int, str]:
    low = name.lower()
    family_rank = 0 if any(
        tok in low for tok in ("flash-lite", "flash", "hydrogen", "helium")
    ) else 1
    is_gemini = 0 if "gemini" in low else 1
    ver_match = re.search(r"(?:^|-)(\d+)(?:\.(\d+))?(?:-|$)", low)
    if ver_match:
        major = int(ver_match.group(1))
        minor = int(ver_match.group(2) or 0)
        is_latest = 0
    else:
        major = 0
        minor = 0
        is_latest = 1 if "latest" in low else 0
    is_unversioned = 0 if (major > 0 or minor > 0 or is_latest) else 1
    is_preview = 1 if any(t in low for t in ("preview", "exp")) else 0
    return (
        family_rank,
        is_gemini,
        is_unversioned,
        -major,
        -minor,
        -is_latest,
        is_preview,
        low,
    )


def discover_live_models(api_key: str) -> List[str]:
    discovered: List[str] = []
    seen: Set[str] = set()
    encoded_key = urllib.parse.quote(api_key, safe="")
    page_token: Optional[str] = None

    for _ in range(5):
        url = f"{GEMINI_API_BASE}/models?key={encoded_key}"
        if page_token:
            url += f"&pageToken={urllib.parse.quote(page_token, safe='')}"
        req = urllib.request.Request(url, method="GET")
        try:
            with urllib.request.urlopen(req, timeout=HTTP_TIMEOUT_SECONDS) as resp:
                payload = json.loads(resp.read().decode("utf-8"))
        except urllib.error.HTTPError as exc:
            detail = exc.read().decode("utf-8", errors="replace")[:300]
            warn(f"Live model discovery HTTP {exc.code}: {detail}")
            break
        except Exception as exc:
            warn(f"Live model discovery failed: {exc}")
            break

        for entry in payload.get("models", []):
            if not isinstance(entry, dict):
                continue
            methods = entry.get("supportedGenerationMethods") or []
            if "generateContent" not in methods:
                continue
            raw_name = str(entry.get("name", ""))
            model_name = normalize_model_name(raw_name)
            if not model_name or model_name in seen:
                continue
            low_name = model_name.lower()
            if any(excluded in low_name for excluded in EXCLUDED_MODEL_SUBSTRINGS):
                continue
            seen.add(model_name)
            discovered.append(model_name)

        next_token = payload.get("nextPageToken")
        if isinstance(next_token, str) and next_token.strip():
            page_token = next_token.strip()
        else:
            break

    discovered.sort(key=rank_discovered_model)
    return discovered


class ModelRouter:
    """Tracks unavailable models, request pacing, deadline, and cached live discovery."""

    def __init__(
        self,
        initial_candidates: Optional[List[str]] = None,
        start_time: Optional[float] = None,
        max_runtime_seconds: float = MAX_RUNTIME_SECONDS,
        request_delay_seconds: float = REQUEST_DELAY_SECONDS,
    ) -> None:
        self.candidates: List[str] = (
            list(initial_candidates)
            if initial_candidates is not None
            else build_candidate_models()
        )
        self.unavailable_models: Set[str] = set()
        self.discovered_models: Optional[List[str]] = None
        self.active_model: Optional[str] = None
        self.start_time: float = time.monotonic() if start_time is None else start_time
        self.max_runtime_seconds: float = max_runtime_seconds
        self.request_delay_seconds: float = request_delay_seconds
        self.has_sent_request: bool = False

    def elapsed_seconds(self) -> float:
        return time.monotonic() - self.start_time

    def time_remaining(self) -> float:
        return self.max_runtime_seconds - self.elapsed_seconds()

    def is_out_of_time(self) -> bool:
        return self.time_remaining() <= 0

    def pace_before_request(self) -> bool:
        """Sleeps REQUEST_DELAY_SECONDS between API calls; returns False if soft deadline reached."""
        if not self.has_sent_request:
            self.has_sent_request = True
            return not self.is_out_of_time()
        if self.request_delay_seconds > 0:
            if self.time_remaining() <= self.request_delay_seconds:
                return False
            time.sleep(self.request_delay_seconds)
        return not self.is_out_of_time()

    def ordered_candidates(self) -> List[str]:
        ordered: List[str] = []
        if self.active_model and self.active_model not in self.unavailable_models:
            ordered.append(self.active_model)
        for model in self.candidates:
            if model not in self.unavailable_models and model not in ordered:
                ordered.append(model)
        return ordered

    def get_discovered_candidates(self, api_key: str, already_tried: Set[str]) -> List[str]:
        if self.discovered_models is None:
            log("All configured Gemini models returned 404/unavailable; querying live models...")
            self.discovered_models = discover_live_models(api_key)
            if self.discovered_models:
                log(
                    f"Discovered {len(self.discovered_models)} candidate generateContent model(s); "
                    f"top picks: {', '.join(self.discovered_models[:MAX_DISCOVERED_RETRIES])}"
                )
            else:
                warn("Live model discovery returned no usable generateContent models.")
        return [
            model
            for model in self.discovered_models
            if model not in self.unavailable_models and model not in already_tried
        ][:MAX_DISCOVERED_RETRIES]


def _post_generate_content(
    api_key: str,
    model_name: str,
    encoded_body: bytes,
    bcp47: str,
    router: ModelRouter,
) -> Tuple[str, Optional[dict]]:
    """Returns (status, translations_dict).

    status is one of: 'ok', 'truncated', 'not_found', 'rate_limit', 'timeout_cap', 'error'.
    """
    url = f"{GEMINI_API_BASE}/models/{urllib.parse.quote(model_name, safe='')}:generateContent"

    for attempt in range(len(RETRY_BACKOFF_SECONDS) + 1):
        if not router.pace_before_request():
            return "timeout_cap", None

        req = urllib.request.Request(
            url,
            data=encoded_body,
            headers={
                "Content-Type": "application/json",
                "x-goog-api-key": api_key,
            },
            method="POST",
        )

        try:
            with urllib.request.urlopen(req, timeout=HTTP_TIMEOUT_SECONDS) as resp:
                raw = json.loads(resp.read().decode("utf-8"))
        except urllib.error.HTTPError as exc:
            detail = exc.read().decode("utf-8", errors="replace")[:300]
            if exc.code == 404:
                warn(f"[{bcp47}] Gemini model '{model_name}' HTTP 404 (unavailable/retired); trying fallback.")
                return "not_found", None
            if exc.code in (429, 503):
                if attempt < len(RETRY_BACKOFF_SECONDS):
                    wait_s = min(RETRY_BACKOFF_SECONDS[attempt], 12.0)
                    if router.time_remaining() <= wait_s:
                        return "timeout_cap", None
                    warn(
                        f"[{bcp47}] Gemini model '{model_name}' HTTP {exc.code}; "
                        f"retrying in {wait_s:.0f}s ({attempt + 1}/{len(RETRY_BACKOFF_SECONDS)})."
                    )
                    time.sleep(wait_s)
                    continue
                warn(f"[{bcp47}] Gemini model '{model_name}' HTTP {exc.code}; switching model.")
                return "rate_limit", None
            warn(f"[{bcp47}] Gemini ({model_name}) API HTTP {exc.code}: {detail}")
            return "error", None
        except Exception as exc:
            warn(f"[{bcp47}] Gemini ({model_name}) API request failed: {exc}")
            return "error", None

        candidates = raw.get("candidates") or []
        if not candidates:
            warn(f"[{bcp47}] Gemini ({model_name}) returned no candidates.")
            return "error", None

        cand = candidates[0]
        finish_reason = str(cand.get("finishReason", "")).upper()
        parts = (cand.get("content") or {}).get("parts") or []
        raw_text = "".join(str(p.get("text", "")) for p in parts if isinstance(p, dict)).strip()

        if finish_reason == "MAX_TOKENS":
            warn(f"[{bcp47}] Gemini ({model_name}) response truncated (MAX_TOKENS).")
            return "truncated", None

        if not raw_text:
            warn(f"[{bcp47}] Gemini ({model_name}) returned empty content.")
            return "error", None

        repaired_text = repair_json_escapes(raw_text)
        try:
            parsed = json.loads(repaired_text)
        except json.JSONDecodeError as exc:
            warn(f"[{bcp47}] Gemini ({model_name}) JSON parse error ({exc}); treating as truncated/retryable.")
            return "truncated", None

        if not isinstance(parsed, dict):
            warn(f"[{bcp47}] Gemini ({model_name}) JSON root is not an object.")
            return "error", None

        translations = parsed.get("translations")
        if isinstance(translations, dict):
            return "ok", translations
        warn(f"[{bcp47}] Gemini ({model_name}) response missing 'translations' object.")
        return "error", None

    return "rate_limit", None


def call_gemini_batch(
    api_key: str,
    bcp47: str,
    language_name: str,
    batch: List[dict],
    router: Optional[ModelRouter] = None,
) -> Tuple[Optional[dict], bool]:
    """Translates a batch of entries.

    Returns (translations_dict_or_none, hit_time_cap).
    Auto-splits the batch in half if the response JSON is truncated.
    """
    if router is None:
        router = ModelRouter()

    if router.is_out_of_time():
        return None, True

    payload_items = []
    for entry in batch:
        item = {"kind": entry["kind"], "name": entry["name"]}
        if entry["comment"]:
            item["note"] = entry["comment"]
        if entry["kind"] == "string":
            # Send plain unescaped source text to the model.
            item["source"] = unescape_xml_entities_once(entry["value"].replace("\\'", "'").replace('\\"', '"'))
        else:
            item["source_items"] = {
                qty: unescape_xml_entities_once(val.replace("\\'", "'").replace('\\"', '"'))
                for qty, val in entry["items"].items()
            }
        payload_items.append(item)

    required_plurals = CLDR_PLURAL_CATEGORIES.get(bcp47, ("one", "other"))
    system_instruction = (
        f"You are a professional Android app localizer translating UI strings for the video player "
        f"app 'Onyx' from English into {language_name} (BCP-47: {bcp47}).\n"
        f"Rules:\n"
        f"1. Respect EVERY 'note' disambiguation hint and length constraint (e.g., max N chars) so text fits mobile buttons, tiles, badges, and headers.\n"
        f"   Pay special attention to ambiguous UI terms: 'Tools' means utilities/features (NOT Data), 'Last' means most recently played (NOT final), 'New' means recently added, 'Pin' means pin to top (NOT a numeric PIN code), and 'Vault' means private PIN-locked hidden videos.\n"
        f"2. Use natural, everyday native Android video-player terminology and tone:\n"
        f"   - pt-BR: standard Brazilian Android phrasing (e.g., 'Configurações', 'Pasta', 'Reproduzir').\n"
        f"   - hi: everyday conversational Hindi with natural tech borrowings (e.g., 'वीडियो', 'फ़ोल्डर', 'सेटिंग्स', 'लॉक', 'फ़िल्टर') rather than overly formal Sanskritized terms.\n"
        f"   - de/fr/es/it/pl/tr/ru/id/vi/zh-CN/ja/ko: crisp, idiomatic mobile media-player wording matching stock Android conventions.\n"
        f"3. For EVERY 'plurals' entry, output ALL required CLDR quantity keys for {bcp47}: {', '.join(required_plurals)}.\n"
        f"4. Preserve ALL placeholders EXACTLY (e.g., %s, %1$s, %d, %1$d, %%, \\n).\n"
        f"5. Do NOT translate brand or technical tokens: {', '.join(PROTECTED_TOKENS)}.\n"
        f"6. Return plain, unescaped UTF-8 text inside valid JSON strings (standard JSON escaping only). "
        f"NEVER write Android XML escapes such as \\', &amp;, &lt;, &gt;, or &quot;.\n"
        f"7. Never return empty strings. Return ONLY a JSON object with shape:\n"
        f'   {{"translations": {{"<name>": "<translated string>" or {{"<quantity>": "<translated item>"}}}}}}'
    )

    body = {
        "system_instruction": {"parts": [{"text": system_instruction}]},
        "contents": [
            {
                "role": "user",
                "parts": [
                    {
                        "text": json.dumps(
                            {"target_locale": bcp47, "entries": payload_items},
                            ensure_ascii=False,
                        )
                    }
                ],
            }
        ],
        "generationConfig": {
            "responseMimeType": "application/json",
        },
    }

    encoded_body = json.dumps(body, ensure_ascii=False).encode("utf-8")
    tried_models: Set[str] = set()
    all_configured_unavailable = True

    def _handle_truncated() -> Tuple[Optional[dict], bool]:
        if len(batch) <= 1:
            warn(f"[{bcp47}] Single-entry batch '{batch[0]['name']}' still failed JSON parse/truncation; skipping.")
            return None, False
        mid = len(batch) // 2
        log(f"[{bcp47}] Splitting truncated batch of {len(batch)} into {mid} + {len(batch) - mid}...")
        left_res, left_cap = call_gemini_batch(api_key, bcp47, language_name, batch[:mid], router=router)
        merged: Dict[str, object] = {}
        if isinstance(left_res, dict):
            merged.update(left_res)
        if left_cap:
            return (merged if merged else None), True
        right_res, right_cap = call_gemini_batch(api_key, bcp47, language_name, batch[mid:], router=router)
        if isinstance(right_res, dict):
            merged.update(right_res)
        return (merged if merged else None), right_cap

    for model_name in router.ordered_candidates():
        tried_models.add(model_name)
        status, translations = _post_generate_content(api_key, model_name, encoded_body, bcp47, router)
        if status == "ok":
            router.active_model = model_name
            return translations, False
        if status == "timeout_cap":
            return None, True
        if status == "truncated":
            router.active_model = model_name
            return _handle_truncated()
        if status == "not_found":
            router.unavailable_models.add(model_name)
            continue
        if status == "rate_limit":
            all_configured_unavailable = False
            continue
        all_configured_unavailable = False
        return None, False

    remaining_available = [m for m in router.candidates if m not in router.unavailable_models]
    if all_configured_unavailable and not remaining_available:
        for model_name in router.get_discovered_candidates(api_key, tried_models):
            tried_models.add(model_name)
            status, translations = _post_generate_content(api_key, model_name, encoded_body, bcp47, router)
            if status == "ok":
                router.active_model = model_name
                if model_name not in router.candidates:
                    router.candidates.append(model_name)
                return translations, False
            if status == "timeout_cap":
                return None, True
            if status == "truncated":
                router.active_model = model_name
                if model_name not in router.candidates:
                    router.candidates.append(model_name)
                return _handle_truncated()
            if status == "not_found":
                router.unavailable_models.add(model_name)
                continue
            if status == "rate_limit":
                continue
            return None, False

    return None, False


def render_locale_xml(
    ordered_base: List[dict],
    strings_map: Dict[str, str],
    plurals_map: Dict[str, Dict[str, str]],
) -> str:
    lines: List[str] = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>"]
    for entry in ordered_base:
        name = entry["name"]
        if entry["kind"] == "string" and name in strings_map:
            escaped = escape_xml_text(strings_map[name])
            lines.append(f'    <string name="{name}">{escaped}</string>')
        elif entry["kind"] == "plurals" and name in plurals_map:
            items = plurals_map[name]
            if not items:
                continue
            lines.append(f'    <plurals name="{name}">')
            for qty, text in items.items():
                escaped = escape_xml_text(text)
                lines.append(f'        <item quantity="{qty}">{escaped}</item>')
            lines.append("    </plurals>")
    lines.append("</resources>")
    lines.append("")
    return "\n".join(lines)


def _iter_existing_locale_xmls() -> List[Tuple[str, Path]]:
    seen_paths: Set[Path] = set()
    found: List[Tuple[str, Path]] = []
    for bcp47, dir_name, _ in TARGET_LOCALES:
        xml_path = RES_DIR / dir_name / "strings.xml"
        if xml_path.is_file():
            found.append((bcp47, xml_path))
            seen_paths.add(xml_path.resolve())
    for xml_path in sorted(RES_DIR.glob("values-*/strings.xml")):
        if xml_path.resolve() not in seen_paths:
            found.append((xml_path.parent.name, xml_path))
    return found


def check_only(ordered_base: List[dict], base_by_key: Dict[str, dict]) -> int:
    errors: List[str] = []
    identical_warnings: List[str] = []
    for entry in ordered_base:
        errors.extend(validate_base_entry(entry))

    manifest = load_manifest()
    locale_files = _iter_existing_locale_xmls()
    locales_found = len(locale_files)
    base_keys = set(base_by_key.keys())

    for label, xml_path in locale_files:
        try:
            strings_map, plurals_map = parse_existing_locale(xml_path)
        except ET.ParseError as exc:
            errors.append(f"[{label}] XML parse error in {xml_path}: {exc}")
            continue

        locale_identical: List[str] = []
        for key, val in strings_map.items():
            if key not in base_by_key:
                continue
            base_entry = base_by_key[key]
            if base_entry["kind"] == "string":
                errors.extend(validate_single_translation(base_entry["value"], val, key, label))
                if is_suspicious_english_identical(base_entry["value"], val, label):
                    locale_identical.append(key)

        expected_plurals = CLDR_PLURAL_CATEGORIES.get(label)
        for key, items in plurals_map.items():
            if key not in base_by_key:
                continue
            base_entry = base_by_key[key]
            if base_entry["kind"] == "plurals":
                if not items:
                    errors.append(f"[{label}] {key}: empty plurals resource")
                    continue
                if expected_plurals:
                    missing_qtys = [q for q in expected_plurals if q not in items]
                    if missing_qtys:
                        errors.append(
                            f"[{label}] {key}: missing CLDR plural quantity item(s): {', '.join(missing_qtys)}"
                        )
                for qty, val in items.items():
                    base_qty = base_entry["items"].get(qty) or base_entry["items"].get("other", "")
                    errors.extend(validate_single_translation(base_qty, val, f"{key}[{qty}]", label))
                    if is_suspicious_english_identical(base_qty, val, label):
                        locale_identical.append(f"{key}[{qty}]")

        if locale_identical:
            preview = ", ".join(locale_identical[:8])
            suffix = f" (+{len(locale_identical) - 8} more)" if len(locale_identical) > 8 else ""
            identical_warnings.append(
                f"[{label}] {len(locale_identical)} entry(ies) identical to English (review warning): {preview}{suffix}"
            )

        present_keys = set(strings_map.keys()) | set(plurals_map.keys())
        missing_keys = sorted(base_keys - present_keys)
        if missing_keys:
            preview = ", ".join(missing_keys[:8])
            suffix = f" (+{len(missing_keys) - 8} more)" if len(missing_keys) > 8 else ""
            log(f"[{label}] Missing {len(missing_keys)} key(s) vs base: {preview}{suffix}")

    for msg in identical_warnings:
        warn(msg)

    if errors:
        for err in errors:
            print(f"ERROR: {err}", file=sys.stderr, flush=True)
        return 1

    log(
        f"l10n check-only OK: {len(ordered_base)} base translatable entries, "
        f"{locales_found}/{len(TARGET_LOCALES)} locale files present, "
        f"{len(manifest.get('locales', {}))} cached locales, "
        f"{len(identical_warnings)} locale warning(s)."
    )
    return 0


def sync_manifest(ordered_base: List[dict], base_by_key: Dict[str, dict]) -> int:
    manifest = load_manifest()
    manifest_locales = manifest.setdefault("locales", {})
    synced_locales = 0
    total_keys_synced = 0

    for bcp47, dir_name, _ in TARGET_LOCALES:
        xml_path = RES_DIR / dir_name / "strings.xml"
        if not xml_path.is_file():
            continue
        try:
            strings_map, plurals_map = parse_existing_locale(xml_path)
        except ET.ParseError as exc:
            warn(f"[{bcp47}] XML parse error in {xml_path} ({exc}); skipping manifest sync for locale.")
            continue

        valid_hashes: Dict[str, str] = {}
        invalid_count = 0
        for entry in ordered_base:
            name = entry["name"]
            if entry["kind"] == "string":
                if name not in strings_map:
                    continue
                errs = validate_single_translation(entry["value"], strings_map[name], name, bcp47)
                if errs:
                    invalid_count += 1
                    continue
                valid_hashes[name] = entry["hash"]
            else:
                if name not in plurals_map:
                    continue
                items = plurals_map[name]
                if not items:
                    invalid_count += 1
                    continue
                ok = True
                for qty, val in items.items():
                    base_qty = entry["items"].get(qty) or entry["items"].get("other", "")
                    if validate_single_translation(base_qty, val, f"{name}[{qty}]", bcp47):
                        ok = False
                        break
                if ok:
                    valid_hashes[name] = entry["hash"]
                else:
                    invalid_count += 1

        manifest_locales[bcp47] = valid_hashes
        synced_locales += 1
        total_keys_synced += len(valid_hashes)
        missing_count = len(base_by_key) - len(valid_hashes)
        log(
            f"[{bcp47}] Synced {len(valid_hashes)} valid key(s) into manifest "
            f"({invalid_count} invalid skipped, {missing_count} missing/pending)."
        )

    save_manifest(manifest)
    log(
        f"Manifest sync complete: {synced_locales}/{len(TARGET_LOCALES)} locale(s), "
        f"{total_keys_synced} valid key hash(es) saved to {MANIFEST_PATH.relative_to(REPO_ROOT)}."
    )
    return 0


def _write_locale_checkpoint(
    bcp47: str,
    locale_path: Path,
    ordered_base: List[dict],
    pruned_strings: Dict[str, str],
    pruned_plurals: Dict[str, Dict[str, str]],
    pruned_hashes: Dict[str, str],
    manifest: dict,
    manifest_locales: dict,
) -> bool:
    if not (pruned_strings or pruned_plurals):
        return False
    rendered = render_locale_xml(ordered_base, pruned_strings, pruned_plurals)
    try:
        ET.fromstring(rendered)
    except ET.ParseError as exc:
        warn(f"[{bcp47}] Generated XML failed validation ({exc}); not writing {locale_path}.")
        return False
    locale_path.parent.mkdir(parents=True, exist_ok=True)
    locale_path.write_text(rendered, encoding="utf-8")
    manifest_locales[bcp47] = pruned_hashes
    save_manifest(manifest)
    log(f"[{bcp47}] Checkpointed {locale_path.relative_to(REPO_ROOT)} and manifest ({len(pruned_hashes)} cached keys).")
    return True


def main() -> int:
    parser = argparse.ArgumentParser(description="Auto-translate Onyx Android strings with Gemini.")
    parser.add_argument("--check-only", action="store_true", help="Validate XML and placeholders without calling API.")
    parser.add_argument(
        "--sync-manifest",
        action="store_true",
        help="Record SHA-256 hashes of already-present valid locale keys into .github/l10n-manifest.json.",
    )
    args = parser.parse_args()

    if not BASE_STRINGS_PATH.is_file():
        warn(f"Base strings file not found: {BASE_STRINGS_PATH}")
        return 0

    try:
        ordered_base, base_by_key = parse_base_strings(BASE_STRINGS_PATH)
    except ET.ParseError as exc:
        print(f"ERROR: Base strings.xml failed to parse: {exc}", file=sys.stderr, flush=True)
        return 1

    if args.check_only:
        return check_only(ordered_base, base_by_key)

    if args.sync_manifest:
        return sync_manifest(ordered_base, base_by_key)

    api_key = os.environ.get("GEMINI_API_KEY", "").strip()
    if not api_key:
        warn("GEMINI_API_KEY is not set; skipping automated string translation.")
        return 0

    manifest = load_manifest()
    manifest_locales = manifest.setdefault("locales", {})
    router = ModelRouter()
    any_updated = False
    hit_time_cap = False

    for bcp47, dir_name, language_name in TARGET_LOCALES:
        if router.is_out_of_time():
            log(f"Soft runtime cap ({MAX_RUNTIME_SECONDS}s) reached; stopping cleanly with progress saved.")
            hit_time_cap = True
            break

        locale_path = RES_DIR / dir_name / "strings.xml"
        try:
            existing_strings, existing_plurals = parse_existing_locale(locale_path)
        except ET.ParseError as exc:
            warn(f"[{bcp47}] Existing {locale_path} is invalid XML ({exc}); rebuilding.")
            existing_strings, existing_plurals = {}, {}

        locale_hashes: Dict[str, str] = manifest_locales.get(bcp47, {})
        if not isinstance(locale_hashes, dict):
            locale_hashes = {}

        # Determine missing or changed keys
        to_translate: List[dict] = []
        for entry in ordered_base:
            name = entry["name"]
            current_hash = entry["hash"]
            present = (
                name in existing_strings
                if entry["kind"] == "string"
                else name in existing_plurals
            )
            if not present or locale_hashes.get(name) != current_hash:
                to_translate.append(entry)

        # Prune orphaned keys even if nothing needs translation
        base_keys = set(base_by_key.keys())
        pruned_strings = {k: v for k, v in existing_strings.items() if k in base_keys}
        pruned_plurals = {k: v for k, v in existing_plurals.items() if k in base_keys}
        pruned_hashes = {k: v for k, v in locale_hashes.items() if k in base_keys}
        orphans_removed = (
            len(pruned_strings) != len(existing_strings)
            or len(pruned_plurals) != len(existing_plurals)
            or len(pruned_hashes) != len(locale_hashes)
        )

        locale_dirty = orphans_removed

        if to_translate:
            log(
                f"[{bcp47}] Translating {len(to_translate)} missing/changed entries into "
                f"{language_name} (batch size {BATCH_SIZE})..."
            )
            for start in range(0, len(to_translate), BATCH_SIZE):
                if router.is_out_of_time():
                    log(
                        f"[{bcp47}] Soft runtime cap ({MAX_RUNTIME_SECONDS}s) reached mid-locale; "
                        f"checkpointing completed batches."
                    )
                    hit_time_cap = True
                    break

                batch = to_translate[start : start + BATCH_SIZE]
                batch_result, batch_cap = call_gemini_batch(api_key, bcp47, language_name, batch, router=router)
                if batch_cap:
                    hit_time_cap = True
                if batch_result is None:
                    if batch_cap:
                        break
                    continue

                for entry in batch:
                    name = entry["name"]
                    translated = batch_result.get(name)
                    if entry["kind"] == "string":
                        if not isinstance(translated, str):
                            warn(f"[{bcp47}] Missing string result for '{name}'; skipping key.")
                            continue
                        escaped_val = normalize_android_apostrophes(translated.strip())
                        errs = validate_single_translation(entry["value"], escaped_val, name, bcp47)
                        if errs:
                            for e in errs:
                                warn(e)
                            continue
                        pruned_strings[name] = escaped_val
                        pruned_hashes[name] = entry["hash"]
                        locale_dirty = True
                    else:
                        if not isinstance(translated, dict):
                            warn(f"[{bcp47}] Missing plurals object for '{name}'; skipping key.")
                            continue
                        valid_items: Dict[str, str] = {}
                        ok = True
                        for qty, val in translated.items():
                            if not isinstance(val, str):
                                ok = False
                                break
                            escaped_val = normalize_android_apostrophes(val.strip())
                            base_qty = entry["items"].get(qty) or entry["items"].get("other", "")
                            errs = validate_single_translation(base_qty, escaped_val, f"{name}[{qty}]", bcp47)
                            if errs:
                                for e in errs:
                                    warn(e)
                                ok = False
                                break
                            valid_items[qty] = escaped_val
                        if ok and valid_items:
                            pruned_plurals[name] = valid_items
                            pruned_hashes[name] = entry["hash"]
                            locale_dirty = True

                if batch_cap:
                    break

        if locale_dirty:
            if _write_locale_checkpoint(
                bcp47=bcp47,
                locale_path=locale_path,
                ordered_base=ordered_base,
                pruned_strings=pruned_strings,
                pruned_plurals=pruned_plurals,
                pruned_hashes=pruned_hashes,
                manifest=manifest,
                manifest_locales=manifest_locales,
            ):
                any_updated = True

        if hit_time_cap:
            break

    if not any_updated and not hit_time_cap:
        log("No translation updates needed.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
