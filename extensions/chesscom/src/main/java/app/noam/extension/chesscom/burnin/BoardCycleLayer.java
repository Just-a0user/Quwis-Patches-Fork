package app.noam.extension.chesscom.burnin;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;

import app.noam.extension.chesscom.board.BoardViews;

/**
 * The changing colours over one board's squares, under its pieces. It is see-through, so that
 * chess.com's own last-move and check highlights, drawn by the board below, still show.
 */
final class BoardCycleLayer extends View {
    private final View board;
    private final ViewGroup pieceView;
    private final Paint paint = new Paint();

    BoardCycleLayer(ViewGroup pieceView, View board) {
        super(pieceView.getContext());
        this.pieceView = pieceView;
        this.board = board;
        setWillNotDraw(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        boolean active = BurnInSettings.enabled() && BurnInSettings.on(BurnInSettings.BOARD)
            && BurnIn.isOnlineGame(getRootView());
        if (active) {
            float size = BoardViews.squareSize(board, pieceView);
            if (size > 0) {
                long now = SystemClock.uptimeMillis();
                int alpha = Math.round(BurnInSettings.number(BurnInSettings.STRENGTH) * 2.55f) << 24;
                int dark = (BurnInSettings.squareColor(true, now) & 0x00FFFFFF) | alpha;
                int light = (BurnInSettings.squareColor(false, now) & 0x00FFFFFF) | alpha;
                // The top left square is light from either side of the board.
                for (int row = 0; row < 8; row++) {
                    for (int column = 0; column < 8; column++) {
                        paint.setColor((row + column) % 2 == 0 ? light : dark);
                        canvas.drawRect(column * size, row * size, (column + 1) * size, (row + 1) * size, paint);
                    }
                }
            }
        }
        postInvalidateDelayed(active ? 200 : 1000);
    }
}
