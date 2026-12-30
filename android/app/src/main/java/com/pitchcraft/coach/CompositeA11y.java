package com.pitchcraft.coach;

import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Virtual descendants for the composite canvas controls (legacy-composite
 * lane, 21 Dec 2026): the five positional-tap surfaces whose drawn parts —
 * pitch zones, timeline markers, evidence chips — a Button class on the
 * host would misrepresent. Each drawn part becomes a real virtual child
 * node TalkBack can swipe to, hear in the words already on screen, and
 * activate; activation runs exactly the callback the positional tap runs,
 * with the same coordinates the tap would have reported. Labels are built
 * by the owning view from its own drawn copy/state, so nothing is spoken
 * that is not already visible (no answer leakage on decision surfaces —
 * none of the five hosts one).
 *
 * <p>Framework {@link AccessibilityNodeProvider} only, no AndroidX
 * ExploreByTouchHelper: the app carries no such dependency in its UI, and
 * the existing canvas pattern (CoverStripView, ScenePitchView,
 * PitchBoardView) is framework accessibility actions on the host. This
 * helper is the descendant counterpart of that pattern. The host keeps its
 * summary content description; children carry the parts.
 *
 * <p>Bounds are host coordinates as drawn; the provider expands every
 * child's bounds to at least 48dp in each dimension around its centre
 * (clamped to the host), so a small drawn tick is still a full-size
 * TalkBack target. Items are queried lazily on every node request, so
 * bounds and labels always match the current size/state; owners call
 * {@link #changed(View)} when their drawn parts change so TalkBack
 * re-reads the children instead of serving a stale tree.
 */
final class CompositeA11y {

    private CompositeA11y() {
    }

    /** One drawn part of a composite canvas, as a virtual descendant. */
    static final class Item {
        final String label;
        /** Bounds in host coordinates, as drawn (expanded to 48dp by the provider). */
        final Rect bounds;
        /** Node class: Button for an activatable part, TextView for a read-only part. */
        final String className;
        final boolean clickable;
        final boolean selected;
        /** Runs on ACTION_CLICK; null for read-only parts. */
        final Runnable onClick;

        private Item(String label, Rect bounds, String className,
                     boolean clickable, boolean selected, Runnable onClick) {
            this.label = label == null ? "" : label;
            this.bounds = bounds == null ? new Rect() : new Rect(bounds);
            this.className = className;
            this.clickable = clickable;
            this.selected = selected;
            this.onClick = onClick;
        }

        /** An activatable part: announces as a Button, click runs {@code onClick}. */
        static Item button(String label, Rect bounds, Runnable onClick) {
            return new Item(label, bounds, "android.widget.Button", true, false, onClick);
        }

        /** An activatable part that is also the current selection. */
        static Item selectedButton(String label, Rect bounds, Runnable onClick) {
            return new Item(label, bounds, "android.widget.Button", true, true, onClick);
        }

        /** A read-only drawn part (a plotted mark, a tally): spoken, not activatable. */
        static Item text(String label, Rect bounds) {
            return new Item(label, bounds, "android.widget.TextView", false, false, null);
        }
    }

    /** The host's current drawn parts, in TalkBack swipe order. */
    interface Items {
        List<Item> items();
    }

    /**
     * Builds the provider a composite view returns from
     * {@code getAccessibilityNodeProvider()}. Construct it in the view's
     * constructor next to where the view makes itself clickable, so the
     * pairing is visible at that site (the ui-dialog gate checks for it).
     */
    static AccessibilityNodeProvider provider(View host, Items items) {
        return new Provider(host, items);
    }

    /** Tells TalkBack the host's virtual children changed and must be re-read. */
    static void changed(View host) {
        if (host == null) return;
        android.view.accessibility.AccessibilityManager am =
                (android.view.accessibility.AccessibilityManager) host.getContext()
                        .getSystemService(android.content.Context.ACCESSIBILITY_SERVICE);
        if (am == null || !am.isEnabled()) return;
        AccessibilityEvent event = AccessibilityEvent.obtain(
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
        event.setPackageName(host.getContext().getPackageName());
        event.setClassName(host.getClass().getName());
        event.setSource(host);
        event.setContentChangeTypes(AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE);
        ViewParent parent = host.getParent();
        if (parent != null) {
            parent.requestSendAccessibilityEvent(host, event);
        } else {
            host.sendAccessibilityEventUnchecked(event);
        }
    }

    /** Pitch-zone words shared by the pitch canvases: thirds along the
     * length (0 = own/left goal), far/centre/near across the width
     * (0 = far touchline). Same words StudyLogPitchView.describe uses. */
    static String zone(float x, float y) {
        String length = x < 1f / 3f ? "defensive third"
                : x > 2f / 3f ? "final third" : "middle third";
        String width = y < 1f / 3f ? "far side" : y > 2f / 3f ? "near side" : "centre";
        return length + ", " + width;
    }

    /** The nine pitch-zone cells of a pitch rect, row-major (far row first),
     * each labelled by {@code verb} + its zone and reporting its centre —
     * the coordinates a tap in that cell reports. */
    static List<Item> pitchZones(Rect pitch, String verb,
                                 java.util.function.BiConsumer<Float, Float> onZone) {
        List<Item> out = new ArrayList<>();
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                float cx = (col + 0.5f) / 3f;
                float cy = (row + 0.5f) / 3f;
                Rect cell = new Rect(
                        pitch.left + pitch.width() * col / 3,
                        pitch.top + pitch.height() * row / 3,
                        pitch.left + pitch.width() * (col + 1) / 3,
                        pitch.top + pitch.height() * (row + 1) / 3);
                out.add(Item.button(verb + " " + zone(cx, cy), cell,
                        () -> onZone.accept(cx, cy)));
            }
        }
        return out;
    }

    /** A square bounds of {@code halfPx} around a drawn point. */
    static Rect around(float cx, float cy, float halfPx) {
        return new Rect(Math.round(cx - halfPx), Math.round(cy - halfPx),
                Math.round(cx + halfPx), Math.round(cy + halfPx));
    }

    /** m:ss clock words, matching the timeline strips' drawn labels. */
    static String clock(long ms) {
        long totalSeconds = Math.max(0, ms) / 1000;
        return (totalSeconds / 60) + ":"
                + String.format(Locale.ROOT, "%02d", totalSeconds % 60);
    }

    private static final class Provider extends AccessibilityNodeProvider {
        private final View host;
        private final Items items;
        private int accessibilityFocused = HOST_VIEW_ID;

        Provider(View host, Items items) {
            this.host = host;
            this.items = items;
        }

        private List<Item> current() {
            List<Item> list = items.items();
            return list == null ? new ArrayList<>() : list;
        }

        @Override
        public AccessibilityNodeInfo createAccessibilityNodeInfo(int virtualViewId) {
            List<Item> list = current();
            if (virtualViewId == HOST_VIEW_ID) {
                AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain(host);
                for (int i = 0; i < list.size(); i++) info.addChild(host, i);
                return info;
            }
            if (virtualViewId < 0 || virtualViewId >= list.size()) return null;
            Item item = list.get(virtualViewId);
            AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain(host, virtualViewId);
            info.setPackageName(host.getContext().getPackageName());
            info.setClassName(item.className);
            info.setContentDescription(item.label);
            info.setBoundsInParent(expanded(item.bounds));
            info.setParent(host);
            info.setVisibleToUser(true);
            info.setEnabled(true);
            info.setFocusable(true);
            info.setAccessibilityFocused(virtualViewId == accessibilityFocused);
            info.setSelected(item.selected);
            info.setClickable(item.clickable);
            info.addAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS);
            info.addAction(AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS);
            if (item.clickable) info.addAction(AccessibilityNodeInfo.ACTION_CLICK);
            return info;
        }

        @Override
        public List<AccessibilityNodeInfo> findAccessibilityNodeInfosByText(
                String text, int virtualViewId) {
            List<AccessibilityNodeInfo> out = new ArrayList<>();
            if (text == null || text.isEmpty()) return out;
            String needle = text.toLowerCase(Locale.ROOT);
            List<Item> list = current();
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).label.toLowerCase(Locale.ROOT).contains(needle)) {
                    AccessibilityNodeInfo info = createAccessibilityNodeInfo(i);
                    if (info != null) out.add(info);
                }
            }
            return out;
        }

        @Override
        public boolean performAction(int virtualViewId, int action, Bundle arguments) {
            List<Item> list = current();
            if (virtualViewId < 0 || virtualViewId >= list.size()) return false;
            Item item = list.get(virtualViewId);
            switch (action) {
                case AccessibilityNodeInfo.ACTION_CLICK:
                    if (!item.clickable || item.onClick == null) return false;
                    item.onClick.run();
                    return true;
                case AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS:
                    accessibilityFocused = virtualViewId;
                    host.invalidate();
                    sendEvent(virtualViewId,
                            AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED);
                    return true;
                case AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS:
                    if (accessibilityFocused == virtualViewId) {
                        accessibilityFocused = HOST_VIEW_ID;
                    }
                    host.invalidate();
                    sendEvent(virtualViewId,
                            AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED);
                    return true;
                default:
                    return false;
            }
        }

        private void sendEvent(int virtualViewId, int type) {
            android.view.accessibility.AccessibilityManager am =
                    (android.view.accessibility.AccessibilityManager) host.getContext()
                            .getSystemService(android.content.Context.ACCESSIBILITY_SERVICE);
            if (am == null || !am.isEnabled()) return;
            AccessibilityEvent event = AccessibilityEvent.obtain(type);
            event.setPackageName(host.getContext().getPackageName());
            event.setClassName(host.getClass().getName());
            event.setSource(host, virtualViewId);
            ViewParent parent = host.getParent();
            if (parent != null) {
                parent.requestSendAccessibilityEvent(host, event);
            } else {
                host.sendAccessibilityEventUnchecked(event);
            }
        }

        /** Drawn bounds grown to a 48dp target around their centre, clamped to the host. */
        private Rect expanded(Rect drawn) {
            int min = Math.round(48f * host.getResources().getDisplayMetrics().density);
            Rect out = new Rect(drawn);
            if (out.width() < min) {
                int grow = (min - out.width()) / 2;
                out.left -= grow;
                out.right += min - out.width() - grow;
            }
            if (out.height() < min) {
                int grow = (min - out.height()) / 2;
                out.top -= grow;
                out.bottom += min - out.height() - grow;
            }
            int w = host.getWidth();
            int h = host.getHeight();
            if (w > 0) {
                if (out.left < 0) { out.right -= out.left; out.left = 0; }
                if (out.right > w) { out.left -= out.right - w; out.right = w; }
                if (out.left < 0) out.left = 0;
            }
            if (h > 0) {
                if (out.top < 0) { out.bottom -= out.top; out.top = 0; }
                if (out.bottom > h) { out.top -= out.bottom - h; out.bottom = h; }
                if (out.top < 0) out.top = 0;
            }
            return out;
        }
    }
}
