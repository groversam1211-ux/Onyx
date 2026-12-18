#!/usr/bin/env python3
"""
Onyx Cinema / Onyx Dune — Circular-First Hybrid Font Foundry & Specimen Generator

Builds three bespoke SIL OFL 1.1 TrueType variants combining Dune Rise's pure-circle,
monoline geometric uppercase (stealing closed `b`/`d` into uppercase `B`/`D` first) with
stroke-matched circular lowercase, circular numerals (`0-9`), UI symbols, and custom
`fontTools` monoline Dune vector glyphs:

  1. onyx_dune_arch      — Outfit base + custom spurless `n`, `m`, `u`, circular-arc `r`,
                           and open-aperture circular `e`
  2. onyx_dune_jost      — Jost base (x-height boosted to match cap balance) + custom
                           spurless `n`, `m`, `u` + sharp geometric `v`/`w`/`x`/`y`
  3. onyx_dune_unbounded — Unbounded base (lightly condensed & x-height balanced) using
                           its pure circular bowls and built-in architectural cuts

For each variant, renders matching 1440x2800 OLED Dark and Warm Cream specimen PNGs
directly from the newly compiled `.ttf`.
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
from fontTools.varLib.instancer import instantiateVariableFont

FOUNDRY_DIR = Path(__file__).resolve().parent


@dataclass(frozen=True)
class VariantSpec:
    key: str
    family_name: str
    ps_name: str
    donor_filename: str
    donor_url: str
    base_font_name: str
    badge_label: str
    default_width: float
    default_weight_hint: int
    custom_glyphs: Tuple[str, ...]
    description: str


VARIANTS: Dict[str, VariantSpec] = {
    "onyx_dune_arch": VariantSpec(
        key="onyx_dune_arch",
        family_name="Onyx Dune Arch",
        ps_name="OnyxDuneArch-Regular",
        donor_filename="Outfit[wght].ttf",
        donor_url="https://github.com/google/fonts/raw/main/ofl/outfit/Outfit%5Bwght%5D.ttf",
        base_font_name="Outfit",
        badge_label="OUTFIT + DUNE ARCHES",
        default_width=1.04,
        default_weight_hint=290,
        custom_glyphs=("n", "m", "u", "r", "e"),
        description="Outfit circular base + spurless Dune arches (n, m, u), circular r & open e",
    ),
    "onyx_dune_jost": VariantSpec(
        key="onyx_dune_jost",
        family_name="Onyx Dune Jost",
        ps_name="OnyxDuneJost-Regular",
        donor_filename="Jost[wght].ttf",
        donor_url="https://github.com/google/fonts/raw/main/ofl/jost/Jost%5Bwght%5D.ttf",
        base_font_name="Jost",
        badge_label="JOST + DUNE ARCHES",
        default_width=1.05,
        default_weight_hint=320,
        custom_glyphs=("n", "m", "u"),
        description="Jost sharp geometric base (x-height matched) + spurless Dune arches (n, m, u)",
    ),
    "onyx_dune_unbounded": VariantSpec(
        key="onyx_dune_unbounded",
        family_name="Onyx Dune Unbounded",
        ps_name="OnyxDuneUnbounded-Regular",
        donor_filename="Unbounded[wght].ttf",
        donor_url="https://github.com/google/fonts/raw/main/ofl/unbounded/Unbounded%5Bwght%5D.ttf",
        base_font_name="Unbounded",
        badge_label="UNBOUNDED SCI-FI",
        default_width=0.90,
        default_weight_hint=320,
        custom_glyphs=(),
        description="Unbounded architectural circular sci-fi (condensed width, x-height balanced)",
    ),
}

VARIANT_ORDER: Tuple[str, ...] = (
    "onyx_dune_arch",
    "onyx_dune_jost",
    "onyx_dune_unbounded",
)

# Symbols transplanted from donor when missing from Dune_Rise (or always replaced like ':').
UI_SYMBOLS: Sequence[Tuple[int, str, bool]] = (
    # (codepoint, glyph_suffix, force_replace)
    (0x003A, "colon", True),            # : (Dune Rise's colon sits low on baseline 0..319)
    (0x2022, "bullet", False),          # •
    (0x00B7, "periodcentered", False),  # ·
    (0x2013, "endash", False),          # –
    (0x2014, "emdash", False),          # —
    (0x2026, "ellipsis", False),        # …
    (0x00D7, "multiply", False),        # ×
    (0x0027, "quotesingle", False),     # '
    (0x0022, "quotedbl", False),        # "
    (0x0025, "percent", False),         # %
    (0x00B0, "degree", False),          # °
)

# Required punctuation verified in every compiled TTF.
REQUIRED_PUNCTUATION = "•-—×%:/().,&+"


@dataclass(frozen=True)
class BuildReport:
    variant: VariantSpec
    ttf_path: Path
    resolved_weight: int
    weight_mode: str
    base_stroke_w: float
    donor_stem_w_final: float
    base_cap_height: float
    final_x_height: float
    x_height_ratio: float
    lower_scale_y: float
    cap_scale_y: float
    width_mult: float
    tracking_delta: int
    ascent: int
    descent: int
    custom_glyphs: Tuple[str, ...]


# ---------------------------------------------------------------------------
# File lookup & caching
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


def ensure_donor_font(spec: VariantSpec) -> Path:
    """Download and cache the SIL OFL variable donor TTF into tools/font_foundry/donors/."""
    donors_dir = FOUNDRY_DIR / "donors"
    donors_dir.mkdir(parents=True, exist_ok=True)
    target = donors_dir / spec.donor_filename

    if target.exists() and target.stat().st_size > 10_000:
        try:
            test_tt = TTFont(str(target))
            test_tt.close()
            return target
        except Exception:
            target.unlink(missing_ok=True)

    tmp_path = target.with_suffix(".tmp")
    req = urllib.request.Request(
        spec.donor_url,
        headers={"User-Agent": "OnyxCinemaFontFoundry/2.0"},
    )
    print(f"[{spec.key}] Downloading {spec.base_font_name} from {spec.donor_url} ...")
    with urllib.request.urlopen(req, timeout=60) as resp, open(tmp_path, "wb") as fh:
        fh.write(resp.read())

    test_tt = TTFont(str(tmp_path))
    test_tt.close()
    tmp_path.replace(target)
    return target


# ---------------------------------------------------------------------------
# Geometry measurement & stroke-width matching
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


def glyph_to_polylines(font: TTFont, glyph_name: str) -> List[List[Tuple[float, float]]]:
    """Decompose and flatten a glyph outline into closed polylines."""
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
            # Handle TrueType splines with arbitrary off-curve points and optional None end.
            if args[-1] is None:
                # Fully off-curve closed contour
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
                    if i == len(offs) - 1:
                        seg_end = end
                    else:
                        nxt = offs[i + 1]
                        seg_end = ((ctrl[0] + nxt[0]) * 0.5, (ctrl[1] + nxt[1]) * 0.5)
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
    """Measure the leftmost vertical stem width of `char` by horizontal scanline crossing."""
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
                    xi = x1 + (y - y1) * (x2 - x1) / (y2 - y1)
                    xs.append(xi)
        xs.sort()
        if len(xs) >= 2:
            width = xs[1] - xs[0]
            if width > 1.0:
                samples.append(width)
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
    """Measure Dune Rise's exact monoline stroke thickness (67 units on standard Dune Rise)."""
    for ch, ratios in (
        ("I", (0.45, 0.50, 0.55)),
        ("H", (0.20, 0.25, 0.75)),
        ("O", (0.48, 0.50, 0.52)),
    ):
        w = measure_stem_width_at_ratios(base_font, ch, ratios)
        if w is not None and 10.0 < w < 250.0:
            return float(w)
    return 67.0


