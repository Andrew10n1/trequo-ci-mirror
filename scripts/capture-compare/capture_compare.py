#!/usr/bin/env python3
"""Trequo capture comparison: reference video vs Android capture.

Staging copy; lands later as scripts/capture-compare/. Not a CI gate.
Requires ffmpeg/ffprobe on PATH and Pillow for measure/contact-sheet.
Missing references (Reel, Inside Run) are reported, never substituted.
"""
import argparse, glob, json, math, os, shutil, subprocess, sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
DEFAULT_CONFIG = HERE / "references.json"
FONT_CANDIDATES = ["/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
                   "/usr/share/fonts/truetype/noto/NotoSans-Regular.ttf"]

def die(msg, code=2):
    print(f"error: {msg}", file=sys.stderr); raise SystemExit(code)

def need(tool):
    if not shutil.which(tool): die(f"{tool} not on PATH")

def run(cmd):
    print("+", " ".join(str(c) for c in cmd), file=sys.stderr)
    r = subprocess.run(cmd, capture_output=True, text=True)
    if r.returncode: die(f"command failed ({r.returncode}):\n{r.stderr[-2000:]}")
    return r

def probe(path):
    """ffprobe -> dict(duration_s, fps, width, height, frames, codec)."""
    need("ffprobe")
    if not Path(path).exists(): die(f"no such file: {path}")
    r = run(["ffprobe","-v","error","-select_streams","v:0",
             "-show_entries","stream=width,height,avg_frame_rate,nb_frames,codec_name",
             "-show_entries","format=duration","-of","json",str(path)])
    d = json.loads(r.stdout); s = (d.get("streams") or [{}])[0]
    num, _, den = (s.get("avg_frame_rate") or "0/1").partition("/")
    fps = float(num)/float(den or 1) if float(den or 1) else 0.0
    return {"path": str(path), "duration_s": round(float(d.get("format",{}).get("duration",0)),3),
            "fps": round(fps,3), "width": s.get("width"), "height": s.get("height"),
            "frames": int(s["nb_frames"]) if str(s.get("nb_frames","")).isdigit() else None,
            "codec": s.get("codec_name")}

def load_config(path):
    p = Path(path).expanduser()
    if not p.exists(): die(f"config not found: {p}")
    return json.loads(p.read_text())

def resolve_clip(cfg, name):
    clip = cfg.get("clips",{}).get(name)
    if clip is None: die(f"unknown clip '{name}' (have: {', '.join(cfg.get('clips',{}))})")
    pat = clip.get("file_glob")
    if clip.get("missing") or not pat: return clip, None
    hits = sorted(glob.glob(os.path.expanduser(pat), recursive=True))
    return clip, (hits[0] if hits else None)

def window_of(clip, name):
    wins = clip.get("windows",{})
    if name is None:
        if not wins: die("clip has no windows")
        name = next(iter(wins))
    if name not in wins: die(f"unknown window '{name}' (have: {', '.join(wins)})")
    w = wins[name]; return name, float(w["start_s"]), float(w["end_s"])

# ---------------------------------------------------------------- measure core
def _luminance(img):
    return img.convert("L")

def landing_diff_pct(a, b, stride=6, threshold=12):
    """Critique method: % sampled pixels (stride 6) with luminance delta > 12.
    a/b: PIL Images; b is resized to a if sizes differ (noted by caller)."""
    la, lb = _luminance(a), _luminance(b)
    if lb.size != la.size: lb = lb.resize(la.size)
    pa, pb = la.load(), lb.load(); w, h = la.size
    changed = total = 0
    for y in range(0, h, stride):
        for x in range(0, w, stride):
            total += 1
            if abs(pa[x,y] - pb[x,y]) > threshold: changed += 1
    return round(100.0*changed/total, 4) if total else 0.0

def frame_to_frame_pct(images, stride=6, threshold=12):
    """Consecutive-frame landing-diff % for a PIL image sequence."""
    return [landing_diff_pct(images[i], images[i+1], stride, threshold)
            for i in range(len(images)-1)]

def geometry_report(geo):
    """Peek/mask/dock from a config dict (px + density), as printed by
    CaptureSetShotsTest CAPTURE lines. All keys optional."""
    density = float(geo.get("density", 3.0)); out = {"density": density}
    if "peek_px" in geo:
        out["peek_dp"] = round(geo["peek_px"]/density, 2)
        if geo.get("frame_width_px"):
            out["peek_share_of_width"] = round(geo["peek_px"]/geo["frame_width_px"], 4)
    if "mask_ramp_px" in geo:
        out["mask_ramp_dp"] = round(geo["mask_ramp_px"]/density, 2)
    if "dock_bounds_px" in geo:
        l,t,r,b = geo["dock_bounds_px"]
        out["dock_bounds_dp"] = [round(v/density,2) for v in (l,t,r,b)]
        out["dock_size_dp"] = [round((r-l)/density,2), round((b-t)/density,2)]
    if "hero_bounds_px" in geo:
        l,t,r,b = geo["hero_bounds_px"]
        out["hero_bounds_dp"] = [round(v/density,2) for v in (l,t,r,b)]
        if geo.get("frame_height_px"):
            out["hero_share_of_height"] = round((b-t)/geo["frame_height_px"], 4)
    return out

