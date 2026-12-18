#!/usr/bin/env python3
"""
Onyx Dune Finalist Foundry — Bespoke Geometric Numerals, Harmonized Stroke & Specimens

Builds two tuned SIL OFL 1.1 finalist TrueType fonts on our winning `ONYX_DUNE_ARCH`
architecture (Dune Rise uppercase + Outfit circular lowercase + custom spurless `n,m,u`,
curved `r`, and brand-new original tabular Onyx geometric numerals `0-9`):

  1. onyx_dune_final_signature — Refined floating-bar Dune `e` (echoing uppercase `E`),
                                 tightened left/right gaps for 12sp legibility, harmonized
                                 ~77u monoline stroke across uppercase/lowercase/numerals.
  2. onyx_dune_final_clean_e   — Identical tuned font, weight, numerals, and metrics,
                                 swapping `e` back to Outfit's crisp closed circular `e`
                                 for direct A/B comparison.

NOTE: Numerals `0-9` are drawn strictly from scratch as original monoline geometric
vector outlines tailored to Onyx's circular DNA (NOT copied from Dune_Rise.ttf and NOT
left as default Outfit digits), with equal tabular advance widths (`680u`) and a
digit-centered circular colon (`:`) so video timestamps never jitter horizontally.
"""

from __future__ import annotations

import argparse
import copy
import math
import statistics
import urllib.request
from dataclasses import dataclass
from pathlib import Path
from typing import Callable, Dict, List, Optional, Sequence, Tuple

from PIL import Image, ImageDraw, ImageFont
from fontTools.pens.recordingPen import DecomposingRecordingPen, RecordingPen
from fontTools.pens.roundingPen import RoundingPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont
from fontTools.ttLib.tables import otTables
from fontTools.varLib.instancer import instantiateVariableFont

FOUNDRY_DIR = Path(__file__).resolve().parent

OUTFIT_DONOR_FILENAME = "Outfit[wght].ttf"
OUTFIT_DONOR_URL = "https://github.com/google/fonts/raw/main/ofl/outfit/Outfit%5Bwght%5D.ttf"

# Tabular numeral metrics on Dune Rise's 1000 UPM / 800 cap-height grid.
NUMERAL_ADVANCE = 680
NUMERAL_CENTER_X = NUMERAL_ADVANCE * 0.5  # 340.0
NUMERAL_OVERSHOOT = 8.0


@dataclass(frozen=True)
class FinalistSpec:
    key: str
    family_name: str
    ps_name: str
    badge_label: str
    default_width: float
    default_weight_hint: int
    use_signature_e: bool
    custom_lower_glyphs: Tuple[str, ...]
    description: str


FINALISTS: Dict[str, FinalistSpec] = {
    "onyx_dune_final_signature": FinalistSpec(
        key="onyx_dune_final_signature",
        family_name="Onyx Dune Final Signature",
        ps_name="OnyxDuneFinalSignature-Regular",
        badge_label="OUTFIT + DUNE ARCHES + SIG E + ONYX 0-9",
        default_width=1.04,
        default_weight_hint=272,
        use_signature_e=True,
        custom_lower_glyphs=("n", "m", "u", "r", "e"),
        description="Refined floating-bar Dune e + spurless n,m,u + curved r + original tabular Onyx 0-9",
    ),
    "onyx_dune_final_clean_e": FinalistSpec(
        key="onyx_dune_final_clean_e",
        family_name="Onyx Dune Final Clean E",
        ps_name="OnyxDuneFinalCleanE-Regular",
        badge_label="OUTFIT + DUNE ARCHES + CLEAN E + ONYX 0-9",
        default_width=1.04,
        default_weight_hint=272,
        use_signature_e=False,
        custom_lower_glyphs=("n", "m", "u", "r"),
        description="Classic Outfit closed e + spurless n,m,u + curved r + original tabular Onyx 0-9",
    ),
}

FINALIST_ORDER: Tuple[str, ...] = (
    "onyx_dune_final_signature",
    "onyx_dune_final_clean_e",
)

# Missing UI symbols transplanted from Outfit at cap-height scale (`:` is drawn custom).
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

# Polished kerning pairs (zero entries for digits/colon to preserve tabular timestamps).
CUSTOM_KERN_PAIRS: Sequence[Tuple[str, str, int]] = (
    ("O", "n", -18),
    ("O", "o", -14),
    ("r", "e", -22),
    ("r", "o", -18),
    ("r", "a", -18),
    ("e", "r", -8),
    ("e", "n", -6),
    ("o", "n", -10),
    ("n", "y", -12),
    ("y", "x", -14),
)

REQUIRED_PUNCTUATION = "•-—×%:/().,&+"


@dataclass(frozen=True)
class BuildReport:
    spec: FinalistSpec
    ttf_path: Path
    resolved_weight: int
    weight_mode: str
    upper_stroke_w: float
    lower_stroke_w: float
    numeral_stroke_w: float
    numeral_advance: int
    base_cap_height: float
    final_x_height: float
    x_height_ratio: float
    lower_scale_y: float
    width_mult: float
    tracking_delta: int
    ascent: int
    descent: int
    custom_glyphs_label: str


# ---------------------------------------------------------------------------
# File lookup & donor caching
# ---------------------------------------------------------------------------

def locate_dune_rise_ttf(out_dir: Path) -> Path:
    """Search tools/font_foundry/base/ and tools/font_foundry/ for Dune_Rise.ttf."""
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


def ensure_outfit_donor() -> Path:
    """Download and cache SIL OFL Outfit[wght].ttf into tools/font_foundry/donors/."""
    donors_dir = FOUNDRY_DIR / "donors"
    donors_dir.mkdir(parents=True, exist_ok=True)
    target = donors_dir / OUTFIT_DONOR_FILENAME

    if target.exists() and target.stat().st_size > 10_000:
        try:
            test_tt = TTFont(str(target))
            test_tt.close()
            return target
        except Exception:
            target.unlink(missing_ok=True)

    tmp_path = target.with_suffix(".tmp")
    req = urllib.request.Request(
        OUTFIT_DONOR_URL,
        headers={"User-Agent": "OnyxCinemaFontFoundry/3.0"},
    )
    print(f"Downloading Outfit variable donor from {OUTFIT_DONOR_URL} ...")
    with urllib.request.urlopen(req, timeout=60) as resp, open(tmp_path, "wb") as fh:
        fh.write(resp.read())

    test_tt = TTFont(str(tmp_path))
    test_tt.close()
    tmp_path.replace(target)
    return target


# ---------------------------------------------------------------------------
# Geometry measurement, contour thickening & stroke auto-solving
# ---------------------------------------------------------------------------

def _flatten_quadratic(
    p0: Tuple[float, float],
    p1: Tuple[float, float],
    p2: Tuple[float, float],
    steps: int = 12,
) -> List[Tuple[float, float]]:
    pts: List[Tuple[float, float]] = []
    for k in range(1, steps + 1):
        t = k / steps
        mt = 1.0 - t
        pts.append((
            mt * mt * p0[0] + 2.0 * mt * t * p1[0] + t * t * p2[0],
            mt * mt * p0[1] + 2.0 * mt * t * p1[1] + t * t * p2[1],
        ))
    return pts


def _flatten_cubic(
    p0: Tuple[float, float],
    p1: Tuple[float, float],
    p2: Tuple[float, float],
    p3: Tuple[float, float],
    steps: int = 12,
) -> List[Tuple[float, float]]:
    pts: List[Tuple[float, float]] = []
    for k in range(1, steps + 1):
        t = k / steps
        mt = 1.0 - t
        pts.append((
            mt**3 * p0[0] + 3 * mt**2 * t * p1[0] + 3 * mt * t**2 * p2[0] + t**3 * p3[0],
            mt**3 * p0[1] + 3 * mt**2 * t * p1[1] + 3 * mt * t**2 * p2[1] + t**3 * p3[1],
        ))
    return pts


def _polygon_signed_area(pts: Sequence[Tuple[float, float]]) -> float:
    n = len(pts)
    if n < 3:
        return 0.0
    return 0.5 * sum(
        pts[i][0] * pts[(i + 1) % n][1] - pts[(i + 1) % n][0] * pts[i][1]
        for i in range(n)
    )


def glyph_to_polylines(font: TTFont, glyph_name: str) -> List[List[Tuple[float, float]]]:
    glyph_set = font.getGlyphSet()
    if glyph_name not in glyph_set:
        return []
    rec = DecomposingRecordingPen(glyph_set)
    glyph_set[glyph_name].draw(rec)

    contours: List[List[Tuple[float, float]]] = []
    current: List[Tuple[float, float]] = []
    for op, args in rec.value:
        if op == "moveTo":
            if current:
                contours.append(current)
            current = [args[0]]
        elif op == "lineTo":
            if current:
                current.append(args[0])
        elif op == "qCurveTo":
            if not current:
                continue
            p0 = current[-1]
            if args[-1] is None:
                off_pts = list(args[:-1])
                n = len(off_pts)
                if n < 2:
                    continue
                start = (
                    (off_pts[-1][0] + off_pts[0][0]) * 0.5,
                    (off_pts[-1][1] + off_pts[0][1]) * 0.5,
                )
                current = [start]
                for i in range(n):
                    ctrl = off_pts[i]
                    nxt = off_pts[(i + 1) % n]
                    end = ((ctrl[0] + nxt[0]) * 0.5, (ctrl[1] + nxt[1]) * 0.5)
                    current.extend(_flatten_quadratic(current[-1], ctrl, end))
            else:
                offs = list(args[:-1])
                end = args[-1]
                cur = p0
                for i, ctrl in enumerate(offs):
                    seg_end = end if i == len(offs) - 1 else (
                        (ctrl[0] + offs[i + 1][0]) * 0.5,
                        (ctrl[1] + offs[i + 1][1]) * 0.5,
                    )
                    current.extend(_flatten_quadratic(cur, ctrl, seg_end))
                    cur = seg_end
        elif op == "curveTo":
            if not current:
                continue
            p0 = current[-1]
            if len(args) == 3:
                current.extend(_flatten_cubic(p0, args[0], args[1], args[2]))
            else:
                current.append(args[-1])
        elif op in ("closePath", "endPath"):
            if current:
                contours.append(current)
                current = []
    if current:
        contours.append(current)
    return contours


