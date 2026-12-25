"""Compare CPU and memory of the two Pulse apps on one connected Android device.

usage: python bench/bench.py OUT.json [rounds]
CPU is process user+system time from /proc/PID/stat, as % of one core.
"""
import ctypes, json, re, statistics, subprocess, sys, time

ADB = r"C:\Users\sonof\Android\Sdk\platform-tools\adb.exe"
APPS = {"blood": "com.harryawk.pulse", "kotlin": "com.harryawk.pulsekotlin"}
TAP = {"lab": (858, 2225)}
SECONDS = 15


def sh(cmd):
    return subprocess.run([ADB, "shell", cmd], capture_output=True, text=True, check=True).stdout


def sample(pid):
    """(device seconds, process CPU seconds)"""
    up, stat = sh(f"cat /proc/uptime /proc/{pid}/stat").splitlines()
    f = stat.rsplit(")", 1)[1].split()
    return float(up.split()[0]), (int(f[11]) + int(f[12])) / 100


def host_times():
    idle, kernel, user = (ctypes.c_ulonglong() for _ in range(3))
    ctypes.windll.kernel32.GetSystemTimes(ctypes.byref(idle), ctypes.byref(kernel), ctypes.byref(user))
    return idle.value, kernel.value + user.value  # kernel includes idle


def measure(pid, pkg):
    """CPU % of one core, frames per second shown, and how busy the PC was, over one window."""
    h0 = host_times()
    t0, c0 = sample(pid)
    f0 = float(sh("dumpsys SurfaceFlinger --timestats -enable -clear; cat /proc/uptime").split()[-2])
    time.sleep(SECONDS)
    dump = sh("cat /proc/uptime; dumpsys SurfaceFlinger --timestats -dump")
    t1, c1 = sample(pid)
    h1 = host_times()
    if pkg + "/" not in sh("dumpsys activity activities | grep topResumedActivity"):
        raise RuntimeError(f"{pkg} lost the foreground, so this run is not valid")
    frames = [int(n) for n in re.findall(rf"layerName = .*{re.escape(pkg)}/.*\n(?:.*\n)*?totalFrames = (\d+)", dump)]
    if not max(frames, default=0):
        raise RuntimeError(f"{pkg} drew nothing")
    return {
        "cpu": round(100 * (c1 - c0) / (t1 - t0), 2),
        "fps": round(max(frames, default=0) / (float(dump.split()[0]) - f0), 1),
        "host": round(100 * (1 - (h1[0] - h0[0]) / (h1[1] - h0[1])), 1),
    }


def memory(pkg):
    for _ in range(5):  # dumpsys gives up when the device is busy
        out = sh(f"dumpsys meminfo {pkg}")
        if "TOTAL PSS" in out:
            break
        time.sleep(3)
    return {k: round(int(re.search(rf"TOTAL {k}:\s+(\d+)", out)[1]) / 1024, 1) for k in ("PSS", "RSS")}


def wait_until_quiet():
    def busy():
        v = [int(x) for x in sh("head -1 /proc/stat").split()[1:]]
        return sum(v), v[3] + v[4]
    for _ in range(40):
        a = busy()
        time.sleep(3)
        b = busy()
        if (b[1] - a[1]) / (b[0] - a[0]) > 0.85:
            return
    raise RuntimeError("device never became quiet")


def one_run(pkg):
    for other in APPS.values():
        sh(f"am force-stop {other}")
    wait_until_quiet()
    launch = sh(f"am start -W -n {pkg}/.MainActivity")
    r = {"launch_ms": int(re.search(r"TotalTime: (\d+)", launch)[1])}
    pid = sh(f"pidof {pkg}").strip()
    time.sleep(25)  # let startup work finish; Android's first full GC later adds 5-7 MB to any app
    for scene, taps in (("breathe", []), ("lab", ["lab"])):
        for t in taps:
            sh("input tap %d %d" % TAP[t])
            time.sleep(1)
        time.sleep(3)
        r.update({f"{scene}_{k}": v for k, v in measure(pid, pkg).items()})
        if scene == "lab":  # both apps print their live FPS here
            png = subprocess.run([ADB, "exec-out", "screencap", "-p"], capture_output=True, check=True).stdout
            open(f"{sys.argv[1]}.{pkg}.lab.png", "wb").write(png)
        m = memory(pkg)
        r[f"{scene}_pss"], r[f"{scene}_rss"] = m["PSS"], m["RSS"]
    return r


def main():
    out, rounds = sys.argv[1], int(sys.argv[2]) if len(sys.argv) > 2 else 3
    runs = {a: [] for a in APPS}
    for i in range(rounds):
        for app in list(APPS)[:: 1 if i % 2 == 0 else -1]:  # alternate order
            runs[app].append(one_run(APPS[app]))
            print(i, app, runs[app][-1], flush=True)
            median = {a: {k: statistics.median(r[k] for r in rs) for k in rs[0]} for a, rs in runs.items() if rs}
            with open(out, "w") as f:
                json.dump({"device": sh("getprop ro.build.fingerprint").strip(), "median": median, "runs": runs}, f, indent=1)
    print(json.dumps(median, indent=1))


main()
