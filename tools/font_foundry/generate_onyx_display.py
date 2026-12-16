#!/usr/bin/env python3
"""
Onyx Cinema — Hybrid TrueType Font Merger & Full-App Preview Generator

Builds true-lowercase SIL OFL hybrid TrueType fonts (`onyx_cinema_<style>.ttf`)
by combining Dune Rise's architectural uppercase (stealing Dune's closed `b`/`d`
into uppercase `B`/`D`) with optical weight/width-matched lowercase (`a-z`) and
missing UI symbols from Google Fonts variable donors (`Outfit` and `Jura`),
then renders 1440x2800 OLED Dark and Warm Cream UI previews directly from each
newly compiled `.ttf`.
"""

from __future__ import annotations

import argparse
import copy
import urllib.request
from pathlib import Path
from typing import Dict, Iterable, List, Optional, Sequence, Tuple

from PIL import Image, ImageDraw, ImageFont
from fontTools.pens.recordingPen import DecomposingRecordingPen
from fontTools.pens.roundingPen import RoundingPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

FOUNDRY_DIR = Path(__file__).resolve().parent

DONOR_SOURCES: Dict[str, Dict[str, str]] = {
    "outfit": {
        "filename": "Outfit[wght].ttf",
        "url": "https://github.com/google/fonts/raw/main/ofl/outfit/Outfit%5Bwght%5D.ttf",
        "label": "OUTFIT LOWERCASE",
    },
    "jura": {
        "filename": "Jura[wght].ttf",
        "url": "https://github.com/google/fonts/raw/main/ofl/jura/Jura%5Bwght%5D.ttf",
        "label": "JURA LOWERCASE",
    },
}

UI_SYMBOLS: Sequence[Tuple[int, str]] = (
    (0x2022, "bullet"),          # •
    (0x00B7, "periodcentered"),  # ·
    (0x2013, "endash"),          # –
    (0x2014, "emdash"),          # —
    (0x2026, "ellipsis"),        # …
    (0x00D7, "multiply"),        # ×
    (0x0027, "quotesingle"),     # '
    (0x0022, "quotedbl"),        # "
    (0x0025, "percent"),         # %
    (0x00B0, "degree"),          # °
)


def locate_dune_rise_ttf(out_dir: Path) -> Path:
    """
    Search tools/font_foundry/base/ and tools/font_foundry/ (excluding out/ and
    donors/) for Dune_Rise.ttf (case-insensitive).
    """
    excluded_roots = {
        (FOUNDRY_DIR / "out").resolve(),
        (FOUNDRY_DIR / "donors").resolve(),
        out_dir.resolve(),
    }
    search_roots = [
        FOUNDRY_DIR / "base",
        FOUNDRY_DIR,
        Path("tools/font_foundry/base"),
        Path("tools/font_foundry"),
    ]
    seen: set[Path] = set()
    for root in search_roots:
        if not root.exists():
            continue
        resolved_root = root.resolve()
        if resolved_root in seen:
            continue
        seen.add(resolved_root)
        for candidate in sorted(resolved_root.rglob("*")):
            if not candidate.is_file():
                continue
            cand_resolved = candidate.resolve()
            if any(
                cand_resolved == ex or ex in cand_resolved.parents
                for ex in excluded_roots
            ):
                continue
            if candidate.name.lower() == "dune_rise.ttf":
                return candidate
    raise FileNotFoundError(
        "Could not locate Dune_Rise.ttf inside tools/font_foundry/base/ or tools/font_foundry/."
    )


def ensure_donor_font(style: str) -> Path:
    """Download and cache the requested SIL OFL variable donor TTF into tools/font_foundry/donors/."""
    info = DONOR_SOURCES[style]
    donors_dir = FOUNDRY_DIR / "donors"
    donors_dir.mkdir(parents=True, exist_ok=True)
    target = donors_dir / info["filename"]

    if target.exists() and target.stat().st_size > 10_000:
        try:
            test_tt = TTFont(str(target))
            test_tt.close()
            return target
        except Exception:
            target.unlink(missing_ok=True)

    url = info["url"]
    tmp_path = target.with_suffix(".tmp")
    req = urllib.request.Request(
        url,
        headers={"User-Agent": "OnyxCinemaFontFoundry/1.0"},
    )
    print(f"Downloading {style} donor font from {url} ...")
    with urllib.request.urlopen(req, timeout=45) as resp, open(tmp_path, "wb") as fh:
        fh.write(resp.read())

    test_tt = TTFont(str(tmp_path))
    test_tt.close()
    tmp_path.replace(target)
    return target


