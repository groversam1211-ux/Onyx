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
    "gemini-3.8-flash",
    "gemini-3.5-flash-lite",
    "gemini-flash-lite-latest",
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
BATCH_SIZE = 40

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

PLACEHOLDER_RE = re.compile(r"%%|%(?:\d+\$)?[-#+ 0,(]*(?:\d+)?(?:\.\d+)?[bBhHsScCdoxXeEfgGaAtT]|\\n")
UNESCAPED_APOSTROPHE_RE = re.compile(r"(?<!\\)'")
COMMENT_RE = re.compile(r"<!--(.*?)-->", re.DOTALL)


def warn(message: str) -> None:
    print(f"::warning::{message}", file=sys.stderr)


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
    return Counter(PLACEHOLDER_RE.findall(text))


def normalize_android_apostrophes(text: str) -> str:
    # Unescape then re-escape cleanly so we never double-escape \'.
    text = text.replace("\\'", "'")
    return text.replace("'", "\\'")


def escape_xml_text(text: str) -> str:
    text = normalize_android_apostrophes(text)
    text = text.replace("&", "&amp;")
    # Fix any already-encoded standard entities accidentally double-escaped.
    text = re.sub(r"&amp;(amp|lt|gt|quot|apos|#\d+|#x[0-9a-fA-F]+);", r"&\1;", text)
    text = text.replace("<", "&lt;").replace(">", "&gt;")
    return text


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
            with urllib.request.urlopen(req, timeout=30) as resp:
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
    """Tracks unavailable models and caches live model discovery across batches."""

    def __init__(self, initial_candidates: Optional[List[str]] = None) -> None:
        self.candidates: List[str] = (
            list(initial_candidates)
            if initial_candidates is not None
            else build_candidate_models()
        )
        self.unavailable_models: Set[str] = set()
        self.discovered_models: Optional[List[str]] = None
        self.active_model: Optional[str] = None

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
            print("All configured Gemini models returned 404/unavailable; querying live models...")
            self.discovered_models = discover_live_models(api_key)
            if self.discovered_models:
                print(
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
) -> Tuple[str, Optional[dict]]:
    """Returns (status, translations_dict).

    status is one of: 'ok', 'not_found', 'rate_limit', 'error'.
    """
    url = f"{GEMINI_API_BASE}/models/{urllib.parse.quote(model_name, safe='')}:generateContent"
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
        with urllib.request.urlopen(req, timeout=90) as resp:
            raw = json.loads(resp.read().decode("utf-8"))
        text = raw["candidates"][0]["content"]["parts"][0]["text"]
        parsed = json.loads(text)
        translations = parsed.get("translations")
        if isinstance(translations, dict):
            return "ok", translations
        warn(f"[{bcp47}] Gemini ({model_name}) response missing 'translations' object.")
        return "error", None
    except urllib.error.HTTPError as exc:
        detail = exc.read().decode("utf-8", errors="replace")[:300]
        if exc.code == 404:
            warn(f"[{bcp47}] Gemini model '{model_name}' HTTP 404 (unavailable/retired); trying fallback.")
            return "not_found", None
        if exc.code == 429:
            warn(f"[{bcp47}] Gemini model '{model_name}' HTTP 429 (rate limited); trying fallback.")
            return "rate_limit", None
        warn(f"[{bcp47}] Gemini ({model_name}) API HTTP {exc.code}: {detail}")
        return "error", None
    except Exception as exc:
        warn(f"[{bcp47}] Gemini ({model_name}) API request failed: {exc}")
        return "error", None


