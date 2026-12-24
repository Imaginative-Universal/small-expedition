"""Turns one emulator run into evidence: for each story, stills cut at its autoplay steps, the log lines that show them,
and a stamp of the code they were taken from.

  python -B tools/studio/evidence.py <full run> <wind run> <full run, camera stepped back> <nightfall run, camera stepped back>

Clip and log are lined up by the title card: it is gone GONE seconds after the log says that Begin was pressed.
A still shows what was on screen; what it proves is judged by whoever opens it.
"""
import re
import subprocess
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
CODE = "app/src/main/java/com/jamesashley/expedition/"
KIT = "kit/src/main/java/com/jamesashley/expedition/kit/"
F, W, B, N = 0, 1, 2, 3
GONE = 0.54
# story: (code it covers, log lines to keep, stills as (run, log text to find, seconds after it, name, and for a
# close-up the part of the 2160 px frame, as ffmpeg's crop))
STORIES = {
    "story-001-rope": (
        ["sim/Ropes.kt", "sim/Expedition.kt", "play/Grabber.kt", "view/Live.kt"], r"step (0|1|23) |event .*(Tied|Peg)|payout",
        [(F, "event .* Grabbed", 0.70, "pulling-the-first-rope"), (B, "autoplay: step 1 ", 0.6, "tied-at-flag-1"),
         (W, "autoplay: step 23 ", 0.6, "peg-in-the-air")]),
    "story-002-party": (
        ["sim/Party.kt", "view/Puppet.kt"], r"step (1|2|6) |SteppedOn|FlagPlanted",
        [(B, "autoplay: step 1 ", 4.0, "six-on-the-first-rope"), (F, "autoplay: step 2 ", 0.4, "flag-1-planted"),
         (F, "autoplay: step 6 ", 0.4, "flag-2-planted")]),
    "story-003-mountain": (
        ["sim/Mountain.kt", "play/RoomSurfaces.kt"], r"surfaces|room|floor|FlagShown",
        [(B, "FlagShown flag 1", 1.0, "camp-and-flag-1"), (F, "FlagShown flag 3", 1.2, "whole-layout")]),
    "story-004-steep": (
        ["sim/Expedition.kt", "sim/Party.kt", "view/Live.kt"], r"step (3|4|5|6) |walked back|did NOT|TooSteep|TakenBack|rope 1 off|FlagShown",
        [(F, "steep=true", -0.25, "red-while-pulled"), (F, "TooSteep", -0.6, "the-leader-tugs"),
         (F, "autoplay: step 5 ", 1.2, "both-hops-and-flag-3")]),
    "story-005-look": (
        ["sim/Expedition.kt", "play/Grabber.kt", "view/ClimbView.kt"], r"step (7|8) ",
        [(B, "autoplay: step 7 ", -0.5, "ghost-rope", "620:620:850:820"), (F, "autoplay: step 8 ", -0.4, "gaze-pull-to-flag-3"),
         (F, "autoplay: step 8 ", 0.6, "tied-by-gaze")]),
    "story-006-wind": (
        ["sim/Weather.kt", "sim/Party.kt", "view/Live.kt", "view/ClimbView.kt"],
        r"step (9|10|11|21|22|23|24) |Gust|Slipped|Rescued|Fell|lifted|wind:|Dusk",
        [(F, "Slipped", 1.9, "one-slipped", "760:760:760:480"), (F, "Rescued", 0.3, "lifted-back", "760:760:760:480"), (F, "GustBlow", 1.2, "the-gust-blows"),
         (W, "Fell", 0.7, "falling", "760:760:760:480"), (W, "DuskWarn", 1.5, "dusk"),
         (W, "Slipped 4", 2.2, "two-hang-apart", "760:760:760:480")]),
    "story-007-result": (
        ["TheGame.kt", "ui/Panels.kt", "ui/Poster.kt", "ui/ResultText.kt", "KIT/Host.kt", "KIT/ui/Heading.kt"], r"step (0|12|13|14|24|27|29|30|31|32|33) |bar:|menu:|^\S+ quit|press:|title:|Done",
        [(F, "title: ready", 2.6, "title"), (F, "'menu' at", 3.0, "menu"), (B, "autoplay: step 13 ", 1.5, "result"),
         (F, "autoplay: step 14 ", 1.0, "camp-again-after-restart"), (N, "autoplay: step 27 ", 1.5, "result-at-dusk"),
         (N, "step 28 ", 3.4, "asks-before-restart"), (N, "'quit' at", 1.8, "asks-before-quit"),
         (F, "autoplay: step 31 ", 0.8, "bar-restart-leads-to-the-camp")]),
    "story-008-sound": (
        ["audio/Sounds.kt", "audio/Snd.kt", "audio/Tape.kt"], r"sounds?:|wind:|GustWarn|GustBlow|menu:|'menu|step (12|25|26|27|28) ",
        [(F, "GustWarn", 1.5, "wind-warning"), (F, "'menu' at", 3.0, "menu-open"), (W, "'menu' at", 1.5, "menu-open-in-the-wind")]),
    "story-009-figures": (
        ["view/Paint.kt", "view/Puppet.kt", "view/Props.kt", "view/ClimbView.kt", "view/TitleView.kt"],
        r"view:|climb cost|frames:|title view",
        [(F, "title: ready", 2.6, "six-at-the-title"), (F, "TooSteep", -0.6, "six-at-flag-1", "760:760:1240:1400"),
         (F, "autoplay: step 6 ", 0.4, "six-near-flag-2", "760:760:640:640"),
         (B, "autoplay: step 5 ", 3.0, "camp-rope-and-flags-at-a-glance")]),
}
LINE = re.compile(r"^\d\d-\d\d (\d\d):(\d\d):([\d.]+)\s+\d+\s+\d+ [IWE] SmallExpedition: (.*)")


