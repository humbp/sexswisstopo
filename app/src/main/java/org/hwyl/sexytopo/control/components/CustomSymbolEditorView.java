package org.hwyl.sexytopo.control.components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.sketch.Colour;
import org.hwyl.sexytopo.model.sketch.CustomSymbol;

/**
 * A square to draw a symbol in with a finger. Each stroke belongs to one of three colour slots, and
 * changing what a slot holds changes every stroke drawn in it, so a symbol never has more than
 * three colours.
 */
public class CustomSymbolEditorView extends View {

    private static final float MINIMUM_STEP = 0.01f;
    private static final float DOT_SIZE = 0.01f;
    private static final float STROKE_WIDTH_DP = 4;

    private static class DrawnStroke {
        final int slot;
        final List<Coord2D> points = new ArrayList<>();

        DrawnStroke(int slot) {
            this.slot = slot;
        }
    }

    private final Colour[] palette = {Colour.BLACK, Colour.RED, Colour.BLUE};
    private final List<DrawnStroke> strokes = new ArrayList<>();
    private DrawnStroke current;
    private int currentSlot = 0;

    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint framePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public CustomSymbolEditorView(Context context, AttributeSet attributes) {
        super(context, attributes);
        float density = getResources().getDisplayMetrics().density;
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        strokePaint.setStrokeWidth(STROKE_WIDTH_DP * density);
        framePaint.setStyle(Paint.Style.STROKE);
        framePaint.setColor(Color.GRAY);
        framePaint.setStrokeWidth(2 * density);
        guidePaint.setStyle(Paint.Style.STROKE);
        guidePaint.setColor(Color.LTGRAY);
        guidePaint.setStrokeWidth(density);
    }

    public Colour getSlotColour(int slot) {
        return palette[slot];
    }

    public void setSlotColour(int slot, Colour colour) {
        palette[slot] = colour;
        invalidate();
    }

    public void setCurrentSlot(int slot) {
        currentSlot = slot;
    }

    public void undoStroke() {
        if (!strokes.isEmpty()) {
            strokes.remove(strokes.size() - 1);
            invalidate();
        }
    }

    public void clear() {
        strokes.clear();
        current = null;
        invalidate();
    }

    public boolean isEmpty() {
        return strokes.isEmpty();
    }

    /** The strokes drawn so far, in the colours the slots hold now. */
    public List<CustomSymbol.Stroke> getStrokes() {
        List<CustomSymbol.Stroke> result = new ArrayList<>();
        for (DrawnStroke stroke : strokes) {
            result.add(new CustomSymbol.Stroke(palette[stroke.slot], stroke.points));
        }
        return result;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = getDefaultSize(0, widthMeasureSpec);
        setMeasuredDimension(width, width);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float width = getWidth();
        float height = getHeight();
        if (width == 0 || height == 0) {
            return false;
        }
        float x = Math.max(-0.5f, Math.min(0.5f, event.getX() / width - 0.5f));
        float y = Math.max(-0.5f, Math.min(0.5f, event.getY() / height - 0.5f));

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                current = new DrawnStroke(currentSlot);
                current.points.add(new Coord2D(x, y));
                invalidate();
                return true;

            case MotionEvent.ACTION_MOVE:
                if (current != null) {
                    Coord2D last = current.points.get(current.points.size() - 1);
                    if (Math.abs(last.x - x) + Math.abs(last.y - y) >= MINIMUM_STEP) {
                        current.points.add(new Coord2D(x, y));
                        invalidate();
                    }
                }
                return true;

            case MotionEvent.ACTION_UP:
                if (current != null) {
                    if (current.points.size() == 1) {
                        // a tap leaves a dot
                        current.points.add(new Coord2D(x + DOT_SIZE, y));
                    }
                    strokes.add(current);
                    current = null;
                    invalidate();
                }
                return true;

            case MotionEvent.ACTION_CANCEL:
                current = null;
                invalidate();
                return true;

            default:
                return false;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float width = getWidth();
        float height = getHeight();
        canvas.drawColor(Color.WHITE);
        canvas.drawLine(width / 2, 0, width / 2, height, guidePaint);
        canvas.drawLine(0, height / 2, width, height / 2, guidePaint);
        canvas.drawRect(0, 0, width, height, framePaint);

        for (DrawnStroke stroke : strokes) {
            drawStroke(canvas, stroke, width, height);
        }
        if (current != null) {
            drawStroke(canvas, current, width, height);
        }
    }

    private void drawStroke(Canvas canvas, DrawnStroke stroke, float width, float height) {
        strokePaint.setColor(palette[stroke.slot].intValue);
        List<Coord2D> points = stroke.points;
        for (int i = 1; i < points.size(); i++) {
            Coord2D from = points.get(i - 1);
            Coord2D to = points.get(i);
            canvas.drawLine(
                    (from.x + 0.5f) * width,
                    (from.y + 0.5f) * height,
                    (to.x + 0.5f) * width,
                    (to.y + 0.5f) * height,
                    strokePaint);
        }
    }
}
