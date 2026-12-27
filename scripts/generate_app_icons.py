#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
generate_app_icons.py
=====================
Deterministischer Generator für Android Adaptive Icons und Legacy-Mipmaps
für sLock (Kotlin / Android Native).

Verwendung:
    python scripts/generate_app_icons.py --source my_icons/proposals/proposal_1_obsidian_key.png
    python scripts/generate_app_icons.py --source my_icons/proposals/proposal_2_eclipse_keyhole.png
    python scripts/generate_app_icons.py --source my_icons/proposals/proposal_3_stealth_key_badge.png
"""

from __future__ import annotations

import argparse
from pathlib import Path
from typing import Tuple

from PIL import Image, ImageDraw

DENSITIES = {
    "mipmap-mdpi": (108, 48),
    "mipmap-hdpi": (162, 72),
    "mipmap-xhdpi": (216, 96),
    "mipmap-xxhdpi": (324, 144),
    "mipmap-xxxhdpi": (432, 192),
}


def compute_content_bbox(rgb_img: Image.Image, dark_threshold: int = 20) -> Tuple[int, int, int, int]:
    """Ermittelt die kompakte Bounding-Box aller sichtbaren Nicht-Hintergrund-Pixel."""
    w, h = rgb_img.size
    gray = rgb_img.convert("L")
    mask = gray.point(lambda p: 255 if p > dark_threshold else 0, mode="L")
    bbox = mask.getbbox()
    if not bbox:
        return (0, 0, w, h)
    # Leichten Padding-Rand belassen, um zarte Glow-Säume nicht abzuschneiden
    pad = max(8, int(min(w, h) * 0.04))
    return (
        max(0, bbox[0] - pad),
        max(0, bbox[1] - pad),
        min(w, bbox[2] + pad),
        min(h, bbox[3] + pad),
    )


def build_adaptive_foreground(src: Image.Image, canvas_size: int) -> Image.Image:
    """
    Erzeugt den 108dp-Adaptive-Icon-Foreground.
    Der dunkle Hintergrund wird weich nach Alpha 0 ausgeblendet, sodass der
    Foreground auf @color/ic_launcher_background (#000000) nahtlos verschmilzt.
    """
    rgb = src.convert("RGB")
    bbox = compute_content_bbox(rgb)
    cropped = rgb.crop(bbox)
    cw, ch = cropped.size

    # Android Adaptive Safe Zone = 66dp / 108dp ≈ 0.611 -> 0.59 hält Glow sauber im sicheren Kreis
    target_dim = int(canvas_size * 0.59)
    scale = target_dim / float(max(cw, ch))
    nw, nh = max(1, int(cw * scale)), max(1, int(ch * scale))
    resized = cropped.resize((nw, nh), Image.Resampling.LANCZOS)

    # Luminanz-basierter sanfter Alpha-Auslauf für dunkle Ränder (kein Banding / keine Box-Kante)
    max_channel = Image.new("L", resized.size, 0)
    r_px, g_px, b_px = resized.split()
    px_r, px_g, px_b, px_m = r_px.load(), g_px.load(), b_px.load(), max_channel.load()
    for y in range(nh):
        for x in range(nw):
            lum = max(px_r[x, y], px_g[x, y], px_b[x, y])
            if lum <= 6:
                px_m[x, y] = 0
            elif lum < 28:
                px_m[x, y] = int(((lum - 6) / 22.0) * 255)
            else:
                px_m[x, y] = 255

    fg_piece = resized.convert("RGBA")
    fg_piece.putalpha(max_channel)

    canvas = Image.new("RGBA", (canvas_size, canvas_size), (0, 0, 0, 0))
    px = (canvas_size - nw) // 2
    py = (canvas_size - nh) // 2
    canvas.paste(fg_piece, (px, py), fg_piece)
    return canvas


def build_legacy_icon(src: Image.Image, size: int, is_round: bool = False) -> Image.Image:
    """Erzeugt quadratische oder runde Legacy-Icons auf reinem OLED-Schwarz (#000000)."""
    rgb = src.convert("RGB")
    bbox = compute_content_bbox(rgb)
    cropped = rgb.crop(bbox)
    cw, ch = cropped.size

    target_dim = int(size * 0.72)
    scale = target_dim / float(max(cw, ch))
    nw, nh = max(1, int(cw * scale)), max(1, int(ch * scale))
    resized = cropped.resize((nw, nh), Image.Resampling.LANCZOS)

    bg = Image.new("RGBA", (size, size), (0, 0, 0, 255))
    px = (size - nw) // 2
    py = (size - nh) // 2
    bg.paste(resized.convert("RGBA"), (px, py))

    if is_round:
        mask = Image.new("L", (size * 4, size * 4), 0)
        draw = ImageDraw.Draw(mask)
        draw.ellipse((0, 0, size * 4 - 1, size * 4 - 1), fill=255)
        mask = mask.resize((size, size), Image.Resampling.LANCZOS)
        out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        out.paste(bg, (0, 0), mask)
        return out

    return bg


def write_adaptive_xml(res_dir: Path) -> None:
    anydpi_dir = res_dir / "mipmap-anydpi-v26"
    anydpi_dir.mkdir(parents=True, exist_ok=True)
    xml_content = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
"""
    (anydpi_dir / "ic_launcher.xml").write_text(xml_content, encoding="utf-8")
    (anydpi_dir / "ic_launcher_round.xml").write_text(xml_content, encoding="utf-8")

    values_dir = res_dir / "values"
    values_dir.mkdir(parents=True, exist_ok=True)
    colors_xml = """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_background">#000000</color>
</resources>
"""
    (values_dir / "colors.xml").write_text(colors_xml, encoding="utf-8")


def generate_icons(source_path: Path, project_root: Path) -> None:
    if not source_path.exists():
        raise FileNotFoundError(f"Quellbild nicht gefunden: {source_path}")

    res_dir = project_root / "app" / "src" / "main" / "res"
    with Image.open(source_path) as src:
        print(f"[sLock Icons] Quelle: {source_path} ({src.size[0]}x{src.size[1]})")
        for folder, (adaptive_size, legacy_size) in DENSITIES.items():
            target_dir = res_dir / folder
            target_dir.mkdir(parents=True, exist_ok=True)

            fg = build_adaptive_foreground(src, adaptive_size)
            fg.save(target_dir / "ic_launcher_foreground.png", "PNG")

            sq = build_legacy_icon(src, legacy_size, is_round=False)
            sq.save(target_dir / "ic_launcher.png", "PNG")

            rd = build_legacy_icon(src, legacy_size, is_round=True)
            rd.save(target_dir / "ic_launcher_round.png", "PNG")

            print(f"  -> {folder}: foreground={adaptive_size}px, legacy={legacy_size}px")

        write_adaptive_xml(res_dir)

        store_icon = build_legacy_icon(src, 512, is_round=False)
        store_out = project_root / "my_icons" / "ic_launcher_playstore_512.png"
        store_out.parent.mkdir(parents=True, exist_ok=True)
        store_icon.save(store_out, "PNG")
        print(f"  -> Play Store Master: {store_out}")

    print("[sLock Icons] Alle Adaptive & Legacy Icons erfolgreich generiert.")


def main() -> None:
    parser = argparse.ArgumentParser(description="sLock Android Adaptive Icon Generator")
    parser.add_argument(
        "--source",
        required=True,
        help="Pfad zur Quellgrafik (z. B. my_icons/proposals/proposal_1_obsidian_key.png)",
    )
    args = parser.parse_args()
    project_root = Path(__file__).resolve().parent.parent
    src_path = Path(args.source)
    if not src_path.is_absolute():
        src_path = project_root / src_path
    generate_icons(src_path, project_root)


if __name__ == "__main__":
    main()
