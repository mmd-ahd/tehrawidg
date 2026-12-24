#!/usr/bin/env python3
"""Generate one image with the Antigravity CLI and log it. Development only.

usage: agy_image.py <slug> <prompt-file>
Writes art/raw/<nnn>-<slug>.<ext> and appends to art/PROMPTS.md. A lock file
keeps it to one agy job at a time.

Uses the isolated, plugin-free agy profile when it exists: MCP servers in the
interactive profile can block a headless run indefinitely.
"""
import datetime, fcntl, json, os, pathlib, shutil, subprocess, sys, time

ROOT = pathlib.Path(__file__).resolve().parent.parent
STYLE = ("original 16-bit pixel art, crisp square pixels, limited palette, flat side view, "
         "light from upper left, no text, no logos, no watermark, no anti-aliasing, no blur")
EXTS = {".png", ".jpg", ".jpeg", ".webp"}


def main():
    slug, prompt_file = sys.argv[1], pathlib.Path(sys.argv[2])
    prompt = " ".join(prompt_file.read_text().split()) + " Style: " + STYLE + "."
    home = pathlib.Path(os.environ.get("AGY_HOME", "~/envs/gemini-agent/home")).expanduser()
    env = dict(os.environ)
    if home.is_dir():
        env["HOME"] = str(home)
    else:
        home = pathlib.Path.home()
    brain = home / ".gemini/antigravity-cli/brain"
    raw = ROOT / "art/raw"
    raw.mkdir(parents=True, exist_ok=True)
    with open(raw / ".lock", "w") as lock:
        fcntl.flock(lock, fcntl.LOCK_EX)
        start = time.time()
        ask = ("Call the built-in generate_image tool exactly once with the prompt between the markers, "
               "unchanged. Do not draw with code. Do not copy the file. Reply only with its absolute path.\n"
               f"<<<{prompt}>>>")
        run = subprocess.run(["agy", "--model", "gemini-4-carbon-low", "--output-format", "json", "-p", ask],
                             env=env, capture_output=True, text=True, timeout=480, cwd=raw)
        found = sorted((p for p in brain.rglob("*") if p.suffix.lower() in EXTS and p.stat().st_mtime >= start),
                       key=lambda p: p.stat().st_mtime)
        if not found:
            sys.exit(f"no image produced (exit {run.returncode})\n{run.stdout[-1500:]}\n{run.stderr[-1500:]}")
        num = 1 + max([int(p.name[:3]) for p in raw.iterdir() if p.name[:3].isdigit()], default=-1)
        out = raw / f"{num:03d}-{slug}{found[-1].suffix.lower()}"
        shutil.copy2(found[-1], out)
        with open(ROOT / "art/PROMPTS.md", "a") as log:
            log.write(f"\n## {num:03d} {slug}\n\n- Date: {datetime.datetime.now():%Y-%m-%d %H:%M}\n"
                      f"- Output: `{out.relative_to(ROOT)}`\n- Prompt: {prompt}\n")
        print(f"{out} ({time.time() - start:.0f}s, {len(found)} image(s))")


main()
