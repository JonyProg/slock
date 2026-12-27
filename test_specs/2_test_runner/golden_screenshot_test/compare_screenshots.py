#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
================================================================================
sLock Golden Screenshot Comparison Engine (Bidirektional)
================================================================================
Vergleicht Maestro Runtime-Screenshots (test_specs/3_temp/screenshots/)
mit den versionierten Golden Samples des jeweiligen iFlows.

Features:
- Bidirektionaler Abgleich:
    * In beiden vorhanden: Intelligenter Abweichindex (TH0, TH1, TH2) + Diff-Bilder
    * Nur in Runtime vorhanden: [NEW] -> Neuer Screenshot ohne Golden Sample
    * Nur in Golden vorhanden:  [ORPHAN] -> Golden Sample fehlt im Testlauf (FAIL)
- Schwellenwert-Bewertung & dynamische Waiver-Unterstützung (waiver.yaml)
- CLI-Synchronisations-Flags:
    * --add-new:        Neue Screenshots nach Freigabe als Golden Samples übernehmen
    * --clean-orphans:  Verwaiste Golden Samples nach Freigabe entfernen
    * --sync:           Kombiniert --add-new und --clean-orphans
    * --save-golden:    Vollständige Initialisierung / Überschreibung
================================================================================
"""

import os
import sys
import argparse
import json
import math
from pathlib import Path
from typing import Dict, Any, List, Tuple, Optional
import yaml
from PIL import Image, ImageChops, ImageDraw, ImageFont


def load_yaml(file_path: Path) -> Dict[str, Any]:
    if not file_path.exists():
        return {}
    with open(file_path, "r", encoding="utf-8") as f:
        return yaml.safe_load(f) or {}


def get_waiver_for_screenshot(waivers_data: List[Dict[str, Any]], flow_name: str, screenshot_name: str) -> Optional[Dict[str, Any]]:
    clean_screenshot = Path(screenshot_name).stem
    for w in waivers_data:
        w_flow = w.get("flow", "*")
        w_screen = w.get("screenshot", "*")
        
        flow_matches = (
            w_flow == "*"
            or w_flow == flow_name
            or flow_name.endswith(w_flow)
            or w_flow.endswith(flow_name)
            or flow_name.replace("iflow_", "") == w_flow.replace("iflow_", "")
        )
        screen_matches = (w_screen == "*" or w_screen == clean_screenshot or clean_screenshot.startswith(w_screen))
        
        if flow_matches and screen_matches:
            return w
    return None


def calculate_image_diff(
    golden_img: Image.Image,
    runtime_img: Image.Image,
    color_tolerance: int = 18,
    ignore_status_bar: bool = True,
    status_bar_height: int = 40,
    ignore_regions: Optional[List[Dict[str, int]]] = None
) -> Tuple[float, int, int, Image.Image, Tuple[int, int, int, int]]:
    """
    Vergleicht zwei Bilder hochoptimiert auf C-Ebene (Pillow ImageChops):
    - deviation_index (% abweichende Pixel)
    - mismatched_pixels
    - total_pixels_evaluated
    - highlight_overlay (RGBA Diff-Bild)
    - bounding_box (min_x, min_y, max_x, max_y)
    """
    if golden_img.size != runtime_img.size:
        runtime_img = runtime_img.resize(golden_img.size, Image.Resampling.LANCZOS)

    g_rgb = golden_img.convert("RGB")
    r_rgb = runtime_img.convert("RGB")
    width, height = g_rgb.size

    # 1. Pixelweiser Absolut-Unterschied via C-Engine
    diff_rgb = ImageChops.difference(g_rgb, r_rgb)
    diff_gray = diff_rgb.convert("L")

    # 2. Maske für zu ignorierende Regionen (Statusleiste, Waiver)
    mask_to_ignore = Image.new("L", (width, height), 0)
    draw_mask = ImageDraw.Draw(mask_to_ignore)

    if ignore_status_bar and status_bar_height > 0:
        draw_mask.rectangle([(0, 0), (width, min(status_bar_height, height))], fill=255)

    if ignore_regions:
        for reg in ignore_regions:
            x, y, w, h = reg.get("x", 0), reg.get("y", 0), reg.get("width", 0), reg.get("height", 0)
            draw_mask.rectangle([(x, y), (x + w, y + h)], fill=255)

    # Ignorierte Pixel in der Differenz auf 0 setzen
    diff_gray = ImageChops.subtract(diff_gray, mask_to_ignore)

    # 3. C-Level Thresholding via Lookup-Tabelle
    point_table = [0 if i <= color_tolerance else 255 for i in range(256)]
    diff_thresh = diff_gray.point(point_table, mode="L")

    # 4. Histogramm-Auswertung in < 1ms
    hist = diff_thresh.histogram()
    mismatched_pixels = hist[255] if len(hist) > 255 else 0

    ignored_hist = mask_to_ignore.histogram()
    ignored_count = ignored_hist[255] if len(ignored_hist) > 255 else 0
    total_evaluated = (width * height) - ignored_count

    if total_evaluated == 0:
        deviation_index = 0.0
    else:
        deviation_index = (mismatched_pixels / float(total_evaluated)) * 100.0

    # 5. Bounding Box & Highlight-Overlay
    bbox = diff_thresh.getbbox() or (0, 0, 0, 0)

    highlight_overlay = Image.new("RGBA", (width, height), (255, 0, 110, 220))
    highlight_overlay.putalpha(diff_thresh)

    return deviation_index, mismatched_pixels, total_evaluated, highlight_overlay, bbox


def generate_side_by_side_diff(
    golden_img: Image.Image,
    runtime_img: Image.Image,
    highlight_overlay: Image.Image,
    output_path: Path,
    title: str,
    deviation_index: float,
    status_label: str,
    bbox: Tuple[int, int, int, int]
) -> None:
    """
    Erstellt ein 3-spaltiges Übersichtsbild:
    [ GOLDEN MASTER ] [ RUNTIME TEST ] [ VISUELLER DIFF & HIGHLIGHTS ]
    """
    output_path.parent.mkdir(parents=True, exist_ok=True)
    width, height = golden_img.size
    banner_height = 80
    panel_gap = 16

    total_width = (width * 3) + (panel_gap * 4)
    total_height = height + banner_height + 40

    # Haupt-Canvas im sLock Dark Theme Stil (#0F172A)
    canvas = Image.new("RGB", (total_width, total_height), (15, 23, 42))
    draw = ImageDraw.Draw(canvas)

    # 1. Header Banner
    header_text = f"sLock Visual Regression Diff: {title}"
    sub_text = f"Abweichindex: {deviation_index:.2f}%  |  Status: {status_label}"
    draw.text((panel_gap, 16), header_text, fill=(255, 255, 255))
    draw.text((panel_gap, 42), sub_text, fill=(148, 163, 184))

    # 2. Panel 1: Golden Image
    p1_x = panel_gap
    p_y = banner_height
    canvas.paste(golden_img.convert("RGB"), (p1_x, p_y))
    draw.text((p1_x + 8, p_y - 24), "[ 1 ] GOLDEN MASTER (SOLL)", fill=(16, 185, 129))

    # 3. Panel 2: Runtime Image
    p2_x = p1_x + width + panel_gap
    canvas.paste(runtime_img.convert("RGB"), (p2_x, p_y))
    draw.text((p2_x + 8, p_y - 24), "[ 2 ] RUNTIME TEST (IST)", fill=(99, 102, 241))

    # 4. Panel 3: Diff Highlight View
    p3_x = p2_x + width + panel_gap
    # Dunklere Version des Runtime-Bildes als Hintergrund
    dimmed_base = Image.blend(runtime_img.convert("RGB"), Image.new("RGB", runtime_img.size, (10, 15, 25)), 0.65)
    dimmed_base.paste(highlight_overlay, (0, 0), highlight_overlay)

    # Bounding Box um die primäre Abweichungszone zeichnen
    if bbox != (0, 0, 0, 0):
        d_draw = ImageDraw.Draw(dimmed_base)
        d_draw.rectangle(
            [(bbox[0] - 4, bbox[1] - 4), (bbox[2] + 4, bbox[3] + 4)],
            outline=(255, 0, 110),
            width=3
        )

    canvas.paste(dimmed_base, (p3_x, p_y))
    draw.text((p3_x + 8, p_y - 24), "[ 3 ] VISUELLER DIFF (HIGHLIGHTS)", fill=(255, 0, 110))

    canvas.save(output_path, "PNG")


def main():
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    if hasattr(sys.stderr, "reconfigure"):
        sys.stderr.reconfigure(encoding="utf-8", errors="replace")

    parser = argparse.ArgumentParser(description="sLock Golden Screenshot Comparison Engine (Bidirektional)")
    parser.add_argument("--flow", type=str, default="", help="Name des iFlows (z.B. iflow_clean_state_baseline)")
    parser.add_argument("--golden-dir", type=str, default="", help="Pfad zum golden_screenshots Ordner")
    parser.add_argument("--runtime-dir", type=str, default="test_specs/3_temp/screenshots", help="Pfad zu den Laufzeit-Screenshots")
    parser.add_argument("--rules", type=str, default="test_specs/2_test_runner/golden_screenshot_test/rules.yaml", help="Pfad zu rules.yaml")
    parser.add_argument("--waiver", type=str, default="test_specs/2_test_runner/golden_screenshot_test/waiver.yaml", help="Pfad zu waiver.yaml")
    
    # Synchronisations- und Freigabeschalter
    parser.add_argument("--save-golden", action="store_true", help="Kopiert ALLE aktuellen Screenshots als Golden Samples (Vollständige Initialisierung)")
    parser.add_argument("--add-new", action="store_true", help="Übernimmt nur NEUE Runtime-Screenshots in Golden Samples (nach Freigabe)")
    parser.add_argument("--clean-orphans", action="store_true", help="Entfernt verwaiste Golden Samples, die im Runtime-Lauf fehlen (nach Freigabe)")
    parser.add_argument("--sync", action="store_true", help="Kombiniert --add-new und --clean-orphans (Vollständiger Sync auf Runtime-Stand)")
    
    args = parser.parse_args()

    project_root = Path.cwd()
    runtime_dir = project_root / args.runtime_dir
    rules_file = project_root / args.rules
    waiver_file = project_root / args.waiver

    rules = load_yaml(rules_file)
    waivers = load_yaml(waiver_file).get("waivers") or []

    thresholds = rules.get("thresholds", {})
    th0_global = float(thresholds.get("th0", 0.20))
    th1_global = float(thresholds.get("th1", 2.00))
    th2_global = float(thresholds.get("th2", 8.00))

    engine_cfg = rules.get("engine", {})
    color_tolerance = int(engine_cfg.get("color_tolerance", 18))
    ignore_status_bar = bool(engine_cfg.get("ignore_status_bar", True))
    status_bar_height = int(engine_cfg.get("status_bar_height_pixels", 40))

    out_cfg = rules.get("output", {})
    diff_dir = project_root / out_cfg.get("diff_output_dir", "test_specs/3_temp/screenshots/diffs")
    report_file = project_root / out_cfg.get("report_json_path", "test_specs/3_temp/run_logs/visual_comparison_report.json")
    generate_diff_images = bool(out_cfg.get("generate_diff_images", True))

    # Runtime Dir anpassen: Falls ein Flow-Unterordner existiert, diesen priorisieren
    if args.flow:
        flow_sub = runtime_dir / args.flow
        if not (flow_sub.exists() and flow_sub.is_dir()) and not args.flow.startswith("iflow_"):
            cand = runtime_dir / f"iflow_{args.flow}"
            if cand.exists() and cand.is_dir():
                flow_sub = cand
        elif not (flow_sub.exists() and flow_sub.is_dir()) and args.flow.startswith("iflow_"):
            cand = runtime_dir / args.flow[6:]
            if cand.exists() and cand.is_dir():
                flow_sub = cand
        if flow_sub.exists() and flow_sub.is_dir():
            runtime_dir = flow_sub
        diff_dir = diff_dir / (flow_sub.name if flow_sub.exists() else args.flow)
    elif not list(runtime_dir.glob("*.png")):
        # Falls keine Bilder im Root liegen, suche nach Unterordnern (z.B. iflow_*)
        subdirs = [d for d in runtime_dir.iterdir() if d.is_dir()]
        for sd in subdirs:
            if list(sd.glob("*.png")):
                runtime_dir = sd
                args.flow = sd.name
                diff_dir = diff_dir / args.flow
                break

    # Golden Dir bestimmen
    if args.golden_dir:
        golden_dir = Path(args.golden_dir)
        if not golden_dir.is_absolute():
            golden_dir = project_root / golden_dir
    elif args.flow:
        # Suche automatisch in test_specs/1_*/<flow>/golden_screenshots
        matches = list(project_root.glob(f"test_specs/1_*/{args.flow}/golden_screenshots"))
        if not matches and not args.flow.startswith("iflow_"):
            matches = list(project_root.glob(f"test_specs/1_*/iflow_{args.flow}/golden_screenshots"))
        elif not matches and args.flow.startswith("iflow_"):
            matches = list(project_root.glob(f"test_specs/1_*/{args.flow[6:]}/golden_screenshots"))

        if matches:
            golden_dir = matches[0]
        else:
            parents = list(project_root.glob(f"test_specs/1_*/{args.flow}"))
            if not parents and not args.flow.startswith("iflow_"):
                parents = list(project_root.glob(f"test_specs/1_*/iflow_{args.flow}"))
            if parents:
                golden_dir = parents[0] / "golden_screenshots"
            else:
                golden_dir = project_root / f"test_specs/1_Settings/{args.flow}/golden_screenshots"
    else:
        # Finde erstes existierendes golden_screenshots Verzeichnis
        all_golden = list(project_root.glob("test_specs/1_*/*/golden_screenshots"))
        golden_dir = all_golden[0] if all_golden else Path()

    # Import des deterministischen Kopier- und Sync-Moduls
    script_dir = Path(__file__).resolve().parent
    if str(script_dir) not in sys.path:
        sys.path.insert(0, str(script_dir))
    from copy_golden_screenshots import sync_golden_samples

    # Modus: Save Golden Samples (Vollständige Initialisierung / Überschreiben)
    if args.save_golden:
        rel_runtime = str(runtime_dir.relative_to(project_root)) if runtime_dir.is_relative_to(project_root) else str(runtime_dir)
        rel_golden = str(golden_dir.relative_to(project_root)) if (golden_dir and golden_dir.is_relative_to(project_root)) else str(golden_dir)
        sync_report = sync_golden_samples(
            project_root=project_root,
            flow_name=args.flow,
            mode="all",
            runtime_arg=rel_runtime,
            golden_arg=rel_golden
        )
        sys.exit(0 if sync_report["error_count"] == 0 else 1)

    # Vorab-Synchronisation (--add-new, --clean-orphans, --sync) über das zentrale Skript
    sync_mode = None
    if args.sync:
        sync_mode = "sync"
    elif args.add_new:
        sync_mode = "new"
    elif args.clean_orphans:
        sync_mode = "clean-orphans"

    if sync_mode:
        rel_runtime = str(runtime_dir.relative_to(project_root)) if runtime_dir.is_relative_to(project_root) else str(runtime_dir)
        rel_golden = str(golden_dir.relative_to(project_root)) if (golden_dir and golden_dir.is_relative_to(project_root)) else str(golden_dir)
        sync_golden_samples(
            project_root=project_root,
            flow_name=args.flow,
            mode=sync_mode,
            runtime_arg=rel_runtime,
            golden_arg=rel_golden
        )

    # Runtime & Golden Dateien erfassen (nach etwaiger Synchronisation)
    runtime_files = {f.name: f for f in runtime_dir.glob("*.png")} if runtime_dir.exists() else {}
    golden_files = {f.name: f for f in golden_dir.glob("*.png")} if (golden_dir and golden_dir.exists()) else {}

    # Prüfung auf leere Verzeichnisse
    if not runtime_files:
        print(f"\n[FEHLER] Keine Screenshots im Runtime-Verzeichnis '{runtime_dir}' gefunden.")
        print("Stelle sicher, dass der Maestro-Testlauf erfolgreich Screenshots aufgenommen hat.")
        sys.exit(1)

    if not golden_files:
        print(f"\n[INFO] Noch keine Golden Samples in '{golden_dir}' hinterlegt.")
        print(f"Es wurden {len(runtime_files)} Runtime-Screenshots gefunden.")
        print("Führe das Skript nach Benutzer-Freigabe mit '--save-golden' oder '--sync' aus, um sie zu initialisieren.")
        sys.exit(0)

    # Bidirektionale Namensmenge bilden
    all_names = sorted(set(golden_files.keys()) | set(runtime_files.keys()))

    results = []
    overall_status = "PASS"  # PASS, WARNING, FAIL
    max_deviation = 0.0
    new_count = 0
    orphan_count = 0

    flow_display_name = args.flow or (golden_dir.parent.name if golden_dir else "unknown_flow")

    print("\n" + "=" * 80)
    print(" sLock VISUAL REGRESSION TEST REPORT (Bidirektional)")
    print("=" * 80)
    print(f" Flow:        {flow_display_name}")
    print(f" Golden Dir:  {golden_dir}")
    print(f" Runtime Dir: {runtime_dir}")
    print(f" Schwellen:   TH0 <= {th0_global:.2f}% (Warning) | TH1 <= {th1_global:.2f}% (Review) | TH2 > {th2_global:.2f}% (Critical)")
    print("-" * 80)
    print(f" {'Status':<8} | {'Screenshot':<38} | {'Abweichindex':<12} | {'Bewertung'}")
    print("-" * 80)

    for name in all_names:
        in_golden = name in golden_files
        in_runtime = name in runtime_files

        # ----------------------------------------------------------------------
        # Fall 1: In beiden vorhanden -> Standard Pixel-Vergleich
        # ----------------------------------------------------------------------
        if in_golden and in_runtime:
            golden_path = golden_files[name]
            runtime_path = runtime_files[name]

            waiver = get_waiver_for_screenshot(waivers, flow_display_name, name)
            is_ignored = (waiver and waiver.get("action") == "ignore")
            custom_th = waiver.get("thresholds", {}) if waiver else {}
            custom_regions = waiver.get("regions", []) if waiver else []

            th0 = float(custom_th.get("th0", th0_global))
            th1 = float(custom_th.get("th1", th1_global))
            th2 = float(custom_th.get("th2", th2_global))

            with Image.open(golden_path) as g_img, Image.open(runtime_path) as r_img:
                if is_ignored:
                    status_tag = "[WAIVE]"
                    verdict_str = f"ℹ️ Ignoriert via Waiver ({waiver.get('reason', '')})"
                    verdict_key = "WAIVED"
                    dev_index = 0.0
                else:
                    dev_index, mismatched, total, highlight_overlay, bbox = calculate_image_diff(
                        g_img, r_img,
                        color_tolerance=color_tolerance,
                        ignore_status_bar=ignore_status_bar,
                        status_bar_height=status_bar_height,
                        ignore_regions=custom_regions
                    )
                    max_deviation = max(max_deviation, dev_index)

                    # Schwellenwert-Bewertung
                    if dev_index <= th0:
                        status_tag = "[OK]"
                        verdict_str = "🟢 Identisch / Sauber (< TH0)"
                        verdict_key = "PASS"
                    elif dev_index <= th1:
                        status_tag = "[WARN]"
                        verdict_str = f"🟡 TH0 Warning: Geringfügig (<= {th1:.2f}%)"
                        verdict_key = "WARNING_TH0"
                        if overall_status == "PASS":
                            overall_status = "WARNING"
                    elif dev_index <= th2:
                        status_tag = "[REVIEW]"
                        verdict_str = f"🟠 TH1 Warning: Signifikant (Review nötig, <= {th2:.2f}%)"
                        verdict_key = "WARNING_TH1"
                        if overall_status == "PASS":
                            overall_status = "WARNING"
                    else:
                        status_tag = "[FAIL]"
                        verdict_str = f"🔴 TH2 Error: Gravierend (> {th2:.2f}%) -> Testabbruch!"
                        verdict_key = "FAIL_TH2"
                        overall_status = "FAIL"

                    # Diff-Bild erzeugen wenn Abweichung vorliegt
                    if generate_diff_images and dev_index > th0:
                        diff_file_path = diff_dir / f"{Path(name).stem}_diff.png"
                        generate_side_by_side_diff(
                            g_img, r_img, highlight_overlay,
                            diff_file_path,
                            title=name,
                            deviation_index=dev_index,
                            status_label=verdict_key,
                            bbox=bbox
                        )

            print(f" {status_tag:<8} | {name:<38} | {dev_index:>6.2f}%      | {verdict_str}")

            results.append({
                "screenshot": name,
                "status": status_tag.strip("[]"),
                "deviation_index": round(dev_index, 2),
                "verdict": verdict_key,
                "waiver_applied": bool(waiver),
                "diff_image": str(diff_dir / f"{Path(name).stem}_diff.png") if (generate_diff_images and dev_index > th0) else None
            })

        # ----------------------------------------------------------------------
        # Fall 2: Nur in Runtime vorhanden -> Neuer Screenshot ohne Golden Sample
        # ----------------------------------------------------------------------
        elif in_runtime and not in_golden:
            new_count += 1
            status_tag = "[NEW]"
            verdict_str = "🟠 Neuer Screenshot ohne Golden Sample (Freigabe erforderlich)"
            verdict_key = "NEW_UNAPPROVED"
            if overall_status == "PASS":
                overall_status = "WARNING"

            print(f" {status_tag:<8} | {name:<38} | {'neu':^12} | {verdict_str}")

            results.append({
                "screenshot": name,
                "status": "NEW",
                "deviation_index": 0.0,
                "verdict": verdict_key,
                "waiver_applied": False,
                "diff_image": None
            })

        # ----------------------------------------------------------------------
        # Fall 3: Nur in Golden vorhanden -> Fehlt im aktuellen Testlauf
        # ----------------------------------------------------------------------
        elif in_golden and not in_runtime:
            orphan_count += 1
            status_tag = "[ORPHAN]"
            verdict_str = "🔴 Golden Sample fehlt im Testlauf! (Schritt ausgelassen/entfernt)"
            verdict_key = "MISSING_IN_RUNTIME"
            overall_status = "FAIL"

            print(f" {status_tag:<8} | {name:<38} | {'fehlt':^12} | {verdict_str}")

            results.append({
                "screenshot": name,
                "status": "ORPHAN",
                "deviation_index": 100.0,
                "verdict": verdict_key,
                "waiver_applied": False,
                "diff_image": None
            })

    print("-" * 80)
    if new_count > 0:
        print(f" ℹ️  HINWEIS: {new_count} neue(r) Screenshot(s) erkannt.")
        print("     Nach visueller Prüfung Freigabe einholen und '--add-new' oder '--sync' ausführen.")
    if orphan_count > 0:
        print(f" ⚠️  WARNUNG: {orphan_count} verwaiste(s) Golden Sample(s) fehlen im Lauf.")
        print("     Falls Schritte absichtlich entfernt wurden, mit '--clean-orphans' bereinigen.")

    if overall_status == "PASS":
        print(f" GESAMTURTEIL: 🟢 BESTANDEN (Maximale Abweichung: {max_deviation:.2f}%)")
    elif overall_status == "WARNING":
        print(f" GESAMTURTEIL: 🟡 FREIGEGEBEN MIT HINWEISEN (Maximale Abweichung: {max_deviation:.2f}%)")
    else:
        print(f" GESAMTURTEIL: 🔴 BLOCKIERT (Kritische Abweichung oder fehlende Screenshots)")
    print("=" * 80 + "\n")

    # JSON-Bericht speichern
    report_file.parent.mkdir(parents=True, exist_ok=True)
    report_data = {
        "flow": flow_display_name,
        "overall_status": overall_status,
        "max_deviation_percent": round(max_deviation, 2),
        "total_compared": len(results),
        "new_screenshots": [r["screenshot"] for r in results if r["status"] == "NEW"],
        "orphan_screenshots": [r["screenshot"] for r in results if r["status"] == "ORPHAN"],
        "results": results
    }
    with open(report_file, "w", encoding="utf-8") as rf:
        json.dump(report_data, rf, indent=2, ensure_ascii=False)

    sys.exit(1 if overall_status == "FAIL" else 0)


if __name__ == "__main__":
    main()
