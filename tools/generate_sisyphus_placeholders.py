#!/usr/bin/env python3
"""Write drop-in placeholder art for the Sisyphus live wallpaper."""

from __future__ import annotations

import json
import math
import struct
import zlib
from pathlib import Path

OUT = Path(__file__).resolve().parents[1] / "app" / "src" / "main" / "assets" / "sisyphus"
HILL_W, HILL_H = 1080, 2400
FRAME = 256
WHITE = (255, 255, 255, 255)
BASELINE = 232
ANCHOR = (0.46, BASELINE / FRAME)
FRAME_SCALE = 0.22
PATH_COUNT = 12


def write_png(path: Path, width: int, height: int, pixels: bytearray) -> None:
    def chunk(tag: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    raw = b"".join(b"\x00" + bytes(pixels[y * width * 4 : (y + 1) * width * 4]) for y in range(height))
    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    path.write_bytes(
        b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
    )


def blank(width: int, height: int) -> bytearray:
    return bytearray(width * height * 4)


def put(pixels: bytearray, width: int, height: int, x: int, y: int, color=WHITE) -> None:
    if 0 <= x < width and 0 <= y < height:
        i = (y * width + x) * 4
        pixels[i : i + 4] = bytes(color)


def fill_circle(pixels: bytearray, width: int, height: int, cx: float, cy: float, radius: float) -> None:
    r = int(math.ceil(radius))
    rr = radius * radius
    for y in range(int(cy) - r, int(cy) + r + 1):
        for x in range(int(cx) - r, int(cx) + r + 1):
            if (x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2 <= rr:
                put(pixels, width, height, x, y)


def fill_capsule(pixels: bytearray, width: int, height: int, x0: float, y0: float, x1: float, y1: float, radius: float) -> None:
    dx, dy = x1 - x0, y1 - y0
    length = math.hypot(dx, dy) or 1.0
    steps = max(int(length), 1)
    for i in range(steps + 1):
        t = i / steps
        fill_circle(pixels, width, height, x0 + dx * t, y0 + dy * t, radius)


def hill_surface_y(x_norm: float) -> float:
    t = min(max(x_norm, 0.0), 1.0)
    rise = t ** 0.82
    wobble = 0.012 * math.sin(t * math.pi)
    return 0.935 - 0.355 * rise - wobble


def hill_points() -> list[list[float]]:
    points = []
    for i in range(PATH_COUNT):
        x = 0.06 + (0.86 * i / (PATH_COUNT - 1))
        points.append([round(x, 4), round(hill_surface_y(x), 4)])
    return points


def draw_hill() -> bytearray:
    pixels = blank(HILL_W, HILL_H)
    surface = [hill_surface_y(x / (HILL_W - 1)) * (HILL_H - 1) for x in range(HILL_W)]
    for x in range(HILL_W):
        y0 = int(surface[x])
        for y in range(max(y0, 0), HILL_H):
            put(pixels, HILL_W, HILL_H, x, y)
    return pixels


def hill_svg(points: list[list[float]]) -> str:
    coords = " ".join(f"{p[0] * HILL_W:.1f},{p[1] * HILL_H:.1f}" for p in points)
    first = points[0]
    last = points[-1]
    d = (
        f"M {first[0] * HILL_W:.1f},{HILL_H} "
        f"L {coords} "
        f"L {last[0] * HILL_W:.1f},{HILL_H} Z"
    )
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{HILL_W}" height="{HILL_H}" '
        f'viewBox="0 0 {HILL_W} {HILL_H}" fill="none">\n'
        f'  <path d="{d}" fill="#FFFFFF"/>\n'
        f"</svg>\n"
    )


def draw_walker(frame: int) -> bytearray:
    pixels = blank(FRAME, FRAME)
    phase = (frame / 12.0) * math.tau
    bob = 2.0 * math.sin(phase * 2.0)
    lean = 6.0
    hip_x, hip_y = 92.0 + lean, 168.0 + bob
    chest_x, chest_y = 108.0 + lean, 128.0 + bob
    head_x, head_y = 118.0 + lean, 102.0 + bob
    fill_circle(pixels, FRAME, FRAME, head_x, head_y, 16.0)
    fill_capsule(pixels, FRAME, FRAME, chest_x, chest_y, hip_x, hip_y, 11.0)
    stride = 16.0 * math.sin(phase)
    fill_capsule(pixels, FRAME, FRAME, hip_x, hip_y, 78.0 + stride, BASELINE - 2.0, 6.0)
    fill_capsule(pixels, FRAME, FRAME, hip_x, hip_y, 108.0 - stride, BASELINE - 2.0, 6.0)
    boulder_x, boulder_y, boulder_r = 168.0, 168.0 + bob * 0.3, 38.0
    fill_circle(pixels, FRAME, FRAME, boulder_x, boulder_y, boulder_r)
    fill_capsule(pixels, FRAME, FRAME, chest_x + 8.0, chest_y + 8.0, boulder_x - boulder_r + 4.0, boulder_y - 6.0, 5.5)
    fill_capsule(pixels, FRAME, FRAME, chest_x + 4.0, chest_y + 18.0, boulder_x - boulder_r + 2.0, boulder_y + 10.0, 5.5)
    return pixels


def draw_rest() -> bytearray:
    pixels = blank(FRAME, FRAME)
    fill_circle(pixels, FRAME, FRAME, 188.0, 176.0, 36.0)
    fill_circle(pixels, FRAME, FRAME, 92.0, 148.0, 15.0)
    fill_capsule(pixels, FRAME, FRAME, 92.0, 164.0, 86.0, 198.0, 11.0)
    fill_capsule(pixels, FRAME, FRAME, 86.0, 198.0, 70.0, BASELINE - 2.0, 6.0)
    fill_capsule(pixels, FRAME, FRAME, 86.0, 198.0, 112.0, BASELINE - 2.0, 6.0)
    fill_capsule(pixels, FRAME, FRAME, 96.0, 176.0, 128.0, 188.0, 5.0)
    return pixels


def draw_sleep() -> bytearray:
    pixels = blank(FRAME, FRAME)
    fill_circle(pixels, FRAME, FRAME, 176.0, 196.0, 34.0)
    fill_circle(pixels, FRAME, FRAME, 58.0, 206.0, 14.0)
    fill_capsule(pixels, FRAME, FRAME, 74.0, 210.0, 128.0, BASELINE - 8.0, 10.0)
    fill_capsule(pixels, FRAME, FRAME, 128.0, BASELINE - 8.0, 148.0, BASELINE - 4.0, 6.0)
    return pixels


def draw_thumbnail(hill: bytearray, walker: bytearray, points: list[list[float]]) -> tuple[int, int, bytearray]:
    tw, th = 256, 512
    pixels = blank(tw, th)
    for y in range(th):
        t = y / (th - 1)
        r = int(18 + 40 * (1 - t))
        g = int(28 + 50 * (1 - t))
        b = int(48 + 70 * (1 - t))
        for x in range(tw):
            put(pixels, tw, th, x, y, (r, g, b, 255))
    for y in range(th):
        src_y = int(y / (th - 1) * (HILL_H - 1))
        for x in range(tw):
            src_x = int(x / (tw - 1) * (HILL_W - 1))
            i = (src_y * HILL_W + src_x) * 4
            if hill[i + 3] > 0:
                put(pixels, tw, th, x, y, (230, 232, 236, 255))
    mid = points[len(points) // 2]
    fw = int(FRAME_SCALE * tw)
    left = int(mid[0] * tw - ANCHOR[0] * fw)
    top = int(mid[1] * th - ANCHOR[1] * fw)
    for y in range(FRAME):
        for x in range(FRAME):
            i = (y * FRAME + x) * 4
            if walker[i + 3] == 0:
                continue
            dx = left + int(x / FRAME * fw)
            dy = top + int(y / FRAME * fw)
            put(pixels, tw, th, dx, dy, (242, 244, 247, 255))
    return tw, th, pixels


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    points = hill_points()
    hill = draw_hill()
    write_png(OUT / "hill.png", HILL_W, HILL_H, hill)
    (OUT / "hill.svg").write_text(hill_svg(points), encoding="utf-8")
    walker = None
    for i in range(12):
        frame = draw_walker(i)
        write_png(OUT / f"walk_{i:02d}.png", FRAME, FRAME, frame)
        if i == 0:
            walker = frame
    rest = draw_rest()
    sleep = draw_sleep()
    write_png(OUT / "rest.png", FRAME, FRAME, rest)
    write_png(OUT / "sleep.png", FRAME, FRAME, sleep)
    (OUT / "path.json").write_text(
        json.dumps({"points": points, "anchor": [round(ANCHOR[0], 4), round(ANCHOR[1], 4)], "frameScale": FRAME_SCALE}, indent=2)
        + "\n",
        encoding="utf-8",
    )
    assert walker is not None
    tw, th, thumb = draw_thumbnail(hill, walker, points)
    drawable = Path(__file__).resolve().parents[1] / "app" / "src" / "main" / "res" / "drawable"
    drawable.mkdir(parents=True, exist_ok=True)
    write_png(drawable / "sisyphus_thumbnail.png", tw, th, thumb)
    print(f"wrote placeholders to {OUT}")


if __name__ == "__main__":
    main()
