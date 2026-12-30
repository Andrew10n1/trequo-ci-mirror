package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintManager;

import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

final class PdfExporter {
    private PdfExporter() {}

    static void print(Activity activity, String title, String content) {
        PrintManager manager = (PrintManager) activity.getSystemService(Context.PRINT_SERVICE);
        if (manager == null) throw new IllegalStateException("Android print service is unavailable.");
        manager.print(title, new TextAdapter(title, content),
                new PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                        .setResolution(new PrintAttributes.Resolution("pitchcraft", "Trequo PDF", 300, 300))
                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                        .build());
    }

    /**
     * Analysis PDF: the report text plus the methods / provenance / caveats
     * footer (source, n, coverage, reliability grade, event-vs-tracking
     * limit), appended once by {@link AnalysisConfidence#withMethodsFooter}.
     * Generic print() above stays footer-free on purpose: a session plan is
     * not an analysis and must not borrow an analysis caveat block.
     * coverage is the share of the intended data present, or NaN when unknown.
     */
    static void printAnalysis(Activity activity, String title, String content,
                              String sourceLabel, int n, double coverage, String sampleNote) {
        print(activity, title, AnalysisConfidence.withMethodsFooter(
                content, sourceLabel, n, coverage, sampleNote));
    }

    /** Analysis PDF straight from a match-data report (its export text carries the footer). */
    static void printAnalysis(Activity activity, String title,
                              MatchDataReport report, String sourceLabel) {
        String content = report == null
                ? AnalysisConfidence.withMethodsFooter(
                        "No events are logged yet, so there is nothing to read.",
                        sourceLabel, 0, Double.NaN, "")
                : report.exportText(sourceLabel);
        print(activity, title, content);
    }

    /**
     * Scenario PDF: one page per board phase (frozen PNG snapshots taken at export start, decoded one page at a time
     * and recycled right after it is drawn), then the scenario text pages. Text and images are immutable copies. The PDF goes only to the system print dialog; nothing is stored or sent by the app.
     */
    static void printScenario(Activity activity, String title, String text, List<byte[]> phasePngs) {
        PrintManager manager = (PrintManager) activity.getSystemService(Context.PRINT_SERVICE);
        if (manager == null) throw new IllegalStateException("Android print service is unavailable.");
        manager.print(title, new ScenarioAdapter(title, text, phasePngs),
                new PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                        .setResolution(new PrintAttributes.Resolution("pitchcraft", "Trequo PDF", 300, 300))
                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                        .build());
    }

    private static final class ScenarioAdapter extends PrintDocumentAdapter {
        private final String title;
        private final int phases;
        /** Frozen when the export starts: later edits to the board never change this PDF. */
        private final List<byte[]> phasePngs;
        private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<String> lines;

        ScenarioAdapter(String title, String text, List<byte[]> phasePngs) {
            this.title = title;
            this.phasePngs = new ArrayList<>(phasePngs);
            this.phases = this.phasePngs.size();
            bodyPaint.setTextSize(PremiumUi.LABEL_SP);
            lines = TextAdapter.wrap(text == null ? "" : text, bodyPaint, 515);
        }

        private int textPages() { return Math.max(1, (int) Math.ceil((double) (lines.size() + 3) / 58)); }

