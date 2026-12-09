package app.noam.extension.chesscom.burnin;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Pattern;

import app.noam.extension.chesscom.arrows.ArrowsButton;
import app.noam.extension.chesscom.board.BoardViews;

/**
 * Fades the still parts of one screen. It fails towards visible: what it takes for a clock, the
 * board, captured pieces, a prompt, Arrows/Clear or a Compose view (whose content it cannot see)
 * is left alone, and without a clock on the screen nothing fades at all.
 *
 * A faded view keeps its place and its touches; only its alpha changes.
 */
final class Fader {
    /** The tag the demo screen puts on views that stay. */
    static final String KEEP = "morphe_keep";
    /** The tag of the demo's Arrows and Clear. */
    static final String SOFT = "morphe_soft";

    private static final Pattern TIME = Pattern.compile("\\s*\\d{1,2}:\\d{2}(:\\d{2})?([.,]\\d)?\\s*");
    private static final String[] CLOCK_NAMES = {"clock", "timer"};
    private static final String[] CAPTURED_NAMES = {"captur"};
    private static final String[] KEEP_NAMES = {
        "clock", "timer", "offer", "rematch", "snackbar", "popup", "banner",
        "gameover", "game_over", "dialog", "challenge", "prompt", "chatmessage", "chat_message", "bubble",
    };
    /** How long a button takes to fade again after its time visible. */
    private static final long FADE_BACK = 1000;

    private static final class State {
        long since;
        long revealedUntil;
        float original;
        float applied;
    }

    private final Map<View, State> states = new WeakHashMap<>();

    /** One step: gives every still view under {@code root} the alpha it has at {@code now}. */
    void tick(View root, long now, long fadeMillis) {
        walk(root, now, fadeMillis);
    }

    /** A finger went down: the faded view under it shows again for a while. */
    void reveal(float rawX, float rawY, long now, long revealMillis) {
        int[] place = new int[2];
        for (Map.Entry<View, State> entry : states.entrySet()) {
            View view = entry.getKey();
            if (view == null || !view.isShown()) continue;
            view.getLocationOnScreen(place);
            if (rawX >= place[0] && rawX < place[0] + view.getWidth()
                    && rawY >= place[1] && rawY < place[1] + view.getHeight()) {
                State state = entry.getValue();
                state.revealedUntil = now + revealMillis;
                apply(view, state, 1f);
            }
        }
    }

    void restore() {
        for (Map.Entry<View, State> entry : states.entrySet()) {
            View view = entry.getKey();
            if (view != null) view.setAlpha(entry.getValue().original);
        }
        states.clear();
    }

    private void walk(View view, long now, long fadeMillis) {
        if (view.getVisibility() != View.VISIBLE || keeps(view)) {
            release(view);
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            // A clickable group is one button and fades as one, unless something in it must stay.
            if (group.getChildCount() > 0 && (!group.isClickable() || containsKept(group))) {
                release(view);
                for (int i = 0; i < group.getChildCount(); i++) walk(group.getChildAt(i), now, fadeMillis);
                return;
            }
        }
        State state = states.get(view);
        if (state == null) {
            state = new State();
            state.since = now;
            state.original = view.getAlpha();
            state.applied = state.original;
            states.put(view, state);
        }
        float shown;
        if (state.revealedUntil > 0) {
            shown = now < state.revealedUntil ? 1f : 1f - (now - state.revealedUntil) / (float) FADE_BACK;
        } else {
            shown = 1f - (now - state.since) / (float) Math.max(1, fadeMillis);
        }
        apply(view, state, Math.max(0f, Math.min(1f, shown)));
    }

    private static void apply(View view, State state, float shown) {
        // The app changed the alpha itself (a button was disabled, say): that is the new original.
        if (view.getAlpha() != state.applied) state.original = view.getAlpha();
        state.applied = state.original * shown;
        view.setAlpha(state.applied);
    }

    private void release(View view) {
        State state = states.remove(view);
        if (state != null) view.setAlpha(state.original);
    }

    static boolean isBoard(View view) {
        for (Class<?> type = view.getClass(); type != null && type != View.class; type = type.getSuperclass()) {
            String name = type.getName();
            if (BoardViews.CHESS_BOARD_VIEW.equals(name) || BoardViews.V2_BOARD.equals(name)) return true;
        }
        return false;
    }

    private static boolean keeps(View view) {
        Object tag = view.getTag();
        if (KEEP.equals(tag) || SOFT.equals(tag) || view instanceof ArrowsButton || isBoard(view)
                || view.getClass().getName().contains("ComposeView") || isTime(view)) {
            return true;
        }
        // A name only counts on something small: a big container called after its snackbar or
        // banner would otherwise keep the whole screen.
        if (view instanceof ViewGroup
                && view.getHeight() > view.getResources().getDisplayMetrics().heightPixels / 4) {
            return false;
        }
        return named(view, KEEP_NAMES)
            || named(view, CAPTURED_NAMES) && !BurnInSettings.on(BurnInSettings.HIDE_CAPTURED);
    }

    private static boolean containsKept(ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (keeps(child)) return true;
            if (child instanceof ViewGroup && containsKept((ViewGroup) child)) return true;
        }
        return false;
    }

    static boolean hasClock(View view) {
        if (view.getVisibility() != View.VISIBLE) return false;
        if (isTime(view) || named(view, CLOCK_NAMES)) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) if (hasClock(group.getChildAt(i))) return true;
        }
        return false;
    }

    static boolean isTime(View view) {
        if (!(view instanceof TextView)) return false;
        CharSequence text = ((TextView) view).getText();
        return text != null && TIME.matcher(text).matches();
    }

    static boolean isClockNamed(View view) {
        return named(view, CLOCK_NAMES);
    }

    /** Whether the view's class or id name has one of these words. */
    private static boolean named(View view, String[] words) {
        String name = (view.getClass().getSimpleName() + " " + idName(view)).toLowerCase(Locale.ROOT);
        for (String word : words) if (name.contains(word)) return true;
        return false;
    }

    private static String idName(View view) {
        int id = view.getId();
        // Ids made up at run time have no package part and no name to look up.
        if (id == View.NO_ID || (id >>> 24) == 0) return "";
        try {
            return view.getResources().getResourceEntryName(id);
        } catch (Throwable ignored) {
            return "";
        }
    }

    /** The screen's views by class, id and size, without any text: for adjusting the rules above. */
    static String describe(View root) {
        List<String> lines = new ArrayList<>();
        describe(root, 0, lines);
        StringBuilder out = new StringBuilder();
        for (String line : lines) out.append(line).append('\n');
        return out.toString();
    }

    private static void describe(View view, int depth, List<String> lines) {
        if (view.getVisibility() != View.VISIBLE || lines.size() >= 600) return;
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < depth; i++) line.append(' ');
        line.append(view.getClass().getName()).append(" #").append(idName(view))
            .append(' ').append(view.getWidth()).append('x').append(view.getHeight());
        if (view.isClickable()) line.append(" click");
        if (keeps(view)) line.append(" keep");
        lines.add(line.toString());
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) describe(group.getChildAt(i), depth + 1, lines);
        }
    }
}
