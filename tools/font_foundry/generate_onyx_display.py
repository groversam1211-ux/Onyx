#!/usr/bin/env python3
"""
Onyx Display — Standalone Geometric Display Typeface Generator

Constructs an original 1000-UPM unicase TrueType typeface (`onyx_display.ttf`)
from mathematical centerline strokes expanded with Shapely and compiled with
fontTools, then renders OLED Dark and Warm Cream specimen PNGs directly from
the freshly generated font binary.
"""

from __future__ import annotations

import argparse
import math
from pathlib import Path
from typing import Iterable, List, Sequence, Tuple

from PIL import Image, ImageDraw, ImageFont
from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont
from shapely.geometry import LineString, MultiPolygon, Point, Polygon
from shapely.geometry.polygon import orient
from shapely.ops import unary_union

UPM = 1000
CAP_HEIGHT = 700.0
BASELINE = 0.0
ASCENT = 850
DESCENT = -150
ARC_SEGS = 28  # >= 24 segments per quarter-turn for smooth circular/capsule arcs

Pt = Tuple[float, float]


def arc_points(
    cx: float,
    cy: float,
    rx: float,
    ry: float,
    start_deg: float,
    end_deg: float,
    segments: int = ARC_SEGS,
) -> List[Pt]:
    """Sample an elliptical/circular arc cleanly from start_deg to end_deg."""
    steps = max(24, segments)
    pts: List[Pt] = []
    for i in range(steps + 1):
        t = i / steps
        ang = math.radians(start_deg + (end_deg - start_deg) * t)
        pts.append((cx + rx * math.cos(ang), cy + ry * math.sin(ang)))
    return pts


def closed_ellipse_pts(
    x0: float,
    y0: float,
    x1: float,
    y1: float,
    segments: int = 96,
) -> List[Pt]:
    """
    Build a smooth continuous ellipse centerline loop (>= 72 segments) with
    zero flat vertical sides.
    """
    steps = max(72, segments)
    cx = (x0 + x1) * 0.5
    cy = (y0 + y1) * 0.5
    rx = max(1.0, (x1 - x0) * 0.5)
    ry = max(1.0, (y1 - y0) * 0.5)
    pts: List[Pt] = []
    for i in range(steps + 1):
        ang = (2.0 * math.pi * i) / steps
        pts.append((cx + rx * math.cos(ang), cy + ry * math.sin(ang)))
    return pts


def dedup_points(pts: Sequence[Pt], eps: float = 1e-4) -> List[Pt]:
    out: List[Pt] = []
    for p in pts:
        if not out or math.hypot(p[0] - out[-1][0], p[1] - out[-1][1]) > eps:
            out.append(p)
    return out


def expand_strokes(
    strokes: Sequence[Sequence[Pt]],
    stroke_width: float,
    dots: Sequence[Tuple[float, float, float]] = (),
):
    """
    Expand centerline strokes with Shapely round caps/joins and optional
    circular dot primitives, then merge all geometry via unary_union.
    """
    half_w = stroke_width / 2.0
    geoms = []
    for raw_pts in strokes:
        pts = dedup_points(raw_pts)
        if len(pts) < 2:
            continue
        poly = LineString(pts).buffer(
            half_w,
            cap_style=1,
            join_style=1,
            quad_segs=16,
        )
        if not poly.is_empty:
            geoms.append(poly)
    for cx, cy, rad in dots:
        dot_poly = Point(cx, cy).buffer(rad, quad_segs=16)
        if not dot_poly.is_empty:
            geoms.append(dot_poly)
    if not geoms:
        return Polygon()
    merged = unary_union(geoms)
    return merged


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