def measure_stem_width_at_ratios(
    font: TTFont,
    char: str,
    y_ratios: Sequence[float],
) -> Optional[float]:
    cmap = font.getBestCmap() or {}
    gname = cmap.get(ord(char))
    if not gname:
        return None
    polys = glyph_to_polylines(font, gname)
    if not polys:
        return None
    ys = [pt[1] for poly in polys for pt in poly]
    if not ys:
        return None
    y_min, y_max = min(ys), max(ys)
    height = y_max - y_min
    if height <= 1.0:
        return None

    samples: List[float] = []
    for yr in y_ratios:
        y = y_min + height * yr
        xs: List[float] = []
        for poly in polys:
            n = len(poly)
            for i in range(n):
                x1, y1 = poly[i]
                x2, y2 = poly[(i + 1) % n]
                if (y1 > y) != (y2 > y):
                    xs.append(x1 + (y - y1) * (x2 - x1) / (y2 - y1))
        xs.sort()
        if len(xs) >= 2 and xs[1] - xs[0] > 1.0:
            samples.append(xs[1] - xs[0])
    return statistics.median(samples) if samples else None


def measure_glyph_bbox(font: TTFont, char: str) -> Optional[Tuple[int, int, int, int]]:
    cmap = font.getBestCmap() or {}
    gname = cmap.get(ord(char))
    if not gname or gname not in font["glyf"]:
        return None
    g = font["glyf"][gname]
    g.recalcBounds(font["glyf"])
    if g.numberOfContours == 0:
        return None
    return (int(g.xMin), int(g.yMin), int(g.xMax), int(g.yMax))


def measure_cap_height(font: TTFont) -> float:
    for ch in ("H", "O", "T"):
        bb = measure_glyph_bbox(font, ch)
        if bb and bb[3] > 0:
            return float(bb[3])
    raise RuntimeError("Could not measure cap height from H, O, or T.")


def measure_x_height(font: TTFont) -> float:
    for ch in ("x", "v", "z", "o"):
        bb = measure_glyph_bbox(font, ch)
        if bb and bb[3] > 0:
            return float(bb[3])
    return measure_cap_height(font) * 0.72


def measure_base_stroke_width(base_font: TTFont) -> float:
    for ch, ratios in (("I", (0.45, 0.50, 0.55)), ("O", (0.48, 0.50, 0.52))):
        w = measure_stem_width_at_ratios(base_font, ch, ratios)
        if w is not None and 10.0 < w < 250.0:
            return float(w)
    return 67.0


def measure_donor_stem_width(donor_font: TTFont) -> float:
    candidates: List[float] = []
    for ch, ratios in (
        ("n", (0.22, 0.28, 0.34)),
        ("h", (0.22, 0.30, 0.72)),
        ("l", (0.45, 0.52, 0.60)),
        ("H", (0.22, 0.28, 0.74)),
    ):
        w = measure_stem_width_at_ratios(donor_font, ch, ratios)
        if w is not None and w > 4.0:
            candidates.append(w)
    if not candidates:
        raise RuntimeError("Could not measure stem width on donor font.")
    return float(statistics.median(candidates))


def thicken_simple_glyph(glyph, delta: float) -> None:
    """
    Uniformly thicken a TrueType simple glyph stroke by `2 * delta` font units by
    shifting every contour point outward along the miter-clamped left-hand edge normal.
    Because Dune Rise uses consistent CW outer / CCW hole winding, the same left-normal
    expands outer edges AND shrinks inner counters identically while preserving circles.
    """
    if abs(delta) < 1e-3 or glyph.numberOfContours <= 0:
        return
    coords = glyph.coordinates
    end_pts = list(glyph.endPtsOfContours)
    start = 0
    new_coords = list(coords)
    for ep in end_pts:
        cnt = ep - start + 1
        if cnt < 3:
            start = ep + 1
            continue
        pts = [(float(coords[start + i][0]), float(coords[start + i][1])) for i in range(cnt)]

        def unit_left_n(a: Tuple[float, float], b: Tuple[float, float]) -> Optional[Tuple[float, float]]:
            dx, dy = b[0] - a[0], b[1] - a[1]
            L = math.hypot(dx, dy)
            return (-dy / L, dx / L) if L > 1e-6 else None

        for i in range(cnt):
            p = pts[i]
            pi = (i - 1) % cnt
            while pi != i and math.hypot(p[0] - pts[pi][0], p[1] - pts[pi][1]) < 1e-6:
                pi = (pi - 1) % cnt
            ni = (i + 1) % cnt
            while ni != i and math.hypot(pts[ni][0] - p[0], pts[ni][1] - p[1]) < 1e-6:
                ni = (ni + 1) % cnt
            n1 = unit_left_n(pts[pi], p)
            n2 = unit_left_n(p, pts[ni])
            if n1 is None and n2 is None:
                continue
            if n1 is None:
                n1 = n2
            if n2 is None:
                n2 = n1
            assert n1 is not None and n2 is not None
            dot = n1[0] * n2[0] + n1[1] * n2[1]
            denom = max(0.35, 1.0 + dot)
            ox = delta * (n1[0] + n2[0]) / denom
            oy = delta * (n1[1] + n2[1]) / denom
            olen = math.hypot(ox, oy)
            max_miter = abs(delta) * 2.4
            if olen > max_miter:
                ox *= max_miter / olen
                oy *= max_miter / olen
            new_coords[start + i] = (int(round(p[0] + ox)), int(round(p[1] + oy)))
        start = ep + 1
    glyph.coordinates = type(coords)(new_coords)


def solve_donor_instance(
    *,
    donor_path: Path,
    weight_arg: str,
    base_cap_height: float,
    target_stroke_w: float,
    target_x_ratio: float,
    width_mult: float,
    weight_hint: int,
) -> Tuple[TTFont, str, int, str, float, float, float]:
    """Instantiate Outfit at an explicit weight or auto-solved to match target_stroke_w."""
    raw_donor = TTFont(str(donor_path))
    donor_copyright = get_name_string(raw_donor, 0) or "Copyright (c) The Outfit Project Authors"
    min_w, max_w = 100.0, 900.0
    if "fvar" in raw_donor:
        for axis in raw_donor["fvar"].axes:
            if axis.axisTag == "wght":
                min_w, max_w = float(axis.minValue), float(axis.maxValue)
                break

    def eval_weight(w: float) -> Tuple[TTFont, float, float, float]:
        inst = instantiateVariableFont(raw_donor, {"wght": float(w)}, inplace=False)
        d_cap = measure_cap_height(inst)
        d_x = measure_x_height(inst)
        lower_scale_y = (base_cap_height * target_x_ratio) / d_x
        lower_scale_x = lower_scale_y * width_mult
        stem_final = measure_donor_stem_width(inst) * lower_scale_x
        return inst, d_cap, lower_scale_y, stem_final

    if weight_arg.strip().lower() != "auto":
        clamped_w = max(min_w, min(max_w, float(weight_arg)))
        inst, d_cap, lsy, stem_final = eval_weight(clamped_w)
        raw_donor.close()
        return inst, donor_copyright, int(round(clamped_w)), "MANUAL", d_cap, lsy, stem_final

    lo, hi = min_w, max_w
    lo_inst, lo_cap, lo_sy, lo_stem = eval_weight(lo)
    if lo_stem >= target_stroke_w:
        raw_donor.close()
        return lo_inst, donor_copyright, int(round(lo)), "AUTO-MIN", lo_cap, lo_sy, lo_stem
    best_w, best_err, best_tuple = lo, abs(lo_stem - target_stroke_w), (lo_inst, lo_cap, lo_sy, lo_stem)

    hi_inst, hi_cap, hi_sy, hi_stem = eval_weight(hi)
    if hi_stem <= target_stroke_w:
        best_tuple[0].close()
        raw_donor.close()
        return hi_inst, donor_copyright, int(round(hi)), "AUTO-MAX", hi_cap, hi_sy, hi_stem
    if abs(hi_stem - target_stroke_w) < best_err:
        best_tuple[0].close()
        best_w, best_err, best_tuple = hi, abs(hi_stem - target_stroke_w), (hi_inst, hi_cap, hi_sy, hi_stem)
    else:
        hi_inst.close()

    for _ in range(10):
        mid = 0.5 * (lo + hi)
        inst, d_cap, lsy, stem_final = eval_weight(mid)
        err = abs(stem_final - target_stroke_w)
        if err < best_err:
            best_tuple[0].close()
            best_w, best_err, best_tuple = mid, err, (inst, d_cap, lsy, stem_final)
        else:
            inst.close()
        if err <= 0.4:
            break
        if stem_final < target_stroke_w:
            lo = mid
        else:
            hi = mid

    raw_donor.close()
    inst, d_cap, lsy, stem_final = best_tuple
    return inst, donor_copyright, int(round(best_w)), "AUTO", d_cap, lsy, stem_final


# ---------------------------------------------------------------------------
# Pure-circle vector drawing primitives
# ---------------------------------------------------------------------------

