#!/usr/bin/env python3
"""
Onyx Display v4 — Standalone Geometric Display Typeface Generator

Builds an original 1000-UPM TrueType typeface (`onyx_display.ttf`) featuring:
- True uppercase (A-Z), true lowercase (a-z), architectural numerals (0-9),
  and UI punctuation/symbols.
- Machined monoline strokes with crisp flat-cut terminals (cap_style=2) and
  smooth rounded joins (join_style=1), merged via unary_union.
- Shared super-elliptical architectural DNA (exp ~= 2.5, R_CAP = 140, R_LOW = 105)
  with restrained Onyx Cut motif on E, F, A, G, and lowercase e.
- Optical kerning (kern format 0) and 1440x2800 OLED Dark + Warm Cream previews.
"""

from __future__ import annotations

import argparse
import math
from pathlib import Path
from typing import Iterable, List, Sequence, Tuple

from PIL import Image, ImageDraw, ImageFont
from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont, newTable
from fontTools.ttLib.tables._k_e_r_n import KernTable_format_0
from shapely.affinity import translate
from shapely.geometry import LineString, LinearRing, MultiPolygon, Polygon
from shapely.geometry.polygon import orient
from shapely.ops import unary_union

UPM = 1000
CAP_HEIGHT = 700.0
X_HEIGHT = 470.0
ASCENDER = 720
DESCENDER = -210
BASELINE = 0.0
OVERSHOOT = 12.0

SE_EXP = 2.5
R_CAP = 140.0
R_LOW = 105.0
ARC_SEGS = 36  # >= 32 points per curved segment

Pt = Tuple[float, float]


def _signed_pow(val: float, power: float) -> float:
    if val == 0.0:
        return 0.0
    return math.copysign(abs(val) ** power, val)


def superellipse_arc_points(
    cx: float,
    cy: float,
    rx: float,
    ry: float,
    start_deg: float,
    end_deg: float,
    exp: float = SE_EXP,
    segments: int = ARC_SEGS,
) -> List[Pt]:
    """Sample a continuous super-elliptical arc cleanly from start_deg to end_deg."""
    steps = max(32, segments)
    p = 2.0 / exp
    pts: List[Pt] = []
    for i in range(steps + 1):
        t = i / steps
        ang = math.radians(start_deg + (end_deg - start_deg) * t)
        x = cx + rx * _signed_pow(math.cos(ang), p)
        y = cy + ry * _signed_pow(math.sin(ang), p)
        pts.append((x, y))
    return pts


def closed_superellipse_pts(
    x0: float,
    y0: float,
    x1: float,
    y1: float,
    exp: float = SE_EXP,
    segments: int = 128,
) -> List[Pt]:
    """Build a closed super-ellipse centerline ring with zero flat boxy walls."""
    steps = max(128, segments)
    cx = (x0 + x1) * 0.5
    cy = (y0 + y1) * 0.5
    rx = max(1.0, (x1 - x0) * 0.5)
    ry = max(1.0, (y1 - y0) * 0.5)
    p = 2.0 / exp
    pts: List[Pt] = []
    for i in range(steps + 1):
        ang = (2.0 * math.pi * i) / steps
        pts.append((cx + rx * _signed_pow(math.cos(ang), p), cy + ry * _signed_pow(math.sin(ang), p)))
    return pts


def rounded_polyline_pts(
    vertices: Sequence[Pt],
    radius: float,
    segs_per_corner: int = ARC_SEGS,
) -> List[Pt]:
    """
    Replace sharp interior corners along a polyline with smooth circular bends
    of the given radius (clamped safely to segment half-lengths).
    """
    if len(vertices) < 3:
        return list(vertices)
    out: List[Pt] = [vertices[0]]
    steps = max(32, segs_per_corner)
    for i in range(1, len(vertices) - 1):
        p_prev = vertices[i - 1]
        p_curr = vertices[i]
        p_next = vertices[i + 1]

        v1x, v1y = p_prev[0] - p_curr[0], p_prev[1] - p_curr[1]
        v2x, v2y = p_next[0] - p_curr[0], p_next[1] - p_curr[1]
        len1 = math.hypot(v1x, v1y)
        len2 = math.hypot(v2x, v2y)
        if len1 < 1e-4 or len2 < 1e-4:
            out.append(p_curr)
            continue

        u1x, u1y = v1x / len1, v1y / len1
        u2x, u2y = v2x / len2, v2y / len2
        dot = max(-0.9999, min(0.9999, u1x * u2x + u1y * u2y))
        theta = math.acos(dot)
        if theta < 1e-3 or theta > math.pi - 1e-3:
            out.append(p_curr)
            continue

        tan_half = math.tan(theta * 0.5)
        max_trim = 0.48 * min(len1, len2)
        trim = min(radius / tan_half, max_trim)
        actual_r = trim * tan_half

        t1 = (p_curr[0] + u1x * trim, p_curr[1] + u1y * trim)
        t2 = (p_curr[0] + u2x * trim, p_curr[1] + u2y * trim)

        # Bisector points toward arc center
        bx, by = u1x + u2x, u1y + u2y
        blen = math.hypot(bx, by)
        if blen < 1e-5:
            out.append(p_curr)
            continue
        bx /= blen
        by /= blen
        dist_center = actual_r / math.sin(theta * 0.5)
        cx = p_curr[0] + bx * dist_center
        cy = p_curr[1] + by * dist_center

        a1 = math.atan2(t1[1] - cy, t1[0] - cx)
        a2 = math.atan2(t2[1] - cy, t2[0] - cx)
        diff = a2 - a1
        while diff > math.pi:
            diff -= 2.0 * math.pi
        while diff < -math.pi:
            diff += 2.0 * math.pi

        for s in range(steps + 1):
            ang = a1 + diff * (s / steps)
            out.append((cx + actual_r * math.cos(ang), cy + actual_r * math.sin(ang)))
    out.append(vertices[-1])
    return out


def dedup_points(pts: Sequence[Pt], eps: float = 1e-4) -> List[Pt]:
    out: List[Pt] = []
    for p in pts:
        if not out or math.hypot(p[0] - out[-1][0], p[1] - out[-1][1]) > eps:
            out.append(p)
    return out


def diag_inset_y(p_start: Pt, p_end: Pt, r: float) -> Tuple[float, float]:
    """Compute vertical half-height protrusion of a cap_style=2 diagonal endpoint."""
    dx = p_end[0] - p_start[0]
    dy = p_end[1] - p_start[1]
    length = math.hypot(dx, dy)
    if length < 1e-5:
        return 0.0, 0.0
    ux = abs(dx) / length
    uy = abs(dy) / length
    return r * uy, r * ux


def expand_strokes(
    strokes: Sequence[Sequence[Pt]],
    stroke_width: float,
    *,
    closed_loops: Sequence[Sequence[Pt]] = (),
    extra_polys: Sequence[Polygon] = (),
):
    """
    Expand open centerline strokes with crisp flat-cut terminals (cap_style=2)
    and smooth rounded joins (join_style=1), expand closed rings seamlessly via
    LinearRing, and merge all primitives via unary_union.
    """
    half_w = stroke_width * 0.5
    geoms = []

    for raw_pts in strokes:
        pts = dedup_points(raw_pts)
        if len(pts) < 2:
            continue
        poly = LineString(pts).buffer(
            half_w,
            cap_style=2,
            join_style=1,
            quad_segs=16,
        )
        if not poly.is_empty:
            geoms.append(poly)

    for raw_ring in closed_loops:
        pts = dedup_points(raw_ring)
        if len(pts) < 4:
            continue
        if math.hypot(pts[0][0] - pts[-1][0], pts[0][1] - pts[-1][1]) > 1e-4:
            pts.append(pts[0])
        poly = LinearRing(pts).buffer(
            half_w,
            join_style=1,
            quad_segs=16,
        )
        if not poly.is_empty:
            geoms.append(poly)

    for ep in extra_polys:
        if not ep.is_empty:
            geoms.append(ep)

    if not geoms:
        return Polygon()
    return unary_union(geoms)


def rect_poly(cx: float, cy: float, w: float, h: float) -> Polygon:
    hw = w * 0.5
    hh = h * 0.5
    return Polygon([(cx - hw, cy - hh), (cx + hw, cy - hh), (cx + hw, cy + hh), (cx - hw, cy + hh)])


def circle_poly(cx: float, cy: float, rad: float) -> Polygon:
    from shapely.geometry import Point

    return Point(cx, cy).buffer(rad, quad_segs=16)


def iter_polygons(geom) -> Iterable[Polygon]:
    if geom.is_empty:
        return
    if isinstance(geom, Polygon):
        yield geom
    elif isinstance(geom, MultiPolygon):
        for g in geom.geoms:
            if not g.is_empty:
                yield g
    elif hasattr(geom, "geoms"):
        for g in geom.geoms:
            yield from iter_polygons(g)