def update_unicode_cmaps(font: TTFont, mapping: Dict[int, str]) -> None:
    """Update every Unicode cmap subtable (and ASCII range in format 0) consistently."""
    for subtable in font["cmap"].tables:
        if subtable.isUnicode():
            for cp, gname in mapping.items():
                if subtable.format == 4 and cp > 0xFFFF:
                    continue
                subtable.cmap[cp] = gname
        elif subtable.format == 0:
            for cp, gname in mapping.items():
                if 0 <= cp < 128:
                    subtable.cmap[cp] = gname


def measure_cap_height(font: TTFont) -> float:
    """Measure cap height from H (fallback O, then T) yMax."""
    cmap = font.getBestCmap() or {}
    glyf = font["glyf"]
    for ch in ("H", "O", "T"):
        gname = cmap.get(ord(ch))
        if gname and gname in glyf:
            g = glyf[gname]
            g.recalcBounds(glyf)
            if g.numberOfContours != 0 and getattr(g, "yMax", 0) > 0:
                return float(g.yMax)
    raise RuntimeError("Could not measure cap height from H, O, or T.")


def get_name_string(font: TTFont, name_id: int) -> Optional[str]:
    """Read a decoded string from the font's name table, preferring Windows Unicode."""
    if "name" not in font:
        return None
    name_tbl = font["name"]
    for plat, enc, lang in ((3, 1, 0x0409), (3, 1, None), (0, 3, None), (1, 0, 0)):
        for rec in name_tbl.names:
            if rec.nameID != name_id:
                continue
            if rec.platformID == plat and rec.platEncID == enc:
                if lang is None or rec.langID == lang:
                    try:
                        text = rec.toUnicode().strip()
                        if text:
                            return text
                    except Exception:
                        pass
    for rec in name_tbl.names:
        if rec.nameID == name_id:
            try:
                text = rec.toUnicode().strip()
                if text:
                    return text
            except Exception:
                pass
    return None


def apply_ofl_name_table(
    base_font: TTFont,
    *,
    base_copyright: str,
    donor_copyright: str,
    style: str,
) -> None:
    """Set SIL OFL 1.1 compliant Onyx Cinema naming and attribution in the name table."""
    name_tbl = base_font["name"]
    combined_copyright = (
        f"{base_copyright} | {donor_copyright} | "
        f"Onyx Cinema ({style}) — hybrid derivative under SIL OFL 1.1."
    )
    records = {
        0: combined_copyright,
        1: "Onyx Cinema",
        2: "Regular",
        3: f"OnyxCinema-Regular-{style}",
        4: "Onyx Cinema Regular",
        5: "Version 1.000; Onyx Foundry",
        6: "OnyxCinema-Regular",
        13: "SIL Open Font License 1.1",
        14: "https://scripts.sil.org/OFL",
        16: "Onyx Cinema",
        17: "Regular",
    }
    target_ids = set(records.keys())
    name_tbl.names = [rec for rec in name_tbl.names if rec.nameID not in target_ids]
    for nid, text in records.items():
        name_tbl.setName(text, nid, 3, 1, 0x0409)
        mac_safe = text.encode("mac_roman", errors="replace").decode("mac_roman")
        name_tbl.setName(mac_safe, nid, 1, 0, 0)