def arc_to(
    pen: RecordingPen,
    cx: float,
    cy: float,
    r: float,
    start_deg: float,
    end_deg: float,
    max_step_deg: float = 24.0,
) -> None:
    """Append a smooth quadratic circular arc from start_deg to end_deg (radial error < 0.04%)."""
    delta = end_deg - start_deg
    if abs(delta) < 1e-6:
        return
    steps = max(1, int(math.ceil(abs(delta) / max_step_deg)))
    step = delta / steps
    rm = r / math.cos(math.radians(abs(step) * 0.5))
    for i in range(steps):
        a0 = start_deg + i * step
        a1 = start_deg + (i + 1) * step
        am = math.radians((a0 + a1) * 0.5)
        a1r = math.radians(a1)
        pen.qCurveTo(
            (cx + rm * math.cos(am), cy + rm * math.sin(am)),
            (cx + r * math.cos(a1r), cy + r * math.sin(a1r)),
        )


def _sample_quad(
    p0: Tuple[float, float],
    p1: Tuple[float, float],
    p2: Tuple[float, float],
    steps: int = 18,
) -> List[Tuple[float, float]]:
    pts: List[Tuple[float, float]] = []
    for k in range(steps + 1):
        t = k / steps
        mt = 1.0 - t
        pts.append((
            mt * mt * p0[0] + 2.0 * mt * t * p1[0] + t * t * p2[0],
            mt * mt * p0[1] + 2.0 * mt * t * p1[1] + t * t * p2[1],
        ))
    return pts


def _stroke_sides(
    spine: Sequence[Tuple[float, float]],
    stroke_w: float,
) -> Tuple[List[Tuple[float, float]], List[Tuple[float, float]]]:
    n = len(spine)
    half = stroke_w * 0.5

    def unit_left_n(a: Tuple[float, float], b: Tuple[float, float]) -> Tuple[float, float]:
        dx, dy = b[0] - a[0], b[1] - a[1]
        L = math.hypot(dx, dy)
        return (-dy / L, dx / L) if L > 1e-6 else (0.0, 1.0)

    left: List[Tuple[float, float]] = []
    right: List[Tuple[float, float]] = []
    for i in range(n):
        if i == 0:
            nv = unit_left_n(spine[0], spine[1])
            ox, oy = half * nv[0], half * nv[1]
        elif i == n - 1:
            nv = unit_left_n(spine[-2], spine[-1])
            ox, oy = half * nv[0], half * nv[1]
        else:
            n1 = unit_left_n(spine[i - 1], spine[i])
            n2 = unit_left_n(spine[i], spine[i + 1])
            dot = n1[0] * n2[0] + n1[1] * n2[1]
            denom = max(0.35, 1.0 + dot)
            ox = half * (n1[0] + n2[0]) / denom
            oy = half * (n1[1] + n2[1]) / denom
            olen = math.hypot(ox, oy)
            if olen > half * 1.8:
                ox *= (half * 1.8) / olen
                oy *= (half * 1.8) / olen
        left.append((spine[i][0] + ox, spine[i][1] + oy))
        right.append((spine[i][0] - ox, spine[i][1] - oy))
    return left, right


def _emit_poly(
    pen: RecordingPen,
    pts: Sequence[Tuple[float, float]],
    *,
    want_cw: bool = True,
) -> None:
    if len(pts) < 3:
        return
    a = _polygon_signed_area(pts)
    ordered = list(reversed(pts)) if ((want_cw and a > 0) or (not want_cw and a < 0)) else list(pts)
    pen.moveTo(ordered[0])
    for p in ordered[1:]:
        pen.lineTo(p)
    pen.closePath()


def _emit_stroke(
    pen: RecordingPen,
    spine: Sequence[Tuple[float, float]],
    stroke_w: float,
    *,
    clip_y0: Optional[float] = None,
    clip_y1: Optional[float] = None,
) -> None:
    left, right = _stroke_sides(spine, stroke_w)
    pts = left + list(reversed(right))
    if clip_y0 is not None:
        pts = [(x, max(clip_y0, y)) for x, y in pts]
    if clip_y1 is not None:
        pts = [(x, min(clip_y1, y)) for x, y in pts]
    _emit_poly(pen, pts, want_cw=True)


def _finalize_recorded_glyph(rec: RecordingPen):
    tt_pen = TTGlyphPen(None)
    round_pen = RoundingPen(tt_pen)
    rec.replay(round_pen)
    return tt_pen.glyph()


# ---------------------------------------------------------------------------
# Custom lowercase Dune glyphs (n, m, u, r, refined floating-bar e)
# ---------------------------------------------------------------------------

def build_spurless_n(
    *,
    x_height: float,
    stroke_w: float,
    target_width: float,
    lsb: float,
    rsb: float,
    tracking_delta: int,
):
    ov = round(x_height * 0.018)
    min_w = max(3.2 * stroke_w, x_height * 0.76)
    max_w = min(x_height * 1.02, 2.0 * (x_height + ov - stroke_w * 0.5))
    w = max(min_w, min(max_w, target_width))
    r_out = w * 0.5
    r_in = r_out - stroke_w
    y_arch = (x_height + ov) - r_out
    x0 = lsb
    cx = x0 + r_out

    rec = RecordingPen()
    rec.moveTo((x0, 0.0))
    rec.lineTo((x0, y_arch))
    arc_to(rec, cx, y_arch, r_out, 180.0, 0.0)
    rec.lineTo((x0 + w, 0.0))
    rec.lineTo((x0 + w - stroke_w, 0.0))
    rec.lineTo((x0 + w - stroke_w, y_arch))
    arc_to(rec, cx, y_arch, r_in, 0.0, 180.0)
    rec.lineTo((x0 + stroke_w, 0.0))
    rec.closePath()
    return _finalize_recorded_glyph(rec), (max(1, int(round(x0 + w + rsb)) + tracking_delta), int(round(x0)))


def build_spurless_u(
    *,
    x_height: float,
    stroke_w: float,
    target_width: float,
    lsb: float,
    rsb: float,
    tracking_delta: int,
):
    ov = round(x_height * 0.018)
    min_w = max(3.2 * stroke_w, x_height * 0.76)
    max_w = min(x_height * 1.02, 2.0 * (x_height + ov - stroke_w * 0.5))
    w = max(min_w, min(max_w, target_width))
    r_out = w * 0.5
    r_in = r_out - stroke_w
    y_arch = -ov + r_out
    x0 = lsb
    cx = x0 + r_out

    rec = RecordingPen()
    rec.moveTo((x0, x_height))
    rec.lineTo((x0 + stroke_w, x_height))
    rec.lineTo((x0 + stroke_w, y_arch))
    arc_to(rec, cx, y_arch, r_in, 180.0, 360.0)
    rec.lineTo((x0 + w - stroke_w, x_height))
    rec.lineTo((x0 + w, x_height))
    rec.lineTo((x0 + w, y_arch))
    arc_to(rec, cx, y_arch, r_out, 360.0, 180.0)
    rec.closePath()
    return _finalize_recorded_glyph(rec), (max(1, int(round(x0 + w + rsb)) + tracking_delta), int(round(x0)))


def build_spurless_m(
    *,
    x_height: float,
    stroke_w: float,
    target_total_width: float,
    lsb: float,
    rsb: float,
    tracking_delta: int,
):
    ov = round(x_height * 0.018)
    desired_arch_w = (target_total_width + stroke_w) * 0.5
    min_arch_w = max(2.85 * stroke_w, x_height * 0.62)
    max_arch_w = min(x_height * 0.88, 2.0 * (x_height + ov - stroke_w * 0.5))
    arch_w = max(min_arch_w, min(max_arch_w, desired_arch_w))
    r_out = arch_w * 0.5
    r_in = r_out - stroke_w
    y_arch = (x_height + ov) - r_out

    x0 = lsb
    cx1 = x0 + r_out
    cx2 = cx1 + (2.0 * r_out - stroke_w)
    w_total = 4.0 * r_out - stroke_w
    dx = r_out - stroke_w * 0.5
    theta_meet_deg = math.degrees(math.acos(max(-1.0, min(1.0, dx / r_out))))

    rec = RecordingPen()
    rec.moveTo((x0, 0.0))
    rec.lineTo((x0, y_arch))
    arc_to(rec, cx1, y_arch, r_out, 180.0, theta_meet_deg)
    arc_to(rec, cx2, y_arch, r_out, 180.0 - theta_meet_deg, 0.0)
    rec.lineTo((x0 + w_total, 0.0))
    rec.lineTo((x0 + w_total - stroke_w, 0.0))
    rec.lineTo((x0 + w_total - stroke_w, y_arch))
    arc_to(rec, cx2, y_arch, r_in, 0.0, 180.0)
    rec.lineTo((cx2 - r_in, 0.0))
    rec.lineTo((cx1 + r_in, 0.0))
    rec.lineTo((cx1 + r_in, y_arch))
    arc_to(rec, cx1, y_arch, r_in, 0.0, 180.0)
    rec.lineTo((x0 + stroke_w, 0.0))
    rec.closePath()
    return _finalize_recorded_glyph(rec), (max(1, int(round(x0 + w_total + rsb)) + tracking_delta), int(round(x0)))


def build_circular_r(
    *,
    x_height: float,
    stroke_w: float,
    n_width: float,
    lsb: float,
    tracking_delta: int,
    end_deg: float = 52.0,
):
    ov = round(x_height * 0.018)
    r_out = max(stroke_w * 1.6, min(n_width * 0.5, x_height + ov - stroke_w * 0.5))
    r_in = r_out - stroke_w
    y_arch = (x_height + ov) - r_out
    x0 = lsb
    cx = x0 + r_out
    end_rad = math.radians(end_deg)

    rec = RecordingPen()
    rec.moveTo((x0, 0.0))
    rec.lineTo((x0, y_arch))
    arc_to(rec, cx, y_arch, r_out, 180.0, end_deg)
    rec.lineTo((cx + r_in * math.cos(end_rad), y_arch + r_in * math.sin(end_rad)))
    arc_to(rec, cx, y_arch, r_in, end_deg, 180.0)
    rec.lineTo((x0 + stroke_w, 0.0))
    rec.closePath()

    x_end = cx + r_out * math.cos(end_rad)
    # Tight right sidebearing under curved overhang for balanced re/ra/ro spacing.
    rsb = max(14.0, lsb * 0.30)
    return _finalize_recorded_glyph(rec), (max(1, int(round(x_end + rsb)) + tracking_delta), int(round(x0)))