def ring_to_int_points(coords: Sequence[Tuple[float, ...]]) -> List[Tuple[int, int]]:
    pts: List[Tuple[int, int]] = []
    for coord in coords:
        ix = int(round(coord[0]))
        iy = int(round(coord[1]))
        if not pts or pts[-1] != (ix, iy):
            pts.append((ix, iy))
    if len(pts) > 1 and pts[0] == pts[-1]:
        pts.pop()
    return pts


def draw_geometry_to_pen(geom, pen: TTGlyphPen) -> None:
    """
    Enforce TrueType contour winding (clockwise outer, counter-clockwise holes)
    and draw integer-rounded vertices into TTGlyphPen.
    """
    for poly in iter_polygons(geom):
        oriented = orient(poly, sign=-1.0)
        for ring in [oriented.exterior, *oriented.interiors]:
            pts = ring_to_int_points(ring.coords)
            if len(pts) < 3:
                continue
            pen.moveTo(pts[0])
            for pt in pts[1:]:
                pen.lineTo(pt)
            pen.closePath()


def build_notdef_glyph(stroke_width: float) -> Tuple[object, int, int]:
    w = 540.0
    t = max(44.0, stroke_width)
    outer = [(0.0, 0.0), (0.0, CAP_HEIGHT), (w, CAP_HEIGHT), (w, 0.0)]
    inner = [(t, t), (w - t, t), (w - t, CAP_HEIGHT - t), (t, CAP_HEIGHT - t)]
    poly = orient(Polygon(outer, [inner]), sign=-1.0)
    lsb = 60
    shifted = translate(poly, xoff=float(lsb), yoff=0.0)
    pen = TTGlyphPen(None)
    draw_geometry_to_pen(shifted, pen)
    return pen.glyph(), int(round(w + lsb * 2)), lsb