def shift_geometry_x(geom, dx: float):
    """Translate all coordinates of a Polygon/MultiPolygon along X."""
    from shapely.affinity import translate

    if geom.is_empty:
        return geom
    return translate(geom, xoff=dx, yoff=0.0)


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
    Enforce TrueType winding (clockwise outer, counter-clockwise holes)
    and draw integer-rounded contours into TTGlyphPen.
    """
    for poly in iter_polygons(geom):
        oriented = orient(poly, sign=-1.0)
        rings = [oriented.exterior] + list(oriented.interiors)
        for ring in rings:
            pts = ring_to_int_points(ring.coords)
            if len(pts) < 3:
                continue
            pen.moveTo(pts[0])
            for pt in pts[1:]:
                pen.lineTo(pt)
            pen.closePath()


def build_notdef_glyph(stroke_width: float) -> Tuple[object, int, int]:
    """Build a simple valid hollow rectangle .notdef glyph."""
    w = 560.0
    t = max(44.0, stroke_width)
    outer = [(0.0, 0.0), (0.0, CAP_HEIGHT), (w, CAP_HEIGHT), (w, 0.0)]
    inner = [(t, t), (w - t, t), (w - t, CAP_HEIGHT - t), (t, CAP_HEIGHT - t)]
    poly = orient(Polygon(outer, [inner]), sign=-1.0)
    lsb = 60
    shifted = shift_geometry_x(poly, float(lsb))
    pen = TTGlyphPen(None)
    draw_geometry_to_pen(shifted, pen)
    return pen.glyph(), int(round(w + lsb * 2)), lsb


def build_glyph_geometries(stroke_width: float) -> dict[str, object]:
    """Construct Shapely geometry for every glyph in the Onyx Display character set."""
    r = stroke_width * 0.5
    y0 = r
    y1 = CAP_HEIGHT - r
    ym = CAP_HEIGHT * 0.5
    gap = max(stroke_width * 1.1, 24.0)

    def x_bounds(w: float) -> Tuple[float, float, float]:
        x0 = r
        x1 = max(r + 20.0, w - r)
        xm = w * 0.5
        return x0, x1, xm

    geoms: dict[str, object] = {}

    # ── ONYX WORDMARK HERO LETTERS ────────────────────────────────────────────
    # O: true smooth wide circular/elliptical ring (width=680, height=700, zero flat sides)
    x0, x1, xm = x_bounds(680.0)
    geoms["O"] = expand_strokes([closed_ellipse_pts(x0, y0, x1, y1, segments=96)], stroke_width)

    # N: pure half-circle arch (radius = arch_width / 2) transitioning seamlessly into vertical legs
    x0, x1, xm = x_bounds(600.0)
    ar_n = (x1 - x0) * 0.5
    n_pts = (
        [(x0, y0), (x0, y1 - ar_n)]
        + arc_points(xm, y1 - ar_n, ar_n, ar_n, 180.0, 0.0, segments=48)
        + [(x1, y0)]
    )
    geoms["N"] = expand_strokes([n_pts], stroke_width)

    # M: pure double half-circle arches matching N
    x0, x1, xm = x_bounds(680.0)
    ar_m = (xm - x0) * 0.5
    m_left = (
        [(x0, y0), (x0, y1 - ar_m)]
        + arc_points((x0 + xm) * 0.5, y1 - ar_m, ar_m, ar_m, 180.0, 0.0, segments=48)
        + [(xm, y0)]
    )
    m_right = (
        [(xm, y0), (xm, y1 - ar_m)]
        + arc_points((xm + x1) * 0.5, y1 - ar_m, ar_m, ar_m, 180.0, 0.0, segments=48)
        + [(x1, y0)]
    )
    geoms["M"] = expand_strokes([m_left, m_right], stroke_width)

    # W: pure double half-circle arches matching U
    x0, x1, xm = x_bounds(680.0)
    ar_w = (xm - x0) * 0.5
    w_left = (
        [(x0, y1), (x0, y0 + ar_w)]
        + arc_points((x0 + xm) * 0.5, y0 + ar_w, ar_w, ar_w, 180.0, 360.0, segments=48)
        + [(xm, y1)]
    )
    w_right = (
        [(xm, y1), (xm, y0 + ar_w)]
        + arc_points((xm + x1) * 0.5, y0 + ar_w, ar_w, ar_w, 180.0, 360.0, segments=48)
        + [(x1, y1)]
    )
    geoms["W"] = expand_strokes([w_left, w_right], stroke_width)

    # Y: wide semicircular U-shaped chalice cup (y=315..700, width=640) on centered stem (y=0..315)
    x0, x1, xm = x_bounds(640.0)
    y_bowl = 315.0
    ar_y = (x1 - x0) * 0.5
    y_cup = (
        [(x0, y1), (x0, y_bowl + ar_y)]
        + arc_points(xm, y_bowl + ar_y, ar_y, ar_y, 180.0, 360.0, segments=48)
        + [(x1, y1)]
    )
    geoms["Y"] = expand_strokes([y_cup, [(xm, y_bowl), (xm, y0)]], stroke_width)

    # X: wide symmetrical geometric diagonals (width=640, height=700)
    x0, x1, xm = x_bounds(640.0)
    geoms["X"] = expand_strokes(
        [[(x0, y1), (x1, y0)], [(x0, y0), (x1, y1)]],
        stroke_width,
    )

    # ── RESTRAINED SIGNATURE "ONYX CUT" LETTERS (ONLY E & A) ──────────────────
    # E: three clean parallel horizontal bars (no vertical spine; middle bar 78% width, left-aligned)
    x0, x1, xm = x_bounds(560.0)
    e_mid_end = x0 + (x1 - x0) * 0.78
    geoms["E"] = expand_strokes(
        [
            [(x0, y1), (x1, y1)],
            [(x0, ym), (e_mid_end, ym)],
            [(x0, y0), (x1, y0)],
        ],
        stroke_width,
    )

    # A: sharp apex (width=640) with sleek floating horizontal crossbar centered in lower half (y=230)
    x0, x1, xm = x_bounds(640.0)
    y_a_bar = 230.0
    t_a = (y_a_bar - y0) / (y1 - y0)
    x_a_left_leg = x0 + t_a * (xm - x0)
    x_a_right_leg = x1 - t_a * (x1 - xm)
    a_inset = stroke_width + gap * 0.85
    a_bar_l = min(xm - 24.0, x_a_left_leg + a_inset)
    a_bar_r = max(xm + 24.0, x_a_right_leg - a_inset)
    geoms["A"] = expand_strokes(
        [
            [(x0, y0), (xm, y1), (x1, y0)],
            [(a_bar_l, y_a_bar), (a_bar_r, y_a_bar)],
        ],
        stroke_width,
    )

    # ── CLOSED-STEM ARCHITECTURAL LETTERS (D, B, P, R, F, K) ──────────────────
    # D: closed vertical left stem connected seamlessly to smooth semicircular right curve
    x0, x1, xm = x_bounds(600.0)
    ar_d = min((y1 - y0) * 0.5, (x1 - x0) * 0.68)
    x_d_cx = max(x0 + 20.0, x1 - ar_d)
    d_outline = (
        [(x0, y1), (x_d_cx, y1)]
        + arc_points(x_d_cx, ym, ar_d, (y1 - y0) * 0.5, 90.0, -90.0, segments=56)
        + [(x0, y0)]
    )
    geoms["D"] = expand_strokes([[(x0, y0), (x0, y1)], d_outline], stroke_width)

    # P: closed vertical left stem with smooth semicircular upper bowl
    x0, x1, xm = x_bounds(570.0)
    y_p_mid = 335.0
    ar_p = (y1 - y_p_mid) * 0.5
    x_p_cx = max(x0 + 20.0, x1 - ar_p)
    p_bowl = (
        [(x0, y1), (x_p_cx, y1)]
        + arc_points(x_p_cx, y_p_mid + ar_p, ar_p, ar_p, 90.0, -90.0, segments=48)
        + [(x0, y_p_mid)]
    )
    geoms["P"] = expand_strokes([[(x0, y0), (x0, y1)], p_bowl], stroke_width)

    # R: closed vertical left stem, smooth semicircular upper bowl, leg meeting bowl cleanly at mid-height
    x0, x1, xm = x_bounds(590.0)
    y_r_mid = 340.0
    ar_r = (y1 - y_r_mid) * 0.5
    x_r_cx = max(x0 + 20.0, x1 - ar_r)
    r_bowl = (
        [(x0, y1), (x_r_cx, y1)]
        + arc_points(x_r_cx, y_r_mid + ar_r, ar_r, ar_r, 90.0, -90.0, segments=48)
        + [(x0, y_r_mid)]
    )
    leg_start_x = min(x_r_cx, x0 + (x1 - x0) * 0.50)
    geoms["R"] = expand_strokes(
        [[(x0, y0), (x0, y1)], r_bowl, [(leg_start_x, y_r_mid), (x1, y0)]],
        stroke_width,
    )

    # B: closed vertical left stem with smooth upper & lower semicircular bowls
    x0, x1, xm = x_bounds(580.0)
    x_top_right = x1 - 24.0
    ar_b_top = (y1 - ym) * 0.5
    ar_b_bot = (ym - y0) * 0.5
    x_b_top_cx = max(x0 + 20.0, x_top_right - ar_b_top)
    x_b_bot_cx = max(x0 + 20.0, x1 - ar_b_bot)
    b_top = (
        [(x0, y1), (x_b_top_cx, y1)]
        + arc_points(x_b_top_cx, ym + ar_b_top, ar_b_top, ar_b_top, 90.0, -90.0, segments=48)
        + [(x0, ym)]
    )
    b_bot = (
        [(x0, ym), (x_b_bot_cx, ym)]
        + arc_points(x_b_bot_cx, y0 + ar_b_bot, ar_b_bot, ar_b_bot, 90.0, -90.0, segments=48)
        + [(x0, y0)]
    )
    geoms["B"] = expand_strokes([[(x0, y0), (x0, y1)], b_top, b_bot], stroke_width)

    # F: connected vertical left stem with top bar and slightly shorter middle bar
    x0, x1, xm = x_bounds(550.0)
    f_mid_end = x0 + (x1 - x0) * 0.78
    geoms["F"] = expand_strokes(
        [
            [(x0, y0), (x0, y1)],
            [(x0, y1), (x1, y1)],
            [(x0, ym + 10.0), (f_mid_end, ym + 10.0)],
        ],
        stroke_width,
    )

    # K: connected vertical left stem with crisp upper and lower diagonals meeting at the stem
    x0, x1, xm = x_bounds(570.0)
    geoms["K"] = expand_strokes(
        [[(x0, y0), (x0, y1)], [(x1, y1), (x0, ym), (x1, y0)]],
        stroke_width,
    )

    # ── CIRCULAR ARCS & REMAINING GEOMETRIC LETTERS ───────────────────────────
    # C: smooth open circular/elliptical arc matching O (~75 deg opening on the right)
    x0, x1, xm = x_bounds(680.0)
    rx_cg = (x1 - x0) * 0.5
    ry_cg = (y1 - y0) * 0.5
    c_pts = arc_points(xm, ym, rx_cg, ry_cg, 37.5, 322.5, segments=80)
    geoms["C"] = expand_strokes([c_pts], stroke_width)

    # G: smooth open circular arc matching O with crisp horizontal inward shelf at mid-height
    g_pts = arc_points(xm, ym, rx_cg, ry_cg, 37.5, 360.0, segments=84) + [(xm + 20.0, ym)]
    geoms["G"] = expand_strokes([g_pts], stroke_width)

    # Q: smooth circular/elliptical O + clean short diagonal tail at bottom-right
    x0, x1, xm = x_bounds(680.0)
    q_tail = [(xm + 125.0, y0 + 185.0), (x1 - 12.0, y0 - 12.0)]
    geoms["Q"] = expand_strokes(
        [closed_ellipse_pts(x0, y0, x1, y1, segments=96), q_tail],
        stroke_width,
    )

    # U: pure half-circle arch matching N inverted
    x0, x1, xm = x_bounds(600.0)
    ar_u = (x1 - x0) * 0.5
    u_pts = (
        [(x0, y1), (x0, y0 + ar_u)]
        + arc_points(xm, y0 + ar_u, ar_u, ar_u, 180.0, 360.0, segments=48)
        + [(x1, y1)]
    )
    geoms["U"] = expand_strokes([u_pts], stroke_width)

    # J: straight vertical right stem transitioning seamlessly into pure half-circle hook
    x0, x1, xm = x_bounds(500.0)
    ar_j = (x1 - x0) * 0.5
    j_pts = (
        [(x1, y1), (x1, y0 + ar_j)]
        + arc_points(xm, y0 + ar_j, ar_j, ar_j, 0.0, -180.0, segments=48)
    )
    geoms["J"] = expand_strokes([j_pts], stroke_width)

    # S: smooth twin circular-arc S-curve (flowing geometric monoline S, zero boxy corners)
    x0, x1, xm = x_bounds(560.0)
    rx_s = (x1 - x0) * 0.5
    ry_s = (y1 - ym) * 0.5
    s_pts = (
        arc_points(xm, ym + ry_s, rx_s, ry_s, 28.0, 270.0, segments=64)
        + arc_points(xm, ym - ry_s, rx_s, ry_s, 90.0, -152.0, segments=64)
    )
    geoms["S"] = expand_strokes([s_pts], stroke_width)

    # H, I, L, T, V, Z
    x0, x1, xm = x_bounds(580.0)
    geoms["H"] = expand_strokes(
        [[(x0, y0), (x0, y1)], [(x1, y0), (x1, y1)], [(x0, ym), (x1, ym)]],
        stroke_width,
    )

    geoms["I"] = expand_strokes([[(r, y0), (r, y1)]], stroke_width)

    x0, x1, xm = x_bounds(520.0)
    geoms["L"] = expand_strokes([[(x0, y1), (x0, y0), (x1, y0)]], stroke_width)

    x0, x1, xm = x_bounds(580.0)
    geoms["T"] = expand_strokes([[(x0, y1), (x1, y1)], [(xm, y1), (xm, y0)]], stroke_width)

    x0, x1, xm = x_bounds(600.0)
    geoms["V"] = expand_strokes([[(x0, y1), (xm, y0), (x1, y1)]], stroke_width)

    x0, x1, xm = x_bounds(580.0)
    geoms["Z"] = expand_strokes([[(x0, y1), (x1, y1), (x0, y0), (x1, y0)]], stroke_width)

    # ── DIGITS 0–9 ────────────────────────────────────────────────────────────
    # 0: smooth wide circular/elliptical ring matching O (width=680, height=700)
    x0, x1, xm = x_bounds(680.0)
    geoms["zero"] = expand_strokes([closed_ellipse_pts(x0, y0, x1, y1, segments=96)], stroke_width)

    # 1: crisp architectural flag + vertical column
    x0, x1, xm = x_bounds(270.0)
    geoms["one"] = expand_strokes(
        [[(x0, y1 - 105.0), (x1, y1), (x1, y0)]],
        stroke_width,
    )

    # 2: smooth circular upper arch + flowing diagonal + flat base
    x0, x1, xm = x_bounds(560.0)
    ar_2 = (x1 - x0) * 0.5
    two_pts = (
        arc_points(xm, y1 - ar_2, ar_2, ar_2, 168.0, -32.0, segments=52)
        + [(x0, y0), (x1, y0)]
    )
    geoms["two"] = expand_strokes([two_pts], stroke_width)

    # 3: twin smooth circular right-facing loops
    x0, x1, xm = x_bounds(540.0)
    ry_3 = (y1 - ym) * 0.5
    rx_3 = (x1 - x0) * 0.5
    three_top = arc_points(xm, ym + ry_3, rx_3, ry_3, 148.0, -90.0, segments=48) + [(xm - 35.0, ym)]
    three_bot = [(xm - 35.0, ym)] + arc_points(xm, ym - ry_3, rx_3, ry_3, 90.0, -148.0, segments=48)
    geoms["three"] = expand_strokes([three_top, three_bot], stroke_width)

    # 4: geometric architectural open 4
    x0, x1, xm = x_bounds(570.0)
    x_stem_4 = x1 - 125.0
    y_bar_4 = 240.0
    geoms["four"] = expand_strokes(
        [
            [(x_stem_4, y0), (x_stem_4, y1)],
            [(x_stem_4, y1), (x0, y_bar_4), (x1, y_bar_4)],
        ],
        stroke_width,
    )

    # 5: clean angular top + smooth semicircular lower bowl
    x0, x1, xm = x_bounds(560.0)
    y_5_mid = 395.0
    ry_5 = (y_5_mid - y0) * 0.5
    rx_5 = (x1 - x0) * 0.55
    five_pts = (
        [(x1, y1), (x0, y1), (x0, y_5_mid), (x1 - rx_5, y_5_mid)]
        + arc_points(x1 - rx_5, y0 + ry_5, rx_5, ry_5, 90.0, -130.0, segments=52)
    )
    geoms["five"] = expand_strokes([five_pts], stroke_width)

    # 6: smooth tangent-continuous elliptical spine + closed lower bowl
    x0, x1, xm = x_bounds(560.0)
    rx_6 = (x1 - x0) * 0.5
    y_6_mid = 390.0
    cy_6_bot = (y0 + y_6_mid) * 0.5
    six_outer = arc_points(xm, cy_6_bot, rx_6, y1 - cy_6_bot, 35.0, 180.0, segments=64)
    six_bowl = closed_ellipse_pts(x0, y0, x1, y_6_mid, segments=72)
    geoms["six"] = expand_strokes([six_outer, six_bowl], stroke_width)

    # 7: horizontal top bar + clean straight diagonal
    x0, x1, xm = x_bounds(550.0)
    geoms["seven"] = expand_strokes([[(x0, y1), (x1, y1), (x0 + 115.0, y0)]], stroke_width)

    # 8: stacked smooth elliptical bowls seamlessly unioned
    x0, x1, xm = x_bounds(560.0)
    eight_top = closed_ellipse_pts(x0 + 20.0, ym, x1 - 20.0, y1, segments=72)
    eight_bot = closed_ellipse_pts(x0, y0, x1, ym, segments=72)
    geoms["eight"] = expand_strokes([eight_top, eight_bot], stroke_width)

    # 9: symmetrical inversion of 6
    x0, x1, xm = x_bounds(560.0)
    rx_9 = (x1 - x0) * 0.5
    y_9_mid = CAP_HEIGHT - 390.0
    cy_9_top = (y1 + y_9_mid) * 0.5
    nine_outer = arc_points(xm, cy_9_top, rx_9, cy_9_top - y0, 215.0, 360.0, segments=64)
    nine_bowl = closed_ellipse_pts(x0, y_9_mid, x1, y1, segments=72)
    geoms["nine"] = expand_strokes([nine_outer, nine_bowl], stroke_width)

    # ── UI PUNCTUATION & SYMBOLS ──────────────────────────────────────────────
    dot_r = max(32.0, stroke_width * 0.68)

    # period '.'
    geoms["period"] = expand_strokes([], stroke_width, dots=[(dot_r, dot_r, dot_r)])

    # comma ','
    geoms["comma"] = expand_strokes(
        [[(dot_r + 4.0, dot_r + 10.0), (dot_r - 18.0, -75.0)]],
        stroke_width * 0.85,
        dots=[(dot_r + 4.0, dot_r + 10.0, dot_r)],
    )

    # colon ':'
    geoms["colon"] = expand_strokes(
        [],
        stroke_width,
        dots=[(dot_r, 130.0, dot_r), (dot_r, 450.0, dot_r)],
    )

    # semicolon ';'
    geoms["semicolon"] = expand_strokes(
        [[(dot_r + 4.0, 130.0), (dot_r - 18.0, -75.0)]],
        stroke_width * 0.85,
        dots=[(dot_r + 4.0, 450.0, dot_r), (dot_r + 4.0, 130.0, dot_r)],
    )

    # hyphen '-', en dash '–', em dash '—', underscore '_'
    x0, x1, _ = x_bounds(260.0)
    geoms["hyphen"] = expand_strokes([[(x0, ym), (x1, ym)]], stroke_width)

    x0, x1, _ = x_bounds(380.0)
    geoms["endash"] = expand_strokes([[(x0, ym), (x1, ym)]], stroke_width)

    x0, x1, _ = x_bounds(540.0)
    geoms["emdash"] = expand_strokes([[(x0, ym), (x1, ym)]], stroke_width)

    x0, x1, _ = x_bounds(520.0)
    geoms["underscore"] = expand_strokes([[(x0, -65.0), (x1, -65.0)]], stroke_width)

    # slash '/'
    x0, x1, _ = x_bounds(340.0)
    geoms["slash"] = expand_strokes([[(x0, -35.0), (x1, 735.0)]], stroke_width)

    # ampersand '&': geometric open loop + diagonal cross
    x0, x1, xm = x_bounds(580.0)
    amp_top_r = min(115.0, (x1 - x0) * 0.25, (y1 - ym) * 0.38)
    amp_bot_r = min(155.0, (x1 - x0) * 0.34, (ym - y0) * 0.45)
    amp_cx = x0 + amp_top_r + 75.0
    amp_stroke = (
        [(x1 - 15.0, y0)]
        + [(amp_cx - amp_top_r * 0.85, ym + 85.0)]
        + arc_points(amp_cx, y1 - amp_top_r, amp_top_r, amp_top_r, 195.0, 90.0)
        + arc_points(amp_cx, y1 - amp_top_r, amp_top_r, amp_top_r, 90.0, -30.0)
        + [(x0 + amp_bot_r * 0.35, ym - 35.0)]
        + arc_points(x0 + amp_bot_r, y0 + amp_bot_r, amp_bot_r, amp_bot_r, 155.0, 270.0)
        + arc_points(x1 - amp_bot_r - 30.0, y0 + amp_bot_r, amp_bot_r, amp_bot_r, 270.0, 355.0)
    )
    geoms["ampersand"] = expand_strokes([amp_stroke], stroke_width)

    # plus '+' and equal '='
    x0, x1, xm = x_bounds(400.0)
    plus_half = (x1 - x0) * 0.5
    geoms["plus"] = expand_strokes(
        [[(x0, ym), (x1, ym)], [(xm, ym - plus_half), (xm, ym + plus_half)]],
        stroke_width,
    )
    geoms["equal"] = expand_strokes(
        [[(x0, ym + 95.0), (x1, ym + 95.0)], [(x0, ym - 95.0), (x1, ym - 95.0)]],
        stroke_width,
    )

    # exclam '!'
    ex_x = max(dot_r, r)
    geoms["exclam"] = expand_strokes(
        [[(ex_x, 200.0), (ex_x, y1)]],
        stroke_width,
        dots=[(ex_x, dot_r, dot_r)],
    )

    # question '?'
    x0, x1, xm = x_bounds(520.0)
    ar_q = min(145.0, (x1 - x0) * 0.42, (y1 - ym) * 0.42)
    q_mark_pts = (
        [(x0, y1 - ar_q)]
        + arc_points(x0 + ar_q, y1 - ar_q, ar_q, ar_q, 180.0, 90.0)
        + arc_points(x1 - ar_q, y1 - ar_q, ar_q, ar_q, 90.0, 0.0)
        + arc_points(x1 - ar_q, ym + ar_q * 0.6, ar_q, ar_q * 0.75, 0.0, -90.0)
        + [(xm, ym + ar_q * 0.6 - ar_q * 0.75), (xm, 200.0)]
    )
    geoms["question"] = expand_strokes(
        [q_mark_pts],
        stroke_width,
        dots=[(xm, dot_r, dot_r)],
    )

    # parens '(' ')'
    x0, x1, _ = x_bounds(220.0)
    p_rx = (x1 - x0)
    p_ry = 390.0
    geoms["parenleft"] = expand_strokes(
        [arc_points(x1, ym, p_rx, p_ry, 110.0, 250.0, segments=32)],
        stroke_width,
    )
    geoms["parenright"] = expand_strokes(
        [arc_points(x0, ym, p_rx, p_ry, 70.0, -70.0, segments=32)],
        stroke_width,
    )

    # brackets '[' ']'
    x0, x1, _ = x_bounds(210.0)
    geoms["bracketleft"] = expand_strokes(
        [[(x1, 740.0 - r), (x0, 740.0 - r), (x0, -40.0 + r), (x1, -40.0 + r)]],
        stroke_width,
    )
    geoms["bracketright"] = expand_strokes(
        [[(x0, 740.0 - r), (x1, 740.0 - r), (x1, -40.0 + r), (x0, -40.0 + r)]],
        stroke_width,
    )

    # bullet '•' and periodcentered '·'
    bul_r = max(44.0, stroke_width * 0.90)
    mid_r = max(30.0, stroke_width * 0.64)
    geoms["bullet"] = expand_strokes([], stroke_width, dots=[(bul_r, ym, bul_r)])
    geoms["periodcentered"] = expand_strokes([], stroke_width, dots=[(mid_r, ym, mid_r)])

    # quotesingle "'" and quotedbl '"'
    geoms["quotesingle"] = expand_strokes([[(r, 495.0), (r, y1)]], stroke_width * 0.9)
    q_dx = stroke_width * 2.15
    geoms["quotedbl"] = expand_strokes(
        [[(r, 495.0), (r, y1)], [(r + q_dx, 495.0), (r + q_dx, y1)]],
        stroke_width * 0.9,
    )

    return geoms


def build_font(stroke_width: float, tracking: int, out_ttf: Path) -> Path:
    """Compile onyx_display.ttf using fontTools.FontBuilder and validate it."""
    geoms = build_glyph_geometries(stroke_width)

    glyphs: dict[str, object] = {}
    metrics: dict[str, Tuple[int, int]] = {}

    notdef_glyph, notdef_adv, notdef_lsb = build_notdef_glyph(stroke_width)
    glyphs[".notdef"] = notdef_glyph
    metrics[".notdef"] = (notdef_adv, notdef_lsb)

    # Empty space glyph
    space_pen = TTGlyphPen(None)
    glyphs["space"] = space_pen.glyph()
    metrics["space"] = (max(180, 220 + tracking), 0)

    lsb = int(round(tracking * 0.5))
    for gname, geom in geoms.items():
        if geom.is_empty:
            pen = TTGlyphPen(None)
            glyphs[gname] = pen.glyph()
            metrics[gname] = (max(200, tracking), 0)
            continue
        minx, _, maxx, _ = geom.bounds
        ink_w = maxx - minx
        shifted = shift_geometry_x(geom, float(lsb) - minx)
        pen = TTGlyphPen(None)
        draw_geometry_to_pen(shifted, pen)
        glyphs[gname] = pen.glyph()
        advance_w = int(round(ink_w + tracking))
        metrics[gname] = (max(advance_w, lsb + 10), lsb)

    glyph_order = [".notdef", "space"] + list(geoms.keys())

    # Build character map: uppercase A-Z, unicase lowercase a-z -> A-Z, digits, punctuation
    cmap: dict[int, str] = {ord(" "): "space"}
    for idx in range(26):
        upper_ch = chr(ord("A") + idx)
        lower_ch = chr(ord("a") + idx)
        cmap[ord(upper_ch)] = upper_ch
        cmap[ord(lower_ch)] = upper_ch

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
    }
    for ch, gname in punct_map.items():
        cmap[ord(ch)] = gname

    fb = FontBuilder(UPM, isTTF=True)
    fb.setupGlyphOrder(glyph_order)
    fb.setupCharacterMap(cmap)
    fb.setupGlyf(glyphs)
    fb.setupHorizontalMetrics(metrics)
    fb.setupHorizontalHeader(ascent=ASCENT, descent=DESCENT)
    fb.setupNameTable(
        {
            "familyName": "Onyx Display",
            "styleName": "Regular",
            "copyright": "Copyright (c) Onyx Player. Original open-source geometric display typeface.",
        }
    )
    fb.setupOS2(
        sTypoAscender=ASCENT,
        sTypoDescender=DESCENT,
        sTypoLineGap=0,
        usWinAscent=ASCENT,
        usWinDescent=abs(DESCENT),
        sxHeight=int(CAP_HEIGHT),
        sCapHeight=int(CAP_HEIGHT),
    )
    fb.setupPost()

    out_ttf.parent.mkdir(parents=True, exist_ok=True)
    fb.save(str(out_ttf))

    # Immediate validation via both fontTools TTFont and Pillow FreeType loader
    validated_tt = TTFont(str(out_ttf))
    for required_table in ("cmap", "glyf", "hmtx", "hhea", "OS/2", "post", "name"):
        if required_table not in validated_tt:
            raise RuntimeError(f"Generated TTF missing required table: {required_table}")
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
    """Render a 1440x2400 specimen sheet using the newly built onyx_display.ttf."""
    W, H = 1440, 2400
    img = Image.new("RGB", (W, H), bg_hex)
    draw = ImageDraw.Draw(img)

    f_hero = ImageFont.truetype(str(ttf_path), size=178)
    f_sub = ImageFont.truetype(str(ttf_path), size=28)
    f_label = ImageFont.truetype(str(ttf_path), size=23)
    f_spec_lg = ImageFont.truetype(str(ttf_path), size=56)
    f_spec_md = ImageFont.truetype(str(ttf_path), size=44)
    f_spec_sm = ImageFont.truetype(str(ttf_path), size=36)
    f_ui_lg = ImageFont.truetype(str(ttf_path), size=46)
    f_ui_md = ImageFont.truetype(str(ttf_path), size=36)
    f_footer = ImageFont.truetype(str(ttf_path), size=22)

    margin = 72
    card_w = W - margin * 2

    # 1. Hero Card
    hero_top, hero_bot = 68, 470
    draw.rounded_rectangle(
        [margin, hero_top, W - margin, hero_bot],
        radius=34,
        fill=card_hex,
        outline=border_hex,
        width=2,
    )
    draw_centered_text(draw, "ONYX", f_hero, W // 2, hero_top + 78, ink_hex)
    draw_centered_text(
        draw,
        f"ONYX DISPLAY  •  {theme_name}",
        f_sub,
        W // 2,
        hero_top + 305,
        muted_hex,
    )

    # 2. Specimen Card
    spec_top, spec_bot = 514, 1300
    draw.rounded_rectangle(
        [margin, spec_top, W - margin, spec_bot],
        radius=34,
        fill=card_hex,
        outline=border_hex,
        width=2,
    )
    draw.text((margin + 52, spec_top + 42), "TYPEFACE SPECIMEN", font=f_label, fill=muted_hex)

    spec_lines = [
        ("A B C D E F G H I J K L M", f_spec_lg, ink_hex, spec_top + 116),
        ("N O P Q R S T U V W X Y Z", f_spec_lg, ink_hex, spec_top + 224),
        ("0 1 2 3 4 5 6 7 8 9", f_spec_lg, ink_hex, spec_top + 340),
        (". , : ; - \u2013 \u2014 _ / & + = ! ? ( ) [ ] \u2022 \u00b7 ' \"", f_spec_md, ink_hex, spec_top + 460),
        ("MIXED-CASE UNICASE CHECK:", f_label, muted_hex, spec_top + 575),
        ("Settings \u2022 History \u2022 Downloads", f_spec_sm, ink_hex, spec_top + 632),
    ]
    for text, font_obj, color, y_pos in spec_lines:
        draw_centered_text(draw, text, font_obj, W // 2, y_pos, color)

    # 3. Onyx App UI Header Mockups Card
    ui_top, ui_bot = 1344, 2230
    draw.rounded_rectangle(
        [margin, ui_top, W - margin, ui_bot],
        radius=34,
        fill=card_hex,
        outline=border_hex,
        width=2,
    )
    draw.text((margin + 52, ui_top + 42), "APP UI HEADER MOCKUPS", font=f_label, fill=muted_hex)

    headers = [
        ("DEVICE FOLDERS", f_ui_lg),
        ("PINNED", f_ui_md),
        ("PLAYER & GESTURES", f_ui_lg),
        ("SUBTITLES", f_ui_md),
        ("BACKGROUND & PIP", f_ui_lg),
        ("ABOUT", f_ui_md),
        ("DOWNLOAD \u2022 BACKGROUND \u2022 PRIVATE VAULT", f_spec_sm),
    ]
    y_cursor = ui_top + 116
    for header_text, header_font in headers:
        row_h = 88
        draw.rounded_rectangle(
            [margin + 44, y_cursor, W - margin - 44, y_cursor + row_h],
            radius=20,
            fill=bg_hex,
            outline=border_hex,
            width=2,
        )
        bbox = draw.textbbox((0, 0), header_text, font=header_font)
        th = bbox[3] - bbox[1]
        text_y = y_cursor + (row_h - th) // 2 - bbox[1]
        draw.text((margin + 78, text_y), header_text, font=header_font, fill=ink_hex)
        y_cursor += row_h + 16

    # 4. Footer
    footer_text = f"STROKE WIDTH: {stroke_width:.1f}   \u2022   TRACKING: {tracking}   \u2022   UPM: {UPM}"
    draw_centered_text(draw, footer_text, f_footer, W // 2, H - 102, muted_hex)

    out_png.parent.mkdir(parents=True, exist_ok=True)
    img.save(str(out_png), format="PNG")
    return out_png


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Build Onyx Display (onyx_display.ttf) and dark/cream preview PNGs."
    )
    parser.add_argument(
        "--stroke-width",
        type=float,
        default=58.0,
        help="Monoline stroke width on a 1000 UPM grid (default: 58.0)",
    )
    parser.add_argument(
        "--tracking",
        type=int,
        default=78,
        help="Total horizontal sidebearing/tracking units per glyph (default: 78)",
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
