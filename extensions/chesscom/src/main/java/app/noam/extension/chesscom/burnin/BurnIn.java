package app.noam.extension.chesscom.burnin;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.arrows.ArrowsButton;

/**
 * Burn-in protection on online games: while one is open, its still parts fade, Arrows and Clear
 * take the board's changing colour, and each board gets a layer of changing square colours.
 */
public final class BurnIn {
    private static final long STEP = 100;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Fader FADER = new Fader();
    private static WeakReference<Activity> activity = new WeakReference<>(null);
    private static String lastScreen = "";
    private static long lastDescribed;
    private static boolean failed;

    private static final Runnable TICK = new Runnable() {
        @Override
        public void run() {
            Activity current = activity.get();
            if (current == null) return;
            try {
                step(current);
            } catch (Throwable throwable) {
                FADER.restore();
                if (!failed) Utils.logError("Burn-in protection failed", throwable);
                failed = true;
            }
            MAIN.postDelayed(this, STEP);
        }
    };

    private BurnIn() {}

    public static void onActivityResumed(Activity resumed) {
        if (!Features.burnInPatched()) return;
        activity = new WeakReference<>(resumed);
        MAIN.removeCallbacks(TICK);
        MAIN.post(TICK);
    }

    public static void onActivityPaused(Activity paused) {
        if (activity.get() != paused) return;
        activity.clear();
        MAIN.removeCallbacks(TICK);
        FADER.restore();
    }

    private static void step(Activity current) {
        View root = current.getWindow().getDecorView();
        boolean online = isOnlineGame(root);
        long now = SystemClock.uptimeMillis();
        // Remember what the last board screen was made of, for "Copy screen layout".
        if (now - lastDescribed > 3000 && hasBoard(root)) {
            lastDescribed = now;
            lastScreen = "online game: " + online + "\n" + Fader.describe(root);
        }
        if (!online || !BurnInSettings.enabled()) {
            FADER.restore();
            return;
        }
        TouchWatcher.watch(current.getWindow(), (x, y) -> FADER.reveal(x, y, SystemClock.uptimeMillis(),
            BurnInSettings.number(BurnInSettings.REVEAL_SECONDS) * 1000L));
        View content = current.findViewById(android.R.id.content);
        if (content == null) return;
        // The whole window except the system bars' own backgrounds, so an app bar fades too.
        View screen = content;
        while (screen.getParent() instanceof View && screen.getParent() != root) screen = (View) screen.getParent();
        if (BurnInSettings.on(BurnInSettings.FADE)) {
            FADER.tick(screen, now, BurnInSettings.number(BurnInSettings.FADE_SECONDS) * 1000L);
        } else {
            FADER.restore();
        }
        if (BurnInSettings.on(BurnInSettings.SOFT_ARROWS)) soften(root, now);
    }

    /** A live or daily game: its control bar has the Chat button, which no other bar has. */
    static boolean isOnlineGame(View root) {
        int id = Utils.resourceId("chatControlView", "id");
        View chat = id == 0 || root == null ? null : root.findViewById(id);
        return chat != null && chat.isShown();
    }

    private static boolean hasBoard(View view) {
        if (Fader.isBoard(view)) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) if (hasBoard(group.getChildAt(i))) return true;
        }
        return false;
    }

    /** Gives Arrows and Clear their soft patch in the dark squares' colour of this moment. */
    static void soften(View view, long now) {
        if (view instanceof ArrowsButton || Fader.SOFT.equals(view.getTag())) {
            if (!(view.getBackground() instanceof SoftDrawable)) view.setBackground(new SoftDrawable());
            ((SoftDrawable) view.getBackground()).color(BurnInSettings.squareColor(true, now));
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) soften(group.getChildAt(i), now);
        }
    }

    /** A board was built: its changing colours go under the pieces and any marked squares. */
    public static void attachBoard(ViewGroup pieceView, View board) {
        if (!Features.burnInPatched()) return;
        BoardCycleLayer layer = new BoardCycleLayer(pieceView, board);
        pieceView.addView(layer, 0);
        app.noam.extension.chesscom.board.BoardViews.fill(pieceView, layer);
    }

    /** What the last screen with a board was made of; empty before one was opened. */
    public static String lastScreen() {
        return lastScreen;
    }
}