def build_glyph_geometries(stroke_width: float) -> dict[str, object]:
    """Construct Shapely geometry for all uppercase, lowercase, numeral, and symbol glyphs."""
    r = stroke_width * 0.5
    gap = max(stroke_width * 1.35, 28.0)

    # Flat vs overshoot centerline limits (accounting for cap_style=2)
    y_base_bar = r
    y_cap_bar = CAP_HEIGHT - r
    y_cap_mid = CAP_HEIGHT * 0.5

    y_base_ov = -OVERSHOOT + r
    y_cap_ov = CAP_HEIGHT + OVERSHOOT - r

    y_x_bar = X_HEIGHT - r
    y_x_ov = X_HEIGHT + OVERSHOOT - r
    y_x_mid = X_HEIGHT * 0.5

    y_desc_bar = -200.0 + r
    y_desc_ov = -200.0 - OVERSHOOT + r

    def x_bounds(w: float) -> Tuple[float, float, float]:
        x0 = r
        x1 = max(r + 24.0, w - r)
        xm = w * 0.5
        return x0, x1, xm

    geoms: dict[str, object] = {}

    # =========================================================================
    # 1. BRAND HERO LETTERS (O, N, Y, X)
    # =========================================================================
    # O: sleek vertical architectural super-ellipse (width=580, height=700+overshoot)
    x0, x1, xm = x_bounds(580.0)
    geoms["O"] = expand_strokes(
        [],
        stroke_width,
        closed_loops=[closed_superellipse_pts(x0, y_base_ov, x1, y_cap_ov)],
    )

    # N: sculpted single-arch shoulder matching O's super-ellipse into straight vertical legs
    x0, x1, xm = x_bounds(560.0)
    n_arch_h = min(260.0, (x1 - x0) * 0.52)
    y_n_arch = y_cap_ov - n_arch_h
    n_pts = (
        [(x0, BASELINE), (x0, y_n_arch)]
        + superellipse_arc_points(xm, y_n_arch, (x1 - x0) * 0.5, n_arch_h, 180.0, 0.0, segments=64)
        + [(x1, BASELINE)]
    )
    geoms["N"] = expand_strokes([n_pts], stroke_width)

    # Y: wide super-elliptical chalice cup (y=330..700, width=580) into crisp stem (y=0..330)
    x0, x1, xm = x_bounds(580.0)
    y_y_join = 330.0
    y_cup_ry = 245.0
    y_cup_pts = (
        [(x0, CAP_HEIGHT), (x0, y_y_join + y_cup_ry)]
        + superellipse_arc_points(xm, y_y_join + y_cup_ry, (x1 - x0) * 0.5, y_cup_ry, 180.0, 360.0, segments=64)
        + [(x1, CAP_HEIGHT)]
    )
    geoms["Y"] = expand_strokes([y_cup_pts, [(xm, y_y_join), (xm, BASELINE)]], stroke_width)

    # X: symmetrical wide geometric diagonals (width=580, height=700) with crisp flat-cut ends
    w_x = 580.0
    x0, x1, xm = x_bounds(w_x)
    _, vy_x = diag_inset_y((x0, 0.0), (x1, CAP_HEIGHT), r)
    geoms["X"] = expand_strokes(
        [
            [(x0, CAP_HEIGHT - vy_x), (x1, vy_x)],
            [(x0, vy_x), (x1, CAP_HEIGHT - vy_x)],
        ],
        stroke_width,
    )

    # =========================================================================
    # 2. SIGNATURE "ONYX CUT" UPPERCASE LETTERS (E, F, A, G)
    # =========================================================================
    # E: continuous R_CAP rounded-turn left spine + detached floating middle bar (y=355, ~82% width)
    w_e = 540.0
    x0, x1, _ = x_bounds(w_e)
    e_spine = rounded_polyline_pts(
        [(w_e, y_cap_bar), (x0, y_cap_bar), (x0, y_base_bar), (w_e, y_base_bar)],
        R_CAP,
    )
    e_mid_start = min(w_e * 0.45, x0 + r + gap)
    e_mid_end = max(e_mid_start + 80.0, w_e * 0.82)
    geoms["E"] = expand_strokes(
        [e_spine, [(e_mid_start, 355.0), (e_mid_end, 355.0)]],
        stroke_width,
    )

    # F: exact sibling of E (vertical spine curving into top bar + floating middle bar at y=355)
    w_f = 520.0
    x0, x1, _ = x_bounds(w_f)
    f_spine = rounded_polyline_pts(
        [(w_f, y_cap_bar), (x0, y_cap_bar), (x0, BASELINE)],
        R_CAP,
    )
    f_mid_start = min(w_f * 0.45, x0 + r + gap)
    f_mid_end = max(f_mid_start + 80.0, w_f * 0.80)
    geoms["F"] = expand_strokes(
        [f_spine, [(f_mid_start, 355.0), (f_mid_end, 355.0)]],
        stroke_width,
    )

    # A: wide inverted-V apex (width=580) + sleek detached floating crossbar at y=225
    w_a = 580.0
    x0, x1, xm = x_bounds(w_a)
    _, vy_a = diag_inset_y((x0, 0.0), (xm, y_cap_bar), r)
    y_a_bot = vy_a
    y_a_bar = 225.0
    t_a = (y_a_bar - y_a_bot) / (y_cap_bar - y_a_bot)
    x_a_l = x0 + t_a * (xm - x0)
    x_a_r = x1 - t_a * (x1 - xm)
    leg_dx = xm - x0
    leg_dy = y_cap_bar - y_a_bot
    sin_a = leg_dy / math.hypot(leg_dx, leg_dy)
    a_clear = (r / sin_a) + (gap * 0.82)
    a_bar_l = min(xm - 24.0, x_a_l + a_clear)
    a_bar_r = max(xm + 24.0, x_a_r - a_clear)
    geoms["A"] = expand_strokes(
        [
            [(x0, y_a_bot), (xm, y_cap_bar), (x1, y_a_bot)],
            [(a_bar_l, y_a_bar), (a_bar_r, y_a_bar)],
        ],
        stroke_width,
    )

    # G: smooth open super-elliptical C-curve matching O + detached floating shelf at y=340
    w_g = 580.0
    x0, x1, xm = x_bounds(w_g)
    g_rx = (x1 - x0) * 0.5
    g_ry = (y_cap_ov - y_base_ov) * 0.5
    g_cy = (y_cap_ov + y_base_ov) * 0.5
    g_arc = superellipse_arc_points(xm, g_cy, g_rx, g_ry, 38.0, 328.0, segments=96)
    g_shelf = [(xm + 15.0, 340.0), (w_g, 340.0)]
    geoms["G"] = expand_strokes([g_arc, g_shelf], stroke_width)

    # =========================================================================
    # 3. REMAINING UPPERCASE LETTERS (SOLID, CONTINUOUS, R_CAP + SUPER-ELLIPSE)
    # =========================================================================
    # C: matching O super-ellipse open on the right
    x0, x1, xm = x_bounds(570.0)
    c_rx = (x1 - x0) * 0.5
    c_ry = (y_cap_ov - y_base_ov) * 0.5
    c_cy = (y_cap_ov + y_base_ov) * 0.5
    geoms["C"] = expand_strokes(
        [superellipse_arc_points(xm, c_cy, c_rx, c_ry, 38.0, 322.0, segments=96)],
        stroke_width,
    )

    # Q: matching O super-ellipse + crisp flat-cut short diagonal tail at bottom-right
    x0, x1, xm = x_bounds(580.0)
    geoms["Q"] = expand_strokes(
        [[(xm + 105.0, 195.0), (572.0, -24.0)]],
        stroke_width,
        closed_loops=[closed_superellipse_pts(x0, y_base_ov, x1, y_cap_ov)],
    )

    # D: solid vertical left spine + smooth super-elliptical right curve
    x0, x1, xm = x_bounds(570.0)
    d_cx = x0 + (x1 - x0) * 0.30
    d_rx = x1 - d_cx
    d_ry = (y_cap_bar - y_base_bar) * 0.5
    d_bowl = (
        [(x0, y_cap_bar), (d_cx, y_cap_bar)]
        + superellipse_arc_points(d_cx, y_cap_mid, d_rx, d_ry, 90.0, -90.0, segments=72)
        + [(x0, y_base_bar)]
    )
    geoms["D"] = expand_strokes([[(x0, BASELINE), (x0, CAP_HEIGHT)], d_bowl], stroke_width)

    # P: solid vertical left spine + upper super-elliptical bowl
    x0, x1, _ = x_bounds(540.0)
    y_p_mid = 325.0
    p_cx = x0 + (x1 - x0) * 0.28
    p_rx = x1 - p_cx
    p_ry = (y_cap_bar - y_p_mid) * 0.5
    p_bowl = (
        [(x0, y_cap_bar), (p_cx, y_cap_bar)]
        + superellipse_arc_points(p_cx, y_p_mid + p_ry, p_rx, p_ry, 90.0, -90.0, segments=64)
        + [(x0, y_p_mid)]
    )
    geoms["P"] = expand_strokes([[(x0, BASELINE), (x0, CAP_HEIGHT)], p_bowl], stroke_width)

    # R: solid vertical left spine + upper bowl + diagonal leg cleanly to baseline
    x0, x1, _ = x_bounds(560.0)
    y_r_mid = 335.0
    r_cx = x0 + (x1 - x0) * 0.28
    r_rx = x1 - r_cx
    r_ry = (y_cap_bar - y_r_mid) * 0.5
    r_bowl = (
        [(x0, y_cap_bar), (r_cx, y_cap_bar)]
        + superellipse_arc_points(r_cx, y_r_mid + r_ry, r_rx, r_ry, 90.0, -90.0, segments=64)
        + [(x0, y_r_mid)]
    )
    r_leg_x0 = r_cx + r_rx * 0.12
    _, vy_r = diag_inset_y((r_leg_x0, y_r_mid), (x1, 0.0), r)
    geoms["R"] = expand_strokes(
        [[(x0, BASELINE), (x0, CAP_HEIGHT)], r_bowl, [(r_leg_x0, y_r_mid), (x1, vy_r)]],
        stroke_width,
    )

    # B: solid vertical left spine + twin super-elliptical bowls
    x0, x1, _ = x_bounds(550.0)
    x1_b_top = x1 - 24.0
    b_top_cx = x0 + (x1_b_top - x0) * 0.26
    b_bot_cx = x0 + (x1 - x0) * 0.28
    b_ry_top = (y_cap_bar - y_cap_mid) * 0.5
    b_ry_bot = (y_cap_mid - y_base_bar) * 0.5
    b_top = (
        [(x0, y_cap_bar), (b_top_cx, y_cap_bar)]
        + superellipse_arc_points(b_top_cx, y_cap_mid + b_ry_top, x1_b_top - b_top_cx, b_ry_top, 90.0, -90.0, segments=56)
        + [(x0, y_cap_mid)]
    )
    b_bot = (
        [(x0, y_cap_mid), (b_bot_cx, y_cap_mid)]
        + superellipse_arc_points(b_bot_cx, y_base_bar + b_ry_bot, x1 - b_bot_cx, b_ry_bot, 90.0, -90.0, segments=56)
        + [(x0, y_base_bar)]
    )
    geoms["B"] = expand_strokes([[(x0, BASELINE), (x0, CAP_HEIGHT)], b_top, b_bot], stroke_width)

    # H, I, K, L, M, S, T, U, V, W, Z
    x0, x1, _ = x_bounds(550.0)
    geoms["H"] = expand_strokes(
        [[(x0, BASELINE), (x0, CAP_HEIGHT)], [(x1, BASELINE), (x1, CAP_HEIGHT)], [(x0, 355.0), (x1, 355.0)]],
        stroke_width,
    )

    geoms["I"] = expand_strokes([[(r, BASELINE), (r, CAP_HEIGHT)]], stroke_width)

    x0, x1, _ = x_bounds(550.0)
    _, vy_k_top = diag_inset_y((x0, y_cap_mid), (x1, CAP_HEIGHT), r)
    _, vy_k_bot = diag_inset_y((x0, y_cap_mid), (x1, 0.0), r)
    geoms["K"] = expand_strokes(
        [
            [(x0, BASELINE), (x0, CAP_HEIGHT)],
            [(x1, CAP_HEIGHT - vy_k_top), (x0 + 6.0, y_cap_mid), (x1, vy_k_bot)],
        ],
        stroke_width,
    )

    w_l = 500.0
    x0, _, _ = x_bounds(w_l)
    geoms["L"] = expand_strokes(
        [rounded_polyline_pts([(x0, CAP_HEIGHT), (x0, y_base_bar), (w_l, y_base_bar)], R_CAP)],
        stroke_width,
    )

    # M: generous wide 780 advance with twin smooth super-elliptical arches matching N
    x0, x1, xm = x_bounds(780.0)
    m_rx = (xm - x0) * 0.5
    m_ry = min(240.0, m_rx * 1.15)
    y_m_arch = y_cap_ov - m_ry
    m_left = (
        [(x0, BASELINE), (x0, y_m_arch)]
        + superellipse_arc_points((x0 + xm) * 0.5, y_m_arch, m_rx, m_ry, 180.0, 0.0, segments=48)
        + [(xm, BASELINE)]
    )
    m_right = (
        [(xm, BASELINE), (xm, y_m_arch)]
        + superellipse_arc_points((xm + x1) * 0.5, y_m_arch, m_rx, m_ry, 180.0, 0.0, segments=48)
        + [(x1, BASELINE)]
    )
    geoms["M"] = expand_strokes([m_left, m_right], stroke_width)

    # S: smooth continuous S-curve built from tangent super-elliptical loops (zero kinked diagonal)
    x0, x1, xm = x_bounds(540.0)
    s_rx = (x1 - x0) * 0.5
    s_cy_mid = (y_cap_ov + y_base_ov) * 0.5
    s_ry = (y_cap_ov - s_cy_mid) * 0.5
    s_pts = (
        superellipse_arc_points(xm, s_cy_mid + s_ry, s_rx - 8.0, s_ry, 26.0, 270.0, exp=2.3, segments=64)
        + superellipse_arc_points(xm, s_cy_mid - s_ry, s_rx, s_ry, 90.0, -154.0, exp=2.3, segments=64)
    )
    geoms["S"] = expand_strokes([s_pts], stroke_width)

    w_t = 560.0
    _, _, xm = x_bounds(w_t)
    geoms["T"] = expand_strokes(
        [[(0.0, y_cap_bar), (w_t, y_cap_bar)], [(xm, BASELINE), (xm, y_cap_bar)]],
        stroke_width,
    )

    # U: inverted N super-elliptical bottom curve
    x0, x1, xm = x_bounds(560.0)
    u_ry = min(260.0, (x1 - x0) * 0.52)
    y_u_arch = y_base_ov + u_ry
    u_pts = (
        [(x0, CAP_HEIGHT), (x0, y_u_arch)]
        + superellipse_arc_points(xm, y_u_arch, (x1 - x0) * 0.5, u_ry, 180.0, 360.0, segments=64)
        + [(x1, CAP_HEIGHT)]
    )
    geoms["U"] = expand_strokes([u_pts], stroke_width)

    # J: narrower 400 super-elliptical hook
    x0, x1, xm = x_bounds(400.0)
    j_ry = min(230.0, (x1 - x0) * 0.62)
    y_j_arch = y_base_ov + j_ry
    j_pts = (
        [(x1, CAP_HEIGHT), (x1, y_j_arch)]
        + superellipse_arc_points(xm, y_j_arch, (x1 - x0) * 0.5, j_ry, 0.0, -172.0, segments=56)
    )
    geoms["J"] = expand_strokes([j_pts], stroke_width)

    # V: crisp symmetrical wide V (width=580)
    x0, x1, xm = x_bounds(580.0)
    _, vy_v = diag_inset_y((x0, CAP_HEIGHT), (xm, y_base_bar), r)
    geoms["V"] = expand_strokes([[(x0, CAP_HEIGHT - vy_v), (xm, y_base_bar), (x1, CAP_HEIGHT - vy_v)]], stroke_width)

    # W: generous wide 780 advance with twin super-elliptical cups matching U
    x0, x1, xm = x_bounds(780.0)
    w_rx = (xm - x0) * 0.5
    w_ry = min(240.0, w_rx * 1.15)
    y_w_arch = y_base_ov + w_ry
    w_left = (
        [(x0, CAP_HEIGHT), (x0, y_w_arch)]
        + superellipse_arc_points((x0 + xm) * 0.5, y_w_arch, w_rx, w_ry, 180.0, 360.0, segments=48)
        + [(xm, CAP_HEIGHT)]
    )
    w_right = (
        [(xm, CAP_HEIGHT), (xm, y_w_arch)]
        + superellipse_arc_points((xm + x1) * 0.5, y_w_arch, w_rx, w_ry, 180.0, 360.0, segments=48)
        + [(x1, CAP_HEIGHT)]
    )
    geoms["W"] = expand_strokes([w_left, w_right], stroke_width)

    w_z = 540.0
    x0, x1, _ = x_bounds(w_z)
    geoms["Z"] = expand_strokes(
        [[(0.0, y_cap_bar), (x1, y_cap_bar), (x0, y_base_bar), (w_z, y_base_bar)]],
        stroke_width,
    )

    # =========================================================================
    # 4. TRUE LOWERCASE ALPHABET (a-z, X_HEIGHT=470, ASC=700, DESC=-200)
    # =========================================================================
    # a: single-story geometric a (super-elliptical bowl + right vertical stem)
    x0, x1, xm = x_bounds(480.0)
    geoms["a"] = expand_strokes(
        [[(x1, BASELINE), (x1, X_HEIGHT)]],
        stroke_width,
        closed_loops=[closed_superellipse_pts(x0, y_base_ov, x1, y_x_ov)],
    )

    # b: left ascender stem (0..700) + right super-elliptical x-height bowl
    x0, x1, _ = x_bounds(490.0)
    b_cx = x0 + (x1 - x0) * 0.42
    b_l_bowl = (
        [(x0, y_x_bar), (b_cx, y_x_bar)]
        + superellipse_arc_points(b_cx, y_x_mid, x1 - b_cx, (y_x_bar - y_base_bar) * 0.5, 90.0, -90.0, segments=56)
        + [(x0, y_base_bar)]
    )
    geoms["b"] = expand_strokes([[(x0, BASELINE), (x0, CAP_HEIGHT)], b_l_bowl], stroke_width)

    # c: x-height super-elliptical open curve matching C
    x0, x1, xm = x_bounds(450.0)
    c_l_rx = (x1 - x0) * 0.5
    c_l_ry = (y_x_ov - y_base_ov) * 0.5
    c_l_cy = (y_x_ov + y_base_ov) * 0.5
    geoms["c"] = expand_strokes(
        [superellipse_arc_points(xm, c_l_cy, c_l_rx, c_l_ry, 40.0, 320.0, segments=72)],
        stroke_width,
    )

    # d: right ascender stem (0..700) + left super-elliptical x-height bowl
    x0, x1, _ = x_bounds(490.0)
    d_l_cx = x1 - (x1 - x0) * 0.42
    d_l_bowl = (
        [(x1, y_x_bar), (d_l_cx, y_x_bar)]
        + superellipse_arc_points(d_l_cx, y_x_mid, d_l_cx - x0, (y_x_bar - y_base_bar) * 0.5, 90.0, 270.0, segments=56)
        + [(x1, y_base_bar)]
    )
    geoms["d"] = expand_strokes([[(x1, BASELINE), (x1, CAP_HEIGHT)], d_l_bowl], stroke_width)

    # e [Signature Onyx Cut]: curved loop + horizontal crossbar extending left stopping short of spine
    x0, x1, xm = x_bounds(470.0)
    e_l_rx = (x1 - x0) * 0.5
    e_l_ry = (y_x_ov - y_base_ov) * 0.5
    e_l_cy = (y_x_ov + y_base_ov) * 0.5
    e_cross_end = min(xm + 20.0, x0 + r + gap * 0.85)
    e_l_pts = (
        [(e_cross_end, e_l_cy), (x1, e_l_cy)]
        + superellipse_arc_points(xm, e_l_cy, e_l_rx, e_l_ry, 0.0, 324.0, segments=96)
    )
    geoms["e"] = expand_strokes([e_l_pts], stroke_width)

    # f: smooth curved top hook (y=700) descending to baseline + crossbar at y=450
    w_lf = 330.0
    x0, x1, _ = x_bounds(w_lf)
    f_stem_x = x0 + 68.0
    f_l_hook = rounded_polyline_pts(
        [(w_lf - 10.0, y_cap_bar), (f_stem_x, y_cap_bar), (f_stem_x, BASELINE)],
        R_LOW,
    )
    geoms["f"] = expand_strokes([f_l_hook, [(0.0, 450.0), (w_lf, 450.0)]], stroke_width)

    # g: single-story geometric g (super-elliptical x-height bowl + smooth bottom hook at y=-200)
    x0, x1, xm = x_bounds(490.0)
    g_l_stem = rounded_polyline_pts(
        [(x1, X_HEIGHT), (x1, y_desc_bar), (x0 + 25.0, y_desc_bar)],
        R_LOW,
    )
    geoms["g"] = expand_strokes(
        [g_l_stem],
        stroke_width,
        closed_loops=[closed_superellipse_pts(x0, y_base_ov, x1, y_x_ov)],
    )

    # h: left ascender stem (0..700) + smooth super-elliptical shoulder arch
    x0, x1, xm = x_bounds(480.0)
    h_ry = min(210.0, (x1 - x0) * 0.5)
    h_pts = (
        [(x0, BASELINE), (x0, X_HEIGHT - h_ry)]
        + superellipse_arc_points(xm, y_x_ov - h_ry, (x1 - x0) * 0.5, h_ry, 180.0, 0.0, segments=56)
        + [(x1, BASELINE)]
    )
    geoms["h"] = expand_strokes([[(x0, BASELINE), (x0, CAP_HEIGHT)], h_pts], stroke_width)

    # i: vertical stem (0..470) + geometric rectangular dot centered at y=605
    geoms["i"] = expand_strokes(
        [[(r, BASELINE), (r, X_HEIGHT)]],
        stroke_width,
        extra_polys=[rect_poly(r, 605.0, stroke_width, stroke_width * 1.15)],
    )

    # j: descending hook to y=-200 + geometric rectangular dot centered at y=605
    x0, x1, _ = x_bounds(260.0)
    j_l_stem = rounded_polyline_pts(
        [(x1, X_HEIGHT), (x1, y_desc_bar), (0.0, y_desc_bar)],
        R_LOW,
    )
    geoms["j"] = expand_strokes(
        [j_l_stem],
        stroke_width,
        extra_polys=[rect_poly(x1, 605.0, stroke_width, stroke_width * 1.15)],
    )

    # k: full ascender stem (0..700) + crisp x-height right chevron (0..470)
    x0, x1, _ = x_bounds(460.0)
    _, vy_kl_top = diag_inset_y((x0, y_x_mid), (x1, X_HEIGHT), r)
    _, vy_kl_bot = diag_inset_y((x0, y_x_mid), (x1, 0.0), r)
    geoms["k"] = expand_strokes(
        [
            [(x0, BASELINE), (x0, CAP_HEIGHT)],
            [(x1, X_HEIGHT - vy_kl_top), (x0 + 6.0, y_x_mid), (x1, vy_kl_bot)],
        ],
        stroke_width,
    )

    # l: full ascender stem (0..700) with subtle smooth bottom-right curve (R_LOW)
    w_ll = 230.0
    x0, _, _ = x_bounds(w_ll)
    geoms["l"] = expand_strokes(
        [rounded_polyline_pts([(x0, CAP_HEIGHT), (x0, y_base_bar), (w_ll, y_base_bar)], R_LOW)],
        stroke_width,
    )

    # m: vertical stem + twin smooth super-elliptical shoulder arches (width=680)
    x0, x1, xm = x_bounds(680.0)
    m_l_rx = (xm - x0) * 0.5
    m_l_ry = min(200.0, m_l_rx * 1.2)
    y_ml_arch = y_x_ov - m_l_ry
    ml_left = (
        [(x0, BASELINE), (x0, y_ml_arch)]
        + superellipse_arc_points((x0 + xm) * 0.5, y_ml_arch, m_l_rx, m_l_ry, 180.0, 0.0, segments=48)
        + [(xm, BASELINE)]
    )
    ml_right = (
        [(xm, BASELINE), (xm, y_ml_arch)]
        + superellipse_arc_points((xm + x1) * 0.5, y_ml_arch, m_l_rx, m_l_ry, 180.0, 0.0, segments=48)
        + [(x1, BASELINE)]
    )
    geoms["m"] = expand_strokes([[(x0, BASELINE), (x0, X_HEIGHT)], ml_left, ml_right], stroke_width)

    # n: vertical left stem + smooth super-elliptical shoulder arch
    x0, x1, xm = x_bounds(480.0)
    n_l_ry = min(210.0, (x1 - x0) * 0.5)
    y_nl_arch = y_x_ov - n_l_ry
    n_l_pts = (
        [(x0, BASELINE), (x0, y_nl_arch)]
        + superellipse_arc_points(xm, y_nl_arch, (x1 - x0) * 0.5, n_l_ry, 180.0, 0.0, segments=56)
        + [(x1, BASELINE)]
    )
    geoms["n"] = expand_strokes([[(x0, BASELINE), (x0, X_HEIGHT)], n_l_pts], stroke_width)

    # o: x-height super-ellipse matching O
    x0, x1, _ = x_bounds(480.0)
    geoms["o"] = expand_strokes(
        [],
        stroke_width,
        closed_loops=[closed_superellipse_pts(x0, y_base_ov, x1, y_x_ov)],
    )

    # p: left descender stem (-200..470) + right super-elliptical x-height bowl
    x0, x1, _ = x_bounds(490.0)
    p_l_cx = x0 + (x1 - x0) * 0.42
    p_l_bowl = (
        [(x0, y_x_bar), (p_l_cx, y_x_bar)]
        + superellipse_arc_points(p_l_cx, y_x_mid, x1 - p_l_cx, (y_x_bar - y_base_bar) * 0.5, 90.0, -90.0, segments=56)
        + [(x0, y_base_bar)]
    )
    geoms["p"] = expand_strokes([[(x0, -200.0), (x0, X_HEIGHT)], p_l_bowl], stroke_width)

    # q: right descender stem (-200..470) + left super-elliptical x-height bowl
    x0, x1, _ = x_bounds(490.0)
    q_l_cx = x1 - (x1 - x0) * 0.42
    q_l_bowl = (
        [(x1, y_x_bar), (q_l_cx, y_x_bar)]
        + superellipse_arc_points(q_l_cx, y_x_mid, q_l_cx - x0, (y_x_bar - y_base_bar) * 0.5, 90.0, 270.0, segments=56)
        + [(x1, y_base_bar)]
    )
    geoms["q"] = expand_strokes([[(x1, -200.0), (x1, X_HEIGHT)], q_l_bowl], stroke_width)

    # r: left stem + clean short arched shoulder
    x0, x1, _ = x_bounds(350.0)
    r_l_rx = x1 - x0
    r_l_ry = 185.0
    r_l_arch = superellipse_arc_points(x1, y_x_ov - r_l_ry, r_l_rx, r_l_ry, 180.0, 82.0, segments=48)
    geoms["r"] = expand_strokes([[(x0, BASELINE), (x0, X_HEIGHT)], r_l_arch], stroke_width)

    # s: smooth x-height continuous twin-arc S-curve
    x0, x1, xm = x_bounds(440.0)
    s_l_rx = (x1 - x0) * 0.5
    s_l_cy = (y_x_ov + y_base_ov) * 0.5
    s_l_ry = (y_x_ov - s_l_cy) * 0.5
    s_l_pts = (
        superellipse_arc_points(xm, s_l_cy + s_l_ry, s_l_rx - 6.0, s_l_ry, 28.0, 270.0, exp=2.3, segments=56)
        + superellipse_arc_points(xm, s_l_cy - s_l_ry, s_l_rx, s_l_ry, 90.0, -152.0, exp=2.3, segments=56)
    )
    geoms["s"] = expand_strokes([s_l_pts], stroke_width)

    # t: ascender stem (y=630 down to baseline) with subtle bottom-right curve + crossbar at y=450
    w_lt = 330.0
    x0, _, _ = x_bounds(w_lt)
    t_stem_x = x0 + 66.0
    t_l_stem = rounded_polyline_pts(
        [(t_stem_x, 630.0), (t_stem_x, y_base_bar), (w_lt, y_base_bar)],
        R_LOW,
    )
    geoms["t"] = expand_strokes([t_l_stem, [(0.0, 450.0), (w_lt - 18.0, 450.0)]], stroke_width)

    # u: inverted n super-elliptical bottom cup
    x0, x1, xm = x_bounds(480.0)
    u_l_ry = min(210.0, (x1 - x0) * 0.5)
    y_ul_arch = y_base_ov + u_l_ry
    u_l_pts = (
        [(x0, X_HEIGHT), (x0, y_ul_arch)]
        + superellipse_arc_points(xm, y_ul_arch, (x1 - x0) * 0.5, u_l_ry, 180.0, 360.0, segments=56)
        + [(x1, X_HEIGHT)]
    )
    geoms["u"] = expand_strokes([u_l_pts, [(x1, BASELINE), (x1, X_HEIGHT)]], stroke_width)

    # v: crisp symmetrical x-height V
    x0, x1, xm = x_bounds(460.0)
    _, vy_vl = diag_inset_y((x0, X_HEIGHT), (xm, y_base_bar), r)
    geoms["v"] = expand_strokes([[(x0, X_HEIGHT - vy_vl), (xm, y_base_bar), (x1, X_HEIGHT - vy_vl)]], stroke_width)

    # w: generous wide 660 twin x-height cups matching W and u
    x0, x1, xm = x_bounds(660.0)
    w_l_rx = (xm - x0) * 0.5
    w_l_ry = min(200.0, w_l_rx * 1.2)
    y_wl_arch = y_base_ov + w_l_ry
    wl_left = (
        [(x0, X_HEIGHT), (x0, y_wl_arch)]
        + superellipse_arc_points((x0 + xm) * 0.5, y_wl_arch, w_l_rx, w_l_ry, 180.0, 360.0, segments=48)
        + [(xm, X_HEIGHT)]
    )
    wl_right = (
        [(xm, X_HEIGHT), (xm, y_wl_arch)]
        + superellipse_arc_points((xm + x1) * 0.5, y_wl_arch, w_l_rx, w_l_ry, 180.0, 360.0, segments=48)
        + [(x1, X_HEIGHT)]
    )
    geoms["w"] = expand_strokes([wl_left, wl_right], stroke_width)

    # x: crisp symmetrical x-height diagonals
    x0, x1, _ = x_bounds(460.0)
    _, vy_xl = diag_inset_y((x0, 0.0), (x1, X_HEIGHT), r)
    geoms["x"] = expand_strokes(
        [[(x0, X_HEIGHT - vy_xl), (x1, vy_xl)], [(x0, vy_xl), (x1, X_HEIGHT - vy_xl)]],
        stroke_width,
    )

    # y: smooth x-height U-cup + right descending hook to y=-200
    x0, x1, xm = x_bounds(480.0)
    y_l_ry = min(205.0, (x1 - x0) * 0.5)
    y_l_cup = (
        [(x0, X_HEIGHT), (x0, y_base_ov + y_l_ry)]
        + superellipse_arc_points(xm, y_base_ov + y_l_ry, (x1 - x0) * 0.5, y_l_ry, 180.0, 360.0, segments=56)
        + [(x1, X_HEIGHT)]
    )
    y_l_tail = rounded_polyline_pts(
        [(x1, X_HEIGHT), (x1, y_desc_bar), (x0 + 25.0, y_desc_bar)],
        R_LOW,
    )
    geoms["y"] = expand_strokes([y_l_cup, y_l_tail], stroke_width)

    # z: clean x-height Z
    w_lz = 440.0
    x0, x1, _ = x_bounds(w_lz)
    geoms["z"] = expand_strokes(
        [[(0.0, y_x_bar), (x1, y_x_bar), (x0, y_base_bar), (w_lz, y_base_bar)]],
        stroke_width,
    )

    # =========================================================================
    # 5. ARCHITECTURAL NUMERALS (0-9, CAP HEIGHT=700)
    # =========================================================================
    # 0: slightly narrower architectural oval than O (width=500)
    x0, x1, _ = x_bounds(500.0)
    geoms["zero"] = expand_strokes(
        [],
        stroke_width,
        closed_loops=[closed_superellipse_pts(x0, y_base_ov, x1, y_cap_ov)],
    )

    # 1: clean vertical stem + short angled top serif
    w_1 = 250.0
    x0, x1, _ = x_bounds(w_1)
    _, vy_1 = diag_inset_y((0.0, 560.0), (x1, y_cap_bar), r)
    geoms["one"] = expand_strokes(
        [[(x1, BASELINE), (x1, CAP_HEIGHT)], [(0.0, 560.0 + vy_1), (x1, y_cap_bar)]],
        stroke_width,
    )

    # 2: smooth curved upper arch + clean diagonal + flat base
    w_2 = 520.0
    x0, x1, xm = x_bounds(w_2)
    two_rx = (x1 - x0) * 0.5
    two_ry = 185.0
    two_arc = superellipse_arc_points(xm, y_cap_ov - two_ry, two_rx, two_ry, 165.0, -24.0, segments=64)
    geoms["two"] = expand_strokes(
        [two_arc + [(x0, y_base_bar)], [(0.0, y_base_bar), (w_2, y_base_bar)]],
        stroke_width,
    )

    # 3: twin smooth open bowls
    x0, x1, xm = x_bounds(510.0)
    three_ry_t = (y_cap_ov - 355.0) * 0.5
    three_ry_b = (355.0 - y_base_ov) * 0.5
    three_rx = (x1 - x0) * 0.5
    three_top = superellipse_arc_points(xm, 355.0 + three_ry_t, three_rx, three_ry_t, 150.0, -90.0, segments=56) + [(xm - 35.0, 355.0)]
    three_bot = [(xm - 35.0, 355.0)] + superellipse_arc_points(xm, y_base_ov + three_ry_b, three_rx, three_ry_b, 90.0, -150.0, segments=56)
    geoms["three"] = expand_strokes([three_top, three_bot], stroke_width)

    # 4: clean closed geometric apex + horizontal crossbar
    w_4 = 540.0
    x0, x1, _ = x_bounds(w_4)
    x_stem_4 = w_4 - 125.0
    geoms["four"] = expand_strokes(
        [
            [(x_stem_4, BASELINE), (x_stem_4, CAP_HEIGHT)],
            [(x_stem_4, y_cap_bar), (x0, 235.0), (w_4, 235.0)],
        ],
        stroke_width,
    )

    # 5: flat top bar + vertical drop + smooth lower super-elliptical bowl
    w_5 = 520.0
    x0, x1, _ = x_bounds(w_5)
    y_5_mid = 395.0
    five_cx = x0 + (x1 - x0) * 0.44
    five_rx = x1 - five_cx
    five_ry = (y_5_mid - y_base_ov) * 0.5
    five_pts = (
        [(w_5 - 16.0, y_cap_bar), (x0, y_cap_bar), (x0, y_5_mid), (five_cx, y_5_mid)]
        + superellipse_arc_points(five_cx, y_base_ov + five_ry, five_rx, five_ry, 90.0, -142.0, segments=64)
    )
    geoms["five"] = expand_strokes([five_pts], stroke_width)

    # 6: continuous curved stem wrapping into smooth bowl
    x0, x1, xm = x_bounds(520.0)
    y_6_mid = 390.0
    cy_6_bot = (y_base_ov + y_6_mid) * 0.5
    six_outer = superellipse_arc_points(xm, cy_6_bot, (x1 - x0) * 0.5, y_cap_ov - cy_6_bot, 38.0, 180.0, segments=64)
    geoms["six"] = expand_strokes(
        [six_outer],
        stroke_width,
        closed_loops=[closed_superellipse_pts(x0, y_base_ov, x1, y_6_mid)],
    )

    # 7: clean flat top bar + crisp diagonal
    w_7 = 510.0
    x0, x1, _ = x_bounds(w_7)
    _, vy_7 = diag_inset_y((135.0, 0.0), (x1, y_cap_bar), r)
    geoms["seven"] = expand_strokes([[(0.0, y_cap_bar), (x1, y_cap_bar), (135.0, vy_7)]], stroke_width)

    # 8: smooth balanced twin-loop figure-8
    x0, x1, _ = x_bounds(520.0)
    geoms["eight"] = expand_strokes(
        [],
        stroke_width,
        closed_loops=[
            closed_superellipse_pts(x0 + 18.0, 355.0 - r * 0.5, x1 - 18.0, y_cap_ov),
            closed_superellipse_pts(x0, y_base_ov, x1, 355.0 + r * 0.5),
        ],
    )

    # 9: symmetrical inversion of 6
    x0, x1, xm = x_bounds(520.0)
    y_9_mid = CAP_HEIGHT - 390.0
    cy_9_top = (y_cap_ov + y_9_mid) * 0.5
    nine_outer = superellipse_arc_points(xm, cy_9_top, (x1 - x0) * 0.5, cy_9_top - y_base_ov, 218.0, 360.0, segments=64)
    geoms["nine"] = expand_strokes(
        [nine_outer],
        stroke_width,
        closed_loops=[closed_superellipse_pts(x0, y_9_mid, x1, y_cap_ov)],
    )

    # =========================================================================
    # 6. PUNCTUATION & SYMBOLS
    # =========================================================================
    dot_sz = max(56.0, stroke_width * 1.12)
    dot_r = dot_sz * 0.5

    geoms["period"] = expand_strokes([], stroke_width, extra_polys=[rect_poly(dot_r, dot_r, dot_sz, dot_sz)])

    geoms["comma"] = expand_strokes(
        [[(dot_r + 6.0, dot_r), (dot_r - 18.0, -90.0)]],
        stroke_width * 0.85,
        extra_polys=[rect_poly(dot_r + 6.0, dot_r, dot_sz, dot_sz)],
    )

    geoms["colon"] = expand_strokes(
        [],
        stroke_width,
        extra_polys=[rect_poly(dot_r, 115.0, dot_sz, dot_sz), rect_poly(dot_r, 405.0, dot_sz, dot_sz)],
    )

    geoms["semicolon"] = expand_strokes(
        [[(dot_r + 6.0, 115.0), (dot_r - 18.0, -90.0)]],
        stroke_width * 0.85,
        extra_polys=[rect_poly(dot_r + 6.0, 405.0, dot_sz, dot_sz), rect_poly(dot_r + 6.0, 115.0, dot_sz, dot_sz)],
    )

    geoms["hyphen"] = expand_strokes([[(0.0, 300.0), (240.0, 300.0)]], stroke_width)
    geoms["endash"] = expand_strokes([[(0.0, 300.0), (360.0, 300.0)]], stroke_width)
    geoms["emdash"] = expand_strokes([[(0.0, 300.0), (520.0, 300.0)]], stroke_width)
    geoms["underscore"] = expand_strokes([[(0.0, -85.0), (480.0, -85.0)]], stroke_width)
    geoms["slash"] = expand_strokes([[(r, -40.0), (340.0 - r, 720.0)]], stroke_width)

    # ampersand '&'
    x0, x1, _ = x_bounds(540.0)
    amp_top_r = 120.0
    amp_bot_r = 155.0
    amp_cx = x0 + amp_top_r + 58.0
    amp_stroke = (
        [(x1 - 12.0, 12.0), (amp_cx - amp_top_r * 0.82, 435.0)]
        + superellipse_arc_points(amp_cx, y_cap_ov - amp_top_r, amp_top_r, amp_top_r, 195.0, 90.0, segments=36)
        + superellipse_arc_points(amp_cx, y_cap_ov - amp_top_r, amp_top_r, amp_top_r, 90.0, -28.0, segments=36)
        + [(x0 + amp_bot_r * 0.35, 310.0)]
        + superellipse_arc_points(x0 + amp_bot_r, y_base_ov + amp_bot_r, amp_bot_r, amp_bot_r, 155.0, 270.0, segments=36)
        + superellipse_arc_points(x1 - amp_bot_r - 24.0, y_base_ov + amp_bot_r, amp_bot_r, amp_bot_r, 270.0, 355.0, segments=36)
    )
    geoms["ampersand"] = expand_strokes([amp_stroke], stroke_width)

    geoms["plus"] = expand_strokes(
        [[(0.0, 350.0), (380.0, 350.0)], [(190.0, 160.0), (190.0, 540.0)]],
        stroke_width,
    )
    geoms["equal"] = expand_strokes(
        [[(0.0, 445.0), (380.0, 445.0)], [(0.0, 255.0), (380.0, 255.0)]],
        stroke_width,
    )

    geoms["exclam"] = expand_strokes(
        [[(dot_r, 175.0), (dot_r, CAP_HEIGHT)]],
        stroke_width,
        extra_polys=[rect_poly(dot_r, dot_r, dot_sz, dot_sz)],
    )

    x0, x1, xm = x_bounds(490.0)
    q_rx = (x1 - x0) * 0.5
    q_ry = 165.0
    q_pts = (
        superellipse_arc_points(xm, y_cap_ov - q_ry, q_rx, q_ry, 172.0, -70.0, segments=64)
        + [(xm, 330.0), (xm, 175.0)]
    )
    geoms["question"] = expand_strokes(
        [q_pts],
        stroke_width,
        extra_polys=[rect_poly(xm, dot_r, dot_sz, dot_sz)],
    )

    x0, x1, _ = x_bounds(210.0)
    geoms["parenleft"] = expand_strokes(
        [superellipse_arc_points(x1, 320.0, x1 - x0, 405.0, 108.0, 252.0, exp=2.2, segments=48)],
        stroke_width,
    )
    geoms["parenright"] = expand_strokes(
        [superellipse_arc_points(x0, 320.0, x1 - x0, 405.0, 72.0, -72.0, exp=2.2, segments=48)],
        stroke_width,
    )

    w_br = 200.0
    x0, x1, _ = x_bounds(w_br)
    geoms["bracketleft"] = expand_strokes(
        [[(w_br, 710.0 - r), (x0, 710.0 - r), (x0, -100.0 + r), (w_br, -100.0 + r)]],
        stroke_width,
    )
    geoms["bracketright"] = expand_strokes(
        [[(0.0, 710.0 - r), (x1, 710.0 - r), (x1, -100.0 + r), (0.0, -100.0 + r)]],
        stroke_width,
    )

    bul_r = max(46.0, stroke_width * 0.88)
    mid_r = max(32.0, stroke_width * 0.62)
    geoms["bullet"] = expand_strokes([], stroke_width, extra_polys=[circle_poly(bul_r, 340.0, bul_r)])
    geoms["periodcentered"] = expand_strokes([], stroke_width, extra_polys=[circle_poly(mid_r, 340.0, mid_r)])

    geoms["quotesingle"] = expand_strokes([[(r, 485.0), (r, CAP_HEIGHT)]], stroke_width * 0.9)
    q_dx = stroke_width * 2.1
    geoms["quotedbl"] = expand_strokes(
        [[(r, 485.0), (r, CAP_HEIGHT)], [(r + q_dx, 485.0), (r + q_dx, CAP_HEIGHT)]],
        stroke_width * 0.9,
    )

    # percent '%'
    w_pct = 620.0
    pct_sw = stroke_width * 0.72
    pct_ring_geoms = expand_strokes(
        [],
        pct_sw,
        closed_loops=[
            closed_superellipse_pts(pct_sw * 0.5, 485.0, 210.0, 690.0),
            closed_superellipse_pts(w_pct - 210.0, 10.0, w_pct - pct_sw * 0.5, 215.0),
        ],
    )
    pct_slash = expand_strokes([[(120.0, 15.0), (w_pct - 120.0, 685.0)]], stroke_width * 0.92)
    geoms["percent"] = unary_union([pct_ring_geoms, pct_slash])

    # multiply '×'
    x0, x1, _ = x_bounds(380.0)
    geoms["multiply"] = expand_strokes(
        [[(x0, 190.0), (x1, 510.0)], [(x0, 510.0), (x1, 190.0)]],
        stroke_width,
    )

    return geoms


