package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import com.pitchcraft.coach.tracking.IdsseTeachingSample;
import com.pitchcraft.coach.tracking.PitchSourceLabel;
import com.pitchcraft.coach.tracking.PitchTrailsHeatmap;
import com.pitchcraft.coach.tracking.TimeToInterceptControl;
import com.pitchcraft.coach.tracking.TrackingFrame;
import com.pitchcraft.coach.tracking.PitchReplayClip;
import com.pitchcraft.coach.tracking.ReplayAnnotations;
import com.pitchcraft.coach.tracking.TrackingAnalytics;
import com.pitchcraft.coach.tracking.TrackingClipLoader;
import com.pitchcraft.coach.tracking.PitchControlModel;
import com.pitchcraft.coach.tracking.ReplayExport;
import com.pitchcraft.coach.tracking.ReplayPlayback;
import com.pitchcraft.coach.tracking.ReplaySync;
import com.pitchcraft.coach.tracking.TrackingImport;
import com.pitchcraft.coach.tracking.TrackingSource;
import com.pitchcraft.coach.tracking.TrackingImportSummary;
import com.pitchcraft.coach.tracking.TrackingPhysicalAnalytics;
import com.pitchcraft.coach.tracking.TrackingProvenance;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Tracking clip screen (page key "trackingclip"): the first surface that makes
 * the clip lane visible. It reads the demo clip bundled in
 * {@code assets/tracking/}, states plainly what the data is and is not, and
 * steps through usable frames with possession, passes and heatmap readouts.
 *
 * <p>Honesty: the header carries the clip's {@code honestyLabel()} ("Tracking
 * data · …", never "event data"), the provenance note counts observed vs
 * extrapolated positions and the frames the producer marked unusable, and the
 * counters use {@link TrackingAnalytics#statisticsNote()} so the rules behind
 * the numbers are on the page, not in a comment. Rendering only — every number
 * comes from the tested analytics.
 */
final class TrackingClipScreen {
    /** Result code for the tracking file picker (MainActivity). */ static final int REQ_TRACKING = 4722;
    /** Persisted user-imported clip (contract JSON) in filesDir. */ static final String IMPORT_FILE =
            com.pitchcraft.coach.tracking.ImportedClipStore.CLIP_FILE;
    private static final int MAX_IMPORT_BYTES = 16 * 1024 * 1024;
    private static String lastImportReading = "";
    private static String lastImportError = "";
    // Bugscan lane 2: parsed imported clip cached by file identity, so render
    // never re-reads/re-parses up to 16 MB on the main thread. A cold cache
    // loads in the background behind a loading line (see render()).
    private static PitchReplayClip.Clip cachedImportedClip;
    private static String cachedImportedKey = "";
    private static boolean importedLoadInFlight;
    private static final TrackingGuidedInterpretation.Session GUIDED =
            new TrackingGuidedInterpretation.Session("compact_without_ball");

    private final MainActivity a;

    TrackingClipScreen(MainActivity activity) {
        this.a = activity;
    }

    void render() {
        a.body.removeAllViews();
        // D-10 honesty at the surface: demo, bundled snippets, and the
        // owner's own imported tracking file — no invented feed.
        addBody("Tracking here is your imported tracking file when one is "
                + "stored, else your stored detection clip, else the "
                + "bundled demo clip. Nearest-player Voronoi is not "
                + "professional pitch control. Physical numbers need "
                + "sampling-rate and identity caveats before any coaching "
                + "claim.", true);
        addBody("Bundled on device: 7 IDSSE match snippets (DFL-MAT-J03WMX, "
                + "J03WN1, J03WOH, J03WOY, J03WPY, J03WQQ, J03WR9; about 250 "
                + "position frames each, CC BY 4.0) as teaching samples — not "
                + "full matches. Open one below, or import your own tracking "
                + "file (trequo.tracking-clip/1 JSON, or long-format CSV "
                + "frame,team,player,x,y in centre-origin metres). "
                + "SkillCorner open data (10 matches, MIT) is not bundled. "
                + "Any commercial tracking feed still needs a licence this "
                + "personal build does not have. Event data elsewhere in "
                + "Trequo is never tracking.", true);
        if (!lastImportReading.isEmpty()) addBody(lastImportReading, true);
        if (!lastImportError.isEmpty()) {
            addBody(lastImportError, true);
            addSecondary(german() ? "Erneut importieren" : "Import again", this::pickTrackingFile);
        }
        addSecondary("Import tracking file (JSON or CSV)", this::pickTrackingFile);
        addSecondary("Open bundled IDSSE snippet J03WMX (CC BY 4.0)", () -> loadBundledIdsse("DFL-MAT-J03WMX"));
        if (importedClip() != null || importedClipPending()) {
            addSecondary("Clear imported tracking file", () -> {
                // Clip + pairing marker + paired Metrica events go
                // together (lane C P0.1); no orphaned events remain.
                com.pitchcraft.coach.tracking.ImportedClipStore
                        .clear(a.getFilesDir());
                cachedImportedClip = null;
                cachedImportedKey = "";
                lastImportReading = "Imported tracking file and its "
                        + "paired stored events cleared; "
                        + "demo/detection clip shows again.";
                render();
            });
        }
        if (importedClipPending()) {
            addBody("Loading your imported tracking file…", true);
            loadImportedClipAsync();
            return;
        }
        // Imported tracking first (explicit owner action), then a stored
        // detection clip, then the bundled demo.
        PitchReplayClip.Clip clip = importedClip();
        if (clip == null) clip = DetectionReplay.loadStored(a.getFilesDir());
        if (clip == null) clip = TrackingClipLoader.loadBundledDemo(a);
        if (clip == null) {
            renderMissing();
            return;
        }
        renderClip(clip);
        // Detector status. DetectionRunner.run writes the detected clip; no import screen calls it yet.
        addBody(DetectorModelStore.statusLine(DetectorModelStore.state(a.getFilesDir())), false);
        if (DetectionReplay.hasStored(a.getFilesDir())) {
            // Kit colours cannot say which side is home. The coach confirms it here.
            String side = DetectionReplay.isSwapped(a.getFilesDir())
                    ? "Home and away are swapped." : "Home is the first colour cluster.";
            addBody(side, true);
            AnalyseUi.addSpaced(a, AnalyseUi.secondary(a, "Swap teams", () -> {
                try {
                    DetectionReplay.toggleSwap(a.getFilesDir());
                } catch (java.io.IOException e) {
                    addBody("Could not swap the teams: " + e.getMessage(), true);
                    return;
                }
                render();
            }), 6);
        }
    }

    private void pickTrackingFile() {
        android.content.Intent pick = new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);
        pick.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        pick.setType("*/*");
        pick.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            a.startActivityForResult(pick, REQ_TRACKING);
        } catch (android.content.ActivityNotFoundException e) {
            lastImportError = TrackingImportSummary.humanErrorEn(
                    "No file picker is available on this device.");
            render();
        }
    }

    private static String importedKey(java.io.File file) {
        return file.length() + ":" + file.lastModified();
    }

    /** Cached imported clip only — no IO, safe in render. Null when cold/absent. */
    private PitchReplayClip.Clip importedClip() {
        java.io.File file = new java.io.File(a.getFilesDir(), IMPORT_FILE);
        if (!file.isFile()) return null;
        return importedKey(file).equals(cachedImportedKey) ? cachedImportedClip : null;
    }

    /** An imported file exists but its parse is not cached yet. */ private boolean importedClipPending() {
        java.io.File file = new java.io.File(a.getFilesDir(), IMPORT_FILE);
        return file.isFile() && !importedKey(file).equals(cachedImportedKey);
    }

    /** Background read+parse of the stored imported clip; re-renders if still here. */
    private void loadImportedClipAsync() {
        if (importedLoadInFlight) return;
        importedLoadInFlight = true;
        a.submitWorker(() -> {
            PitchReplayClip.Clip clip = null;
            String key = "";
            try {
                java.io.File file = new java.io.File(a.getFilesDir(), IMPORT_FILE);
                if (file.isFile()) {
                    key = importedKey(file);
                    String json = new String(java.nio.file.Files.readAllBytes(
                            file.toPath()), java.nio.charset.StandardCharsets.UTF_8);
                    clip = PitchReplayClip.parse(json);
                }
            } catch (Exception e) {
                clip = null; // corrupt file reads as none, as before
            }
            final PitchReplayClip.Clip loaded = clip;
            final String loadedKey = key;
            a.runOnUiThread(() -> {
                importedLoadInFlight = false;
                if (isFinishingOrDestroyed()) return;
                // Cache even a corrupt-file null under its key, so render
                // does not retry the parse on every pass.
                cachedImportedClip = loaded;
                cachedImportedKey = loadedKey;
                if ("trackingclip".equals(a.page)) render();
            });
        });
    }

    private boolean isFinishingOrDestroyed() {
        return a.isFinishing() || a.isDestroyed();
    }

    private void loadBundledIdsse(String matchId) {
        // Bugscan lane 2: ~700 KB of bundled XML parsed synchronously in a
        // click handler before; now on the serialised import queue with a
        // loading banner, UI updated on the main thread only.
        a.runImportWork("Opening bundled IDSSE snippet…", () -> {
            String base = "tracking/idsse/" + matchId;
            try (java.io.InputStream info = a.getAssets().open( base + "-matchinformation.xml");
                 java.io.InputStream positions = openPositionsAsset(matchId)) {
                IdsseTeachingSample.Loaded loaded = IdsseTeachingSample.load(matchId, info, positions);
                TrackingImport.Result result = TrackingImport.fromIdsse(
                        loaded.meta, loaded.frames, matchId + " bundled snippet");
                storeImported(result);
                return null;
            } catch (Exception e) {
                return TrackingImportSummary.humanErrorEn(e.getMessage());
            }
        }, problem -> {
            if (problem != null) lastImportError = problem;
            if ("trackingclip".equals(a.page)) render();
        });
    }

    private java.io.InputStream openPositionsAsset(String matchId)
            throws java.io.IOException {
        for (String name : a.getAssets().list("tracking/idsse")) {
            if (name.startsWith(matchId + "-positions-")) {
                return a.getAssets().open("tracking/idsse/" + name);
            }
        }
        throw new java.io.IOException("no positions asset for " + matchId);
    }

    private void storeImported(TrackingImport.Result result)
            throws java.io.IOException {
        // Atomic clip-only commit; clears any stale Metrica bundle so
        // its events never sit beside this clip (lane C P0.1).
        com.pitchcraft.coach.tracking.ImportedClipStore.commit( a.getFilesDir(), result.json, null, null);
        lastImportReading = result.reading;
        lastImportError = "";
        cachedImportedClip = result.clip;
        cachedImportedKey = importedKey(new java.io.File(a.getFilesDir(), IMPORT_FILE));
    }

    /**
     * MainActivity picker result (runs on the background import queue): read the picked file (capped),
     * convert by content (clip JSON vs CSV), store, report. Returns a
     * problem line, or null on success. IDSSE XML needs its
     * matchinformation pair, so a lone positions XML is refused with
     * the reason instead of guessed sides.
     */
    static String acceptPicked(MainActivity a, android.content.Intent data) {
        try {
            if (data == null || data.getData() == null) {
                return importProblem("No tracking file was picked.");
            }
            byte[] bytes;
            try (java.io.InputStream in = a.getContentResolver().openInputStream(data.getData())) {
                if (in == null) return importProblem( "Tracking file could not be opened.");
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > MAX_IMPORT_BYTES) {
                        return importProblem("Tracking file is over 16 MB; "
                                + "shorten the window and import again.");
                    }
                }
                bytes = out.toByteArray();
            }
            String text = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
            String trimmed = text.trim();
            TrackingImport.Result result;
            if (trimmed.startsWith("{")) {
                result = TrackingImport.fromClipJson(text, "picked file");
            } else if (trimmed.startsWith("<")) {
                return importProblem("IDSSE XML needs its matchinformation "
                        + "file for team sides; open the bundled snippet below, "
                        + "or import clip JSON / CSV.");
            } else {
                result = TrackingImport.fromCsv(text, "picked file");
            }
            com.pitchcraft.coach.tracking.ImportedClipStore.commit( a.getFilesDir(), result.json, null, null);
            lastImportReading = result.reading;
            lastImportError = "";
            cachedImportedClip = result.clip;
            cachedImportedKey = importedKey(new java.io.File(a.getFilesDir(), IMPORT_FILE));
            return null;
        } catch (Exception e) {
            return importProblem(e.getMessage());
        }
    }

    /** Human-readable import failure; also arms the retry button. */
    private static String importProblem(String rawMessage) {
        lastImportError = TrackingImportSummary.humanErrorEn(rawMessage);
        return lastImportError;
    }

    private void renderMissing() {
        addLabel("Tracking clip");
        addTitle("No clip on this device");
        addBody("A converted pitch-replay clip (trequo.tracking-clip/1) was expected in "
                + "assets/tracking/ but could not be read. Nothing is simulated: convert a "
                + "clip with tools/pitch-replay-clip.py and rebuild.", false);
        addSecondary("Back to Data & clips", () -> a.showPageBack("matchlab"));
    }

    private void renderClip(PitchReplayClip.Clip clip) {
        addLabel(clip.honestyLabel());
        // Lane D provenance truth: the kind is classified from the
        // file (measured feed / detected / demo / unknown), never
        // hardcoded measured. The summary card comes before analysis.
        boolean german = german();
        TrackingImportSummary.Summary summary = TrackingImportSummary.of(clip);
        PitchSourceLabel.Decision decision = PitchSourceLabel.decide( new PitchSourceLabel.Feed(
                        PitchSourceLabel.sourceFor(clip.provenance.kind), clip.source, confidenceFor(clip, summary),
                        clip.provenance.rightsAttested, clip.match.snapshot == null ? ""
                                : clip.match.snapshot.attribution));
        for (String line : (german ? summary.linesDe() : summary.linesEn())) {
            addBody(line, true);
        }
        if (!decision.showable()) {
            addBody((german ? "Quellen-Gate: " : "Source gate: ")
                    + decision.reason(), true);
        }
        addTitle(clip.home.name + " vs " + clip.away.name);
        addBody(clip.provenanceNote(), true);
        if (clip.match.source == TrackingSource.BROADCAST_CV) {
            addBody(a.getString(R.string.tracking_broadcast_estimate), true);
        }
        renderReplay(clip);

        TrackingAnalytics.PossessionSummary possession =
                TrackingAnalytics.possession(clip.frames, clip.match, clip::usable);
        TrackingAnalytics.Heatmap heatmap = TrackingAnalytics.heatmap(clip.frames, clip.match, clip::usable);

        addStatLine(String.format(Locale.ROOT,
                "Clip: %.1f s at %.0f fps, %d frames (%d written by the converter)",
                clip.durationSeconds(), clip.fps, clip.nFrames, clip.frames.size()));
        addStatLine(String.format(Locale.ROOT,
                "Usable play: %d frames · possession home %d%%, away %d%%, loose %d", possession.frames.size(),
                Math.round(possession.homeShare * 100.0), Math.round(possession.awayShare * 100.0),
                possession.unownedFrames));
        addStatLine(String.format(Locale.ROOT,
                "Passes: home %d, away %d · turnovers lost by home %d, by away %d",
                possession.passCount(com.pitchcraft.coach.tracking.TeamSide.HOME),
                possession.passCount(com.pitchcraft.coach.tracking.TeamSide.AWAY),
                possession.turnoverCount(com.pitchcraft.coach.tracking.TeamSide.HOME),
                possession.turnoverCount(com.pitchcraft.coach.tracking.TeamSide.AWAY)));
        addStatLine(String.format(Locale.ROOT,
                "Heatmap (%.0f m cells): home samples %d in its busiest cell %.0f%%, "
                        + "away samples %d, off-pitch dropped %d",
                heatmap.cellM, heatmap.samples(com.pitchcraft.coach.tracking.TeamSide.HOME),
                heatmap.peakShare(com.pitchcraft.coach.tracking.TeamSide.HOME) * 100.0,
                heatmap.samples(com.pitchcraft.coach.tracking.TeamSide.AWAY), heatmap.offPitchSamples));
        addBody(TrackingAnalytics.statisticsNote(), true);
        // D-11 wiring: time-to-intercept control on the first usable
        // frame + ball trail/heatmap, constants labelled ASSUMED.
        List<TrackingFrame> usable = clip.usableFrames();
        if (!usable.isEmpty()) {
            TimeToInterceptControl.Grid grid = TimeToInterceptControl.compute(
                    usable.get(0), clip.match, 21, 14);
            if (grid.sufficient) {
                addStatLine(String.format(Locale.ROOT, "Time-to-intercept control (first usable frame %d): "
                                + "home share %.0f%% of cells (home %d, away %d). "
                                + "ASSUMED constants (reaction %.1fs, speed %.0f "
                                + "m/s for every player) — a snapshot model, not "
                                + "professional pitch control.",
                        grid.frameIndex, grid.homeShare * 100.0,
                        grid.homeCells, grid.awayCells,
                        TimeToInterceptControl.REACTION_S,
                        TimeToInterceptControl.MAX_SPEED_MPS));
            } else {
                // Sparse frame: the % is withheld, the counts are shown.
                addStatLine(String.format(Locale.ROOT,
                        "Time-to-intercept control not quotable on the first "
                                + "usable frame: %d home / %d away players "
                                + "observed (need %d..%d per team).",
                        grid.observedHome, grid.observedAway,
                        PitchControlModel.MIN_OBSERVED_PER_TEAM,
                        PitchControlModel.MAX_OBSERVED_PER_TEAM));
            }
            List<PitchTrailsHeatmap.Point> ballPoints = new ArrayList<>();
            for (TrackingFrame frame : usable) {
                if (frame.ball == null || frame.ball.point == null
                        || !frame.ball.isDetected) continue;
                ballPoints.add(new PitchTrailsHeatmap.Point(
                        (frame.ball.point.x + 52.5) / 105.0,
                        (frame.ball.point.y + 34.0) / 68.0,
                        frame.timeSeconds));
            }
            PitchTrailsHeatmap.Heatmap ballHeat =
                    PitchTrailsHeatmap.heatmap(ballPoints, 6, 4);
            if (ballHeat.available()) {
                addStatLine("Ball heatmap (6x4): " + ballHeat.placed()
                        + " ball samples placed, " + ballHeat.dropped()
                        + " off-pitch dropped, busiest cell "
                        + ballHeat.max() + " samples.");
            }
        }

        renderTrackingDepth(clip, summary);
        addLabel("Frame by frame (usable frames only)");
        int shown = 0;
        for (PitchReplayClip.Segment segment : clip.segments) {
            if (segment.usable) {
                addStatLine(String.format(Locale.ROOT,
                        "Frames %d–%d: usable play", segment.startFrame, segment.endFrame));
            } else {
                addStatLine(String.format(Locale.ROOT, "Frames %d–%d: not counted (%s)",
                        segment.startFrame, segment.endFrame,
                        segment.reason == null ? "unusable" : segment.reason));
            }
        }
        for (TrackingAnalytics.PossessionFrame reading : possession.frames) {
            if (shown >= 12) {
                addBody("… " + (possession.frames.size() - shown) + " more frames in the clip",
                        true);
                break;
            }
            String owner = reading.owned()
                    ? "track " + reading.playerId + " (" + reading.team.name().toLowerCase(Locale.ROOT) + ")"
                    : "loose ball";
            addStatLine(String.format(Locale.ROOT, "Frame %d: %s", reading.frameIndex, owner));
            shown++;
        }

        if (clip.view != null && !clip.view.isEmpty()) {
            addBody("Camera footprint carried through from the converter ("
                    + clip.view.size() + " frames).", true);
        }
        // Contextual Coach K: only the recorded counts of this clip, each labelled as a fact.
        final java.util.List<CoachKGuidedMoment.Evidence> evidence = new java.util.ArrayList<>();
        final String source = "Tracking clip · "
                + clip.provenance.shortLabelEn();
        evidence.add(new CoachKGuidedMoment.Evidence(source, "Possession home / away",
                Math.round(possession.homeShare * 100.0) + "% / " + Math.round(possession.awayShare * 100.0) + "%"));
        evidence.add(new CoachKGuidedMoment.Evidence(source, "Passes home / away",
                possession.passCount(com.pitchcraft.coach.tracking.TeamSide.HOME) + " / "
                        + possession.passCount(com.pitchcraft.coach.tracking.TeamSide.AWAY)));
        evidence.add(new CoachKGuidedMoment.Evidence(source, "Turnovers home / away",
                possession.turnoverCount(com.pitchcraft.coach.tracking.TeamSide.HOME) + " / "
                        + possession.turnoverCount(com.pitchcraft.coach.tracking.TeamSide.AWAY)));
        final com.pitchcraft.coach.GameLabEngine.Model gameModel = GameModelAdapter.load(a.store);
        final boolean momentGerman = AnalysisConfidence.german();
        final String momentTitle = ModelMomentCopy.momentFmt(momentGerman,
                ModelMomentCopy.C_TRACKING_TITLE, clip.home.name, clip.away.name);
        a.body.addView(ModelMomentPanel.build(a, momentTitle,
                ModelMomentCopy.momentFmt(momentGerman, ModelMomentCopy.C_TRACKING_SOURCE_LINE,
                        ModelMomentCopy.momentCopy(momentGerman,
                                ModelMomentCopy.C_SOURCE_TRACKING)),
                java.util.Arrays.asList(clip.home.name, clip.away.name),
                side -> ModelMomentCheck.evaluateFor(gameModel,
                        ModelMomentTracking.momentsFor(clip.frames, clip.match,
                                side == 0 ? com.pitchcraft.coach.tracking.TeamSide.HOME
                                        : com.pitchcraft.coach.tracking.TeamSide.AWAY,
                                clip::usable, momentGerman),
                        momentGerman),
                gameModel));
        a.body.addView(CoachKSurfaceEntry.card(a, () ->
                CoachKSurfaceEntry.matchContext(momentTitle, "clip-" + momentTitle, evidence, "")));
        addSecondary("Back to Data & clips", () -> a.showPageBack("matchlab"));
    }

    /**
     * Pitch replay with the coach's frame-pinned drawings. Drawings live only for
     * this visit to the screen; they are not saved and never change the tracking data.
     */
    private void renderReplay(PitchReplayClip.Clip clip) {
        addLabel("Replay with coach drawings");
        ReplayAnnotations annotations = new ReplayAnnotations(Math.max(1, clip.nFrames));
        TextView status = EditorialUi.body(a, "", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY);
        final TrackingReplayView replay = new TrackingReplayView(a, clip, annotations,
                message -> status.setText(message));
        if (replay.positionCount() == 0) {
            addBody("No usable frames to replay in this clip.", true);
            return;
        }
        LinearLayout.LayoutParams pitchParams = new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 260));
        pitchParams.topMargin = PremiumUi.dp(a, 8);
        a.body.addView(replay, pitchParams);

        SeekBar frameSlider = ActivityStage.scrub(a);
        frameSlider.setMax(replay.positionCount() - 1);
        frameSlider.setContentDescription(frameSlider.getContext().getString(R.string.cd_replay_frame_slider));
        frameSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                replay.setPosition(progress);
                status.setText(replay.describeAtPlayhead());
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        addSpaced(frameSlider, 8);
        renderEliteReplayControls(clip, replay, frameSlider, status);

        final TextView[] toggle = new TextView[1];
        toggle[0] = TrequoUi.secondaryButton(a, "Draw arrow", () -> {
            replay.setDrawing(!replay.isDrawing());
            toggle[0].setText(a.getString(replay.isDrawing()
                    ? R.string.lint_b_stop_drawing : R.string.lint_b_draw_arrow));
            status.setText(replay.isDrawing() ? a.getString(R.string.lint_b_drag_draw_arrow)
                    : replay.describeAtPlayhead());
        });
        toggle[0].setContentDescription(toggle[0].getContext().getString(R.string.cd_draw_arrow_pitch));
        addSpaced(toggle[0], 10);
        addSecondary("Undo last drawing", () -> {
            status.setText(replay.undoDrawing() ? replay.describeAtPlayhead()
                    : a.getString(R.string.lint_b_nothing_to_undo));
        });
        addSecondary("Clear all drawings", () -> {
            replay.clearDrawings();
            status.setText(a.getString(R.string.lint_b_drawings_cleared));
        });
        status.setText(replay.describeAtPlayhead());
        addSpaced(status, 8);
    }

    private static boolean german() {
        return "de".equals(Locale.getDefault().getLanguage());
    }

    private static double confidenceFor(PitchReplayClip.Clip clip,
                                        TrackingImportSummary.Summary summary) {
        if (clip.provenance.quality.meanConfidence != null) {
            return clip.provenance.quality.meanConfidence;
        }
        double share = summary.counts.observedShare();
        return Double.isFinite(share) ? share : Double.NaN;
    }

    /**
     * Lane D depth: gated physical + shape reads, metric explainers,
     * guided Question→Evidence→Interpret→Next with commit-before-
     * reveal, and a provenance-carrying share export. Text-light:
     * short lines and buttons, one next action, no dead end.
     */
    private void renderTrackingDepth(PitchReplayClip.Clip clip,
                                     TrackingImportSummary.Summary summary) {
        boolean german = german();
        TrackingPhysicalAnalytics.Report report = TrackingPhysicalAnalytics.compute(
                clip.frames, clip.match, clip::usable, clip.homeAttacksStated);
        if (summary.physicalGate.allowed) {
            addLabel(german ? "Körperliche Werte (beschreibend)"
                    : "Physical reads (descriptive)");
            addBody(german ? report.methodNoteDe() : report.methodNoteEn(), true);
            int shown = 0;
            for (TrackingPhysicalAnalytics.PlayerLine player : report.players) {
                if (shown >= 5) break;
                addStatLine(german ? player.lineDe() : player.lineEn());
                shown++;
            }
            TrackingPhysicalAnalytics.PlayerLine top = report.topByHighSpeedDistance();
            if (top != null) {
                addExplainer(TrackingGuidedInterpretation.trackingSpeed(top, summary),
                        german);
                addExplainer(TrackingGuidedInterpretation.trackingDistance(top, summary),
                        german);
            }
        }
        if (summary.shapeGate.allowed) {
            addLabel(german ? "Teamform & Raum (beschreibend)"
                    : "Team shape & space (descriptive)");
            addStatLine(german ? report.home.lineDe(report.directionKnown)
                    : report.home.lineEn(report.directionKnown));
            addStatLine(german ? report.away.lineDe(report.directionKnown)
                    : report.away.lineEn(report.directionKnown));
            addExplainer(TrackingGuidedInterpretation.spaceControl(report, summary),
                    german);
        }
        renderGuided(clip, german);
        addSecondary(german ? "Zusammenfassung teilen (mit Herkunft)"
                        : "Share summary (with provenance)",
                () -> shareSummary(clip, report, summary, german));
    }

    /** Means / does-not-prove / next-check; sample+provenance are on the card. */
    private void addExplainer(MetricExplainer.Explanation explanation, boolean german) {
        String[] lines = german ? explanation.linesDe() : explanation.linesEn();
        addBody(lines[0], true);
        addBody(lines[1], true);
        addBody(lines[3], true);
    }

    private void renderGuided(PitchReplayClip.Clip clip, boolean german) {
        addLabel(german ? "Geführte Lesart" : "Guided read");
        for (TrackingGuidedInterpretation.Question q
                : TrackingGuidedInterpretation.QUESTIONS) {
            addSecondary(german ? q.questionDe : q.questionEn, () -> {
                GUIDED.select(q.id);
                render();
            });
        }
        TrackingGuidedInterpretation.Question question =
                TrackingGuidedInterpretation.question(GUIDED.questionId());
        addTitle(german ? question.questionDe : question.questionEn);
        String[] options = german ? question.optionsDe : question.optionsEn;
        for (int i = 0; i < options.length; i++) {
            final int index = i;
            String prefix = GUIDED.committed() == i ? "✓ " : "";
            addSecondary(prefix + options[i], () -> {
                GUIDED.commit(index);
                render();
            });
        }
        if (!GUIDED.revealed()) {
            addSecondary(german ? "Evidenz aufdecken" : "Reveal evidence", () -> {
                if (!GUIDED.reveal()) {
                    lastImportError = german
                            ? "Lege dich erst auf eine Antwort fest, dann decke auf."
                            : "Commit to an answer first, then reveal.";
                }
                render();
            });
            return;
        }
        TrackingGuidedInterpretation.Read read =
                TrackingGuidedInterpretation.readFor(question.id, clip);
        addBody(german ? read.verdictDe(GUIDED.committed())
                : read.verdictEn(GUIDED.committed()), false);
        addBody((german ? "Evidenz: " : "Evidence: ")
                + (german ? read.evidenceDe : read.evidenceEn), false);
        addBody((german ? "Deutung: " : "Interpret: ")
                + (german ? read.interpretDe : read.interpretEn), false);
        addSecondary(german ? question.nextLabelDe : question.nextLabelEn,
                () -> a.showPage(question.nextPage));
    }

    private void shareSummary(PitchReplayClip.Clip clip,
                              TrackingPhysicalAnalytics.Report report,
                              TrackingImportSummary.Summary summary,
                              boolean german) {
        String text = german
                ? TrackingImportSummary.exportTextDe(clip, report)
                : TrackingImportSummary.exportTextEn(clip, report);
        TrackingPhysicalAnalytics.PlayerLine top = report.topByHighSpeedDistance();
        if (top != null) {
            text += (german
                    ? TrackingGuidedInterpretation.trackingSpeed(top, summary).textDe()
                    : TrackingGuidedInterpretation.trackingSpeed(top, summary).textEn())
                    + "\n";
        }
        android.content.Intent send =
                new android.content.Intent(android.content.Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(android.content.Intent.EXTRA_TEXT, text);
        a.startActivity(android.content.Intent.createChooser(send,
                german ? "Tracking-Zusammenfassung teilen"
                        : "Share tracking summary"));
    }

    /**
     * Lane 9 elite replay controls: play/pause/speed, synchronised event
     * list with jump + freeze, sync-offset correction, overlay toggles,
     * export, and the TalkBack event list (each event button speaks its
     * label plus the pitch-control reading at that event). Events here are
     * derived from possession changes in the clip itself and labelled
     * derived; provider events (SkillCorner dynamic, Metrica, StatsBomb 360)
     * enter through the same ReplaySync when an importer supplies them.
     */
    private void renderEliteReplayControls(PitchReplayClip.Clip clip,
                                           TrackingReplayView replay,
                                           SeekBar frameSlider, TextView status) {
        final boolean german = "de".equals(Locale.getDefault().getLanguage());
        List<TrackingFrame> usable = clip.usableFrames();
        TrackingAnalytics.PossessionSummary summary =
                TrackingAnalytics.possession(clip.frames, clip.match, clip::usable);
        final ReplaySync[] sync = {new ReplaySync(usable,
                ReplaySync.derivedEvents(summary, usable), 0.0)};
        replay.setSync(sync[0]);
        addLabel(a.getString(R.string.replay_sync_title));
        addBody(sync[0].syncNote(german), true);
        if (!sync[0].reliability().combinedAllowed) {
            addBody(german
                    ? "Kombinierte Ereignis-/Tracking-Analyse zurückgehalten: "
                            + "kein Ereignis ließ sich belastbar platzieren."
                    : "Combined event+tracking analysis withheld: no event "
                            + "could be placed reliably.", true);
        }
        addBody(PitchControlModel.assumptions(german), true);

        // 90-second narrative beats (ReplayNarrative): capability label
        // first, withheld whole on unreliable sync, grades only for named
        // identity + observed-sample floor. Captions carry their counts.
        // Beats live in their own container, rebuilt on every sync-offset
        // change (see ReplayNarrativeView); unreliable sync withholds them.
        addLabel(german ? "90-Sekunden-Erzählung" : "90-second narrative");
        final LinearLayout narrativeBox = new LinearLayout(a);
        narrativeBox.setOrientation(LinearLayout.VERTICAL);
        addSpaced(narrativeBox, 0);
        final Runnable refreshNarrative = () -> ReplayNarrativeView.refresh(
                a, narrativeBox, clip, sync[0], german);
        refreshNarrative.run();

        final boolean[] playing = {false};
        final boolean[] looping = {false};
        final double[] speeds = {0.25, 0.5, 1.0, 2.0, 4.0};
        final int[] speedIndex = {2};
        final TextView[] playButton = new TextView[1];
        final Runnable[] ticker = new Runnable[1];
        ticker[0] = () -> {
            if (!playing[0]) return;
            int current = replay.position();
            int next = current + 1;
            if (next >= replay.positionCount()) {
                if (!looping[0]) {
                    playing[0] = false;
                    playButton[0].setText(a.getString(R.string.replay_play));
                    return;
                }
                next = 0;
            }
            replay.setPosition(next);
            frameSlider.setProgress(next);
            status.setText(replay.describeAtPlayhead());
            // Real frame timestamps, not 1/fps: usable frames are unevenly
            // spaced once unusable frames are removed (ReplayPlayback).
            long delay = ReplayPlayback.delayMillis(
                    usable.get(current).timeSeconds,
                    usable.get(next).timeSeconds,
                    clip.fps, speeds[speedIndex[0]]);
            replay.removeCallbacks(ticker[0]);
            replay.postDelayed(ticker[0], delay);
        };
        playButton[0] = TrequoUi.secondaryButton(a,
                a.getString(R.string.replay_play), () -> {
                    playing[0] = !playing[0];
                    playButton[0].setText(a.getString(playing[0]
                            ? R.string.replay_pause : R.string.replay_play));
                    if (playing[0]) {
                        if (replay.position() >= replay.positionCount() - 1) {
                            replay.setPosition(0);
                            frameSlider.setProgress(0);
                        }
                        // One ticker chain only: a quick pause/resume must not
                        // leave the old pending tick alive beside the new one.
                        replay.removeCallbacks(ticker[0]);
                        replay.postDelayed(ticker[0], 16L);
                    } else {
                        replay.removeCallbacks(ticker[0]);
                    }
                });
        playButton[0].setContentDescription(a.getString(R.string.replay_play));
        addSpaced(playButton[0], 10);
        replay.addOnAttachStateChangeListener(
                new android.view.View.OnAttachStateChangeListener() {
                    @Override
                    public void onViewAttachedToWindow(android.view.View v) {
                    }

                    @Override
                    public void onViewDetachedFromWindow(android.view.View v) {
                        // No ticker may outlive the screen.
                        playing[0] = false;
                        replay.removeCallbacks(ticker[0]);
                    }
                });
        final TextView[] speedButton = new TextView[1];
        speedButton[0] = TrequoUi.secondaryButton(a,
                a.getString(R.string.replay_speed) + " 1x", () -> {
                    speedIndex[0] = (speedIndex[0] + 1) % speeds.length;
                    speedButton[0].setText(a.getString(R.string.lint_b_replay_speed_value,
                            a.getString(R.string.replay_speed), speeds[speedIndex[0]]));
                });
        addSpaced(speedButton[0], 8);
        final TextView[] loopButton = new TextView[1];
        loopButton[0] = TrequoUi.secondaryButton(a,
                a.getString(R.string.replay_loop), () -> {
                    looping[0] = !looping[0];
                    loopButton[0].setText(looping[0]
                            ? a.getString(R.string.lint_b_checked_suffix,
                                    a.getString(R.string.replay_loop))
                            : a.getString(R.string.replay_loop));
                    loopButton[0].setContentDescription(
                            a.getString(R.string.replay_loop)
                                    + (looping[0] ? " on" : " off"));
                });
        loopButton[0].setContentDescription(a.getString(R.string.replay_loop));
        addSpaced(loopButton[0], 8);

        Runnable freezeAt = () -> {
            playing[0] = false;
            replay.removeCallbacks(ticker[0]);
            playButton[0].setText(a.getString(R.string.replay_play));
            frameSlider.setProgress(replay.position());
            status.setText(replay.describeAtPlayhead());
        };
        addSecondary(a.getString(R.string.replay_step_back), () -> {
            replay.setPosition(Math.max(0, replay.position() - 1));
            freezeAt.run();
        });
        addSecondary(a.getString(R.string.replay_step_forward), () -> {
            replay.setPosition(Math.min(replay.positionCount() - 1,
                    replay.position() + 1));
            freezeAt.run();
        });
        java.util.List<Integer> periodsPresent = new java.util.ArrayList<>();
        for (TrackingFrame frame : usable) {
            if (!periodsPresent.contains(frame.period)) {
                periodsPresent.add(frame.period);
            }
        }
        if (periodsPresent.size() > 1) {
            addSecondary(a.getString(R.string.replay_next_period), () -> {
                int currentPeriod = usable.get(replay.position()).period;
                int targetPeriod = periodsPresent.get(0);
                for (int period : periodsPresent) {
                    if (period > currentPeriod) {
                        targetPeriod = period;
                        break;
                    }
                }
                for (int i = 0; i < usable.size(); i++) {
                    if (usable.get(i).period == targetPeriod) {
                        replay.setPosition(i);
                        break;
                    }
                }
                freezeAt.run();
                status.setText(a.getString(R.string.tracking_period_status,
                        targetPeriod, replay.describeAtPlayhead()));
            });
        }
        // Event list lives in its own container further down, rebuilt on
        // every sync-offset change like the narrative (ReplayEventListView);
        // the holder is assigned when that container is created, so the
        // offset handlers above it can already call it.
        final Runnable[] refreshEventList = new Runnable[1];
        addSecondary(a.getString(R.string.replay_prev_event), () -> {
            int target = sync[0].previousPosition(replay.position());
            if (target >= 0) replay.setPosition(target);
            freezeAt.run();
        });
        addSecondary(a.getString(R.string.replay_next_event), () -> {
            int target = sync[0].nextPosition(replay.position());
            if (target >= 0) replay.setPosition(target);
            freezeAt.run();
        });
        addSecondary(a.getString(R.string.replay_offset_earlier), () -> {
            sync[0] = sync[0].nudged(-0.1);
            replay.setSync(sync[0]);
            refreshNarrative.run();
            if (refreshEventList[0] != null) refreshEventList[0].run();
            status.setText(sync[0].syncNote(german));
        });
        addSecondary(a.getString(R.string.replay_offset_later), () -> {
            sync[0] = sync[0].nudged(0.1);
            replay.setSync(sync[0]);
            refreshNarrative.run();
            if (refreshEventList[0] != null) refreshEventList[0].run();
            status.setText(sync[0].syncNote(german));
        });
        addSecondary(a.getString(R.string.replay_estimate_offset), () -> {
            ReplaySync.OffsetEstimate estimate = sync[0].estimateOffset();
            if (estimate.reliable) {
                sync[0] = sync[0].withOffset(estimate.offsetSeconds);
                replay.setSync(sync[0]);
                refreshNarrative.run();
                if (refreshEventList[0] != null) refreshEventList[0].run();
            }
            // Refused estimates change nothing and say why.
            status.setText(a.getString(R.string.lint_b_join_space, estimate.note(german),
                    sync[0].syncNote(german)));
        });
        String[][] overlays = {
                {"control", a.getString(R.string.replay_overlay_control)},
                {"trails", a.getString(R.string.replay_overlay_trails)},
                {"heat", a.getString(R.string.replay_overlay_heat)},
                {"shape", a.getString(R.string.replay_overlay_shape)}};
        for (String[] overlay : overlays) {
            final String name = overlay[0];
            final String label = overlay[1];
            final TextView[] button = new TextView[1];
            button[0] = TrequoUi.secondaryButton(a, label, () -> {
                boolean on = replay.toggleOverlay(name);
                button[0].setText(on ? a.getString(R.string.lint_b_checked_suffix, label) : label);
                status.setText(replay.describeAtPlayhead());
            });
            button[0].setContentDescription(label);
            addSpaced(button[0], 8);
        }

        addLabel(a.getString(R.string.replay_events_title));
        final LinearLayout eventBox = new LinearLayout(a);
        eventBox.setOrientation(LinearLayout.VERTICAL);
        addSpaced(eventBox, 0);
        refreshEventList[0] = () -> ReplayEventListView.refresh(
                a, eventBox, clip, usable, sync[0], german, position -> {
                    replay.setPosition(position);
                    freezeAt.run();
                });
        refreshEventList[0].run();

        addSecondary(a.getString(R.string.replay_export_frame), () -> {
            String json = ReplayExport.frameJson(usable, replay.position(),
                    clip.match, sync[0], replay.controlResult(),
                    clip.honestyLabel());
            shareReplayJson(json, a.getString(R.string.replay_export_frame));
        });
        addSecondary(a.getString(R.string.replay_export_clip), () -> {
            String json = ReplayExport.clipJson(usable, clip.match, sync[0],
                    clip.honestyLabel());
            shareReplayJson(json, a.getString(R.string.replay_export_clip));
        });
    }

    private void shareReplayJson(String json, String title) {
        android.content.Intent send = new android.content.Intent(
                android.content.Intent.ACTION_SEND);
        send.setType("application/json");
        send.putExtra(android.content.Intent.EXTRA_SUBJECT, title);
        send.putExtra(android.content.Intent.EXTRA_TEXT, json);
        a.startActivity(android.content.Intent.createChooser(send, title));
    }

    private void addStatLine(String text) {
        addBody(text, false);
    }

    private void addLabel(String text) {
        TextView view = EditorialUi.label(a, text, TrequoTheme.TEXT_MUTED);
        view.setTag("trackingclip-label");
        addSpaced(view, 14);
    }

    private void addTitle(String text) {
        TextView view = a.text(text, TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true);
        view.setContentDescription(text.replace("\n", " "));
        TrequoA11y.heading(view);
        addSpaced(view, 8);
    }

    private void addBody(String text, boolean muted) {
        TextView view = EditorialUi.body(a, text, TrequoTheme.TEXT_BODY,
                muted ? TrequoTheme.TEXT_MUTED : TrequoTheme.TEXT_SECONDARY);
        addSpaced(view, 8);
    }

    private void addSecondary(String label, Runnable action) {
        TextView button = TrequoUi.secondaryButton(a, label, action);
        button.setContentDescription(label);
        addSpaced(button, 10);
    }

    private void addSpaced(View view, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(a, topDp);
        a.body.addView(view, p);
    }
}