def duration_delta_pct(ref_s, android_s):
    return round(100.0*(android_s-ref_s)/ref_s, 2) if ref_s else None

# ---------------------------------------------------------------- ffmpeg ops
def cut(src, start, end, out, fps=30):
    need("ffmpeg"); Path(out).parent.mkdir(parents=True, exist_ok=True)
    run(["ffmpeg","-y","-v","error","-ss",str(start),"-to",str(end),"-i",str(src),
         "-vf",f"fps={fps}","-an","-c:v","libx264","-pix_fmt","yuv420p","-crf","20",str(out)])
    return probe(out)

def extract_frame(src, at_s, out, height=None):
    need("ffmpeg"); Path(out).parent.mkdir(parents=True, exist_ok=True)
    vf = f"scale=-2:{height}" if height else "null"
    t = at_s
    for _ in range(6):  # seeking at/near EOF can yield no frame; step back
        run(["ffmpeg","-y","-v","error","-ss",f"{max(t,0):.3f}","-i",str(src),
             "-frames:v","1","-vf",vf,str(out)])
        if Path(out).exists() and Path(out).stat().st_size: return out
        t -= 0.1
    die(f"could not extract frame at {at_s}s from {src}")

def _drawtext(label, font):
    esc = label.replace("\\","\\\\").replace(":","\\:").replace("'","\\'")
    f = f"fontfile={font}:" if font else ""
    return (f"drawtext={f}text='{esc}':x=10:y=10:fontsize=28:fontcolor=white:"
            "box=1:boxcolor=black@0.55:boxborderw=8")

def side_by_side(ref, android, out, height=540, fps=30, slowmo=False,
                 ref_label="REFERENCE", android_label="ANDROID", frames_dir=None):
    """hstack reference|android, same height/fps, trimmed to the shorter cut.
    Optional 0.25x slow-mo. Optionally extract start/mid/end frames both sides."""
    need("ffmpeg")
    pr, pa = probe(ref), probe(android)
    dur = min(pr["duration_s"], pa["duration_s"])
    if dur <= 0: die("zero-duration input")
    font = next((f for f in FONT_CANDIDATES if Path(f).exists()), None)
    speed = 0.25 if slowmo else 1.0
    def chain(label):
        return (f"trim=0:{dur},setpts=(PTS-STARTPTS)/{speed},fps={fps},"
                f"scale=-2:{height}:flags=lanczos,setsar=1,{_drawtext(label,font)}")
    Path(out).parent.mkdir(parents=True, exist_ok=True)
    run(["ffmpeg","-y","-v","error","-i",str(ref),"-i",str(android),
         "-filter_complex",f"[0:v]{chain(ref_label)}[l];[1:v]{chain(android_label)}[r];[l][r]hstack=inputs=2[v]",
         "-map","[v]","-an","-c:v","libx264","-pix_fmt","yuv420p","-crf","22",
         "-t",str(dur/speed),str(out)])
    result = {"out": str(out), "trimmed_to_s": dur, "slowmo": slowmo,
              "reference": pr, "android": pa,
              "duration_delta_pct_android_vs_ref": duration_delta_pct(pr["duration_s"], pa["duration_s"]),
              "output": probe(out)}
    if frames_dir:
        fd = Path(frames_dir); fd.mkdir(parents=True, exist_ok=True)
        result["frames"] = {}
        for tag, t in [("start",0.0),("mid",dur/2),("end",max(dur-1.0/fps,0))]:
            result["frames"][tag] = {
                "reference": str(extract_frame(ref,t,fd/f"ref-{tag}.png",height)),
                "android":   str(extract_frame(android,t,fd/f"android-{tag}.png",height))}
    return result