def call_gemini_batch(
    api_key: str,
    bcp47: str,
    language_name: str,
    batch: List[dict],
    router: Optional[ModelRouter] = None,
) -> Optional[dict]:
    if router is None:
        router = ModelRouter()

    payload_items = []
    for entry in batch:
        item = {"kind": entry["kind"], "name": entry["name"]}
        if entry["comment"]:
            item["note"] = entry["comment"]
        if entry["kind"] == "string":
            item["source"] = entry["value"]
        else:
            item["source_items"] = entry["items"]
        payload_items.append(item)

    system_instruction = (
        f"You are a professional Android app localizer translating UI strings for the video player "
        f"app 'Onyx' from English into {language_name} (BCP-47: {bcp47}).\n"
        f"Rules:\n"
        f"1. Respect any 'note' length constraint (e.g., max N chars) so text fits mobile buttons/headers.\n"
        f"2. Preserve ALL placeholders EXACTLY (e.g., %s, %1$s, %d, %1$d, %%, \\n).\n"
        f"3. Do NOT translate brand or technical tokens: {', '.join(PROTECTED_TOKENS)}.\n"
        f"4. Escape apostrophes as \\' in Android strings (or avoid unnecessary apostrophes).\n"
        f"5. Never return empty strings. Output concise, natural, native UI wording.\n"
        f"6. Return ONLY a JSON object with shape:\n"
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

    for model_name in router.ordered_candidates():
        tried_models.add(model_name)
        status, translations = _post_generate_content(api_key, model_name, encoded_body, bcp47)
        if status == "ok":
            router.active_model = model_name
            return translations
        if status == "not_found":
            router.unavailable_models.add(model_name)
            continue
        if status == "rate_limit":
            all_configured_unavailable = False
            continue
        # Non-404/429 failure: do not trigger model discovery; stop batch cleanly
        all_configured_unavailable = False
        return None

    # Only trigger live model discovery when every configured candidate is 404/unavailable
    remaining_available = [m for m in router.candidates if m not in router.unavailable_models]
    if all_configured_unavailable and not remaining_available:
        for model_name in router.get_discovered_candidates(api_key, tried_models):
            tried_models.add(model_name)
            status, translations = _post_generate_content(api_key, model_name, encoded_body, bcp47)
            if status == "ok":
                router.active_model = model_name
                if model_name not in router.candidates:
                    router.candidates.append(model_name)
                return translations
            if status == "not_found":
                router.unavailable_models.add(model_name)
                continue
            if status == "rate_limit":
                continue
            return None

    return None


def render_locale_xml(
    ordered_base: List[dict],
    strings_map: Dict[str, str],
    plurals_map: Dict[str, Dict[str, str]],
) -> str:
    lines: List[str] = ["<?xml version=\"1.0\" encoding=\"utf-8\"?>", "<resources>"]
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


def check_only(ordered_base: List[dict], base_by_key: Dict[str, dict]) -> int:
    errors: List[str] = []
    manifest = load_manifest()
    locales_found = 0
    for bcp47, dir_name, _ in TARGET_LOCALES:
        xml_path = RES_DIR / dir_name / "strings.xml"
        if not xml_path.is_file():
            continue
        locales_found += 1
        try:
            strings_map, plurals_map = parse_existing_locale(xml_path)
        except ET.ParseError as exc:
            errors.append(f"[{bcp47}] XML parse error in {xml_path}: {exc}")
            continue
        for key, val in strings_map.items():
            if key not in base_by_key:
                continue
            base_entry = base_by_key[key]
            if base_entry["kind"] == "string":
                errors.extend(validate_single_translation(base_entry["value"], val, key, bcp47))
        for key, items in plurals_map.items():
            if key not in base_by_key:
                continue
            base_entry = base_by_key[key]
            if base_entry["kind"] == "plurals":
                for qty, val in items.items():
                    base_qty = base_entry["items"].get(qty) or base_entry["items"].get("other", "")
                    errors.extend(validate_single_translation(base_qty, val, f"{key}[{qty}]", bcp47))
    if errors:
        for err in errors:
            print(f"ERROR: {err}", file=sys.stderr)
        return 1
    print(
        f"l10n check-only OK: {len(ordered_base)} base translatable entries, "
        f"{locales_found}/{len(TARGET_LOCALES)} locale files present, "
        f"{len(manifest.get('locales', {}))} cached locales."
    )
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="Auto-translate Onyx Android strings with Gemini.")
    parser.add_argument("--check-only", action="store_true", help="Validate XML and placeholders without calling API.")
    args = parser.parse_args()

    if not BASE_STRINGS_PATH.is_file():
        warn(f"Base strings file not found: {BASE_STRINGS_PATH}")
        return 0

    try:
        ordered_base, base_by_key = parse_base_strings(BASE_STRINGS_PATH)
    except ET.ParseError as exc:
        print(f"ERROR: Base strings.xml failed to parse: {exc}", file=sys.stderr)
        return 1

    if args.check_only:
        return check_only(ordered_base, base_by_key)

    api_key = os.environ.get("GEMINI_API_KEY", "").strip()
    if not api_key:
        warn("GEMINI_API_KEY is not set; skipping automated string translation.")
        return 0

    manifest = load_manifest()
    manifest_locales = manifest.setdefault("locales", {})
    router = ModelRouter()
    any_updated = False

    for bcp47, dir_name, language_name in TARGET_LOCALES:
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
            print(f"[{bcp47}] Translating {len(to_translate)} missing/changed entries into {language_name}...")
            for start in range(0, len(to_translate), BATCH_SIZE):
                batch = to_translate[start : start + BATCH_SIZE]
                batch_result = call_gemini_batch(api_key, bcp47, language_name, batch, router=router)
                if batch_result is None:
                    # Keep existing valid translations and exit gracefully if API is unreachable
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

        if locale_dirty and (pruned_strings or pruned_plurals):
            rendered = render_locale_xml(ordered_base, pruned_strings, pruned_plurals)
            try:
                ET.fromstring(rendered)
            except ET.ParseError as exc:
                warn(f"[{bcp47}] Generated XML failed validation ({exc}); not writing {locale_path}.")
                continue
            locale_path.parent.mkdir(parents=True, exist_ok=True)
            locale_path.write_text(rendered, encoding="utf-8")
            manifest_locales[bcp47] = pruned_hashes
            any_updated = True
            print(f"[{bcp47}] Wrote {locale_path.relative_to(REPO_ROOT)}")

    if any_updated:
        save_manifest(manifest)
        print(f"Updated {MANIFEST_PATH.relative_to(REPO_ROOT)}")
    else:
        print("No translation updates needed.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