def build_kerning_pairs(glyphs: dict[str, object]) -> dict[Tuple[str, str], int]:
    """Return optical format-0 kerning pairs filtered to glyphs present in the font."""
    raw_pairs: dict[Tuple[str, str], int] = {
        ("A", "V"): -58,
        ("V", "A"): -58,
        ("A", "W"): -46,
        ("W", "A"): -46,
        ("A", "Y"): -62,
        ("Y", "A"): -62,
        ("A", "T"): -52,
        ("T", "A"): -52,
        ("F", "A"): -45,
        ("L", "T"): -48,
        ("L", "Y"): -52,
        ("P", "A"): -48,
        ("T", "o"): -45,
        ("T", "e"): -45,
        ("T", "a"): -42,
        ("T", "r"): -32,
        ("Y", "o"): -48,
        ("Y", "e"): -48,
        ("Y", "a"): -45,
        ("V", "a"): -42,
        ("V", "e"): -44,
        ("V", "o"): -44,
        ("W", "a"): -34,
        ("W", "e"): -36,
        ("W", "o"): -36,
        ("A", "v"): -38,
        ("A", "w"): -32,
        ("A", "y"): -40,
        ("F", "e"): -28,
        ("F", "o"): -28,
    }
    return {
        (l, r): val
        for (l, r), val in raw_pairs.items()
        if l in glyphs and r in glyphs
    }


