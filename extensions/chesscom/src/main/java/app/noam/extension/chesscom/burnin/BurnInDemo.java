package app.noam.extension.chesscom.burnin;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.noam.extension.chesscom.Utils;

/**
 * A made-up online game that behaves like the real one with your settings. It is only a picture:
 * no button does anything except the two under the board and Close.
 */
public final class BurnInDemo {
    /** "Fast" runs time this many times quicker, for the colours and the fading. */
    private static final int FAST = 5;

    private BurnInDemo() {}

    public static void show(Activity activity) {
        if (activity == null) return;
        Dialog dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar);
        Handler main = new Handler(Looper.getMainLooper());
        Fader fader = new Fader();
        // Virtual time, so that switching speed does not jump.
        long[] clock = {0, SystemClock.uptimeMillis()};
        int[] speed = {1};

        LinearLayout screen = column(activity);
        screen.setBackgroundColor(0xFF000000);
        screen.setFitsSystemWindows(true);

        LinearLayout top = row(activity);
        top.addView(button(activity, "←"));
        TextView title = text(activity, "Chess.com", 18);
        title.setGravity(Gravity.CENTER);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(button(activity, "⚙"));
        screen.addView(top);

        screen.addView(player(activity, "Opponent (900)", "10:00", "♟♟♞"));
        View board = board(activity, clock);
        board.setTag(Fader.KEEP);
        int width = activity.getResources().getDisplayMetrics().widthPixels;
        int height = activity.getResources().getDisplayMetrics().heightPixels;
        int side = Math.min(width, height / 2);
        LinearLayout.LayoutParams boardParams = new LinearLayout.LayoutParams(side, side);
        boardParams.gravity = Gravity.CENTER_HORIZONTAL;
        screen.addView(board, boardParams);
        screen.addView(player(activity, "You (1200)", "8:34", "♙♙"));

        TextView prompt = text(activity, "Opponent offers a draw   ✓   ✗", 15);
        prompt.setGravity(Gravity.CENTER);
        prompt.setPadding(0, Utils.dp(10), 0, Utils.dp(10));
        prompt.setTag(Fader.KEEP);
        prompt.setVisibility(View.INVISIBLE);
        screen.addView(prompt);

        LinearLayout extras = row(activity);
        extras.setTag(Fader.KEEP);
        TextView offer = button(activity, "Draw offer and chat");
        offer.setOnClickListener(view -> prompt.setVisibility(
            prompt.getVisibility() == View.VISIBLE ? View.INVISIBLE : View.VISIBLE));
        TextView fast = button(activity, "Speed 1x");
        fast.setOnClickListener(view -> {
            speed[0] = speed[0] == 1 ? FAST : 1;
            fast.setText("Speed " + speed[0] + "x");
        });
        TextView close = button(activity, "Close demo");
        close.setOnClickListener(view -> dialog.dismiss());
        for (TextView extra : new TextView[]{offer, fast, close}) {
            extras.addView(extra, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        screen.addView(extras);

        screen.addView(new View(activity), new LinearLayout.LayoutParams(1, 0, 1f));

        LinearLayout bar = row(activity);
        for (String label : new String[]{"Options", "Chat", "Arrows", "Clear", "Back", "Forward"}) {
            TextView item = button(activity, label);
            if ("Arrows".equals(label) || "Clear".equals(label)) item.setTag(Fader.SOFT);
            bar.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        screen.addView(bar);

        dialog.setContentView(screen);
        Runnable tick = new Runnable() {
            @Override
            public void run() {
                long real = SystemClock.uptimeMillis();
                clock[0] += (real - clock[1]) * speed[0];
                clock[1] = real;
                if (BurnInSettings.on(BurnInSettings.FADE)) {
                    fader.tick(screen, clock[0], BurnInSettings.number(BurnInSettings.FADE_SECONDS) * 1000L);
                }
                if (BurnInSettings.on(BurnInSettings.SOFT_ARROWS)) BurnIn.soften(screen, clock[0]);
                board.invalidate();
                main.postDelayed(this, 100);
            }
        };
        dialog.setOnDismissListener(closed -> main.removeCallbacks(tick));
        dialog.show();
        TouchWatcher.watch(dialog.getWindow(), (x, y) -> fader.reveal(x, y, clock[0],
            BurnInSettings.number(BurnInSettings.REVEAL_SECONDS) * 1000L * speed[0]));
        main.post(tick);
    }

    private static View board(Activity activity, long[] clock) {
        String[] ranks = {
            "♜♞♝♛♚♝♞♜", "♟♟♟♟♟♟♟♟",
            "", "", "", "",
            "♙♙♙♙♙♙♙♙", "♖♘♗♕♔♗♘♖",
        };
        return new View(activity) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(Canvas canvas) {
                float size = getWidth() / 8f;
                boolean cycle = BurnInSettings.on(BurnInSettings.BOARD);
                int dark = cycle ? BurnInSettings.squareColor(true, clock[0]) : 0xFF779952;
                int light = cycle ? BurnInSettings.squareColor(false, clock[0]) : 0xFFEDEED1;
                paint.setTextSize(size * 0.8f);
                paint.setTextAlign(Paint.Align.CENTER);
                for (int row = 0; row < 8; row++) {
                    for (int column = 0; column < 8; column++) {
                        paint.setColor((row + column) % 2 == 0 ? light : dark);
                        canvas.drawRect(column * size, row * size, (column + 1) * size, (row + 1) * size, paint);
                        if (column < ranks[row].length()) {
                            paint.setColor(row < 2 ? 0xFF111111 : 0xFFFFFFFF);
                            canvas.drawText(ranks[row].substring(column, column + 1),
                                (column + 0.5f) * size, (row + 0.78f) * size, paint);
                        }
                    }
                }
            }
        };
    }

    private static View player(Activity activity, String name, String time, String captured) {
        LinearLayout row = row(activity);
        LinearLayout texts = column(activity);
        texts.addView(text(activity, name, 15));
        TextView taken = text(activity, captured, 15);
        if (!BurnInSettings.on(BurnInSettings.HIDE_CAPTURED)) taken.setTag(Fader.KEEP);
        texts.addView(taken);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView clock = text(activity, time, 20);
        if (!BurnInSettings.on(BurnInSettings.CLOCK_BOXES)) clock.setBackgroundColor(0xFF4A4A4A);
        clock.setPadding(Utils.dp(16), Utils.dp(8), Utils.dp(16), Utils.dp(8));
        row.addView(clock);
        return row;
    }

    private static LinearLayout row(Activity activity) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Utils.dp(8), Utils.dp(8), Utils.dp(8), Utils.dp(8));
        return row;
    }

    private static LinearLayout column(Activity activity) {
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private static TextView text(Activity activity, String value, int sp) {
        TextView text = new TextView(activity);
        text.setText(value);
        text.setTextSize(sp);
        text.setTextColor(0xFFFFFFFF);
        return text;
    }

    private static TextView button(Activity activity, String value) {
        TextView button = text(activity, value, 13);
        button.setGravity(Gravity.CENTER);
        button.setPadding(Utils.dp(6), Utils.dp(14), Utils.dp(6), Utils.dp(14));
        button.setClickable(true);
        return button;
    }
}
