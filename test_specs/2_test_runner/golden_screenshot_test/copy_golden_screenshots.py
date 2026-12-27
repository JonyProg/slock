#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
================================================================================
sLock Deterministic Golden Screenshot Copy & Sync Tool
================================================================================
Kopiert und synchronisiert Maestro Runtime-Screenshots (test_specs/3_temp/screenshots/)
deterministisch in den golden_screenshots-Ordner des jeweiligen iFlows.

Eigenschaften:
- Deterministische Sortierung (Natural Number Sorting: 01, 02, ... 10)
- Strikte Integritätsprüfung (PNG Magic Bytes & SHA-256 Hash-Validierung)
- Atomares Schreiben (schreibt erst .tmp, validiert Hash, dann rename)
- Modi:
    * all:           Kopiert alle Runtime-Screenshots nach golden_screenshots
    * new:           Kopiert nur neue Screenshots (keine bestehenden überschreiben)
    * clean-orphans: Entfernt verwaiste Golden Samples, die im Testlauf fehlen
    * sync:          Kombiniert 'new' und 'clean-orphans'
- Dry-Run Unterstützung für risikofreie Vorschau
- Maschinenlesbares Audit-Log in test_specs/3_temp/run_logs/sync_golden_log.json
================================================================================
"""

import os
import sys
import re
import argparse
import hashlib
import json
from pathlib import Path
from typing import Dict, Any, List, Tuple, Optional

PNG_HEADER = b"\x89PNG\r\n\x1a\n"


def natural_sort_key(s: Any) -> List[Any]:
    """Sorgt für deterministische Sortierung numerischer Dateinamen (z.B. 1, 2, 10 statt 1, 10, 2)."""
    return [int(text) if text.isdigit() else text.lower() for text in re.split(r"(\d+)", str(s))]


def compute_sha256(file_path: Path) -> str:
    """Berechnet den SHA-256 Hash einer Datei."""
    hasher = hashlib.sha256()
    with open(file_path, "rb") as f:
        while chunk := f.read(65536):
            hasher.update(chunk)
    return hasher.hexdigest()


def validate_png(file_path: Path) -> Tuple[bool, str]:
    """Prüft, ob eine Datei existiert, nicht leer ist und die validen PNG-Magic-Bytes besitzt."""
    if not file_path.exists():
        return False, "Datei existiert nicht."
    if file_path.stat().st_size == 0:
        return False, "Datei ist 0 Bytes groß."
    with open(file_path, "rb") as f:
        header = f.read(8)
    if header != PNG_HEADER:
        return False, "Ungültiger PNG-Header (beschädigte Bilddatei)."
    return True, "OK"


def resolve_paths(project_root: Path, flow_name: str, runtime_arg: str, golden_arg: str) -> Tuple[Path, Path]:
    """Ermittelt deterministisch die Quell- und Zielpfade."""
    runtime_dir = project_root / runtime_arg
    if flow_name:
        sub = runtime_dir / flow_name
        if not (sub.exists() and sub.is_dir()) and not flow_name.startswith("iflow_"):
            candidate = runtime_dir / f"iflow_{flow_name}"
            if candidate.exists() and candidate.is_dir():
                sub = candidate
        elif not (sub.exists() and sub.is_dir()) and flow_name.startswith("iflow_"):
            candidate = runtime_dir / flow_name[6:]
            if candidate.exists() and candidate.is_dir():
                sub = candidate
        if sub.exists() and sub.is_dir():
            runtime_dir = sub
    elif not list(runtime_dir.glob("*.png")):
        for sd in runtime_dir.iterdir():
            if sd.is_dir() and list(sd.glob("*.png")):
                runtime_dir = sd
                flow_name = sd.name
                break

    if golden_arg:
        golden_dir = Path(golden_arg)
        if not golden_dir.is_absolute():
            golden_dir = project_root / golden_dir
    elif flow_name:
        matches = list(project_root.glob(f"test_specs/1_*/{flow_name}/golden_screenshots"))
        if not matches and not flow_name.startswith("iflow_"):
            matches = list(project_root.glob(f"test_specs/1_*/iflow_{flow_name}/golden_screenshots"))
        elif not matches and flow_name.startswith("iflow_"):
            matches = list(project_root.glob(f"test_specs/1_*/{flow_name[6:]}/golden_screenshots"))

        if matches:
            golden_dir = matches[0]
        else:
            parents = list(project_root.glob(f"test_specs/1_*/{flow_name}"))
            if not parents and not flow_name.startswith("iflow_"):
                parents = list(project_root.glob(f"test_specs/1_*/iflow_{flow_name}"))
            if parents:
                golden_dir = parents[0] / "golden_screenshots"
            else:
                golden_dir = project_root / f"test_specs/1_Settings/{flow_name}/golden_screenshots"
    else:
        matches = list(project_root.glob("test_specs/1_*/*/golden_screenshots"))
        golden_dir = matches[0] if matches else (project_root / "test_specs/1_Settings/unknown_flow/golden_screenshots")

    return runtime_dir, golden_dir


def copy_screenshot_atomic(src_path: Path, dst_path: Path, dry_run: bool = False) -> Tuple[bool, str, str]:
    """
    Kopiert einen Screenshot atomar mit Hash-Validierung.
    Gibt (success, sha256, message) zurück.
    """
    valid, err_msg = validate_png(src_path)
    if not valid:
        return False, "", f"Quell-Validierung fehlgeschlagen: {err_msg}"

    src_hash = compute_sha256(src_path)

    if dry_run:
        return True, src_hash, "[DRY-RUN] Würde kopiert werden"

    dst_path.parent.mkdir(parents=True, exist_ok=True)
    tmp_path = dst_path.with_suffix(f".tmp_{os.getpid()}")

    try:
        with open(src_path, "rb") as fsrc, open(tmp_path, "wb") as fdst:
            fdst.write(fsrc.read())
            fdst.flush()
            os.fsync(fdst.fileno())

        tmp_hash = compute_sha256(tmp_path)
        if tmp_hash != src_hash:
            tmp_path.unlink(missing_ok=True)
            return False, "", f"Hash-Mismatch nach Kopieren (Quelle: {src_hash[:8]}, Temp: {tmp_hash[:8]})"

        # Atomares Ersetzen
        os.replace(tmp_path, dst_path)
        return True, src_hash, "Erfolgreich kopiert und verifiziert"
    except Exception as e:
        tmp_path.unlink(missing_ok=True)
        return False, "", f"Kopierfehler: {str(e)}"


def sync_golden_samples(
    project_root: Path,
    flow_name: str = "",
    mode: str = "all",
    runtime_arg: str = "test_specs/3_temp/screenshots",
    golden_arg: str = "",
    dry_run: bool = False,
    verbose: bool = False,
    target_files: Optional[List[str]] = None
) -> Dict[str, Any]:
    """
    Hauptfunktion für das deterministische Kopieren und Synchronisieren.
    Modi: 'all', 'new', 'clean-orphans', 'sync'.
    """
    runtime_dir, golden_dir = resolve_paths(project_root, flow_name, runtime_arg, golden_arg)

    if not runtime_dir.exists():
        raise FileNotFoundError(f"Runtime-Verzeichnis existiert nicht: {runtime_dir}")

    runtime_files = {f.name: f for f in runtime_dir.glob("*.png")}
    golden_files = {f.name: f for f in golden_dir.glob("*.png")} if golden_dir.exists() else {}

    runtime_sorted = sorted(runtime_files.keys(), key=natural_sort_key)
    golden_sorted = sorted(golden_files.keys(), key=natural_sort_key)

    if target_files:
        clean_targets = {Path(t).name for t in target_files}
        runtime_sorted = [
            f for f in runtime_sorted
            if f in clean_targets or any(Path(f).stem == Path(t).stem for t in clean_targets)
        ]

    operations = []
    success_count = 0
    fail_count = 0
    deleted_count = 0

    print("\n" + "=" * 80)
    print(" sLock DETERMINISTIC GOLDEN SCREENSHOT COPY & SYNC")
    print("=" * 80)
    print(f" Flow:        {flow_name or golden_dir.parent.name}")
    print(f" Modus:       {mode.upper()} {'(DRY RUN - KEINE DATEIEN GEÄNDERT)' if dry_run else ''}")
    print(f" Quelle (Ist):{runtime_dir}")
    print(f" Ziel (Soll): {golden_dir}")
    print("-" * 80)
    print(f" {'Aktion':<12} | {'Dateiname':<38} | {'Größe':<9} | {'Status'}")
    print("-" * 80)

    # 1. Dateien kopieren / hinzufügen (je nach Modus)
    if mode in ("all", "new", "sync"):
        for name in runtime_sorted:
            src_path = runtime_files[name]
            dst_path = golden_dir / name
            size_kb = f"{src_path.stat().st_size / 1024:.1f} KB"

            is_new = name not in golden_files

            if mode in ("new", "sync") and not is_new:
                # Bereits vorhanden -> überspringen
                continue

            action_label = "ADD_NEW" if is_new else "COPY_ALL"
            ok, sha, msg = copy_screenshot_atomic(src_path, dst_path, dry_run=dry_run)

            if ok:
                success_count += 1
                status_icon = "🟢 OK" if not dry_run else "🟡 DRY-RUN"
            else:
                fail_count += 1
                status_icon = "🔴 FEHLER"

            print(f" {action_label:<12} | {name:<38} | {size_kb:<9} | {status_icon} ({msg})")
            if verbose and sha:
                print(f"   └─ SHA256: {sha}")

            operations.append({
                "action": action_label,
                "file": name,
                "size_bytes": src_path.stat().st_size,
                "sha256": sha,
                "success": ok,
                "message": msg
            })

    # 2. Verwaiste Golden Samples löschen (clean-orphans oder sync)
    if mode in ("clean-orphans", "sync"):
        for name in golden_sorted:
            if name not in runtime_files:
                target = golden_files[name]
                action_label = "CLEAN_ORPHAN"
                if dry_run:
                    print(f" {action_label:<12} | {name:<38} | {'-':<9} | 🟡 DRY-RUN (Würde gelöscht)")
                    operations.append({
                        "action": action_label,
                        "file": name,
                        "success": True,
                        "message": "[DRY-RUN] Würde gelöscht"
                    })
                    deleted_count += 1
                else:
                    try:
                        target.unlink()
                        deleted_count += 1
                        print(f" {action_label:<12} | {name:<38} | {'-':<9} | 🟢 Gelöscht")
                        operations.append({
                            "action": action_label,
                            "file": name,
                            "success": True,
                            "message": "Erfolgreich gelöscht"
                        })
                    except Exception as e:
                        print(f" {action_label:<12} | {name:<38} | {'-':<9} | 🔴 Fehler: {e}")
                        operations.append({
                            "action": action_label,
                            "file": name,
                            "success": False,
                            "message": str(e)
                        })

    print("-" * 80)
    print(f" ERGEBNIS: {success_count} kopiert/aktualisiert, {deleted_count} gelöscht, {fail_count} Fehler.")
    print("=" * 80 + "\n")

    # Audit Log speichern
    audit_file = project_root / "test_specs/3_temp/run_logs/sync_golden_log.json"
    audit_file.parent.mkdir(parents=True, exist_ok=True)
    summary_report = {
        "flow": flow_name or golden_dir.parent.name,
        "mode": mode,
        "dry_run": dry_run,
        "copied_count": success_count,
        "deleted_count": deleted_count,
        "error_count": fail_count,
        "operations": operations
    }
    with open(audit_file, "w", encoding="utf-8") as f:
        json.dump(summary_report, f, indent=2, ensure_ascii=False)

    return summary_report


def main():
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    if hasattr(sys.stderr, "reconfigure"):
        sys.stderr.reconfigure(encoding="utf-8", errors="replace")

    parser = argparse.ArgumentParser(description="sLock Deterministic Golden Screenshot Copy & Sync Tool")
    parser.add_argument("--flow", type=str, default="", help="Name des iFlows (z.B. iflow_clean_state_baseline)")
    parser.add_argument("--mode", type=str, choices=["all", "new", "clean-orphans", "sync"], default="all",
                        help="Modus: all (alle kopieren), new (nur neue kopieren), clean-orphans (verwaiste löschen), sync (new + clean)")
    parser.add_argument("--runtime-dir", type=str, default="test_specs/3_temp/screenshots", help="Pfad zu den Laufzeit-Screenshots")
    parser.add_argument("--golden-dir", type=str, default="", help="Pfad zum golden_screenshots Zielordner")
    parser.add_argument("--files", nargs="+", default=None, help="Optionale Liste spezifischer Dateinamen zum Kopieren/Aktualisieren")
    parser.add_argument("--dry-run", action="store_true", help="Führt eine Simulation durch, ohne Dateien zu ändern")
    parser.add_argument("--verbose", action="store_true", help="Gibt SHA256-Checksummen detailliert aus")

    args = parser.parse_args()
    project_root = Path.cwd()

    try:
        report = sync_golden_samples(
            project_root=project_root,
            flow_name=args.flow,
            mode=args.mode,
            runtime_arg=args.runtime_dir,
            golden_arg=args.golden_dir,
            dry_run=args.dry_run,
            verbose=args.verbose,
            target_files=args.files
        )
        if report["error_count"] > 0:
            sys.exit(1)
        sys.exit(0)
    except Exception as e:
        print(f"\n[FATALER FEHLER] {e}")
        sys.exit(1)


if __name__ == "__main__":
    main()