def build_font(stroke_width: float, tracking: int, out_ttf: Path) -> Path:
    """Compile onyx_display.ttf with TrueType tables + kern subtable and validate it."""
    geoms = build_glyph_geometries(stroke_width)

    glyphs: dict[str, object] = {}
    metrics: dict[str, Tuple[int, int]] = {}

    notdef_glyph, notdef_adv, notdef_lsb = build_notdef_glyph(stroke_width)
    glyphs[".notdef"] = notdef_glyph
    metrics[".notdef"] = (notdef_adv, notdef_lsb)

    space_pen = TTGlyphPen(None)
    glyphs["space"] = space_pen.glyph()
    metrics["space"] = (max(180, 210 + tracking), 0)

    lsb = int(round(tracking * 0.5))
    for gname, geom in geoms.items():
        if geom.is_empty:
            pen = TTGlyphPen(None)
            glyphs[gname] = pen.glyph()
            metrics[gname] = (max(200, tracking), 0)
            continue
        minx, _, maxx, _ = geom.bounds
        ink_w = maxx - minx
        shifted = translate(geom, xoff=float(lsb) - minx, yoff=0.0)
        pen = TTGlyphPen(None)
        draw_geometry_to_pen(shifted, pen)
        glyphs[gname] = pen.glyph()
        advance_w = int(round(ink_w + tracking))
        metrics[gname] = (max(advance_w, lsb + 10), lsb)

    glyph_order = [".notdef", "space"] + list(geoms.keys())

    # True uppercase A-Z AND true lowercase a-z
    cmap: dict[int, str] = {ord(" "): "space"}
    for idx in range(26):
        upper_ch = chr(ord("A") + idx)
        lower_ch = chr(ord("a") + idx)
        cmap[ord(upper_ch)] = upper_ch
        cmap[ord(lower_ch)] = lower_ch

    digit_names = [
        "zero",
        "one",
        "two",
        "three",
        "four",
        "five",
        "six",
        "seven",
        "eight",
        "nine",
    ]
    for idx, gname in enumerate(digit_names):
        cmap[ord("0") + idx] = gname

    punct_map = {
        ".": "period",
        ",": "comma",
        ":": "colon",
        ";": "semicolon",
        "-": "hyphen",
        "\u2013": "endash",
        "\u2014": "emdash",
        "_": "underscore",
        "/": "slash",
        "&": "ampersand",
        "+": "plus",
        "=": "equal",
        "!": "exclam",
        "?": "question",
        "(": "parenleft",
        ")": "parenright",
        "[": "bracketleft",
        "]": "bracketright",
        "\u2022": "bullet",
        "\u00b7": "periodcentered",
        "'": "quotesingle",
        '"': "quotedbl",
        "%": "percent",
        "\u00d7": "multiply",
    }
    for ch, gname in punct_map.items():
        cmap[ord(ch)] = gname

    fb = FontBuilder(UPM, isTTF=True)
    fb.setupGlyphOrder(glyph_order)
    fb.setupCharacterMap(cmap)
    fb.setupGlyf(glyphs)
    fb.setupHorizontalMetrics(metrics)
    fb.setupHorizontalHeader(ascent=ASCENDER, descent=DESCENDER)
    fb.setupNameTable(
        {
            "familyName": "Onyx Display",
            "styleName": "Regular",
            "copyright": "Copyright (c) Onyx Player. Original open-source geometric display typeface.",
        }
    )
    fb.setupOS2(
        sTypoAscender=ASCENDER,
        sTypoDescender=DESCENDER,
        sTypoLineGap=0,
        usWinAscent=ASCENDER,
        usWinDescent=abs(DESCENDER),
        sxHeight=int(X_HEIGHT),
        sCapHeight=int(CAP_HEIGHT),
    )
    fb.setupPost()

    # Optical Kerning Table (kern format 0)
    kern_pairs = build_kerning_pairs(glyphs)
    if kern_pairs:
        kern_table = newTable("kern")
        kern_table.version = 0
        subtable = KernTable_format_0(apple=False)
        subtable.version = 0
        subtable.coverage = 1
        subtable.kernTable = kern_pairs
        kern_table.kernTables = [subtable]
        fb.font["kern"] = kern_table

    out_ttf.parent.mkdir(parents=True, exist_ok=True)
    fb.save(str(out_ttf))

    # Immediate validation via both fontTools TTFont and Pillow FreeType loader
    validated_tt = TTFont(str(out_ttf))
    for required_table in ("cmap", "glyf", "hmtx", "hhea", "OS/2", "post", "name", "kern"):
        if required_table not in validated_tt:
            raise RuntimeError(f"Generated TTF missing required table: {required_table}")
    _ = validated_tt["kern"].kernTables[0].kernTable
    validated_tt.close()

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