def contact_sheet(ref, android, out, height=360, ref_label="REFERENCE", android_label="ANDROID"):
    """Annotated 2-row (ref/android) x start/mid/end grid PNG via PIL."""
    from PIL import Image, ImageDraw
    pr, pa = probe(ref), probe(android); dur = min(pr["duration_s"], pa["duration_s"])
    tmp = Path(out).parent / ".contact-tmp"; tmp.mkdir(parents=True, exist_ok=True)
    rows = []
    for side, src in [(ref_label,ref),(android_label,android)]:
        cells = []
        for tag, t in [("start",0.0),("mid",dur/2),("end",max(dur-1/30,0))]:
            p = extract_frame(src,t,tmp/f"{side}-{tag}.png",height)
            cells.append((tag, Image.open(p).convert("RGB")))
        rows.append((side,cells))
    cw = max(c.width for _,cells in rows for _,c in cells); label_h = 28
    sheet = Image.new("RGB",(cw*3,(height+label_h)*2),(18,18,18)); d = ImageDraw.Draw(sheet)
    for r,(side,cells) in enumerate(rows):
        for c,(tag,img) in enumerate(cells):
            x,y = c*cw, r*(height+label_h)
            sheet.paste(img,(x+(cw-img.width)//2,y+label_h))
            d.text((x+8,y+6),f"{side} {tag}",fill=(255,255,255))
    Path(out).parent.mkdir(parents=True, exist_ok=True); sheet.save(out)
    shutil.rmtree(tmp, ignore_errors=True)
    return {"out":str(out),"size":sheet.size,"trimmed_to_s":dur}

def capture_contact_sheet(capture_dir, out, cols=7, thumb_h=320):
    """Grid of Robolectric capture-*.png (capture-{home,learn,reader}-{fwd,rev}-tNNN.png)."""
    from PIL import Image, ImageDraw
    files = sorted(Path(capture_dir).glob("capture-*.png"))
    if not files: die(f"no capture-*.png in {capture_dir}")
    thumbs = []
    for f in files:
        im = Image.open(f).convert("RGB"); w = round(im.width*thumb_h/im.height)
        thumbs.append((f.name, im.resize((w,thumb_h))))
    cw = max(t.width for _,t in thumbs); rows = math.ceil(len(thumbs)/cols); label_h = 22
    sheet = Image.new("RGB",(cw*cols,(thumb_h+label_h)*rows),(18,18,18)); d = ImageDraw.Draw(sheet)
    for i,(name,img) in enumerate(thumbs):
        x,y = (i%cols)*cw,(i//cols)*(thumb_h+label_h)
        sheet.paste(img,(x,y+label_h)); d.text((x+4,y+4),name,fill=(255,255,255))
    Path(out).parent.mkdir(parents=True, exist_ok=True); sheet.save(out)
    return {"out":str(out),"frames":len(files),"size":sheet.size}

# ---------------------------------------------------------------- CLI
def emit(obj, report=None):
    text = json.dumps(obj, indent=2, default=str); print(text)
    if report:
        Path(report).parent.mkdir(parents=True, exist_ok=True)
        Path(report).write_text("# Capture report\n\n```json\n"+text+"\n```\n\n"
            "Gap/reason/next correction: fill in after viewing side-by-side. "
            "Never mark done on stills alone; frame pacing needs device/emulator capture.\n")

def main(argv=None):
    ap = argparse.ArgumentParser(prog="capture_compare.py", description=__doc__)
    ap.add_argument("--config", default=str(DEFAULT_CONFIG))
    sub = ap.add_subparsers(dest="cmd", required=True)

    p = sub.add_parser("probe"); p.add_argument("files", nargs="*"); p.add_argument("--clip")
    p = sub.add_parser("cut-reference"); p.add_argument("--clip", required=True)
    p.add_argument("--window"); p.add_argument("--out"); p.add_argument("--all", action="store_true")
    p.add_argument("--outdir", default="cuts")
    p = sub.add_parser("side-by-side"); p.add_argument("--reference", required=True)
    p.add_argument("--android", required=True); p.add_argument("--out", required=True)
    p.add_argument("--height", type=int, default=540); p.add_argument("--fps", type=int, default=30)
    p.add_argument("--slowmo", action="store_true"); p.add_argument("--frames-dir")
    p.add_argument("--ref-label", default="REFERENCE"); p.add_argument("--android-label", default="ANDROID")
    p.add_argument("--report")
    p = sub.add_parser("measure"); p.add_argument("--a"); p.add_argument("--b")
    p.add_argument("--sequence", help="dir of PNGs: consecutive frame-to-frame diff")
    p.add_argument("--stride", type=int, default=6); p.add_argument("--threshold", type=int, default=12)
    p.add_argument("--geometry", help="JSON file: peek_px/mask_ramp_px/dock_bounds_px/hero_bounds_px/density/frame_*_px")
    p.add_argument("--report")
    p = sub.add_parser("contact-sheet"); p.add_argument("--reference"); p.add_argument("--android")
    p.add_argument("--capture-dir"); p.add_argument("--out", required=True)
    p.add_argument("--height", type=int, default=360)
    p.add_argument("--ref-label", default="REFERENCE"); p.add_argument("--android-label", default="ANDROID")
    p = sub.add_parser("verify"); p.add_argument("--android"); p.add_argument("--strict", action="store_true")
    args = ap.parse_args(argv); cfg = load_config(args.config)

    if args.cmd == "probe":
        files = list(args.files)
        if args.clip:
            clip, f = resolve_clip(cfg, args.clip)
            if not f: die(f"clip '{args.clip}' missing/not found (glob={clip.get('file_glob')}) — do not substitute")
            files.append(f)
        if not files: die("probe needs files or --clip")
        emit([probe(f) for f in files])

    elif args.cmd == "cut-reference":
        clip, f = resolve_clip(cfg, args.clip)
        if not f: die(f"clip '{args.clip}' missing/not found — flagged, not faked")
        names = list(clip.get("windows",{})) if args.all else [args.window]
        results = []
        for n in names:
            wname, s, e = window_of(clip, n)
            out = args.out if (args.out and not args.all) else str(Path(args.outdir)/f"{args.clip}-{wname}.mp4")
            results.append({"clip":args.clip,"window":wname,"start_s":s,"end_s":e,
                            "destination":clip.get("destination"),"cut":cut(f,s,e,out)})
        emit(results)

    elif args.cmd == "side-by-side":
        emit(side_by_side(args.reference,args.android,args.out,args.height,args.fps,
                          args.slowmo,args.ref_label,args.android_label,args.frames_dir), args.report)

    elif args.cmd == "measure":
        from PIL import Image
        result = {"method": f"% sampled pixels stride={args.stride} luminance delta>{args.threshold}"}
        if args.a and args.b:
            ia, ib = Image.open(args.a), Image.open(args.b)
            result.update({"a":args.a,"b":args.b,"a_size":ia.size,"b_size":ib.size,
                           "resized_b_to_a": ia.size != ib.size,
                           "landing_diff_pct": landing_diff_pct(ia,ib,args.stride,args.threshold),
                           "tolerance_pct": 0.5})
            result["within_tolerance"] = result["landing_diff_pct"] < 0.5
        if args.sequence:
            files = sorted(Path(args.sequence).glob("*.png"))
            if len(files) < 2: die(f"need >=2 PNGs in {args.sequence}")
            imgs = [Image.open(f) for f in files]
            result["sequence"] = {"files":[f.name for f in files],
                                  "frame_to_frame_diff_pct": frame_to_frame_pct(imgs,args.stride,args.threshold)}
        if args.geometry:
            result["geometry"] = geometry_report(json.loads(Path(args.geometry).read_text()))
        if len(result) == 1: die("measure needs --a/--b, --sequence, or --geometry")
        emit(result, args.report)

    elif args.cmd == "contact-sheet":
        if args.capture_dir: emit(capture_contact_sheet(args.capture_dir,args.out))
        elif args.reference and args.android:
            emit(contact_sheet(args.reference,args.android,args.out,args.height,args.ref_label,args.android_label))
        else: die("contact-sheet needs --capture-dir or --reference + --android")

    elif args.cmd == "verify":
        gaps, clips = [], {}
        for name, clip in cfg.get("clips",{}).items():
            _, f = resolve_clip(cfg, name)
            if not f:
                gaps.append(f"{name}: MISSING (glob={clip.get('file_glob')}) — do not fake/substitute")
                clips[name] = {"present": False, "destination": clip.get("destination")}
            else:
                info = probe(f); clips[name] = {"present": True, **info,
                    "expected": clip.get("expected"), "destination": clip.get("destination"),
                    "windows": clip.get("windows")}
                exp = clip.get("expected") or {}
                if exp.get("duration_s") and abs(info["duration_s"]-exp["duration_s"]) > 0.6:
                    gaps.append(f"{name}: duration {info['duration_s']}s vs expected ~{exp['duration_s']}s")
                if exp.get("width") and (info["width"],info["height"]) != (exp["width"],exp["height"]):
                    gaps.append(f"{name}: {info['width']}x{info['height']} vs expected {exp['width']}x{exp['height']}")
        android = None
        if args.android:
            if Path(args.android).exists(): android = probe(args.android)
            else: gaps.append(f"android capture not found: {args.android}")
        else: gaps.append("no Android capture supplied (--android) — frame pacing not proven")
        emit({"clips":clips,"android":android,"gaps":gaps,
              "note":"Robolectric capture PNGs are fraction-stepped; they do not prove frame pacing."})
        if args.strict and gaps: raise SystemExit(1)

if __name__ == "__main__":
    main()
