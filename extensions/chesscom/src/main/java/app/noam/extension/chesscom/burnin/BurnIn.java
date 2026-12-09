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
import app.noam.extension.chesscom.arrows.Arrows;
import app.noam.extension.chesscom.arrows.ArrowsButton;

/**
 * Burn-in protection on online, pass and play and finished games: while one is open, its still parts fade, Arrows and Clear
 * take the board's changing colour, and each board gets a layer of changing square colours.
 */
public final class BurnIn {
    private static final long STEP = 100;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Fader FADER = new Fader();
    private static final ClockBoxes CLOCKS = new ClockBoxes();
    private static long lastAttached;
    private static long noClockSince;
    private static boolean told;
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
                CLOCKS.restore();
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
        CLOCKS.restore();
        noClockSince = 0;
    }

    private static void step(Activity current) {
        View root = current.getWindow().getDecorView();
        boolean live = isLiveGame(root);
        boolean game = live || isOtherGame(root);
        long now = SystemClock.uptimeMillis();
        // Remember what the last board screen was made of, for "Copy screen layout".
        if (now - lastDescribed > 3000 && hasBoard(root)) {
            lastDescribed = now;
            lastScreen = "live: " + live + ", game: " + game + "\n" + Fader.describe(root);
        }
        if (!game || !BurnInSettings.enabled()) {
            FADER.restore();
            CLOCKS.restore();
            noClockSince = 0;
            return;
        }
        // Some boards are built where the patch's hook does not reach; the arrows find them on
        // their first tap, the changing colours must not wait for one.
        if (now - lastAttached > 1000) {
            lastAttached = now;
            Arrows.attachShown(root);
        }
        TouchWatcher.watch(current.getWindow(), (x, y) -> FADER.reveal(x, y, SystemClock.uptimeMillis(),
            BurnInSettings.number(BurnInSettings.REVEAL_SECONDS) * 1000L));
        View content = current.findViewById(android.R.id.content);
        if (content == null) return;
        // The whole window except the system bars' own backgrounds, so an app bar fades too.
        View screen = content;
        while (screen.getParent() instanceof View && screen.getParent() != root) screen = (View) screen.getParent();
        // On a live game with no clock recognised, fading could take the clock with it.
        boolean safe = !live || Fader.hasClock(screen);
        noClockSince = safe ? 0 : noClockSince == 0 ? now : noClockSince;
        if (!safe && !told && now - noClockSince > 3000) {
            told = true;
            Utils.toast("Burn-in protection: clock not found. Please send \"Copy screen layout\".");
        }
        if (BurnInSettings.on(BurnInSettings.CLOCK_BOXES)) CLOCKS.tick(screen);
        else CLOCKS.restore();
        if (safe && BurnInSettings.on(BurnInSettings.FADE)) {
            FADER.tick(screen, now, BurnInSettings.number(BurnInSettings.FADE_SECONDS) * 1000L);
        } else {
            FADER.restore();
        }
        if (BurnInSettings.on(BurnInSettings.SOFT_ARROWS)) soften(root, now);
    }

    static boolean isGame(View root) {
        return isLiveGame(root) || isOtherGame(root);
    }

    /** A live or daily game: its control bar has the Chat button, which no other bar has. */
    private static boolean isLiveGame(View root) {
        return shows(root, "chatControlView");
    }

    /** Pass and play (its bar has Pause) or one of your finished games (Options and Analysis). */
    private static boolean isOtherGame(View root) {
        return shows(root, "pauseControlView")
            || shows(root, "optionsControlView") && shows(root, "analyzeControlViewContainer");
    }

    private static boolean shows(View root, String name) {
        int id = Utils.resourceId(name, "id");
        View view = id == 0 || root == null ? null : root.findViewById(id);
        return view != null && view.isShown();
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
