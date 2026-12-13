package uz.domino.gams;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.widget.Button;

import java.util.List;

/**
 * A list item with a picture above its text. It stays an ordinary Button,
 * so TalkBack, Jieshuo and the built-in reader still read the text.
 */
class CardButton extends Button {
    /** What to draw above the text; all empty for a plain button. */
    static final class Picture {
        Engine.Tile tile;
        boolean playable;
        List<Engine.Tile> chain;
        int backs = -1;
    }

    private static final int PER_ROW = 7;
    private static final int IVORY = Color.rgb(255, 248, 225);
    private static final int DIM = Color.rgb(170, 170, 160);
    private static final int INK = Color.rgb(25, 25, 25);

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float dp;
    private Picture picture = new Picture();

    CardButton(Context context) {
        super(context);
        dp = context.getResources().getDisplayMetrics().density;
        setBackground(null);
        setStateListAnimator(null);
        setAllCaps(false);
        setTextSize(21);
        setTextColor(Color.WHITE);
        setMinHeight((int) (72 * dp));
        setMinimumHeight((int) (72 * dp));
    }

    void setPicture(Picture next) {
        picture = next == null ? new Picture() : next;
        requestLayout();
        invalidate();
    }

    private float pictureHeight(int width) {
        if (picture.tile != null) return 84 * dp;
        if (picture.chain != null) {
            int rows = Math.max(1, (picture.chain.size() + PER_ROW - 1) / PER_ROW);
            return rows * (cell(width) / 2 + 6 * dp) + 6 * dp;
        }
        if (picture.backs >= 0) {
            int rows = Math.max(1, (picture.backs + 11) / 12);
            return rows * 46 * dp + 6 * dp;
        }
        return 0;
    }

    private float cell(int width) { return (width - 24 * dp) / PER_ROW; }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int top = (int) (pictureHeight(MeasureSpec.getSize(widthSpec)) + 12 * dp);
        int side = (int) (16 * dp), bottom = (int) (12 * dp);
        if (getPaddingTop() != top || getPaddingLeft() != side) setPadding(side, top, side, bottom);
        super.onMeasure(widthSpec, heightSpec);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int width = getWidth();
        rect.set(3 * dp, 3 * dp, width - 3 * dp, getHeight() - 3 * dp);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(isSelected() ? Color.rgb(20, 20, 20) : Color.rgb(12, 62, 40));
        canvas.drawRoundRect(rect, 16 * dp, 16 * dp, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth((isSelected() ? 6 : 2) * dp);
        paint.setColor(isSelected() ? Color.YELLOW : Color.rgb(205, 170, 90));
        canvas.drawRoundRect(rect, 16 * dp, 16 * dp, paint);

        if (picture.tile != null) {
            float w = 152 * dp, h = 76 * dp, x = (width - w) / 2, y = 10 * dp;
            drawTile(canvas, x, y, w, h, picture.tile.a, picture.tile.b, picture.playable ? IVORY : DIM);
            if (picture.playable) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(4 * dp);
                paint.setColor(Color.rgb(80, 230, 120));
                rect.set(x - 3 * dp, y - 3 * dp, x + w + 3 * dp, y + h + 3 * dp);
                canvas.drawRoundRect(rect, 14 * dp, 14 * dp, paint);
            }
        } else if (picture.chain != null) {
            drawChain(canvas, width);
        } else if (picture.backs >= 0) {
            drawBacks(canvas, width);
        }
        super.onDraw(canvas);
    }

    /** The chain winds like a snake: every second row runs from right to left. */
    private void drawChain(Canvas canvas, int width) {
        float w = cell(width), h = w / 2;
        for (int i = 0; i < picture.chain.size(); i++) {
            Engine.Tile t = picture.chain.get(i);
            int row = i / PER_ROW, column = i % PER_ROW;
            boolean reverse = row % 2 == 1;
            if (reverse) column = PER_ROW - 1 - column;
            float x = 12 * dp + column * w, y = 10 * dp + row * (h + 6 * dp);
            drawTile(canvas, x + dp, y, w - 2 * dp, h, reverse ? t.b : t.a, reverse ? t.a : t.b, IVORY);
        }
    }

    private void drawBacks(Canvas canvas, int width) {
        float w = 22 * dp, h = 42 * dp, gap = 5 * dp;
        for (int i = 0; i < picture.backs; i++) {
            int row = i / 12;
            int inRow = Math.min(12, picture.backs - row * 12);
            float x = (width - inRow * (w + gap)) / 2 + (i % 12) * (w + gap);
            float y = 10 * dp + row * 46 * dp;
            rect.set(x, y, x + w, y + h);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(140, 45, 40));
            canvas.drawRoundRect(rect, 5 * dp, 5 * dp, paint);
            paint.setColor(Color.rgb(240, 200, 110));
            canvas.drawCircle(rect.centerX(), rect.centerY(), 4 * dp, paint);
        }
    }

    private void drawTile(Canvas canvas, float x, float y, float w, float h, int left, int right, int face) {
        float round = h * 0.16f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(110, 0, 0, 0));
        rect.set(x + 2 * dp, y + 3 * dp, x + w + 2 * dp, y + h + 3 * dp);
        canvas.drawRoundRect(rect, round, round, paint);
        paint.setColor(face);
        rect.set(x, y, x + w, y + h);
        canvas.drawRoundRect(rect, round, round, paint);
        paint.setColor(INK);
        paint.setStrokeWidth(Math.max(dp, h * 0.03f));
        canvas.drawLine(x + w / 2, y + h * 0.12f, x + w / 2, y + h * 0.88f, paint);
        drawPips(canvas, x, y, w / 2, h, left);
        drawPips(canvas, x + w / 2, y, w / 2, h, right);
    }

    private void drawPips(Canvas canvas, float x, float y, float w, float h, int n) {
        float side = Math.min(w, h), r = side * 0.09f;
        float cx = x + w / 2, cy = y + h / 2, d = side * 0.27f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(INK);
        if (n % 2 == 1) canvas.drawCircle(cx, cy, r, paint);
        if (n >= 2) {
            canvas.drawCircle(cx - d, cy - d, r, paint);
            canvas.drawCircle(cx + d, cy + d, r, paint);
        }
        if (n >= 4) {
            canvas.drawCircle(cx + d, cy - d, r, paint);
            canvas.drawCircle(cx - d, cy + d, r, paint);
        }
        if (n == 6) {
            canvas.drawCircle(cx - d, cy, r, paint);
            canvas.drawCircle(cx + d, cy, r, paint);
        }
    }
}