def build_signature_floating_e(
    *,
    x_height: float,
    stroke_w: float,
    lsb: float,
    tracking_delta: int,
):
    """
    Refined Dune signature floating-bar `e` echoing uppercase `E`:
    - Pure circular outer C-bowl with crisp upper cut (+12 deg) and open lower jaw (-36 deg)
    - Lengthened floating horizontal pill bar with tightened left/right gaps so it reads
      unmistakably as `e` (never `c`) even at 12sp subtitle sizes.
    """
    ov = round(x_height * 0.018)
    cy = x_height * 0.5
    r_out = x_height * 0.5 + ov
    r_in = r_out - stroke_w
    x0 = max(22.0, lsb * 0.68)
    cx = x0 + r_out

    up_deg, lo_deg = 12.0, -36.0
    up_r, lo_r = math.radians(up_deg), math.radians(lo_deg)

    rec = RecordingPen()
    # Contour 1: outer circular C-bowl (exact CW, area < 0)
    rec.moveTo((cx + r_out * math.cos(lo_r), cy + r_out * math.sin(lo_r)))
    arc_to(rec, cx, cy, r_out, 360.0 + lo_deg, up_deg)
    rec.lineTo((cx + r_in * math.cos(up_r), cy + r_in * math.sin(up_r)))
    arc_to(rec, cx, cy, r_in, up_deg, 360.0 + lo_deg)
    rec.closePath()

    # Contour 2: lengthened floating horizontal bar echoing Dune `E` (exact CW, area < 0)
    bar_h = stroke_w * 0.88
    bar_r = bar_h * 0.5
    bar_y = cy + stroke_w * 0.06
    bx0 = (cx - r_in) + stroke_w * 0.36
    bx1 = (cx + r_out) - stroke_w * 0.06
    by0 = bar_y - bar_r
    by1 = bar_y + bar_r
    rec.moveTo((bx0 + bar_r, by1))
    rec.lineTo((bx1, by1))
    rec.lineTo((bx1, by0))
    rec.lineTo((bx0 + bar_r, by0))
    arc_to(rec, bx0 + bar_r, bar_y, bar_r, 270.0, 90.0)
    rec.closePath()

    rsb = max(22.0, lsb * 0.62)
    return _finalize_recorded_glyph(rec), (max(1, int(round(x0 + 2.0 * r_out + rsb)) + tracking_delta), int(round(x0)))


# ---------------------------------------------------------------------------
# Original bespoke tabular Onyx geometric numerals (0-9) & circular colon (:)
# ---------------------------------------------------------------------------

def _draw_numeral_0_rec(rec: RecordingPen, H: float, s: float) -> None:
    half_w = 280.0
    r_out = half_w
    r_in = r_out - s
    y_bot = -NUMERAL_OVERSHOOT + r_out
    y_top = (H + NUMERAL_OVERSHOOT) - r_out
    cx = NUMERAL_CENTER_X

    # Outer capsule (CW)
    rec.moveTo((cx - r_out, y_bot))
    rec.lineTo((cx - r_out, y_top))
    arc_to(rec, cx, y_top, r_out, 180.0, 0.0)
    rec.lineTo((cx + r_out, y_bot))
    arc_to(rec, cx, y_bot, r_out, 360.0, 180.0)
    rec.closePath()
    # Inner counter (CCW)
    rec.moveTo((cx - r_in, y_bot))
    arc_to(rec, cx, y_bot, r_in, 180.0, 360.0)
    rec.lineTo((cx + r_in, y_top))
    arc_to(rec, cx, y_top, r_in, 0.0, 180.0)
    rec.closePath()


def _draw_numeral_1_rec(rec: RecordingPen, H: float, s: float) -> None:
    sx = NUMERAL_CENTER_X + 64.0
    xl, xr = sx - s * 0.5, sx + s * 0.5
    ang = math.radians(38.0)
    nose_len = 165.0
    top_tip = (xl - nose_len * math.cos(ang), H - nose_len * math.sin(ang))
    bot_tip = (top_tip[0] + s * math.sin(ang), top_tip[1] - s * math.cos(ang))
    t_hit = (xl - bot_tip[0]) / math.cos(ang)
    y_hit = bot_tip[1] + t_hit * math.sin(ang)
    _emit_poly(rec, [top_tip, (xl, H), (xr, H), (xr, 0.0), (xl, 0.0), (xl, y_hit), bot_tip], want_cw=True)


def _draw_numeral_2_rec(rec: RecordingPen, H: float, s: float) -> None:
    cx = NUMERAL_CENTER_X
    r_mid = 232.0
    cy = (H + NUMERAL_OVERSHOOT) - s * 0.5 - r_mid
    xl, xr = cx - 265.0, cx + 265.0
    spine: List[Tuple[float, float]] = []
    for k in range(21):
        a = math.radians(166.0 - k * (166.0 + 42.0) / 20.0)
        spine.append((cx + r_mid * math.cos(a), cy + r_mid * math.sin(a)))
    spine.append((xl + 58.0, s * 0.5))
    spine.append((xr, s * 0.5))
    _emit_stroke(rec, spine, s, clip_y0=0.0)


def _draw_numeral_3_rec(rec: RecordingPen, H: float, s: float) -> None:
    cx = NUMERAL_CENTER_X - 8.0
    r_hi = 186.0
    cy_hi = (H + NUMERAL_OVERSHOOT) - s * 0.5 - r_hi
    r_lo = 212.0
    cy_lo = (-NUMERAL_OVERSHOOT) + s * 0.5 + r_lo
    ro_hi, ri_hi = r_hi + s * 0.5, r_hi - s * 0.5
    ro_lo, ri_lo = r_lo + s * 0.5, r_lo - s * 0.5

    y_waist = 0.5 * (cy_hi - r_hi + cy_lo + r_lo)
    y_mid_t, y_mid_b = y_waist + s * 0.5, y_waist - s * 0.5
    t_hi, t_lo = math.radians(152.0), math.radians(-154.0)

    a_hi_out = math.degrees(math.asin(max(-0.95, min(0.95, (y_mid_t - cy_hi) / ro_hi))))
    a_lo_out = math.degrees(math.asin(max(-0.95, min(0.95, (y_mid_b - cy_lo) / ro_lo))))
    ang_hi_in = math.degrees(math.asin(max(-0.95, min(0.95, (y_mid_t - cy_hi) / ri_hi))))
    ang_lo_in = math.degrees(math.asin(max(-0.95, min(0.95, (y_mid_b - cy_lo) / ri_lo))))
    x_mid_l = cx - s * 0.95

    rec.moveTo((cx + ro_hi * math.cos(t_hi), cy_hi + ro_hi * math.sin(t_hi)))
    arc_to(rec, cx, cy_hi, ro_hi, 152.0, a_hi_out)
    rec.lineTo((cx + ro_lo * math.cos(math.radians(a_lo_out)), cy_lo + ro_lo * math.sin(math.radians(a_lo_out))))
    arc_to(rec, cx, cy_lo, ro_lo, a_lo_out, -154.0)
    rec.lineTo((cx + ri_lo * math.cos(t_lo), cy_lo + ri_lo * math.sin(t_lo)))
    arc_to(rec, cx, cy_lo, ri_lo, -154.0, ang_lo_in)
    rec.lineTo((x_mid_l, y_mid_b))
    rec.lineTo((x_mid_l, y_mid_t))
    rec.lineTo((cx + ri_hi * math.cos(math.radians(ang_hi_in)), y_mid_t))
    arc_to(rec, cx, cy_hi, ri_hi, ang_hi_in, 152.0)
    rec.closePath()


def _draw_numeral_4_rec(rec: RecordingPen, H: float, s: float) -> None:
    """Original open-top sci-fi geometric 4: curved left sweep + horizontal bar + open stem."""
    cx = NUMERAL_CENTER_X
    x_stem = cx + 132.0
    y_bar = 258.0
    xl, xr = cx - 258.0, cx + 272.0

    spine_l = _sample_quad((x_stem - 105.0, H), (xl + 58.0, y_bar + 275.0), (xl + 36.0, y_bar + 12.0), 18)
    spine_l.append((xl + 36.0, y_bar))
    spine_l.append((xr, y_bar))
    _emit_stroke(rec, spine_l, s, clip_y1=H)

    stem_pts = [
        (x_stem - s * 0.5, 540.0),
        (x_stem + s * 0.5, 540.0),
        (x_stem + s * 0.5, 0.0),
        (x_stem - s * 0.5, 0.0),
    ]
    _emit_poly(rec, stem_pts, want_cw=True)


def _draw_numeral_5_rec(rec: RecordingPen, H: float, s: float) -> None:
    cx = NUMERAL_CENTER_X + 10.0
    r_mid = 218.0
    cy = (-NUMERAL_OVERSHOOT) + s * 0.5 + r_mid
    xl, xr = NUMERAL_CENTER_X - 208.0, NUMERAL_CENTER_X + 225.0
    spine: List[Tuple[float, float]] = [(xr, H - s * 0.5), (xl, H - s * 0.5), (xl, cy + 165.0)]
    for k in range(21):
        a = math.radians(138.0 - k * (138.0 + 158.0) / 20.0)
        spine.append((cx + r_mid * math.cos(a), cy + r_mid * math.sin(a)))
    _emit_stroke(rec, spine, s, clip_y1=H)


