package app.noam.extension.chesscom.burnin;

import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Takes away the coloured boxes behind the clocks and leaves the time. The box was what showed
 * whose clock runs, so the digits take that over: white where they were dark (on a light box,
 * the running clock), grey otherwise.
 */
final class ClockBoxes {
    private static final int RUNNING = 0xFFFFFFFF;
    private static final int IDLE = 0xFF8A8A8A;

    private static final class Text {
        int original;
        int applied;
    }

    private final Map<View, Integer> boxes = new WeakHashMap<>();
    private final Map<TextView, Text> texts = new WeakHashMap<>();

    void tick(View view) {
        if (view.getVisibility() != View.VISIBLE) return;
        if (Fader.isClockNamed(view) || Fader.isTime(view)) {
            strip(view);
            // The box may belong to a small wrapper around the digits.
            if (view.getParent() instanceof View) {
                View parent = (View) view.getParent();
                if (parent.getWidth() < view.getResources().getDisplayMetrics().widthPixels / 2
                        && parent.getHeight() < view.getHeight() * 2) {
                    clear(parent);
                }
            }
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) tick(group.getChildAt(i));
        }
    }

    void restore() {
        for (Map.Entry<View, Integer> entry : boxes.entrySet()) {
            View view = entry.getKey();
            if (view != null && view.getBackground() != null) view.getBackground().setAlpha(entry.getValue());
        }
        boxes.clear();
        for (Map.Entry<TextView, Text> entry : texts.entrySet()) {
            TextView view = entry.getKey();
            if (view != null) view.setTextColor(entry.getValue().original);
        }
        texts.clear();
    }

    private void strip(View view) {
        clear(view);
        if (view instanceof TextView) {
            recolor((TextView) view);
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) strip(group.getChildAt(i));
        }
    }

    private void clear(View view) {
        Drawable background = view.getBackground();
        if (background == null || background.getAlpha() == 0) return;
        // The two clocks may share one drawable.
        background = background.mutate();
        boxes.put(view, background.getAlpha());
        background.setAlpha(0);
    }

    private void recolor(TextView view) {
        int current = view.getCurrentTextColor();
        Text text = texts.get(view);
        if (text == null) {
            text = new Text();
            texts.put(view, text);
        } else if (current == text.applied) {
            return;
        }
        // The app set its own colour (the first time, or the turn changed).
        text.original = current;
        boolean dark = Color.red(current) + Color.green(current) + Color.blue(current) < 3 * 0x70;
        text.applied = dark ? RUNNING : IDLE;
        view.setTextColor(text.applied);
    }
}