def measure_donor_stem_width(donor_font: TTFont) -> float:
    """Measure donor vertical stem width using straight lowercase/uppercase stem sections."""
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


def get_wght_bounds(raw_donor: TTFont) -> Tuple[float, float, float]:
    if "fvar" not in raw_donor:
        return (400.0, 400.0, 400.0)
    for axis in raw_donor["fvar"].axes:
        if axis.axisTag == "wght":
            return (float(axis.minValue), float(axis.defaultValue), float(axis.maxValue))
    return (400.0, 400.0, 400.0)


def solve_donor_instance(
    *,
    donor_path: Path,
    weight_arg: str,
    base_cap_height: float,
    base_stroke_w: float,
    target_x_ratio: float,
    width_mult: float,
    weight_hint: int,
) -> Tuple[TTFont, str, int, str, float, float, float]:
    """
    Instantiate the variable donor at either a user-supplied weight or the auto-solved
    `wght` axis value whose scaled vertical stem width matches Dune Rise's uppercase stroke.
    """
    raw_donor = TTFont(str(donor_path))
    donor_copyright = get_name_string(raw_donor, 0) or "SIL Open Font License 1.1 Donor"
    min_w, _def_w, max_w = get_wght_bounds(raw_donor)

    def eval_weight(w: float) -> Tuple[TTFont, float, float, float]:
        if "fvar" in raw_donor:
            inst = instantiateVariableFont(raw_donor, {"wght": float(w)}, inplace=False)
        else:
            inst = TTFont(str(donor_path))
        d_cap = measure_cap_height(inst)
        d_x = measure_x_height(inst)
        lower_scale_y = (base_cap_height * target_x_ratio) / d_x
        lower_scale_x = lower_scale_y * width_mult
        stem_final = measure_donor_stem_width(inst) * lower_scale_x
        return inst, d_cap, lower_scale_y, stem_final

    if "fvar" not in raw_donor:
        inst, d_cap, lower_scale_y, stem_final = eval_weight(400.0)
        raw_donor.close()
        return inst, donor_copyright, 400, "STATIC", d_cap, lower_scale_y, stem_final

    if weight_arg.strip().lower() != "auto":
        req_w = float(weight_arg)
        clamped_w = max(min_w, min(max_w, req_w))
        inst, d_cap, lower_scale_y, stem_final = eval_weight(clamped_w)
        raw_donor.close()
        return inst, donor_copyright, int(round(clamped_w)), "MANUAL", d_cap, lower_scale_y, stem_final

    # Auto-solve: binary search wght so scaled stem width matches base_stroke_w cleanly.
    lo, hi = min_w, max_w
    best_w = max(min_w, min(max_w, float(weight_hint)))
    best_err = float("inf")
    best_tuple: Optional[Tuple[TTFont, float, float, float]] = None

    # Check extremes first to clamp cleanly if base stroke lies outside donor range.
    lo_inst, lo_cap, lo_sy, lo_stem = eval_weight(lo)
    if lo_stem >= base_stroke_w:
        raw_donor.close()
        return lo_inst, donor_copyright, int(round(lo)), "AUTO-MIN", lo_cap, lo_sy, lo_stem
    lo_err = abs(lo_stem - base_stroke_w)
    best_w, best_err, best_tuple = lo, lo_err, (lo_inst, lo_cap, lo_sy, lo_stem)

    hi_inst, hi_cap, hi_sy, hi_stem = eval_weight(hi)
    if hi_stem <= base_stroke_w:
        best_tuple[0].close()
        raw_donor.close()
        return hi_inst, donor_copyright, int(round(hi)), "AUTO-MAX", hi_cap, hi_sy, hi_stem
    if abs(hi_stem - base_stroke_w) < best_err:
        best_tuple[0].close()
        best_w, best_err, best_tuple = hi, abs(hi_stem - base_stroke_w), (hi_inst, hi_cap, hi_sy, hi_stem)
    else:
        hi_inst.close()

    for _ in range(9):
        mid = 0.5 * (lo + hi)
        inst, d_cap, lsy, stem_final = eval_weight(mid)
        err = abs(stem_final - base_stroke_w)
        if err < best_err:
            if best_tuple is not None:
                best_tuple[0].close()
            best_w = mid
            best_err = err
            best_tuple = (inst, d_cap, lsy, stem_final)
        else:
            inst.close()
        if err <= 0.45:
            break
        if stem_final < base_stroke_w:
            lo = mid
        else:
            hi = mid

    assert best_tuple is not None
    raw_donor.close()
    inst, d_cap, lsy, stem_final = best_tuple
    return inst, donor_copyright, int(round(best_w)), "AUTO", d_cap, lsy, stem_final


