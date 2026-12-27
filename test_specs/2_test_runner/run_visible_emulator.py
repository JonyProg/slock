import ctypes
from ctypes import wintypes
import os
import subprocess
import sys
import time

kernel32 = ctypes.windll.kernel32


class STARTUPINFO(ctypes.Structure):
    _fields_ = [
        ('cb', wintypes.DWORD),
        ('lpReserved', wintypes.LPWSTR),
        ('lpDesktop', wintypes.LPWSTR),
        ('lpTitle', wintypes.LPWSTR),
        ('dwX', wintypes.DWORD),
        ('dwY', wintypes.DWORD),
        ('dwXSize', wintypes.DWORD),
        ('dwYSize', wintypes.DWORD),
        ('dwXCountChars', wintypes.DWORD),
        ('dwYCountChars', wintypes.DWORD),
        ('dwFillAttribute', wintypes.DWORD),
        ('dwFlags', wintypes.DWORD),
        ('wShowWindow', wintypes.WORD),
        ('cbReserved2', wintypes.WORD),
        ('lpReserved2', ctypes.c_char_p),
        ('hStdInput', wintypes.HANDLE),
        ('hStdOutput', wintypes.HANDLE),
        ('hStdError', wintypes.HANDLE),
    ]


class PROCESS_INFORMATION(ctypes.Structure):
    _fields_ = [
        ('hProcess', wintypes.HANDLE),
        ('hThread', wintypes.HANDLE),
        ('dwProcessId', wintypes.DWORD),
        ('dwThreadId', wintypes.DWORD),
    ]


def log(msg: str) -> None:
    print(f"[{time.strftime('%H:%M:%S')}] {msg}", flush=True)


def get_sdk_dir() -> str:
    candidates = [
        os.environ.get("ANDROID_HOME"),
        os.environ.get("ANDROID_SDK_ROOT"),
        os.path.join(os.environ.get("LOCALAPPDATA", ""), "Android", "Sdk"),
        os.path.expanduser("~/AppData/Local/Android/Sdk"),
    ]
    for candidate in candidates:
        if candidate and os.path.exists(candidate):
            return candidate
    return os.path.join(os.environ.get("LOCALAPPDATA", ""), "Android", "Sdk")


def main() -> None:
    sdk_dir = get_sdk_dir()
    adb = os.path.join(sdk_dir, "platform-tools", "adb.exe")
    emulator_exe = os.path.join(sdk_dir, "emulator", "emulator.exe")

    log(f"Using Android SDK at: {sdk_dir}")
    log("Cleaning up any existing emulator processes...")
    os.system(f'"{adb}" -s emulator-5554 emu kill >nul 2>&1')
    time.sleep(1)
    os.system("taskkill /F /IM emulator.exe /IM qemu-system-x86_64.exe >nul 2>&1")
    time.sleep(1)

    si = STARTUPINFO()
    si.cb = ctypes.sizeof(STARTUPINFO)
    si.lpDesktop = "WinSta0\\Default"
    pi = PROCESS_INFORMATION()

    args = f'"{emulator_exe}" -avd Pixel_10_Pro -netdelay none -netspeed full'
    workdir = os.path.join(sdk_dir, "emulator")
    flags = 0x00000010  # CREATE_NEW_CONSOLE

    log("Launching Pixel_10_Pro on interactive desktop (WinSta0\\Default)...")
    res = kernel32.CreateProcessW(
        emulator_exe,
        args,
        None,
        None,
        False,
        flags,
        None,
        workdir,
        ctypes.byref(si),
        ctypes.byref(pi),
    )

    if not res:
        err = kernel32.GetLastError()
        log(f"Failed to launch emulator. Error: {err}")
        sys.exit(1)

    log(f"Process created successfully! PID: {pi.dwProcessId}")
    kernel32.CloseHandle(pi.hThread)

    log("Waiting for emulator to appear in adb...")
    for _ in range(60):
        try:
            out = subprocess.check_output([adb, "devices"], text=True)
            if "emulator-5554" in out and "offline" not in out:
                log("emulator-5554 online in adb!")
                break
        except Exception:
            pass
        time.sleep(1)

    log("Waiting for boot completion (sys.boot_completed=1)...")
    for _ in range(120):
        try:
            out = subprocess.check_output(
                [adb, "-s", "emulator-5554", "shell", "getprop", "sys.boot_completed"],
                text=True,
            ).strip()
            if out == "1":
                log("Boot completed!")
                break
        except Exception:
            pass
        time.sleep(2)

    log("Waking screen and configuring Maestro stability settings...")
    subprocess.run([adb, "-s", "emulator-5554", "shell", "input", "keyevent", "82"], check=False)
    subprocess.run([adb, "-s", "emulator-5554", "shell", "settings", "put", "system", "screen_off_timeout", "2147483647"], check=False)
    subprocess.run([adb, "-s", "emulator-5554", "shell", "settings", "put", "secure", "back_gesture_inset_scale_left", "0"], check=False)
    subprocess.run([adb, "-s", "emulator-5554", "shell", "settings", "put", "secure", "back_gesture_inset_scale_right", "0"], check=False)
    subprocess.run([adb, "-s", "emulator-5554", "shell", "settings", "put", "global", "window_animation_scale", "0"], check=False)
    subprocess.run([adb, "-s", "emulator-5554", "shell", "settings", "put", "global", "transition_animation_scale", "0"], check=False)
    subprocess.run([adb, "-s", "emulator-5554", "shell", "settings", "put", "global", "animator_duration_scale", "0"], check=False)
    subprocess.run([adb, "-s", "emulator-5554", "shell", "wm", "density", "reset"], check=False)

    log("Pixel_10_Pro is ready and visible on desktop.")
    kernel32.WaitForSingleObject(pi.hProcess, 0xFFFFFFFF)
    log("Emulator process terminated.")
    kernel32.CloseHandle(pi.hProcess)


if __name__ == "__main__":
    main()