def _draw_numeral_6_rec(rec: RecordingPen, H: float, s: float) -> None:
    """Pure circular lower bowl + wide sweeping C/G upper arc (2 non-overlapping contours)."""
    cx = NUMERAL_CENTER_X
    r_out = 262.0
    r_in = r_out - s
    cy = r_out - NUMERAL_OVERSHOOT

    p0 = (cx - (r_out - s * 0.5), cy)
    p1 = (cx - (r_out - s * 0.5), H + NUMERAL_OVERSHOOT + 40.0)
    p2 = (cx + 150.0, H - 36.0)
    spine = _sample_quad(p0, p1, p2, 18)
    left, right = _stroke_sides(spine, s)

    hit_idx = 0
    for i in range(len(right) - 1, -1, -1):
        if math.hypot(right[i][0] - cx, right[i][1] - cy) <= r_out:
            hit_idx = i
            break
    hx, hy = right[hit_idx]
    hit_deg = math.degrees(math.atan2(hy - cy, hx - cx))

    rec.moveTo((cx - r_out, cy))
    for p in left[1:]:
        rec.lineTo(p)
    for p in reversed(right[hit_idx:]):
        rec.lineTo(p)
    arc_to(rec, cx, cy, r_out, hit_deg, -180.0)
    rec.closePath()

    rec.moveTo((cx + r_in, cy))
    arc_to(rec, cx, cy, r_in, 0.0, 360.0)
    rec.closePath()


def _draw_numeral_7_rec(rec: RecordingPen, H: float, s: float) -> None:
    cx = NUMERAL_CENTER_X
    xl, xr = cx - 262.0, cx + 262.0
    x_foot = cx - 102.0
    y_bar_bot = H - s
    # Explicit right/left curved edges joined cleanly under the top bar (zero miter crossing).
    right_curve = _sample_quad((xr, y_bar_bot), (cx - 10.0, H * 0.45), (x_foot + s, 0.0), 18)
    left_curve = _sample_quad((xr - s - 16.0, y_bar_bot), (cx - 10.0 - s, H * 0.45), (x_foot, 0.0), 18)
    pts: List[Tuple[float, float]] = [(xl, H), (xr, H)]
    pts.extend(right_curve)
    pts.extend(reversed(left_curve))
    pts.append((xl, y_bar_bot))
    _emit_poly(rec, pts, want_cw=True)


def _draw_numeral_8_rec(rec: RecordingPen, H: float, s: float) -> None:
    """Monoline stacked circles with subtly fuller lower bowl (3 non-overlapping contours)."""
    cx = NUMERAL_CENTER_X
    r_hi = 208.0
    cy_hi = (H + NUMERAL_OVERSHOOT) - r_hi
    r_lo = 236.0
    cy_lo = (-NUMERAL_OVERSHOOT) + r_lo
    d = cy_hi - cy_lo
    a = (r_lo**2 - r_hi**2 + d**2) / (2.0 * d)
    y_m = cy_lo + a
    x_m = math.sqrt(max(0.0, r_lo**2 - a**2))
    ang_lo = math.degrees(math.atan2(y_m - cy_lo, x_m))
    ang_hi = math.degrees(math.atan2(y_m - cy_hi, x_m))

    # Outer figure-8 silhouette (exact CW)
    rec.moveTo((cx - x_m, y_m))
    arc_to(rec, cx, cy_hi, r_hi, 180.0 - ang_hi, ang_hi)
    arc_to(rec, cx, cy_lo, r_lo, ang_lo, -180.0 - ang_lo)
    rec.closePath()

    # Upper & lower inner circles (exact CCW holes)
    ri_hi = r_hi - s
    rec.moveTo((cx + ri_hi, cy_hi))
    arc_to(rec, cx, cy_hi, ri_hi, 0.0, 360.0)
    rec.closePath()

    ri_lo = r_lo - s
    rec.moveTo((cx + ri_lo, cy_lo))
    arc_to(rec, cx, cy_lo, ri_lo, 0.0, 360.0)
    rec.closePath()


def _draw_numeral_9_rec(rec: RecordingPen, H: float, s: float) -> None:
    """Exact 180-degree rotational twin of 6 (determinant +1 preserves CW/CCW winding)."""
    tmp = RecordingPen()
    _draw_numeral_6_rec(tmp, H, s)
    t_pen = TransformPen(rec, (-1.0, 0.0, 0.0, -1.0, 2.0 * NUMERAL_CENTER_X, H))
    tmp.replay(t_pen)


NUMERAL_BUILDERS: Dict[str, Callable[[RecordingPen, float, float], None]] = {
    "0": _draw_numeral_0_rec,
    "1": _draw_numeral_1_rec,
    "2": _draw_numeral_2_rec,
    "3": _draw_numeral_3_rec,
    "4": _draw_numeral_4_rec,
    "5": _draw_numeral_5_rec,
    "6": _draw_numeral_6_rec,
    "7": _draw_numeral_7_rec,
    "8": _draw_numeral_8_rec,
    "9": _draw_numeral_9_rec,
}


def build_onyx_numeral(digit: str, *, cap_height: float, stroke_w: float, tracking_delta: int):
    rec = RecordingPen()
    NUMERAL_BUILDERS[digit](rec, cap_height, stroke_w)
    glyph = _finalize_recorded_glyph(rec)
    adv = NUMERAL_ADVANCE + tracking_delta
    return glyph, (adv, 0)


def build_centered_colon(*, cap_height: float, stroke_w: float):
    """Pure circular colon vertically centered to Onyx numerals for jitter-free timestamps."""
    adv = 236
    cx = adv * 0.5
    r = stroke_w * 0.56
    rec = RecordingPen()
    for cy in (cap_height * 0.30, cap_height * 0.70):
        rec.moveTo((cx - r, cy))
        arc_to(rec, cx, cy, r, 180.0, -180.0)
        rec.closePath()
    return _finalize_recorded_glyph(rec), (adv, int(round(cx - r)))


# ---------------------------------------------------------------------------
# Font tables, GPOS kerning & validation
# ---------------------------------------------------------------------------

def update_unicode_cmaps(font: TTFont, mapping: Dict[int, str]) -> None:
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


def apply_custom_gpos_kerning(font: TTFont, pairs: Sequence[Tuple[str, str, int]]) -> None:
    """Append a GPOS PairPosFormat1 lookup for Onyx kerning pairs without touching digits."""
    if "GPOS" not in font:
        return
    cmap = font.getBestCmap() or {}
    grouped: Dict[str, List[Tuple[str, int]]] = {}
    for ch_l, ch_r, val in pairs:
        if val == 0:
            continue
        gl = cmap.get(ord(ch_l))
        gr = cmap.get(ord(ch_r))
        if gl and gr:
            grouped.setdefault(gl, []).append((gr, int(val)))
    if not grouped:
        return

    gpos = font["GPOS"].table
    if not gpos.LookupList:
        return

    first_glyphs = sorted(grouped.keys(), key=lambda g: font.getGlyphID(g))
    subtable = otTables.PairPos()
    subtable.Format = 1
    subtable.Coverage = otTables.Coverage()
    subtable.Coverage.glyphs = first_glyphs
    subtable.ValueFormat1 = 4  # XAdvance
    subtable.ValueFormat2 = 0
    subtable.PairSet = []
    for gl in first_glyphs:
        ps = otTables.PairSet()
        ps.PairValueRecord = []
        for gr, x_adv in sorted(grouped[gl], key=lambda item: font.getGlyphID(item[0])):
            pvr = otTables.PairValueRecord()
            pvr.SecondGlyph = gr
            vr1 = otTables.ValueRecord()
            vr1.XAdvance = x_adv
            pvr.Value1 = vr1
            pvr.Value2 = None
            ps.PairValueRecord.append(pvr)
        subtable.PairSet.append(ps)

    lookup = otTables.Lookup()
    lookup.LookupType = 2  # Pair Adjustment
    lookup.LookupFlag = 0
    lookup.SubTable = [subtable]
    lookup.SubTableCount = 1

    new_idx = len(gpos.LookupList.Lookup)
    gpos.LookupList.Lookup.append(lookup)
    gpos.LookupList.LookupCount = len(gpos.LookupList.Lookup)

    if gpos.FeatureList:
        for fr in gpos.FeatureList.FeatureRecord:
            if fr.FeatureTag == "kern":
                fr.Feature.LookupListIndex.append(new_idx)
                fr.Feature.LookupCount = len(fr.Feature.LookupListIndex)


def get_name_string(font: TTFont, name_id: int) -> Optional[str]:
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
    spec: FinalistSpec,
    base_copyright: str,
    donor_copyright: str,
) -> None:
    name_tbl = base_font["name"]
    combined_copyright = (
        f"{base_copyright} | {donor_copyright} | "
        f"{spec.family_name} — custom Onyx Dune & geometric numerals under SIL OFL 1.1."
    )
    records = {
        0: combined_copyright,
        1: spec.family_name,
        2: "Regular",
        3: f"{spec.ps_name}-v3",
        4: f"{spec.family_name} Regular",
        5: "Version 3.000; Onyx Foundry",
        6: spec.ps_name,
        13: "SIL Open Font License 1.1",
        14: "https://scripts.sil.org/OFL",
        16: spec.family_name,
        17: "Regular",
    }
    target_ids = set(records.keys())
    name_tbl.names = [rec for rec in name_tbl.names if rec.nameID not in target_ids]
    for nid, text in records.items():
        name_tbl.setName(text, nid, 3, 1, 0x0409)
        mac_safe = text.encode("mac_roman", errors="replace").decode("mac_roman")
        name_tbl.setName(mac_safe, nid, 1, 0, 0)