# ---------------------------------------------------------------------------
# Custom monoline Dune vector glyph builders (pure circular TrueType curves)
# ---------------------------------------------------------------------------

def arc_to(
    pen: RecordingPen,
    cx: float,
    cy: float,
    r: float,
    start_deg: float,
    end_deg: float,
    max_step_deg: float = 30.0,
) -> None:
    """
    Append a smooth quadratic circular arc from start_deg to end_deg (angles in degrees,
    standard Cartesian CCW-positive). Max step 30 deg keeps radial error under 0.06%.
    """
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
        ctrl = (cx + rm * math.cos(am), cy + rm * math.sin(am))
        end = (cx + r * math.cos(a1r), cy + r * math.sin(a1r))
        pen.qCurveTo(ctrl, end)


def _finalize_recorded_glyph(rec: RecordingPen):
    tt_pen = TTGlyphPen(None)
    round_pen = RoundingPen(tt_pen)
    rec.replay(round_pen)
    return tt_pen.glyph()


def build_spurless_n(
    *,
    x_height: float,
    stroke_w: float,
    target_width: float,
    lsb: float,
    rsb: float,
    tracking_delta: int,
):
    """Spurless pure-semicircle arch `n`, directly mirroring Dune Rise uppercase `N`."""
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

    adv = max(1, int(round(x0 + w + rsb)) + tracking_delta)
    return _finalize_recorded_glyph(rec), (adv, int(round(x0)))


