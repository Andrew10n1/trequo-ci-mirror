"""Detections -> tracks -> teams -> pitch metres -> clip + quality.

Honesty rules enforced here:
- provenance is DETECTED_FROM_VIDEO, never MEASURED;
- players the camera cannot see are absent, never completed/invented;
- positions landing off the pitch (beyond a small margin) are dropped
  and counted, never clamped onto it;
- short gaps may be linearly filled only as observed=false, which the
  app draws but excludes from statistics;
- quality gates refuse (raise GateRefusal with counts) rather than
  emit a clip that would mislead: bad calibration, too few
  detections/players, or a window over the app's 7500-frame import cap.
"""
from __future__ import annotations

import math
from collections import defaultdict

from .export import MAX_IMPORT_FRAMES, PROVENANCE, build_clip
from .geometry import on_pitch
from .metrics import MAX_BALL_SPEED_MPS, MAX_PLAYER_SPEED_MPS, track_metrics
from .teams import cluster_teams, rgb_to_hex
from .tracker import ByteStyleTracker, Detection

PLAYER_CLASSES = {"player", "goalkeeper"}


class GateRefusal(Exception):
    """A quality gate refused the export; message carries the counts."""


def _track_class(detections, cls_names, tracker_kwargs):
    """Run the fallback tracker per class; detections with a preset
    track_id (external tracker, e.g. Ultralytics ByteTrack) pass through
    grouped by that id."""
    by_frame = defaultdict(list)
    external = defaultdict(list)
    for det in detections:
        if det.cls in cls_names:
            if det.track_id is not None:
                external[det.track_id].append(det)
            else:
                by_frame[det.frame].append(det)
    tracks = []
    births = 0
    if by_frame:
        tracker = ByteStyleTracker(**tracker_kwargs)
        for frame in range(min(by_frame), max(by_frame) + 1):
            tracker.update(frame, by_frame.get(frame, []))
        tracks.extend(tracker.finish())
        births = tracker.total_births
    if external:
        from .tracker import Track
        for tid, obs in sorted(external.items()):
            obs.sort(key=lambda d: d.frame)
            track = Track(track_id=tid, cls=obs[0].cls,
                          observations=obs, hits=len(obs),
                          born_frame=obs[0].frame, last_frame=obs[-1].frame)
            tracks.append(track)
        births += len(external)
    return tracks, births