def build_hybrid_variant(
    *,
    dune_path: Path,
    donor_path: Path,
    style: str,
    lowercase_weight: int,
    lowercase_scale: float,
    lowercase_width: float,
    tracking_delta: int,
    out_dir: Path,
) -> Path:
    """Merge Dune Rise uppercase + stolen B/D with transformed variable donor lowercase."""
    # Step 1: Open a fresh copy of Dune_Rise.ttf
    base_font = TTFont(str(dune_path))
    glyf = base_font["glyf"]
    hmtx = base_font["hmtx"]
    glyph_order: List[str] = list(base_font.getGlyphOrder())
    base_cmap = base_font.getBestCmap() or {}
    base_copyright = get_name_string(base_font, 0) or "Copyright (c) 2021, Fontswan"

    # Step 2: Steal lowercase b & d for uppercase B & D FIRST (before overwriting lowercase)
    src_b = base_cmap.get(0x0062) or ("b" if "b" in glyf else None)
    src_d = base_cmap.get(0x0064) or ("d" if "d" in glyf else None)
    if not src_b or src_b not in glyf:
        raise RuntimeError("Dune_Rise.ttf does not contain source lowercase 'b' (0x0062).")
    if not src_d or src_d not in glyf:
        raise RuntimeError("Dune_Rise.ttf does not contain source lowercase 'd' (0x0064).")

    target_B = "B" if src_b != "B" else "onyx_upper_B"
    target_D = "D" if src_d != "D" else "onyx_upper_D"

    glyf[target_B] = copy.deepcopy(glyf[src_b])
    hmtx[target_B] = hmtx[src_b]
    glyf[target_D] = copy.deepcopy(glyf[src_d])
    hmtx[target_D] = hmtx[src_d]

    if target_B not in glyph_order:
        glyph_order.append(target_B)
    if target_D not in glyph_order:
        glyph_order.append(target_D)
    base_font.setGlyphOrder(glyph_order)
    update_unicode_cmaps(base_font, {0x0042: target_B, 0x0044: target_D})

    # Step 3: Instantiate donor variable font to requested weight
    raw_donor = TTFont(str(donor_path))
    donor_copyright = get_name_string(raw_donor, 0) or f"Copyright (c) {style.title()} Authors"
    if "fvar" in raw_donor:
        donor_font = instantiateVariableFont(
            raw_donor,
            {"wght": float(lowercase_weight)},
            inplace=False,
        )
        raw_donor.close()
    else:
        donor_font = raw_donor

    # Step 4: Compute exact optical transform matrix
    base_cap_height = measure_cap_height(base_font)
    donor_cap_height = measure_cap_height(donor_font)
    scale_y = (base_cap_height / donor_cap_height) * lowercase_scale
    scale_x = scale_y * lowercase_width

    # Step 5: Transplant true lowercase (a-z) + missing UI symbols
    donor_glyph_set = donor_font.getGlyphSet()
    donor_cmap = donor_font.getBestCmap() or {}
    donor_hmtx = donor_font["hmtx"]

    transplants: List[Tuple[int, str]] = [
        (cp, f"onyx_low_{chr(cp)}") for cp in range(0x0061, 0x007B)
    ]
    for cp, sym_name in UI_SYMBOLS:
        if cp not in base_cmap and cp in donor_cmap:
            transplants.append((cp, f"onyx_sym_{sym_name}_{cp:04X}"))

    cmap_updates: Dict[int, str] = {}
    for cp, target_gname in transplants:
        src_gname = donor_cmap.get(cp)
        if not src_gname or src_gname not in donor_glyph_set:
            raise RuntimeError(
                f"Donor font '{style}' is missing codepoint U+{cp:04X} ({chr(cp)!r})."
            )
        rec_pen = DecomposingRecordingPen(donor_glyph_set)
        donor_glyph_set[src_gname].draw(rec_pen)

        tt_pen = TTGlyphPen(None)
        round_pen = RoundingPen(tt_pen)
        t_pen = TransformPen(round_pen, (scale_x, 0.0, 0.0, scale_y, 0.0, 0.0))
        rec_pen.replay(t_pen)

        glyf[target_gname] = tt_pen.glyph()
        donor_adv, donor_lsb = donor_hmtx[src_gname]
        new_adv = max(1, int(round(donor_adv * scale_x)) + tracking_delta)
        new_lsb = int(round(donor_lsb * scale_x))
        hmtx[target_gname] = (new_adv, new_lsb)

        if target_gname not in glyph_order:
            glyph_order.append(target_gname)
        cmap_updates[cp] = target_gname

    base_font.setGlyphOrder(glyph_order)
    update_unicode_cmaps(base_font, cmap_updates)

    # Verify uppercase B/D do not share glyph names with lowercase b/d
    updated_cmap = base_font.getBestCmap() or {}
    if updated_cmap.get(0x0042) == updated_cmap.get(0x0062):
        raise RuntimeError("Collision detected between uppercase B and lowercase b glyph names.")
    if updated_cmap.get(0x0044) == updated_cmap.get(0x0064):
        raise RuntimeError("Collision detected between uppercase D and lowercase d glyph names.")

    # Step 6: Recompute bounds & fix vertical metrics for Android Compose (no clipping)
    min_y = 0
    max_y = 0
    for gname in glyph_order:
        g = glyf[gname]
        g.recalcBounds(glyf)
        if g.numberOfContours != 0:
            min_y = min(min_y, getattr(g, "yMin", 0))
            max_y = max(max_y, getattr(g, "yMax", 0))

    asc = int(max_y + 80)
    desc = int(min_y - 80)
    base_font["hhea"].ascent = asc
    base_font["hhea"].descent = desc

    os2 = base_font["OS/2"]
    os2.sTypoAscender = asc
    os2.sTypoDescender = desc
    os2.usWinAscent = max(0, asc)
    os2.usWinDescent = max(0, abs(desc))
    if getattr(os2, "version", 0) >= 2:
        os2.sCapHeight = int(round(base_cap_height))
        x_gname = updated_cmap.get(0x0078)
        if x_gname and x_gname in glyf:
            glyf[x_gname].recalcBounds(glyf)
            os2.sxHeight = int(getattr(glyf[x_gname], "yMax", int(round(base_cap_height * 0.7))))

    for stale_tag in ("hdmx", "LTSH", "VDMX"):
        if stale_tag in base_font:
            del base_font[stale_tag]

    # Step 7: SIL OFL 1.1 compliant name table
    apply_ofl_name_table(
        base_font,
        base_copyright=base_copyright,
        donor_copyright=donor_copyright,
        style=style,
    )

    # Step 8: Save and validate
    out_dir.mkdir(parents=True, exist_ok=True)
    out_ttf = out_dir / f"onyx_cinema_{style}.ttf"
    base_font.save(str(out_ttf))
    base_font.close()
    donor_font.close()

    validated = TTFont(str(out_ttf))
    val_cmap = validated.getBestCmap() or {}
    for cp in (0x0042, 0x0044, *range(0x0061, 0x007B)):
        if cp not in val_cmap:
            raise RuntimeError(f"Validation failed: missing U+{cp:04X} in {out_ttf.name}")
    validated.close()

    _ = ImageFont.truetype(str(out_ttf), size=64)
    return out_ttf