def build_spurless_u(
    *,
    x_height: float,
    stroke_w: float,
    target_width: float,
    lsb: float,
    rsb: float,
    tracking_delta: int,
):
    """Spurless inverted pure-semicircle arch `u`, directly mirroring Dune Rise `U`."""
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

    adv = max(1, int(round(x0 + w + rsb)) + tracking_delta)
    return _finalize_recorded_glyph(rec), (adv, int(round(x0)))


def build_spurless_m(
    *,
    x_height: float,
    stroke_w: float,
    target_total_width: float,
    lsb: float,
    rsb: float,
    tracking_delta: int,
):
    """Spurless double-arch `m` with shared monoline center stem mirroring Dune Rise `M`."""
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

    adv = max(1, int(round(x0 + w_total + rsb)) + tracking_delta)
    return _finalize_recorded_glyph(rec), (adv, int(round(x0)))


def build_circular_r(
    *,
    x_height: float,
    stroke_w: float,
    n_width: float,
    lsb: float,
    tracking_delta: int,
    end_deg: float = 52.0,
):
    """Spurless vertical stem sweeping into a pure circular-arc shoulder `r`."""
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
    rsb = max(18.0, lsb * 0.38)
    adv = max(1, int(round(x_end + rsb)) + tracking_delta)
    return _finalize_recorded_glyph(rec), (adv, int(round(x0)))


def build_open_circular_e(
    *,
    x_height: float,
    stroke_w: float,
    lsb: float,
    tracking_delta: int,
    cut_deg: float = -34.0,
):
    """Pure circular bowl `e` with wide open lower-right aperture echoing Dune Rise `E`."""
    ov = round(x_height * 0.018)
    cy = x_height * 0.5
    r_out = x_height * 0.5 + ov
    r_in = r_out - stroke_w
    x0 = max(24.0, lsb * 0.72)
    cx = x0 + r_out

    y_bar_mid = cy + stroke_w * 0.10
    max_offset = r_in * 0.44
    y_bar_top = min(cy + max_offset, y_bar_mid + stroke_w * 0.5)
    y_bar_bot = max(cy - max_offset, y_bar_mid - stroke_w * 0.5)

    ang_bot_out_deg = math.degrees(math.asin((y_bar_bot - cy) / r_out))
    ang_bot_in_deg = math.degrees(math.asin((y_bar_bot - cy) / r_in))
    ang_top_in_deg = math.degrees(math.asin((y_bar_top - cy) / r_in))
    ang_bot_out_rad = math.radians(ang_bot_out_deg)
    ang_bot_in_rad = math.radians(ang_bot_in_deg)
    ang_top_in_rad = math.radians(ang_top_in_deg)
    cut_rad = math.radians(cut_deg)

    rec = RecordingPen()
    # Contour 1: outer body (clockwise, area < 0)
    rec.moveTo((cx + r_out * math.cos(ang_bot_out_rad), y_bar_bot))
    rec.lineTo((cx + r_in * math.cos(math.pi - ang_bot_in_rad), y_bar_bot))
    arc_to(rec, cx, cy, r_in, 180.0 - ang_bot_in_deg, 360.0 + cut_deg)
    rec.lineTo((cx + r_out * math.cos(cut_rad), cy + r_out * math.sin(cut_rad)))
    arc_to(rec, cx, cy, r_out, 360.0 + cut_deg, ang_bot_out_deg)
    rec.closePath()

    # Contour 2: upper D-shaped counter hole (counter-clockwise, area > 0)
    rec.moveTo((cx + r_in * math.cos(ang_top_in_rad), y_bar_top))
    arc_to(rec, cx, cy, r_in, ang_top_in_deg, 180.0 - ang_top_in_deg)
    rec.closePath()

    rsb = max(24.0, lsb * 0.65)
    adv = max(1, int(round(x0 + 2.0 * r_out + rsb)) + tracking_delta)
    return _finalize_recorded_glyph(rec), (adv, int(round(x0)))