def validate_compiled_font(ttf_path: Path, spec: FinalistSpec, expected_num_adv: int) -> None:
    font = TTFont(str(ttf_path))
    cmap = font.getBestCmap() or {}
    glyf = font["glyf"]
    hmtx = font["hmtx"]

    required_cps = (
        list(range(0x0041, 0x005B))       # A-Z
        + list(range(0x0061, 0x007B))     # a-z
        + list(range(0x0030, 0x003A))     # 0-9
        + [ord(ch) for ch in REQUIRED_PUNCTUATION]
    )
    missing = [f"U+{cp:04X} ({chr(cp)!r})" for cp in required_cps if cp not in cmap]
    if missing:
        font.close()
        raise RuntimeError(f"Validation failed in {ttf_path.name}: missing {', '.join(missing)}")

    if cmap.get(0x0042) == cmap.get(0x0062) or cmap.get(0x0044) == cmap.get(0x0064):
        font.close()
        raise RuntimeError(f"Uppercase/lowercase B/D collision in {ttf_path.name}")

    # Confirm all numerals 0-9 share identical tabular advance width and valid winding.
    for d in "0123456789":
        gn = cmap[ord(d)]
        adv, _ = hmtx[gn]
        if adv != expected_num_adv:
            font.close()
            raise RuntimeError(
                f"Numeral '{d}' advanceWidth={adv} != tabular {expected_num_adv} in {ttf_path.name}"
            )
        g = glyf[gn]
        g.recalcBounds(glyf)
        if g.numberOfContours <= 0 or g.xMax <= g.xMin or g.yMax <= g.yMin:
            font.close()
            raise RuntimeError(f"Numeral '{d}' has invalid bounds/contours in {ttf_path.name}")
        areas = [_polygon_signed_area(p) for p in glyph_to_polylines(font, gn)]
        if not areas or areas[0] >= 0:
            font.close()
            raise RuntimeError(f"Numeral '{d}' outer contour not CW (areas={areas}) in {ttf_path.name}")
        if d in ("0", "6", "8", "9"):
            for ha in areas[1:]:
                if ha <= 0:
                    font.close()
                    raise RuntimeError(f"Numeral '{d}' hole contour not CCW (areas={areas}) in {ttf_path.name}")

    # Validate custom lowercase glyph contours & winding.
    for ch in spec.custom_lower_glyphs:
        gn = cmap[ord(ch)]
        areas = [_polygon_signed_area(p) for p in glyph_to_polylines(font, gn)]
        if not areas or any(a >= 0 for a in areas):
            font.close()
            raise RuntimeError(f"Custom glyph '{ch}' contour winding error (areas={areas}) in {ttf_path.name}")

    hhea = font["hhea"]
    os2 = font["OS/2"]
    if hhea.ascent <= 0 or hhea.descent >= 0 or os2.usWinAscent < hhea.ascent or os2.usWinDescent < abs(hhea.descent):
        font.close()
        raise RuntimeError(f"Invalid vertical metrics in {ttf_path.name}")

    font.close()
    _ = ImageFont.truetype(str(ttf_path), size=64)


# ---------------------------------------------------------------------------
# Finalist font builder
# ---------------------------------------------------------------------------

def build_finalist(
    *,
    spec: FinalistSpec,
    dune_path: Path,
    donor_path: Path,
    target_stroke_w: float,
    weight_arg: str,
    target_x_ratio: float,
    width_override: Optional[float],
    tracking_delta: int,
    out_dir: Path,
) -> BuildReport:
    width_mult = spec.default_width if width_override is None else width_override

    # Step 1: Open fresh copy of Dune_Rise.ttf
    base_font = TTFont(str(dune_path))
    glyf = base_font["glyf"]
    hmtx = base_font["hmtx"]
    glyph_order: List[str] = list(base_font.getGlyphOrder())
    base_cmap = base_font.getBestCmap() or {}
    base_copyright = get_name_string(base_font, 0) or "Copyright (c) 2021, Fontswan"

    # Step 2: Steal closed lowercase `b` & `d` into uppercase `B` & `D` FIRST
    src_b = base_cmap.get(0x0062) or ("b" if "b" in glyf else None)
    src_d = base_cmap.get(0x0064) or ("d" if "d" in glyf else None)
    if not src_b or src_b not in glyf or not src_d or src_d not in glyf:
        raise RuntimeError("Dune_Rise.ttf is missing source lowercase 'b' or 'd' glyphs.")

    target_B = "B" if src_b != "B" else "onyx_upper_B"
    target_D = "D" if src_d != "D" else "onyx_upper_D"
    glyf[target_B] = copy.deepcopy(glyf[src_b])
    hmtx[target_B] = hmtx[src_b]
    glyf[target_D] = copy.deepcopy(glyf[src_d])
    hmtx[target_D] = hmtx[src_d]
    for tgt in (target_B, target_D):
        if tgt not in glyph_order:
            glyph_order.append(tgt)
    base_font.setGlyphOrder(glyph_order)
    update_unicode_cmaps(base_font, {0x0042: target_B, 0x0044: target_D})

    # Step 3: Gently harmonize uppercase A-Z & base punctuation stroke weight to target_stroke_w
    base_cap_height = measure_cap_height(base_font)  # 800.0
    raw_base_stroke = measure_base_stroke_width(base_font)  # 67.0
    thick_delta = max(0.0, (target_stroke_w - raw_base_stroke) * 0.5)
    if thick_delta > 0.25:
        updated_base_cmap = base_font.getBestCmap() or {}
        thickened_names: set[str] = set()
        for ch in "ABCDEFGHIJKLMNOPQRSTUVWXYZ-/()+&.,":
            gn = updated_base_cmap.get(ord(ch))
            if gn and gn in glyf and gn not in thickened_names:
                thicken_simple_glyph(glyf[gn], thick_delta)
                glyf[gn].recalcBounds(glyf)
                thickened_names.add(gn)
    upper_stroke_w = measure_base_stroke_width(base_font)

    # Step 4: Instantiate Outfit at exact weight matching upper_stroke_w
    (
        donor_font,
        donor_copyright,
        resolved_weight,
        weight_mode,
        donor_cap_height,
        lower_scale_y,
        lower_stroke_w,
    ) = solve_donor_instance(
        donor_path=donor_path,
        weight_arg=weight_arg,
        base_cap_height=base_cap_height,
        target_stroke_w=upper_stroke_w,
        target_x_ratio=target_x_ratio,
        width_mult=width_mult,
        weight_hint=spec.default_weight_hint,
    )
    lower_scale_x = lower_scale_y * width_mult
    cap_scale_y = base_cap_height / donor_cap_height
    cap_scale_x = cap_scale_y * width_mult

    donor_glyph_set = donor_font.getGlyphSet()
    donor_cmap = donor_font.getBestCmap() or {}
    donor_hmtx = donor_font["hmtx"]

    def copy_donor_glyph(cp: int, target_gname: str, sx: float, sy: float) -> None:
        src_gname = donor_cmap.get(cp)
        if not src_gname or src_gname not in donor_glyph_set:
            raise RuntimeError(f"Outfit donor is missing U+{cp:04X} ({chr(cp)!r}).")
        rec_pen = DecomposingRecordingPen(donor_glyph_set)
        donor_glyph_set[src_gname].draw(rec_pen)

        tt_pen = TTGlyphPen(None)
        round_pen = RoundingPen(tt_pen)
        t_pen = TransformPen(round_pen, (sx, 0.0, 0.0, sy, 0.0, 0.0))
        rec_pen.replay(t_pen)

        glyf[target_gname] = tt_pen.glyph()
        donor_adv, donor_lsb = donor_hmtx[src_gname]
        hmtx[target_gname] = (
            max(1, int(round(donor_adv * sx)) + tracking_delta),
            int(round(donor_lsb * sx)),
        )
        if target_gname not in glyph_order:
            glyph_order.append(target_gname)

    cmap_updates: Dict[int, str] = {}

    # Transplant Outfit lowercase a-z (including clean closed `e` for Variant B)
    for cp in range(0x0061, 0x007B):
        tname = f"onyx_low_{chr(cp)}"
        copy_donor_glyph(cp, tname, lower_scale_x, lower_scale_y)
        cmap_updates[cp] = tname

    # Transplant missing UI symbols from Outfit at cap-height scale
    for cp, sym_name in UI_SYMBOLS:
        if cp not in base_cmap and cp in donor_cmap:
            tname = f"onyx_sym_{sym_name}_{cp:04X}"
            copy_donor_glyph(cp, tname, cap_scale_x, cap_scale_y)
            cmap_updates[cp] = tname

    # Step 5: Custom monoline Dune lowercase glyphs (n, m, u, r, and signature e for Variant A)
    donor_n_bb = measure_glyph_bbox(donor_font, "n")
    donor_m_bb = measure_glyph_bbox(donor_font, "m")
    donor_x_h = measure_x_height(donor_font) * lower_scale_y
    donor_n_gname = donor_cmap.get(ord("n"))
    donor_n_lsb_raw = float(donor_hmtx[donor_n_gname][1]) * lower_scale_x if donor_n_gname else 52.0
    donor_n_lsb = max(32.0, min(upper_stroke_w * 1.15, donor_n_lsb_raw))

    n_target_w = (
        float(donor_n_bb[2] - donor_n_bb[0]) * lower_scale_x if donor_n_bb else donor_x_h * 0.90
    )
    m_target_w = (
        float(donor_m_bb[2] - donor_m_bb[0]) * lower_scale_x if donor_m_bb else donor_x_h * 1.44
    )
    custom_stroke = round(upper_stroke_w, 1)
    actual_n_w = max(
        max(3.2 * custom_stroke, donor_x_h * 0.76),
        min(
            min(donor_x_h * 1.02, 2.0 * (donor_x_h + round(donor_x_h * 0.018) - custom_stroke * 0.5)),
            n_target_w,
        ),
    )

    custom_builders: Dict[str, Callable[[], Tuple[object, Tuple[int, int]]]] = {
        "n": lambda: build_spurless_n(
            x_height=donor_x_h,
            stroke_w=custom_stroke,
            target_width=n_target_w,
            lsb=donor_n_lsb,
            rsb=donor_n_lsb,
            tracking_delta=tracking_delta,
        ),
        "u": lambda: build_spurless_u(
            x_height=donor_x_h,
            stroke_w=custom_stroke,
            target_width=n_target_w,
            lsb=donor_n_lsb,
            rsb=donor_n_lsb,
            tracking_delta=tracking_delta,
        ),
        "m": lambda: build_spurless_m(
            x_height=donor_x_h,
            stroke_w=custom_stroke,
            target_total_width=m_target_w,
            lsb=donor_n_lsb,
            rsb=donor_n_lsb,
            tracking_delta=tracking_delta,
        ),
        "r": lambda: build_circular_r(
            x_height=donor_x_h,
            stroke_w=custom_stroke,
            n_width=actual_n_w,
            lsb=donor_n_lsb,
            tracking_delta=tracking_delta,
            end_deg=52.0,
        ),
        "e": lambda: build_signature_floating_e(
            x_height=donor_x_h,
            stroke_w=custom_stroke,
            lsb=donor_n_lsb,
            tracking_delta=tracking_delta,
        ),
    }

    for ch in spec.custom_lower_glyphs:
        tname = f"onyx_low_{ch}"
        glyph_obj, metrics = custom_builders[ch]()
        glyf[tname] = glyph_obj
        hmtx[tname] = metrics
        cmap_updates[ord(ch)] = tname

    # Step 6: Original bespoke tabular Onyx geometric numerals (0-9) & circular colon (:)
    numeral_stroke_w = round(upper_stroke_w, 1)
    for digit in "0123456789":
        tname = f"onyx_num_{digit}"
        glyph_obj, metrics = build_onyx_numeral(
            digit,
            cap_height=base_cap_height,
            stroke_w=numeral_stroke_w,
            tracking_delta=tracking_delta,
        )
        glyf[tname] = glyph_obj
        hmtx[tname] = metrics
        if tname not in glyph_order:
            glyph_order.append(tname)
        cmap_updates[ord(digit)] = tname

    colon_name = "onyx_sym_colon_003A"
    colon_glyph, colon_metrics = build_centered_colon(
        cap_height=base_cap_height,
        stroke_w=numeral_stroke_w,
    )
    glyf[colon_name] = colon_glyph
    hmtx[colon_name] = colon_metrics
    if colon_name not in glyph_order:
        glyph_order.append(colon_name)
    cmap_updates[0x003A] = colon_name

    base_font.setGlyphOrder(glyph_order)
    update_unicode_cmaps(base_font, cmap_updates)

    # Step 7: Polished GPOS kerning for Onyx & subtitle flow (zero kerning on numerals/colon)
    apply_custom_gpos_kerning(base_font, CUSTOM_KERN_PAIRS)

    # Step 8: Recompute bounds & harmonize vertical metrics for Android Compose
    min_y, max_y = 0, 0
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
    base_font["hhea"].lineGap = 60

    os2 = base_font["OS/2"]
    os2.sTypoAscender = asc
    os2.sTypoDescender = desc
    os2.sTypoLineGap = 60
    os2.usWinAscent = max(0, asc)
    os2.usWinDescent = max(0, abs(desc))

    updated_cmap = base_font.getBestCmap() or {}
    x_gname = updated_cmap.get(0x0078)
    final_x_height = base_cap_height * target_x_ratio
    if x_gname and x_gname in glyf:
        glyf[x_gname].recalcBounds(glyf)
        final_x_height = float(getattr(glyf[x_gname], "yMax", final_x_height))

    if getattr(os2, "version", 0) >= 2:
        os2.sCapHeight = int(round(base_cap_height))
        os2.sxHeight = int(round(final_x_height))

    for stale_tag in ("hdmx", "LTSH", "VDMX"):
        if stale_tag in base_font:
            del base_font[stale_tag]

    apply_ofl_name_table(
        base_font,
        spec=spec,
        base_copyright=base_copyright,
        donor_copyright=donor_copyright,
    )

    out_dir.mkdir(parents=True, exist_ok=True)
    out_ttf = out_dir / f"{spec.key}.ttf"
    base_font.save(str(out_ttf))
    base_font.close()
    donor_font.close()

    expected_adv = NUMERAL_ADVANCE + tracking_delta
    validate_compiled_font(out_ttf, spec, expected_adv)

    custom_label = f"{','.join(spec.custom_lower_glyphs)}+0-9"
    return BuildReport(
        spec=spec,
        ttf_path=out_ttf,
        resolved_weight=resolved_weight,
        weight_mode=weight_mode,
        upper_stroke_w=upper_stroke_w,
        lower_stroke_w=lower_stroke_w,
        numeral_stroke_w=numeral_stroke_w,
        numeral_advance=expected_adv,
        base_cap_height=base_cap_height,
        final_x_height=final_x_height,
        x_height_ratio=final_x_height / base_cap_height if base_cap_height else 0.0,
        lower_scale_y=lower_scale_y,
        width_mult=width_mult,
        tracking_delta=tracking_delta,
        ascent=asc,
        descent=desc,
        custom_glyphs_label=custom_label,
    )