def read(run):
    """The app's own log lines of a run: (second of the day, time and text)."""
    out = []
    for raw in (ROOT / "shots" / run / "logcat.txt").read_text(encoding="utf-8", errors="replace").splitlines():
        m = LINE.match(raw)
        if m and not m[4].startswith("pose:"):
            out.append((int(m[1]) * 3600 + int(m[2]) * 60 + float(m[3]), raw[6:18] + " " + m[4]))
    return out


def offset(run, log):
    """Clip time minus log time (from the log's first app line)."""
    size, per = 216, 8
    raw = subprocess.run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-i", str(ROOT / "shots" / run / "raw.mp4"), "-t", "12", "-vf",
                          f"fps={per},scale={size}:{size}", "-f", "rawvideo", "-pix_fmt", "rgb24", "-"], capture_output=True).stdout
    step = size * size * 3
    seen = False
    for i in range(len(raw) // step):
        card = Image.frombytes("RGB", (size, size), raw[i * step:(i + 1) * step]).crop((70, 95, 150, 160)).tobytes()
        cream = sum(1 for k in range(0, len(card), 3) if card[k] > 215 and 195 < card[k + 1] < 235 and 150 < card[k + 2] < 205)
        if cream > 300:
            seen = True
        elif seen:
            begin = next(t for t, s in log if "'begin' at" in s) - log[0][0]
            return i / per - (begin + GONE)
    raise SystemExit(f"{run}: the title card was not found in the clip")


def main():
    runs = sys.argv[1:5]
    logs = [read(r) for r in runs]
    start = [log[0][0] for log in logs]
    off = [offset(r, log) for r, log in zip(runs, logs)]
    print("offsets", ["%.2f" % x for x in off])
    code_at = [(ROOT / "shots" / r / "commit.txt").read_text().strip() for r in runs]
    for story, (code, keep, stills) in STORIES.items():
        out = ROOT / "production/qa/evidence" / story
        out.mkdir(parents=True, exist_ok=True)
        jobs = []
        for i, (r, find, after, name, *part) in enumerate(stills, 1):
            at = next((t for t, s in logs[r] if re.search(find, s)), None)
            if at is None:
                print("MISSING in the log:", story, find)
                continue
            to = out / f"{i:02d}-{name}.png"
            sec = at + after - start[r] + off[r]
            cmd = ["ffmpeg", "-hide_banner", "-loglevel", "error", "-y", "-ss", f"{sec:.2f}", "-i",
                   str(ROOT / "shots" / runs[r] / "raw.mp4"), "-frames:v", "1", "-vf",
                   f"crop={part[0]},scale=1080:1080" if part else "scale=1080:1080", str(to)]
            jobs.append((to, subprocess.Popen(cmd)))
        for to, job in jobs:
            job.wait()
            print("ok" if to.exists() and job.returncode == 0 else "NO PICTURE", to.relative_to(ROOT))
        with open(out / "log.txt", "w", encoding="utf-8", newline="\n") as f:
            for r in (F, W, B, N):
                f.write(f"# emulator run {runs[r]}, app code at commit {code_at[r]}; lines matching: {keep}\n")
                f.writelines(s + "\n" for _, s in logs[r] if re.search(keep, s))
        stamp = subprocess.run(["bash", ".claude/scripts/review-receipts.sh", "hash"] + [c.replace("KIT/", KIT) if c.startswith("KIT/") else CODE + c for c in code],
                               cwd=ROOT, capture_output=True, text=True)
        (out / "stamp.txt").write_text(stamp.stdout, encoding="utf-8", newline="\n")
        if stamp.returncode or not stamp.stdout.strip():
            print("STAMP FAILED", story, stamp.stderr[:200])


main()