        @Override
        public void onLayout(PrintAttributes oldAttributes, PrintAttributes newAttributes,
                             CancellationSignal cancellationSignal, LayoutResultCallback callback, Bundle extras) {
            if (cancellationSignal.isCanceled()) { callback.onLayoutCancelled(); return; }
            callback.onLayoutFinished(new PrintDocumentInfo.Builder(TextAdapter.safeFileName(title) + ".pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(phases + textPages()).build(), true);
        }

        @Override
        public void onWrite(PageRange[] requested, ParcelFileDescriptor destination,
                            CancellationSignal cancellationSignal, WriteResultCallback callback) {
            PdfDocument document = new PdfDocument();
            try {
                int total = phases + textPages();
                Paint heading = new Paint(Paint.ANTI_ALIAS_FLAG);
                heading.setColor(PremiumUi.PDF_HEADING_INK);
                heading.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                heading.setTextSize(PremiumUi.SUBTITLE_SP);
                bodyPaint.setColor(PremiumUi.PDF_BODY_INK);
                for (int n = 0; n < total; n++) {
                    if (cancellationSignal.isCanceled()) { callback.onWriteCancelled(); document.close(); return; }
                    boolean wanted = false;
                    for (PageRange range : requested) if (n >= range.getStart() && n <= range.getEnd()) wanted = true;
                    if (!wanted) continue;
                    PdfDocument.Page page = document.startPage(new PdfDocument.PageInfo.Builder(595, 842, n + 1).create());
                    Canvas canvas = page.getCanvas();
                    canvas.drawText(title, 40, 48, heading);
                    if (n < phases) {
                        canvas.drawText("Trequo · phase " + (n + 1) + " of " + phases, 40, 70, bodyPaint);
                        byte[] png = phasePngs.get(n);
                        android.graphics.Bitmap image = png == null ? null
                                : android.graphics.BitmapFactory.decodeByteArray(png, 0, png.length);
                        if (image != null) {
                            try {
                                float w = 515f, h = w * image.getHeight() / image.getWidth();
                                canvas.drawBitmap(image, null, new android.graphics.RectF(40, 90, 40 + w, 90 + h), null);
                            } finally {
                                image.recycle();
                            }
                        }
                    } else {
                        int tp = n - phases;
                        canvas.drawText("Trequo · notes " + (tp + 1) + " / " + textPages(), 40, 70, bodyPaint);
                        int from = tp * 58, to = Math.min(lines.size(), from + 58);
                        float y = 100;
                        for (int i = from; i < to; i++, y += 12.5f) canvas.drawText(lines.get(i), 40, y, bodyPaint);
                    }
                    document.finishPage(page);
                }
                try (FileOutputStream output = new FileOutputStream(destination.getFileDescriptor())) {
                    document.writeTo(output);
                }
                callback.onWriteFinished(requested);
            } catch (Exception | OutOfMemoryError e) {
                callback.onWriteFailed(String.valueOf(e.getMessage()));
            } finally {
                document.close();
            }
        }
    }

    private static final class TextAdapter extends PrintDocumentAdapter {
        private final String title;
        private final String content;
        private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private List<String> lines = new ArrayList<>();

        TextAdapter(String title, String content) {
            this.title = title;
            this.content = content == null ? "" : content;
            bodyPaint.setTextSize(PremiumUi.LABEL_SP);
            lines = wrap(this.content, bodyPaint, 515);
        }

        @Override
        public void onLayout(PrintAttributes oldAttributes, PrintAttributes newAttributes,
                             CancellationSignal cancellationSignal, LayoutResultCallback callback, Bundle extras) {
            if (cancellationSignal.isCanceled()) {
                callback.onLayoutCancelled();
                return;
            }
            int count = Math.max(1, (int) Math.ceil((double) (lines.size() + 3) / 58));
            PrintDocumentInfo info = new PrintDocumentInfo.Builder(safeFileName(title) + ".pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(count)
                    .build();
            callback.onLayoutFinished(info, true);
        }

        @Override
        public void onWrite(PageRange[] requested, ParcelFileDescriptor destination,
                            CancellationSignal cancellationSignal, WriteResultCallback callback) {
            PdfDocument document = new PdfDocument();
            try {
                int pageCount = Math.max(1, (int) Math.ceil((double) (lines.size() + 3) / 58));
                Paint heading = new Paint(Paint.ANTI_ALIAS_FLAG);
                heading.setColor(PremiumUi.PDF_HEADING_INK);
                heading.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                heading.setTextSize(PremiumUi.SUBTITLE_SP);
                bodyPaint.setColor(PremiumUi.PDF_BODY_INK);
                for (int pageNumber = 0; pageNumber < pageCount; pageNumber++) {
                    if (cancellationSignal.isCanceled()) {
                        callback.onWriteCancelled();
                        document.close();
                        return;
                    }
                    boolean requestedPage = false;
                    for (PageRange range : requested) if (pageNumber >= range.getStart() && pageNumber <= range.getEnd()) requestedPage = true;
                    if (!requestedPage) continue;
                    PdfDocument.Page page = document.startPage(new PdfDocument.PageInfo.Builder(595, 842, pageNumber + 1).create());
                    Canvas canvas = page.getCanvas();
                    canvas.drawText(title, 40, 48, heading);
                    canvas.drawText("Trequo · page " + (pageNumber + 1) + " / " + pageCount, 40, 70, bodyPaint);
                    int from = pageNumber * 58;
                    int to = Math.min(lines.size(), from + 58);
                    float y = 100;
                    for (int i = from; i < to; i++, y += 12.5f) canvas.drawText(lines.get(i), 40, y, bodyPaint);
                    document.finishPage(page);
                }
                try (FileOutputStream output = new FileOutputStream(destination.getFileDescriptor())) {
                    document.writeTo(output);
                }
                callback.onWriteFinished(requested);
            } catch (Exception e) {
                callback.onWriteFailed(e.getMessage());
            } finally {
                document.close();
            }
        }

        static List<String> wrap(String text, Paint paint, float width) {
            List<String> result = new ArrayList<>();
            for (String paragraph : text.split("\\R", -1)) {
                if (paragraph.isEmpty()) {
                    result.add("");
                    continue;
                }
                StringBuilder line = new StringBuilder();
                for (String word : paragraph.split("\\s+")) {
                    String candidate = line.length() == 0 ? word : line + " " + word;
                    if (paint.measureText(candidate) > width && line.length() > 0) {
                        result.add(line.toString());
                        line = new StringBuilder(word);
                    } else {
                        line.setLength(0);
                        line.append(candidate);
                    }
                }
                result.add(line.toString());
            }
            return result;
        }

        static String safeFileName(String input) {
            return input.replaceAll("[^A-Za-z0-9._-]", "_");
        }
    }
}