# ---------------------------------------------------------------------------
# Specimen PNG renderer (1440x2980 Warm Cream & OLED Dark + 12sp metadata row)
# ---------------------------------------------------------------------------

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


def fit_font_to_width(
    draw: ImageDraw.ImageDraw,
    text: str,
    ttf_path: Path,
    start_size: int,
    max_width: int,
    min_size: int = 12,
) -> ImageFont.FreeTypeFont:
    size = start_size
    while size >= min_size:
        font = ImageFont.truetype(str(ttf_path), size=size)
        bbox = draw.textbbox((0, 0), text, font=font)
        if (bbox[2] - bbox[0]) <= max_width:
            return font
        size -= 1
    return ImageFont.truetype(str(ttf_path), size=min_size)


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
    report: BuildReport,
    out_png: Path,
    *,
    theme_name: str,
    bg_hex: str,
    card_hex: str,
    border_hex: str,
    ink_hex: str,
    muted_hex: str,
    accent_hex: str,
) -> Path:
    W, H = 1440, 2980
    ttf_path = report.ttf_path
    spec = report.spec

    img = Image.new("RGB", (W, H), bg_hex)
    draw = ImageDraw.Draw(img)

    f_hero = ImageFont.truetype(str(ttf_path), size=124)
    f_label = ImageFont.truetype(str(ttf_path), size=20)
    f_upper = ImageFont.truetype(str(ttf_path), size=44)
    f_lower = ImageFont.truetype(str(ttf_path), size=48)
    f_num = ImageFont.truetype(str(ttf_path), size=44)
    f_punct = ImageFont.truetype(str(ttf_path), size=30)
    f_sec_hdr = ImageFont.truetype(str(ttf_path), size=36)
    f_folder_title = ImageFont.truetype(str(ttf_path), size=34)
    f_folder_sub = ImageFont.truetype(str(ttf_path), size=22)
    f_set_title = ImageFont.truetype(str(ttf_path), size=22)
    f_set_desc = ImageFont.truetype(str(ttf_path), size=16)
    f_meta_12sp = ImageFont.truetype(str(ttf_path), size=17)
    f_tabular = ImageFont.truetype(str(ttf_path), size=26)

    margin = 68

    # 1. Brand Header Card (ONYX | Onyx + variant badge)
    hero_top, hero_bot = 52, 404
    draw.rounded_rectangle([margin, hero_top, W - margin, hero_bot], radius=34, fill=card_hex, outline=border_hex, width=2)
    draw.text((margin + 44, hero_top + 30), "BRAND WORDMARK", font=f_label, fill=muted_hex)
    draw_centered_text(draw, "ONYX", f_hero, int(W * 0.30), hero_top + 102, ink_hex)
    draw.line([(W // 2, hero_top + 92), (W // 2, hero_top + 260)], fill=border_hex, width=2)
    draw_centered_text(draw, "Onyx", f_hero, int(W * 0.70), hero_top + 102, ink_hex)
    badge_text = f"{spec.key.upper()}  \u2022  {spec.badge_label}  \u2022  {theme_name}"
    f_badge_fit = fit_font_to_width(draw, badge_text, ttf_path, 20, W - 2 * margin - 80)
    draw_centered_text(draw, badge_text, f_badge_fit, W // 2, hero_top + 314, muted_hex)

    # 2. Alphabet, Bespoke Onyx Numerals & Punctuation Card
    alpha_top, alpha_bot = 436, 1062
    draw.rounded_rectangle([margin, alpha_top, W - margin, alpha_bot], radius=34, fill=card_hex, outline=border_hex, width=2)
    draw.text((margin + 44, alpha_top + 32), "ALPHABET, BESPOKE ONYX NUMERALS (TABULAR) & PUNCTUATION", font=f_label, fill=muted_hex)
    draw_centered_text(draw, "A B C D E F G H I J K L M", f_upper, W // 2, alpha_top + 98, ink_hex)
    draw_centered_text(draw, "N O P Q R S T U V W X Y Z", f_upper, W // 2, alpha_top + 180, ink_hex)
    draw_centered_text(draw, "a b c d e f g h i j k l m", f_lower, W // 2, alpha_top + 280, ink_hex)
    draw_centered_text(draw, "n o p q r s t u v w x y z", f_lower, W // 2, alpha_top + 364, ink_hex)
    draw_centered_text(draw, "0 1 2 3 4 5 6 7 8 9", f_num, W // 2, alpha_top + 462, ink_hex)
    draw_centered_text(
        draw,
        "\u2022   -   \u2013   \u2014   \u00d7   %   :   /   (   )   .   ,   &   +",
        f_punct,
        W // 2,
        alpha_top + 548,
        muted_hex,
    )

    # 3. Mock Home Folder Cards
    fld_top, fld_bot = 1094, 1630
    draw.rounded_rectangle([margin, fld_top, W - margin, fld_bot], radius=34, fill=card_hex, outline=border_hex, width=2)
    draw.text((margin + 44, fld_top + 34), "Device Folders", font=f_sec_hdr, fill=ink_hex)
    y_fld = fld_top + 112
    for folder_title, folder_sub in (
        ("Download", "9 videos \u2022 29.8 MB"),
        ("Background Clips", "58 videos \u2022 2.33 GB"),
    ):
        row_h = 184
        draw.rounded_rectangle([margin + 40, y_fld, W - margin - 40, y_fld + row_h], radius=24, fill=bg_hex, outline=border_hex, width=2)
        thumb_x0, thumb_y0 = margin + 72, y_fld + 33
        draw.rounded_rectangle([thumb_x0, thumb_y0, thumb_x0 + 118, thumb_y0 + 118], radius=20, fill=card_hex, outline=border_hex, width=2)
        draw.rounded_rectangle([thumb_x0 + 28, thumb_y0 + 38, thumb_x0 + 90, thumb_y0 + 82], radius=8, outline=accent_hex, width=3)
        draw.text((thumb_x0 + 150, y_fld + 44), folder_title, font=f_folder_title, fill=ink_hex)
        draw.text((thumb_x0 + 150, y_fld + 106), folder_sub, font=f_folder_sub, fill=muted_hex)
        y_fld += row_h + 22

    # 4. Mock Player & Gestures Card (+ Realistic 12sp Video Metadata & Tabular Timestamp Row)
    set_top, set_bot = 1662, 2838
    draw.rounded_rectangle([margin, set_top, W - margin, set_bot], radius=34, fill=card_hex, outline=border_hex, width=2)
    draw.text((margin + 44, set_top + 36), "Player & Gestures", font=f_sec_hdr, fill=ink_hex)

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
    y_set = set_top + 116
    text_max_w = (W - margin - 40) - (margin + 72) - 128
    for title, desc, is_on in settings_rows:
        card_h = 246
        draw.rounded_rectangle([margin + 40, y_set, W - margin - 40, y_set + card_h], radius=24, fill=bg_hex, outline=border_hex, width=2)
        draw.text((margin + 72, y_set + 38), title, font=f_set_title, fill=ink_hex)
        y_line = y_set + 90
        for line in wrap_text(draw, desc, f_set_desc, text_max_w):
            draw.text((margin + 72, y_line), line, font=f_set_desc, fill=muted_hex)
            y_line += 29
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
        y_set += card_h + 20

    # Extra Row: 12sp Video Metadata + Stacked Tabular Timestamp Proof
    meta_h = 224
    draw.rounded_rectangle([margin + 40, y_set, W - margin - 40, y_set + meta_h], radius=24, fill=bg_hex, outline=border_hex, width=2)
    draw.text((margin + 72, y_set + 28), "Video Card Metadata & Tabular Timestamps (12sp Check)", font=f_set_title, fill=ink_hex)
    meta_line = "1080p \u2022 24 fps \u2022 01:42:18 / 02:15:09 \u2022 2.33 GB \u2022 MKV"
    draw.text((margin + 72, y_set + 76), meta_line, font=f_meta_12sp, fill=accent_hex)
    # Two stacked timestamps prove zero horizontal jitter across all digits
    draw.text((margin + 72, y_set + 124), "01:42:18 / 02:15:09   (tabular width lock)", font=f_tabular, fill=ink_hex)
    draw.text((margin + 72, y_set + 168), "08:88:88 / 04:44:44   (colons & slashes aligned)", font=f_tabular, fill=muted_hex)

    # 5. Detailed Comparison Footer
    delta_str = f"{report.tracking_delta:+d}" if report.tracking_delta != 0 else "0"
    footer_line_1 = (
        f"{spec.key.upper()}  \u2022  BASE: OUTFIT  \u2022  "
        f"WGHT: {report.resolved_weight} ({report.weight_mode})  \u2022  "
        f"SCALE: {report.lower_scale_y:.2f} (xH {report.x_height_ratio * 100:.0f}%)  \u2022  "
        f"WIDTH: {report.width_mult:.2f}  \u2022  TRACK: {delta_str}"
    )
    footer_line_2 = (
        f"STEM U:{report.upper_stroke_w:.0f}u / L:{report.lower_stroke_w:.0f}u / 0-9:{report.numeral_stroke_w:.0f}u  \u2022  "
        f"TABULAR ADV: {report.numeral_advance}u  \u2022  "
        f"CUSTOM GLYPHS: {report.custom_glyphs_label}  \u2022  "
        f"METRICS: {report.ascent}/{report.descent}"
    )
    f_foot_1 = fit_font_to_width(draw, footer_line_1, ttf_path, 17, W - 2 * margin)
    f_foot_2 = fit_font_to_width(draw, footer_line_2, ttf_path, 15, W - 2 * margin)
    draw_centered_text(draw, footer_line_1, f_foot_1, W // 2, H - 102, ink_hex)
    draw_centered_text(draw, footer_line_2, f_foot_2, W // 2, H - 64, muted_hex)

    out_png.parent.mkdir(parents=True, exist_ok=True)
    img.save(str(out_png), format="PNG")
    return out_png


# ---------------------------------------------------------------------------
# CLI entry point
# ---------------------------------------------------------------------------

def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description=(
            "Build 2 finalist Onyx Dune TrueType fonts (onyx_dune_final_signature, "
            "onyx_dune_final_clean_e) with original tabular geometric numerals (0-9) "
            "and 4 Warm Cream / OLED Dark specimen PNGs."
        )
    )
    parser.add_argument(
        "--variant",
        choices=["all", *FINALIST_ORDER],
        default="all",
        help="Finalist variant(s) to build (default: all)",
    )
    parser.add_argument(
        "--target-stroke",
        type=float,
        default=77.0,
        help="Harmonized monoline stroke target for upper/lower/numerals in font units (default: 77)",
    )
    parser.add_argument(
        "--lowercase-weight",
        type=str,
        default="auto",
        help="Outfit wght axis value or 'auto' to match target stroke (default: auto)",
    )
    parser.add_argument(
        "--target-x-ratio",
        type=float,
        default=0.72,
        help="Target lowercase x-height as fraction of cap height (default: 0.72)",
    )
    parser.add_argument(
        "--width-override",
        type=str,
        default="auto",
        help="Horizontal width override or 'auto' (default: 1.04)",
    )
    parser.add_argument(
        "--tracking-delta",
        type=int,
        default=0,
        help="Optional spacing tweak added to advanceWidth (default: 0)",
    )
    parser.add_argument(
        "--out-dir",
        type=str,
        default="tools/font_foundry/out",
        help="Output directory for TTFs and specimen PNGs (default: tools/font_foundry/out)",
    )
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)

    width_override: Optional[float] = None
    if args.width_override.strip().lower() != "auto":
        width_override = float(args.width_override)

    if not (60.0 <= args.target_stroke <= 95.0):
        raise ValueError(f"--target-stroke should be between 60 and 95, got {args.target_stroke}")
    if not (0.55 <= args.target_x_ratio <= 0.85):
        raise ValueError(f"--target-x-ratio must be between 0.55 and 0.85, got {args.target_x_ratio}")

    dune_path = locate_dune_rise_ttf(out_dir)
    donor_path = ensure_outfit_donor()
    print(f"Using base font:  {dune_path}")
    print(f"Using donor font: {donor_path}")

    keys = list(FINALIST_ORDER) if args.variant == "all" else [args.variant]
    for key in keys:
        spec = FINALISTS[key]
        report = build_finalist(
            spec=spec,
            dune_path=dune_path,
            donor_path=donor_path,
            target_stroke_w=args.target_stroke,
            weight_arg=args.lowercase_weight,
            target_x_ratio=args.target_x_ratio,
            width_override=width_override,
            tracking_delta=args.tracking_delta,
            out_dir=out_dir,
        )
        dark_png = render_preview_png(
            report,
            out_dir / f"preview_{spec.key}_oled_dark.png",
            theme_name="OLED DARK",
            bg_hex="#000000",
            card_hex="#121212",
            border_hex="#262626",
            ink_hex="#F5F5F5",
            muted_hex="#9A9A9A",
            accent_hex="#38BDF8",
        )
        cream_png = render_preview_png(
            report,
            out_dir / f"preview_{spec.key}_warm_cream.png",
            theme_name="WARM CREAM",
            bg_hex="#EFE7DA",
            card_hex="#FAF7F2",
            border_hex="#DFD5C5",
            ink_hex="#1C1A17",
            muted_hex="#6B645B",
            accent_hex="#0284C7",
        )
        print(
            f"[{spec.key}] wght={report.resolved_weight}({report.weight_mode}) "
            f"stem=U:{report.upper_stroke_w:.1f}/L:{report.lower_stroke_w:.1f}/0-9:{report.numeral_stroke_w:.1f} "
            f"tabAdv={report.numeral_advance} xH={report.final_x_height:.0f}/{report.base_cap_height:.0f} "
            f"scale={report.lower_scale_y:.3f} width={report.width_mult:.2f} "
            f"custom=[{report.custom_glyphs_label}] metrics={report.ascent}/{report.descent}"
        )
        print(f"  TTF:   {report.ttf_path} ({report.ttf_path.stat().st_size} bytes)")
        print(f"  DARK:  {dark_png} ({dark_png.stat().st_size} bytes)")
        print(f"  CREAM: {cream_png} ({cream_png.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