def draw_centered_text(
    draw: ImageDraw.ImageDraw,
    text: str,
    font: ImageFont.FreeTypeFont,
    cx: int,
    y: int,
    fill: str,
) -> int:
    bbox = draw.textbbox((0, 0), text, font=font)
    tw = bbox[2] - bbox[0]
    th = bbox[3] - bbox[1]
    draw.text((cx - tw // 2 - bbox[0], y - bbox[1]), text, font=font, fill=fill)
    return th


def wrap_text(
    draw: ImageDraw.ImageDraw,
    text: str,
    font: ImageFont.FreeTypeFont,
    max_width: int,
) -> List[str]:
    words = text.split()
    lines: List[str] = []
    current = ""
    for word in words:
        candidate = word if not current else f"{current} {word}"
        bbox = draw.textbbox((0, 0), candidate, font=font)
        if bbox[2] - bbox[0] <= max_width or not current:
            current = candidate
        else:
            lines.append(current)
            current = word
    if current:
        lines.append(current)
    return lines


def draw_switch_pill(
    draw: ImageDraw.ImageDraw,
    x: int,
    cy: int,
    *,
    enabled: bool,
    accent_hex: str,
    border_hex: str,
    card_hex: str,
    thumb_off_hex: str,
) -> None:
    w, h = 76, 42
    top = cy - h // 2
    fill = accent_hex if enabled else card_hex
    outline = accent_hex if enabled else border_hex
    draw.rounded_rectangle([x, top, x + w, top + h], radius=h // 2, fill=fill, outline=outline, width=2)
    r = 15
    cx = (x + w - 21) if enabled else (x + 21)
    thumb_fill = card_hex if enabled else thumb_off_hex
    draw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=thumb_fill)


def render_preview_png(
    ttf_path: Path,
    out_png: Path,
    *,
    style: str,
    theme_name: str,
    bg_hex: str,
    card_hex: str,
    border_hex: str,
    ink_hex: str,
    muted_hex: str,
    accent_hex: str,
    lowercase_weight: int,
    lowercase_scale: float,
    lowercase_width: float,
    tracking_delta: int,
) -> Path:
    """Render a 1440x2800 full-app Onyx Cinema UI preview PNG strictly from ttf_path."""
    W, H = 1440, 2800
    img = Image.new("RGB", (W, H), bg_hex)
    draw = ImageDraw.Draw(img)

    f_hero = ImageFont.truetype(str(ttf_path), size=124)
    f_badge = ImageFont.truetype(str(ttf_path), size=24)
    f_label = ImageFont.truetype(str(ttf_path), size=20)
    f_upper = ImageFont.truetype(str(ttf_path), size=44)
    f_lower = ImageFont.truetype(str(ttf_path), size=48)
    f_num = ImageFont.truetype(str(ttf_path), size=40)
    f_sec_hdr = ImageFont.truetype(str(ttf_path), size=36)
    f_folder_title = ImageFont.truetype(str(ttf_path), size=34)
    f_folder_sub = ImageFont.truetype(str(ttf_path), size=22)
    f_set_title = ImageFont.truetype(str(ttf_path), size=22)
    f_set_desc = ImageFont.truetype(str(ttf_path), size=16)
    f_footer = ImageFont.truetype(str(ttf_path), size=19)

    margin = 68
    variant_badge = DONOR_SOURCES[style]["label"]

    # 1. Brand Header Card (ONYX & Onyx side-by-side + variant badge)
    hero_top, hero_bot = 56, 412
    draw.rounded_rectangle(
        [margin, hero_top, W - margin, hero_bot],
        radius=34,
        fill=card_hex,
        outline=border_hex,
        width=2,
    )
    draw.text((margin + 44, hero_top + 32), "BRAND WORDMARK", font=f_label, fill=muted_hex)
    draw_centered_text(draw, "ONYX", f_hero, int(W * 0.30), hero_top + 106, ink_hex)
    draw.line([(W // 2, hero_top + 96), (W // 2, hero_top + 266)], fill=border_hex, width=2)
    draw_centered_text(draw, "Onyx", f_hero, int(W * 0.70), hero_top + 106, ink_hex)
    draw_centered_text(
        draw,
        f"ONYX CINEMA  \u2022  {variant_badge}  \u2022  {theme_name}",
        f_badge,
        W // 2,
        hero_top + 318,
        muted_hex,
    )

    # 2. Alphabet & Numerals Card
    alpha_top, alpha_bot = 446, 1028
    draw.rounded_rectangle(
        [margin, alpha_top, W - margin, alpha_bot],
        radius=34,
        fill=card_hex,
        outline=border_hex,
        width=2,
    )
    draw.text((margin + 44, alpha_top + 34), "ALPHABET & NUMERALS", font=f_label, fill=muted_hex)
    draw_centered_text(draw, "A B C D E F G H I J K L M", f_upper, W // 2, alpha_top + 102, ink_hex)
    draw_centered_text(draw, "N O P Q R S T U V W X Y Z", f_upper, W // 2, alpha_top + 188, ink_hex)
    draw_centered_text(draw, "a b c d e f g h i j k l m", f_lower, W // 2, alpha_top + 292, ink_hex)
    draw_centered_text(draw, "n o p q r s t u v w x y z", f_lower, W // 2, alpha_top + 378, ink_hex)
    draw_centered_text(
        draw,
        "0 1 2 3 4 5 6 7 8 9   \u2022   \u2013   \u2014   \u00d7   %",
        f_num,
        W // 2,
        alpha_top + 482,
        muted_hex,
    )

    # 3. Mock Home Folder Cards (Real Scale)
    fld_top, fld_bot = 1062, 1614
    draw.rounded_rectangle(
        [margin, fld_top, W - margin, fld_bot],
        radius=34,
        fill=card_hex,
        outline=border_hex,
        width=2,
    )
    draw.text((margin + 44, fld_top + 36), "Device Folders", font=f_sec_hdr, fill=ink_hex)

    folder_cards = [
        ("Download", "9 videos \u2022 29.8 MB"),
        ("Background Clips", "58 videos \u2022 2.33 GB"),
    ]
    y_fld = fld_top + 116
    for folder_title, folder_sub in folder_cards:
        row_h = 190
        draw.rounded_rectangle(
            [margin + 40, y_fld, W - margin - 40, y_fld + row_h],
            radius=24,
            fill=bg_hex,
            outline=border_hex,
            width=2,
        )
        # Clean stylized thumbnail/folder badge
        thumb_x0 = margin + 72
        thumb_y0 = y_fld + 36
        draw.rounded_rectangle(
            [thumb_x0, thumb_y0, thumb_x0 + 118, thumb_y0 + 118],
            radius=20,
            fill=card_hex,
            outline=border_hex,
            width=2,
        )
        draw.rounded_rectangle(
            [thumb_x0 + 28, thumb_y0 + 38, thumb_x0 + 90, thumb_y0 + 82],
            radius=8,
            outline=accent_hex,
            width=3,
        )
        draw.text((thumb_x0 + 150, y_fld + 44), folder_title, font=f_folder_title, fill=ink_hex)
        draw.text((thumb_x0 + 150, y_fld + 108), folder_sub, font=f_folder_sub, fill=muted_hex)
        y_fld += row_h + 22

    # 4. Mock Settings Screen (Real Body Readability Test)
    set_top, set_bot = 1648, 2678
    draw.rounded_rectangle(
        [margin, set_top, W - margin, set_bot],
        radius=34,
        fill=card_hex,
        outline=border_hex,
        width=2,
    )
    draw.text((margin + 44, set_top + 38), "Player & Gestures", font=f_sec_hdr, fill=ink_hex)

    settings_rows = [
        (
            "Fast Keyframe Scrubbing",
            "Snap to nearest keyframe for instant scrubbing (turn off for exact frame accuracy)",
            True,
        ),
        (
            "Remember Brightness Across Sessions",
            "Persist custom player brightness level across app launches",
            False,
        ),
        (
            "Display Over Other Apps",
            "True OS-level floating overlay with drag, pinch-to-resize, and quick audio handoff",
            True,
        ),
    ]
    y_set = set_top + 124
    text_max_w = (W - margin - 40) - (margin + 72) - 128
    for title, desc, is_on in settings_rows:
        card_h = 276
        draw.rounded_rectangle(
            [margin + 40, y_set, W - margin - 40, y_set + card_h],
            radius=24,
            fill=bg_hex,
            outline=border_hex,
            width=2,
        )
        draw.text((margin + 72, y_set + 44), title, font=f_set_title, fill=ink_hex)

        desc_lines = wrap_text(draw, desc, f_set_desc, text_max_w)
        y_line = y_set + 96
        for line in desc_lines:
            draw.text((margin + 72, y_line), line, font=f_set_desc, fill=muted_hex)
            y_line += 30

        draw_switch_pill(
            draw,
            W - margin - 40 - 32 - 76,
            y_set + card_h // 2,
            enabled=is_on,
            accent_hex=accent_hex,
            border_hex=border_hex,
            card_hex=card_hex,
            thumb_off_hex=muted_hex,
        )
        y_set += card_h + 22

    # 5. Footer
    delta_str = f"{tracking_delta:+d}" if tracking_delta != 0 else "0"
    footer_text = (
        f"STYLE: {style.upper()}  \u2022  WEIGHT: {lowercase_weight}  \u2022  "
        f"SCALE: {lowercase_scale:.2f}  \u2022  WIDTH: {lowercase_width:.2f}  \u2022  "
        f"TRACKING DELTA: {delta_str}"
    )
    draw_centered_text(draw, footer_text, f_footer, W // 2, H - 78, muted_hex)

    out_png.parent.mkdir(parents=True, exist_ok=True)
    img.save(str(out_png), format="PNG")
    return out_png


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Build hybrid Onyx Cinema TrueType fonts (Dune Rise uppercase + Outfit/Jura lowercase) and UI previews."
    )
    parser.add_argument(
        "--lowercase-style",
        choices=["both", "outfit", "jura"],
        default="both",
        help="Donor variable font style for lowercase & UI symbols (default: both)",
    )
    parser.add_argument(
        "--lowercase-weight",
        type=int,
        default=380,
        help="Donor variable font wght axis value (default: 380)",
    )
    parser.add_argument(
        "--lowercase-scale",
        type=float,
        default=1.04,
        help="Fine-tuning multiplier on top of cap-height alignment (default: 1.04)",
    )
    parser.add_argument(
        "--lowercase-width",
        type=float,
        default=1.08,
        help="Horizontal stretch multiplier for wide geometric matching (default: 1.08)",
    )
    parser.add_argument(
        "--tracking-delta",
        type=int,
        default=0,
        help="Optional spacing adjustment added to transplanted advanceWidth (default: 0)",
    )
    parser.add_argument(
        "--out-dir",
        type=str,
        default="tools/font_foundry/out",
        help="Output directory for hybrid TTFs and preview PNGs (default: tools/font_foundry/out)",
    )
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)

    dune_path = locate_dune_rise_ttf(out_dir)
    print(f"Using base font: {dune_path}")

    styles = ["outfit", "jura"] if args.lowercase_style == "both" else [args.lowercase_style]
    for style in styles:
        donor_path = ensure_donor_font(style)
        ttf_path = build_hybrid_variant(
            dune_path=dune_path,
            donor_path=donor_path,
            style=style,
            lowercase_weight=args.lowercase_weight,
            lowercase_scale=args.lowercase_scale,
            lowercase_width=args.lowercase_width,
            tracking_delta=args.tracking_delta,
            out_dir=out_dir,
        )
        dark_png = render_preview_png(
            ttf_path=ttf_path,
            out_png=out_dir / f"preview_{style}_oled_dark.png",
            style=style,
            theme_name="OLED DARK",
            bg_hex="#000000",
            card_hex="#121212",
            border_hex="#262626",
            ink_hex="#F5F5F5",
            muted_hex="#9A9A9A",
            accent_hex="#38BDF8",
            lowercase_weight=args.lowercase_weight,
            lowercase_scale=args.lowercase_scale,
            lowercase_width=args.lowercase_width,
            tracking_delta=args.tracking_delta,
        )
        cream_png = render_preview_png(
            ttf_path=ttf_path,
            out_png=out_dir / f"preview_{style}_warm_cream.png",
            style=style,
            theme_name="WARM CREAM",
            bg_hex="#EFE7DA",
            card_hex="#FAF7F2",
            border_hex="#DFD5C5",
            ink_hex="#1C1A17",
            muted_hex="#6B645B",
            accent_hex="#0284C7",
            lowercase_weight=args.lowercase_weight,
            lowercase_scale=args.lowercase_scale,
            lowercase_width=args.lowercase_width,
            tracking_delta=args.tracking_delta,
        )
        print(f"[{style}] Built font:   {ttf_path} ({ttf_path.stat().st_size} bytes)")
        print(f"[{style}] Dark preview: {dark_png} ({dark_png.stat().st_size} bytes)")
        print(f"[{style}] Cream preview:{cream_png} ({cream_png.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