# ---------------------------------------------------------------------------
# Font table helpers & validation
# ---------------------------------------------------------------------------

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
    spec: VariantSpec,
    base_copyright: str,
    donor_copyright: str,
) -> None:
    """Set SIL OFL 1.1 compliant variant naming and combined attribution."""
    name_tbl = base_font["name"]
    combined_copyright = (
        f"{base_copyright} | {donor_copyright} | "
        f"{spec.family_name} — circular geometric derivative under SIL OFL 1.1."
    )
    records = {
        0: combined_copyright,
        1: spec.family_name,
        2: "Regular",
        3: f"{spec.ps_name}-v2",
        4: f"{spec.family_name} Regular",
        5: "Version 2.000; Onyx Foundry",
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


def _polygon_signed_area(pts: Sequence[Tuple[float, float]]) -> float:
    n = len(pts)
    if n < 3:
        return 0.0
    return 0.5 * sum(
        pts[i][0] * pts[(i + 1) % n][1] - pts[(i + 1) % n][0] * pts[i][1]
        for i in range(n)
    )


def validate_compiled_font(ttf_path: Path, custom_glyphs: Tuple[str, ...]) -> None:
    """Verify cmap coverage, uppercase/lowercase separation, valid bounds & contour winding."""
    font = TTFont(str(ttf_path))
    cmap = font.getBestCmap() or {}
    glyf = font["glyf"]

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

    if cmap.get(0x0042) == cmap.get(0x0062):
        font.close()
        raise RuntimeError(f"Collision between uppercase B and lowercase b in {ttf_path.name}")
    if cmap.get(0x0044) == cmap.get(0x0064):
        font.close()
        raise RuntimeError(f"Collision between uppercase D and lowercase d in {ttf_path.name}")

    # Validate custom vector glyph geometry & TrueType winding (outer CW < 0, hole CCW > 0).
    for ch in custom_glyphs:
        gname = cmap[ord(ch)]
        g = glyf[gname]
        g.recalcBounds(glyf)
        if g.numberOfContours <= 0:
            font.close()
            raise RuntimeError(f"Custom glyph '{ch}' has no contours in {ttf_path.name}")
        if g.xMax <= g.xMin or g.yMax <= g.yMin:
            font.close()
            raise RuntimeError(f"Custom glyph '{ch}' has degenerate bounds in {ttf_path.name}")
        polys = glyph_to_polylines(font, gname)
        areas = [_polygon_signed_area(p) for p in polys]
        if not areas or areas[0] >= 0:
            font.close()
            raise RuntimeError(
                f"Custom glyph '{ch}' outer contour is not clockwise (areas={areas}) in {ttf_path.name}"
            )
        for hole_area in areas[1:]:
            if hole_area <= 0:
                font.close()
                raise RuntimeError(
                    f"Custom glyph '{ch}' inner hole contour is not CCW (areas={areas}) in {ttf_path.name}"
                )

    # Check vertical metrics are generous and unclipped.
    hhea = font["hhea"]
    os2 = font["OS/2"]
    if hhea.ascent <= 0 or hhea.descent >= 0:
        font.close()
        raise RuntimeError(f"Invalid hhea metrics ({hhea.ascent}, {hhea.descent}) in {ttf_path.name}")
    if os2.usWinAscent < hhea.ascent or os2.usWinDescent < abs(hhea.descent):
        font.close()
        raise RuntimeError(f"OS/2 win metrics tighter than hhea in {ttf_path.name}")

    font.close()
    _ = ImageFont.truetype(str(ttf_path), size=64)


# ---------------------------------------------------------------------------
# Hybrid font builder
# ---------------------------------------------------------------------------

def build_variant(
    *,
    spec: VariantSpec,
    dune_path: Path,
    donor_path: Path,
    weight_arg: str,
    target_x_ratio: float,
    width_override: Optional[float],
    tracking_delta: int,
    out_dir: Path,
) -> BuildReport:
    """Build one complete Onyx Dune circular hybrid TTF variant and validate it."""
    width_mult = spec.default_width if width_override is None else width_override

    # Step 1: Open a fresh copy of Dune_Rise.ttf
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

    # Step 3: Measure Dune Rise uppercase DNA & solve matching donor weight
    base_cap_height = measure_cap_height(base_font)
    base_stroke_w = measure_base_stroke_width(base_font)

    (
        donor_font,
        donor_copyright,
        resolved_weight,
        weight_mode,
        donor_cap_height,
        lower_scale_y,
        donor_stem_w_final,
    ) = solve_donor_instance(
        donor_path=donor_path,
        weight_arg=weight_arg,
        base_cap_height=base_cap_height,
        base_stroke_w=base_stroke_w,
        target_x_ratio=target_x_ratio,
        width_mult=width_mult,
        weight_hint=spec.default_weight_hint,
    )

    lower_scale_x = lower_scale_y * width_mult
    cap_scale_y = base_cap_height / donor_cap_height
    cap_scale_x = cap_scale_y * width_mult

    # Step 4: Transplant donor lowercase (a-z), circular numerals (0-9), and UI symbols
    donor_glyph_set = donor_font.getGlyphSet()
    donor_cmap = donor_font.getBestCmap() or {}
    donor_hmtx = donor_font["hmtx"]

    def copy_donor_glyph(cp: int, target_gname: str, sx: float, sy: float) -> Tuple[int, int]:
        src_gname = donor_cmap.get(cp)
        if not src_gname or src_gname not in donor_glyph_set:
            raise RuntimeError(
                f"Donor '{spec.base_font_name}' is missing U+{cp:04X} ({chr(cp)!r})."
            )
        rec_pen = DecomposingRecordingPen(donor_glyph_set)
        donor_glyph_set[src_gname].draw(rec_pen)

        tt_pen = TTGlyphPen(None)
        round_pen = RoundingPen(tt_pen)
        t_pen = TransformPen(round_pen, (sx, 0.0, 0.0, sy, 0.0, 0.0))
        rec_pen.replay(t_pen)

        glyf[target_gname] = tt_pen.glyph()
        donor_adv, donor_lsb = donor_hmtx[src_gname]
        new_adv = max(1, int(round(donor_adv * sx)) + tracking_delta)
        new_lsb = int(round(donor_lsb * sx))
        hmtx[target_gname] = (new_adv, new_lsb)
        if target_gname not in glyph_order:
            glyph_order.append(target_gname)
        return new_adv, new_lsb

    cmap_updates: Dict[int, str] = {}

    # Lowercase a-z scaled to exact target x-height
    for cp in range(0x0061, 0x007B):
        tname = f"onyx_low_{chr(cp)}"
        copy_donor_glyph(cp, tname, lower_scale_x, lower_scale_y)
        cmap_updates[cp] = tname

    # Circular numerals 0-9 scaled to cap height (NOT inflated by Jost x-height boost)
    for cp in range(0x0030, 0x003A):
        tname = f"onyx_num_{chr(cp)}"
        copy_donor_glyph(cp, tname, cap_scale_x, cap_scale_y)
        cmap_updates[cp] = tname

    # Missing UI symbols + vertically centered colon scaled to cap height
    for cp, sym_name, force_replace in UI_SYMBOLS:
        if (force_replace or cp not in base_cmap) and cp in donor_cmap:
            tname = f"onyx_sym_{sym_name}_{cp:04X}"
            copy_donor_glyph(cp, tname, cap_scale_x, cap_scale_y)
            cmap_updates[cp] = tname

    # Step 5: Programmatically replace signature lowercase glyphs with monoline Dune vectors
    if spec.custom_glyphs:
        # Measure exact scaled metrics directly from the donor's transplanted 'n'/'m'/'x'
        donor_n_bb = measure_glyph_bbox(donor_font, "n")
        donor_m_bb = measure_glyph_bbox(donor_font, "m")
        donor_x_h = measure_x_height(donor_font) * lower_scale_y

        donor_n_gname = donor_cmap.get(ord("n"))
        donor_n_lsb_raw = float(donor_hmtx[donor_n_gname][1]) * lower_scale_x if donor_n_gname else 52.0
        donor_n_lsb = max(32.0, min(donor_stem_w_final * 1.25, donor_n_lsb_raw))

        n_target_w = (
            float(donor_n_bb[2] - donor_n_bb[0]) * lower_scale_x
            if donor_n_bb
            else donor_x_h * 0.90
        )
        m_target_w = (
            float(donor_m_bb[2] - donor_m_bb[0]) * lower_scale_x
            if donor_m_bb
            else donor_x_h * 1.44
        )
        # Match custom glyph monoline stroke to the scaled donor stem (which itself tracks Dune Rise).
        custom_stroke = max(44.0, min(base_stroke_w * 1.15, donor_stem_w_final))
        actual_n_w = max(
            max(3.2 * custom_stroke, donor_x_h * 0.76),
            min(min(donor_x_h * 1.02, 2.0 * (donor_x_h + round(donor_x_h * 0.018) - custom_stroke * 0.5)), n_target_w),
        )

        builders: Dict[str, Callable[[], Tuple[object, Tuple[int, int]]]] = {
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
            "e": lambda: build_open_circular_e(
                x_height=donor_x_h,
                stroke_w=custom_stroke,
                lsb=donor_n_lsb,
                tracking_delta=tracking_delta,
                cut_deg=-34.0,
            ),
        }

        for ch in spec.custom_glyphs:
            tname = f"onyx_low_{ch}"
            glyph_obj, metrics = builders[ch]()
            glyf[tname] = glyph_obj
            hmtx[tname] = metrics
            cmap_updates[ord(ch)] = tname

    base_font.setGlyphOrder(glyph_order)
    update_unicode_cmaps(base_font, cmap_updates)

    # Step 6: Recompute bounds & harmonize vertical metrics for Android Compose (zero clipping)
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

    # Step 7: SIL OFL 1.1 compliant name table
    apply_ofl_name_table(
        base_font,
        spec=spec,
        base_copyright=base_copyright,
        donor_copyright=donor_copyright,
    )

    # Step 8: Save & validate compiled TTF
    out_dir.mkdir(parents=True, exist_ok=True)
    out_ttf = out_dir / f"{spec.key}.ttf"
    base_font.save(str(out_ttf))
    base_font.close()
    donor_font.close()

    validate_compiled_font(out_ttf, spec.custom_glyphs)

    return BuildReport(
        variant=spec,
        ttf_path=out_ttf,
        resolved_weight=resolved_weight,
        weight_mode=weight_mode,
        base_stroke_w=base_stroke_w,
        donor_stem_w_final=donor_stem_w_final,
        base_cap_height=base_cap_height,
        final_x_height=final_x_height,
        x_height_ratio=final_x_height / base_cap_height if base_cap_height else 0.0,
        lower_scale_y=lower_scale_y,
        cap_scale_y=cap_scale_y,
        width_mult=width_mult,
        tracking_delta=tracking_delta,
        ascent=asc,
        descent=desc,
        custom_glyphs=spec.custom_glyphs,
    )


# ---------------------------------------------------------------------------
# Specimen PNG renderer (existing 1440x2800 Warm Cream & OLED Dark layout)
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
    """Render a 1440x2800 Onyx Dune UI specimen PNG strictly from report.ttf_path."""
    W, H = 1440, 2800
    ttf_path = report.ttf_path
    spec = report.variant

    img = Image.new("RGB", (W, H), bg_hex)
    draw = ImageDraw.Draw(img)

    f_hero = ImageFont.truetype(str(ttf_path), size=124)
    f_badge = ImageFont.truetype(str(ttf_path), size=22)
    f_label = ImageFont.truetype(str(ttf_path), size=20)
    f_upper = ImageFont.truetype(str(ttf_path), size=44)
    f_lower = ImageFont.truetype(str(ttf_path), size=48)
    f_num = ImageFont.truetype(str(ttf_path), size=38)
    f_punct = ImageFont.truetype(str(ttf_path), size=30)
    f_sec_hdr = ImageFont.truetype(str(ttf_path), size=36)
    f_folder_title = ImageFont.truetype(str(ttf_path), size=34)
    f_folder_sub = ImageFont.truetype(str(ttf_path), size=22)
    f_set_title = ImageFont.truetype(str(ttf_path), size=22)
    f_set_desc = ImageFont.truetype(str(ttf_path), size=16)

    margin = 68

    # 1. Brand Header Card (ONYX | Onyx + variant badge)
    hero_top, hero_bot = 52, 404
    draw.rounded_rectangle(
        [margin, hero_top, W - margin, hero_bot],
        radius=34,
        fill=card_hex,
        outline=border_hex,
        width=2,
    )
    draw.text((margin + 44, hero_top + 30), "BRAND WORDMARK", font=f_label, fill=muted_hex)
    draw_centered_text(draw, "ONYX", f_hero, int(W * 0.30), hero_top + 102, ink_hex)
    draw.line([(W // 2, hero_top + 92), (W // 2, hero_top + 260)], fill=border_hex, width=2)
    draw_centered_text(draw, "Onyx", f_hero, int(W * 0.70), hero_top + 102, ink_hex)
    badge_text = f"{spec.key.upper()}  \u2022  {spec.badge_label}  \u2022  {theme_name}"
    f_badge_fit = fit_font_to_width(draw, badge_text, ttf_path, 22, W - 2 * margin - 80)
    draw_centered_text(draw, badge_text, f_badge_fit, W // 2, hero_top + 312, muted_hex)

    # 2. Alphabet, Numerals & Punctuation Card
    alpha_top, alpha_bot = 436, 1054
    draw.rounded_rectangle(
        [margin, alpha_top, W - margin, alpha_bot],
        radius=34,
        fill=card_hex,
        outline=border_hex,
        width=2,
    )
    draw.text((margin + 44, alpha_top + 32), "ALPHABET, NUMERALS & PUNCTUATION", font=f_label, fill=muted_hex)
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
        alpha_top + 542,
        muted_hex,
    )

    # 3. Mock Home Folder Cards (Real Scale)
    fld_top, fld_bot = 1086, 1626
    draw.rounded_rectangle(
        [margin, fld_top, W - margin, fld_bot],
        radius=34,
        fill=card_hex,
        outline=border_hex,
        width=2,
    )
    draw.text((margin + 44, fld_top + 34), "Device Folders", font=f_sec_hdr, fill=ink_hex)

    folder_cards = [
        ("Download", "9 videos \u2022 29.8 MB"),
        ("Background Clips", "58 videos \u2022 2.33 GB"),
    ]
    y_fld = fld_top + 112
    for folder_title, folder_sub in folder_cards:
        row_h = 186
        draw.rounded_rectangle(
            [margin + 40, y_fld, W - margin - 40, y_fld + row_h],
            radius=24,
            fill=bg_hex,
            outline=border_hex,
            width=2,
        )
        thumb_x0 = margin + 72
        thumb_y0 = y_fld + 34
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
        draw.text((thumb_x0 + 150, y_fld + 106), folder_sub, font=f_folder_sub, fill=muted_hex)
        y_fld += row_h + 22

    # 4. Mock Settings Screen (Real Body Readability Test)
    set_top, set_bot = 1658, 2662
    draw.rounded_rectangle(
        [margin, set_top, W - margin, set_bot],
        radius=34,
        fill=card_hex,
        outline=border_hex,
        width=2,
    )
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
    y_set = set_top + 120
    text_max_w = (W - margin - 40) - (margin + 72) - 128
    for title, desc, is_on in settings_rows:
        card_h = 266
        draw.rounded_rectangle(
            [margin + 40, y_set, W - margin - 40, y_set + card_h],
            radius=24,
            fill=bg_hex,
            outline=border_hex,
            width=2,
        )
        draw.text((margin + 72, y_set + 42), title, font=f_set_title, fill=ink_hex)

        desc_lines = wrap_text(draw, desc, f_set_desc, text_max_w)
        y_line = y_set + 94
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

    # 5. Comparison Footer (variant name, base font, weight, scale, width, tracking)
    delta_str = f"{report.tracking_delta:+d}" if report.tracking_delta != 0 else "0"
    custom_tag = ",".join(report.custom_glyphs) if report.custom_glyphs else "native"
    footer_line_1 = (
        f"{spec.key.upper()}  \u2022  BASE: {spec.base_font_name.upper()}  \u2022  "
        f"WGHT: {report.resolved_weight} ({report.weight_mode})  \u2022  "
        f"SCALE: {report.lower_scale_y:.2f} (xH {report.x_height_ratio * 100:.0f}%)  \u2022  "
        f"WIDTH: {report.width_mult:.2f}  \u2022  TRACK: {delta_str}"
    )
    footer_line_2 = (
        f"STEM: {report.donor_stem_w_final:.0f} / {report.base_stroke_w:.0f}u  \u2022  "
        f"CUSTOM GLYPHS: {custom_tag}  \u2022  METRICS: {report.ascent}/{report.descent}"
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
            "Build 3 circular-first Onyx Dune hybrid TrueType fonts "
            "(onyx_dune_arch, onyx_dune_jost, onyx_dune_unbounded) and 6 UI specimen PNGs."
        )
    )
    parser.add_argument(
        "--variant",
        choices=["all", *VARIANT_ORDER],
        default="all",
        help="Variant(s) to build (default: all)",
    )
    parser.add_argument(
        "--lowercase-weight",
        type=str,
        default="auto",
        help="Donor wght axis value or 'auto' to match Dune Rise uppercase stroke (default: auto)",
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
        help="Horizontal stretch override or 'auto' for per-variant tuned width (default: auto)",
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

    width_override: Optional[float] = None
    if args.width_override.strip().lower() != "auto":
        width_override = float(args.width_override)

    if not (0.55 <= args.target_x_ratio <= 0.85):
        raise ValueError(f"--target-x-ratio must be between 0.55 and 0.85, got {args.target_x_ratio}")

    dune_path = locate_dune_rise_ttf(out_dir)
    print(f"Using base font: {dune_path}")

    keys = list(VARIANT_ORDER) if args.variant == "all" else [args.variant]
    for key in keys:
        spec = VARIANTS[key]
        donor_path = ensure_donor_font(spec)
        report = build_variant(
            spec=spec,
            dune_path=dune_path,
            donor_path=donor_path,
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
        custom_str = ",".join(report.custom_glyphs) if report.custom_glyphs else "native"
        print(
            f"[{spec.key}] base={spec.base_font_name} wght={report.resolved_weight}({report.weight_mode}) "
            f"stem={report.donor_stem_w_final:.1f}/{report.base_stroke_w:.1f} "
            f"xH={report.final_x_height:.0f}/{report.base_cap_height:.0f} ({report.x_height_ratio*100:.1f}%) "
            f"scale={report.lower_scale_y:.3f} width={report.width_mult:.2f} "
            f"track={report.tracking_delta:+d} custom=[{custom_str}] "
            f"metrics={report.ascent}/{report.descent}"
        )
        print(f"  TTF:   {report.ttf_path} ({report.ttf_path.stat().st_size} bytes)")
        print(f"  DARK:  {dark_png} ({dark_png.stat().st_size} bytes)")
        print(f"  CREAM: {cream_png} ({cream_png.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