def render_preview_png(
    ttf_path: Path,
    out_png: Path,
    *,
    theme_name: str,
    bg_hex: str,
    card_hex: str,
    border_hex: str,
    ink_hex: str,
    muted_hex: str,
    stroke_width: float,
    tracking: int,
) -> Path:
    """Render a 4-section 1440x2800 specimen sheet using the newly built onyx_display.ttf."""
    W, H = 1440, 2800
    img = Image.new("RGB", (W, H), bg_hex)
    draw = ImageDraw.Draw(img)

    f_hero = ImageFont.truetype(str(ttf_path), size=148)
    f_sub = ImageFont.truetype(str(ttf_path), size=25)
    f_label = ImageFont.truetype(str(ttf_path), size=21)
    f_alpha = ImageFont.truetype(str(ttf_path), size=76)
    f_num = ImageFont.truetype(str(ttf_path), size=62)
    f_sym = ImageFont.truetype(str(ttf_path), size=38)
    f_ui = ImageFont.truetype(str(ttf_path), size=36)
    f_footer = ImageFont.truetype(str(ttf_path), size=21)

    margin = 72

    # 1. Hero Wordmarks Card (ONYX & Onyx)
    hero_top, hero_bot = 64, 490
    draw.rounded_rectangle(
        [margin, hero_top, W - margin, hero_bot],
        radius=34,
        fill=card_hex,
        outline=border_hex,
        width=2,
    )
    draw.text((margin + 48, hero_top + 36), "HERO WORDMARKS", font=f_label, fill=muted_hex)
    draw_centered_text(draw, "ONYX", f_hero, int(W * 0.31), hero_top + 132, ink_hex)
    draw.line([(W // 2, hero_top + 118), (W // 2, hero_top + 305)], fill=border_hex, width=2)
    draw_centered_text(draw, "Onyx", f_hero, int(W * 0.69), hero_top + 132, ink_hex)
    draw_centered_text(
        draw,
        f"ONYX DISPLAY v4  \u2022  {theme_name}",
        f_sub,
        W // 2,
        hero_top + 356,
        muted_hex,
    )

    # 2. Full Uppercase Specimen Card (A-Z across 3 large rows)
    uc_top, uc_bot = 530, 1120
    draw.rounded_rectangle(
        [margin, uc_top, W - margin, uc_bot],
        radius=34,
        fill=card_hex,
        outline=border_hex,
        width=2,
    )
    draw.text((margin + 48, uc_top + 38), "UPPERCASE SPECIMEN (A\u2013Z)", font=f_label, fill=muted_hex)
    uc_rows = [
        ("A B C D E F G H I", uc_top + 132),
        ("J K L M N O P Q R", uc_top + 282),
        ("S T U V W X Y Z", uc_top + 432),
    ]
    for row_txt, row_y in uc_rows:
        draw_centered_text(draw, row_txt, f_alpha, W // 2, row_y, ink_hex)

    # 3. Full Lowercase Specimen Card (a-z across 3 large rows)
    lc_top, lc_bot = 1160, 1750
    draw.rounded_rectangle(
        [margin, lc_top, W - margin, lc_bot],
        radius=34,
        fill=card_hex,
        outline=border_hex,
        width=2,
    )
    draw.text((margin + 48, lc_top + 38), "LOWERCASE SPECIMEN (a\u2013z)", font=f_label, fill=muted_hex)
    lc_rows = [
        ("a b c d e f g h i", lc_top + 132),
        ("j k l m n o p q r", lc_top + 282),
        ("s t u v w x y z", lc_top + 432),
    ]
    for row_txt, row_y in lc_rows:
        draw_centered_text(draw, row_txt, f_alpha, W // 2, row_y, ink_hex)

    # 4. Numerals, Punctuation & Real Onyx UI Card
    ui_top, ui_bot = 1790, 2680
    draw.rounded_rectangle(
        [margin, ui_top, W - margin, ui_bot],
        radius=34,
        fill=card_hex,
        outline=border_hex,
        width=2,
    )
    draw.text((margin + 48, ui_top + 38), "NUMERALS, SYMBOLS & ONYX UI", font=f_label, fill=muted_hex)
    draw_centered_text(draw, "0 1 2 3 4 5 6 7 8 9", f_num, W // 2, ui_top + 106, ink_hex)
    draw_centered_text(
        draw,
        ". , : ; - \u2013 \u2014 _ / & + = ! ? ( ) [ ] \u2022 \u00b7 ' \" % \u00d7",
        f_sym,
        W // 2,
        ui_top + 216,
        muted_hex,
    )

    ui_samples = [
        "Device Folders",
        "Player & Gestures",
        "Background & PiP",
        "Settings \u2022 Subtitles \u2022 About",
        "1.5x \u2022 4K HDR \u2022 01:42:08",
        "PINNED \u2022 PRIVATE VAULT",
    ]
    y_cursor = ui_top + 314
    for sample_text in ui_samples:
        row_h = 74
        draw.rounded_rectangle(
            [margin + 44, y_cursor, W - margin - 44, y_cursor + row_h],
            radius=18,
            fill=bg_hex,
            outline=border_hex,
            width=2,
        )
        bbox = draw.textbbox((0, 0), sample_text, font=f_ui)
        th = bbox[3] - bbox[1]
        text_y = y_cursor + (row_h - th) // 2 - bbox[1]
        draw.text((margin + 76, text_y), sample_text, font=f_ui, fill=ink_hex)
        y_cursor += row_h + 14

    # Footer
    footer_text = f"STROKE WIDTH: {stroke_width:.1f}   \u2022   TRACKING: {tracking}   \u2022   UPM: {UPM}"
    draw_centered_text(draw, footer_text, f_footer, W // 2, H - 80, muted_hex)

    out_png.parent.mkdir(parents=True, exist_ok=True)
    img.save(str(out_png), format="PNG")
    return out_png


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Build Onyx Display v4 (onyx_display.ttf) and dark/cream preview PNGs."
    )
    parser.add_argument(
        "--stroke-width",
        type=float,
        default=62.0,
        help="Monoline stroke width on a 1000 UPM grid (default: 62.0)",
    )
    parser.add_argument(
        "--tracking",
        type=int,
        default=64,
        help="Total horizontal sidebearing/tracking units per glyph (default: 64)",
    )
    parser.add_argument(
        "--out-dir",
        type=str,
        default="tools/font_foundry/out",
        help="Output directory for TTF and PNG previews (default: tools/font_foundry/out)",
    )
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    if args.stroke_width <= 4.0 or args.stroke_width >= 180.0:
        raise ValueError(f"--stroke-width must be within (4, 180), got {args.stroke_width}")

    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)

    ttf_path = build_font(
        stroke_width=args.stroke_width,
        tracking=args.tracking,
        out_ttf=out_dir / "onyx_display.ttf",
    )
    dark_png = render_preview_png(
        ttf_path=ttf_path,
        out_png=out_dir / "preview_oled_dark.png",
        theme_name="OLED DARK",
        bg_hex="#000000",
        card_hex="#121212",
        border_hex="#262626",
        ink_hex="#F5F5F5",
        muted_hex="#9A9A9A",
        stroke_width=args.stroke_width,
        tracking=args.tracking,
    )
    cream_png = render_preview_png(
        ttf_path=ttf_path,
        out_png=out_dir / "preview_warm_cream.png",
        theme_name="WARM CREAM",
        bg_hex="#EFE7DA",
        card_hex="#FAF7F2",
        border_hex="#DFD5C5",
        ink_hex="#1C1A17",
        muted_hex="#6B645B",
        stroke_width=args.stroke_width,
        tracking=args.tracking,
    )

    print(f"Built font:   {ttf_path} ({ttf_path.stat().st_size} bytes)")
    print(f"Dark preview: {dark_png} ({dark_png.stat().st_size} bytes)")
    print(f"Cream preview:{cream_png} ({cream_png.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