def run_pipeline(detections, homography, *, fps, n_frames,
                 home_name="Home", away_name="Away", home_colour=None,
                 home_attacks=None, source_video=None, model_label="",
                 fill_gaps=5, off_pitch_margin_m=2.0,
                 max_calibration_rms_m=1.0, warn_calibration_rms_m=0.5,
                 min_mean_players=4.0, warn_mean_players=14.0,
                 allow_long=False, tracker_kwargs=None,
                 rights_attested=False):
    """Returns (clip_dict, quality_dict). Raises GateRefusal."""
    tracker_kwargs = tracker_kwargs or {}
    warnings = []
    if homography.rms_error_m > max_calibration_rms_m:
        raise GateRefusal(
            f"calibration reprojection RMS {homography.rms_error_m:.2f} m "
            f"(max {homography.max_error_m:.2f} m over "
            f"{homography.n_points} points) exceeds the "
            f"{max_calibration_rms_m:.2f} m gate; re-pick calibration "
            "points on clear pitch markings")
    if homography.rms_error_m > warn_calibration_rms_m:
        warnings.append(
            f"calibration RMS {homography.rms_error_m:.2f} m is high; "
            "positions far from calibration points may be off by metres")
    if not detections:
        raise GateRefusal("no detections at all; nothing to track")
    if n_frames > MAX_IMPORT_FRAMES and not allow_long:
        raise GateRefusal(
            f"window is {n_frames} frames at {fps:g} fps; the app import "
            f"cap is {MAX_IMPORT_FRAMES} frames "
            f"({MAX_IMPORT_FRAMES / fps:.0f} s at this fps). Shorten the "
            "window or increase --stride, or pass --allow-long to write "
            "a file the app will refuse")

    player_tracks, player_births = _track_class(
        detections, PLAYER_CLASSES, tracker_kwargs)
    referee_tracks, _ = _track_class(detections, {"referee"}, tracker_kwargs)
    ball_tracks, ball_births = _track_class(
        detections, {"ball"}, {**tracker_kwargs, "min_hits": 2,
                               "max_centre_dist_px": 250.0})
    # One ball identity: keep the longest ball track, count the rest as
    # fragmentation (the clip contract allows one ball per frame).
    ball_tracks.sort(key=lambda t: -len(t.observations))
    ball_track = ball_tracks[0] if ball_tracks else None
    ball_fragments = max(0, len(ball_tracks) - 1)

    if not player_tracks:
        raise GateRefusal(
            f"{len(detections)} detections produced no confirmed player "
            "tracks (min_hits not reached); check detector/classes")

    # Team assignment by jersey colour; uncoloured tracks stay "unknown"
    # (validated by the app, placed on no team) rather than guessed.
    colours = {t.track_id: t.median_colour() for t in player_tracks}
    sides, centroids = cluster_teams(colours, home_colour=home_colour)
    if not sides:
        warnings.append("no jersey colours sampled; every player is "
                        "role=unknown and team shape/possession will be empty")
    elif home_colour is None:
        warnings.append("home/away split is by colour cluster only; "
                        "which cluster is 'home' is arbitrary without "
                        "--home-colour")

    # Project foot points to pitch metres; drop + count off-pitch.
    dropped_off_pitch = 0
    horizon_dropped = 0

    def project(track):
        nonlocal dropped_off_pitch, horizon_dropped
        pts = {}  # frame -> (x, y, confidence, observed)
        for det in track.observations:
            got = homography.apply(*det.foot)
            if got is None:
                horizon_dropped += 1
                continue
            x, y = got
            if not on_pitch(x, y, off_pitch_margin_m):
                dropped_off_pitch += 1
                continue
            pts[det.frame] = (x, y, det.confidence, True)
        return pts

    # Stable clip ids: players, then referees, then ball last.
    entries = []  # (clip_id, role, track, points, team_conf)
    next_id = 1
    for track in sorted(player_tracks, key=lambda t: t.track_id):
        role, team_conf = sides.get(track.track_id, ("unknown", None))
        entries.append((next_id, role, track, project(track), team_conf))
        next_id += 1
    for track in sorted(referee_tracks, key=lambda t: t.track_id):
        entries.append((next_id, "referee", track, project(track), None))
        next_id += 1
    ball_entry = None
    if ball_track is not None:
        ball_entry = (next_id, "ball", ball_track, project(ball_track), None)
        entries.append(ball_entry)

    # Fill short gaps as observed=false (drawn, never counted by app).
    filled = 0
    if fill_gaps > 0:
        for _cid, _role, _track, pts, _tc in entries:
            frames_sorted = sorted(pts)
            for f0, f1 in zip(frames_sorted, frames_sorted[1:]):
                gap = f1 - f0 - 1
                if 0 < gap <= fill_gaps:
                    x0, y0, c0, _ = pts[f0]
                    x1, y1, c1, _ = pts[f1]
                    for k in range(1, gap + 1):
                        a = k / (gap + 1)
                        pts[f0 + k] = (x0 + a * (x1 - x0),
                                       y0 + a * (y1 - y0),
                                       min(c0, c1), False)
                        filled += 1

    frames_map = defaultdict(list)
    for clip_id, role, _track, pts, _tc in entries:
        for frame, (x, y, conf, observed) in pts.items():
            if 0 <= frame < n_frames:
                frames_map[frame].append({
                    "id": clip_id, "role": role,
                    "x": round(x, 3), "y": round(y, 3),
                    "observed": observed,
                    "confidence": round(conf, 3),
                })
    frames = [{"frame": f, "t": round(f / fps, 4),
               "tracks": sorted(frames_map[f], key=lambda t: t["id"])}
              for f in sorted(frames_map)]
    if not frames:
        raise GateRefusal(
            f"all {len(detections)} detections projected off-pitch or to "
            "the horizon; calibration or foot points are wrong")

    # Coverage: how many players per frame, honestly (off-camera absent).
    players_per_frame = [
        sum(1 for t in fr["tracks"] if t["role"] in ("home", "away", "unknown")
            and t["observed"]) for fr in frames]
    mean_players = sum(players_per_frame) / len(players_per_frame)
    if mean_players < min_mean_players:
        raise GateRefusal(
            f"mean {mean_players:.1f} observed players/frame over "
            f"{len(frames)} frames is below the {min_mean_players:g} gate; "
            "this cannot support team-shape claims")
    if mean_players < warn_mean_players:
        warnings.append(
            f"mean {mean_players:.1f} observed players/frame (22 on a "
            "pitch): broadcast framing/occlusion leaves players absent; "
            "they are NOT completed")
    ball_frames = sum(1 for fr in frames
                      if any(t["role"] == "ball" and t["observed"]
                             for t in fr["tracks"]))
    if ball_frames == 0:
        warnings.append("ball never detected; possession cannot be derived")
    elif ball_frames < 0.5 * len(frames):
        warnings.append(
            f"ball observed in only {ball_frames}/{len(frames)} frames "
            f"({100.0 * ball_frames / len(frames):.0f}%)")

    # Fragmentation estimate: tracks born after the opening second plus
    # very short tracks suggest ID switches/re-acquisitions. An estimate,
    # labelled as such — true ID switches need ground truth.
    late_births = sum(1 for t in player_tracks if t.born_frame > fps)
    short_tracks = sum(1 for t in player_tracks
                       if len(t.observations) < fps)
    est_id_switches = max(0, late_births - 0)  # every late birth is suspect

    home_hex = rgb_to_hex(centroids[0]) if centroids[0] else "#E8B33D"
    away_hex = rgb_to_hex(centroids[1]) if centroids[1] else "#7FB2E5"
    source = (f"{PROVENANCE} personal video tracking"
              + (f" ({model_label})" if model_label else "")
              + " — estimated positions, not measured tracking")
    producer = {
        "provenance": PROVENANCE,
        "personalUseOnly": True,
        "model": model_label or None,
        "calibrationRmsM": round(homography.rms_error_m, 3),
        "calibrationMaxM": round(homography.max_error_m, 3),
        "calibrationPoints": homography.n_points,
    }
    clip = build_clip(
        fps=fps, n_frames=n_frames, frames=frames, source=source,
        home_name=home_name, home_colour=home_hex,
        away_name=away_name, away_colour=away_hex,
        home_attacks=home_attacks, source_video=source_video,
        producer=producer)

    per_track = []
    for clip_id, role, track, pts, team_conf in entries:
        observed_pts = [(f, v[0], v[1]) for f, v in sorted(pts.items())
                        if v[3]]
        cap = MAX_BALL_SPEED_MPS if role == "ball" else MAX_PLAYER_SPEED_MPS
        m = track_metrics(observed_pts, fps, max_speed_mps=cap)
        per_track.append({
            "clipId": clip_id, "role": role,
            "detectorTrackId": track.track_id,
            "framesObserved": len(observed_pts),
            "coveragePct": round(100.0 * len(observed_pts) / n_frames, 1),
            "meanDetectionConfidence": round(track.mean_confidence, 3),
            "teamAssignmentConfidence": team_conf,
            **m,
        })
    quality = {
        "provenance": PROVENANCE,
        "personalUseOnly": True,
        "note": ("Estimated from a single broadcast-style camera. "
                 "Off-camera players are absent, never completed. "
                 "Speeds/distances are smoothed estimates with sanity "
                 "caps, not measured physical data."),
        "fps": fps, "nFrames": n_frames, "framesWritten": len(frames),
        "detectionsIn": len(detections),
        "playerTracks": len(player_tracks),
        "refereeTracks": len(referee_tracks),
        "ballTrackFrames": ball_frames,
        "ballCoveragePct": round(100.0 * ball_frames / len(frames), 1),
        "meanObservedPlayersPerFrame": round(mean_players, 2),
        "maxObservedPlayersPerFrame": max(players_per_frame),
        "framesWith22PlayersPct": round(
            100.0 * sum(1 for n in players_per_frame if n >= 22)
            / len(players_per_frame), 1),
        "framesWithAtLeast18PlayersPct": round(
            100.0 * sum(1 for n in players_per_frame if n >= 18)
            / len(players_per_frame), 1),
        "calibration": {
            "points": homography.n_points,
            "rmsErrorM": round(homography.rms_error_m, 3),
            "maxErrorM": round(homography.max_error_m, 3),
        },
        "droppedOffPitch": dropped_off_pitch,
        "droppedHorizon": horizon_dropped,
        "gapFilledObservedFalse": filled,
        "fragmentation": {
            "playerTrackBirths": player_births,
            "confirmedPlayerTracks": len(player_tracks),
            "lateBirthsAfter1s": late_births,
            "shortTracksUnder1s": short_tracks,
            "ballFragmentsDiscarded": ball_fragments,
            "estimatedIdSwitches": est_id_switches,
            "note": "estimate only; true ID switches need ground truth",
        },
        "warnings": warnings,
        "tracks": per_track,
    }
    # Embed provenance + quality summary in the clip itself so the app's
    # TrackingProvenance gates read them on import (PitchReplayClip
    # readProvenance contract: provenance{kind,producer,model,
    # rightsAttested}, quality{coverage,ballCoverage,idFragmentation,
    # idSwitches,calibrationErrorM,meanConfidence} as 0..1 shares).
    mean_conf = (sum(t.mean_confidence for t in player_tracks)
                 / len(player_tracks)) if player_tracks else 0.0
    visible_slots = max(1, min(22, round(mean_players)))
    clip["provenance"] = {
        "kind": PROVENANCE,
        "producer": "trequo-tracking pipeline (personal use)",
        "model": model_label or None,
        "rightsAttested": bool(rights_attested),
    }
    clip["quality"] = {
        "coverage": round(min(1.0, mean_players / 22.0), 4),
        "ballCoverage": round(ball_frames / len(frames), 4) if frames else 0.0,
        "idFragmentation": round(
            max(1.0, len(player_tracks) / visible_slots), 3),
        "idSwitches": int(est_id_switches),
        "calibrationErrorM": round(homography.rms_error_m, 3),
        "meanConfidence": round(min(1.0, max(0.0, mean_conf)), 4),
    }
    return clip, quality
