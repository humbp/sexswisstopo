package org.hwyl.sexytopo.control.components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import java.util.List;
import org.hwyl.sexytopo.R;

/**
 * A wheel of tools that opens over the sketch, fanned out around the button that opened it. Each
 * tool is a large round target that can be reached with the thumb without leaving the drawing. The
 * round tile in the middle shows the current menu, and tapping it moves on to the next menu. A tap
 * anywhere else closes the wheel.
 */
public class ToolWheelView extends View {

    /** One tool on the wheel. */
    public static class Item {
        private final int id;
        private final Drawable icon;
        private final String label;
        private final boolean isOuter;

        public Item(int id, Drawable icon, String label) {
            this(id, icon, label, false);
        }

        /**
         * An item of the outer arc, for the commands that are the same whichever menu is open,
         * rather than the tools of the menu on the inner arc.
         */
        public Item(int id, Drawable icon, String label, boolean isOuter) {
            this.id = id;
            this.icon = icon;
            this.label = label;
            this.isOuter = isOuter;
        }
    }

    /** What to do when the wheel is used. */
    public interface Listener {
        /** A tool was chosen. The wheel has closed. */
        void onItemSelected(int id);

        /** The tile in the middle was tapped, to move on to the next menu. */
        void onCentreSelected();
    }

    private static final float RADIUS_DP = 200;
    private static final float OUTER_RADIUS_DP = 305;
    private static final float ITEM_RADIUS_DP = 30;
    private static final float CENTRE_RADIUS_DP = 36;
    private static final float START_ANGLE_DEGREES = 180;
    private static final float END_ANGLE_DEGREES = 270;
    private static final int NONE = -2;
    private static final int CENTRE = -1;

    private final float density;
    private final Paint tilePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final float[] itemX = new float[16];
    private final float[] itemY = new float[16];

    private final List<Item> items = new ArrayList<>();
    private Drawable centreIcon;
    private String centreLabel = "";
    private int selectedId;
    private float anchorX;
    private float anchorY;
    private int pressed = NONE;
    private Listener listener;

    public ToolWheelView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = context.getResources().getDisplayMetrics().density;

        tilePaint.setStyle(Paint.Style.FILL);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(4 * density);

        textPaint.setColor(ContextCompat.getColor(context, R.color.white));
        textPaint.setTextSize(13 * density);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        textPaint.setShadowLayer(3 * density, 0, 0, ContextCompat.getColor(context, R.color.black));
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * Shows the wheel around a point, fanned out up and to the left of it, as it is meant for a
     * button in the bottom corner. The tool in use is ringed.
     */
    public void open(
            List<Item> newItems,
            int selectedId,
            Drawable centreIcon,
            String centreLabel,
            float anchorX,
            float anchorY) {
        items.clear();
        items.addAll(newItems.subList(0, Math.min(newItems.size(), itemX.length)));
        this.selectedId = selectedId;
        this.centreIcon = centreIcon;
        this.centreLabel = centreLabel;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        pressed = NONE;
        layoutItems();
        setVisibility(VISIBLE);
        invalidate();
    }

    public void close() {
        setVisibility(GONE);
        pressed = NONE;
    }

    public boolean isOpen() {
        return getVisibility() == VISIBLE;
    }

    private void layoutItems() {
        int innerCount = 0;
        int outerCount = 0;
        for (Item item : items) {
            if (item.isOuter) {
                outerCount++;
            } else {
                innerCount++;
            }
        }
        int innerIndex = 0;
        int outerIndex = 0;
        for (int i = 0; i < items.size(); i++) {
            boolean isOuter = items.get(i).isOuter;
            int count = isOuter ? outerCount : innerCount;
            int index = isOuter ? outerIndex++ : innerIndex++;
            float radius = (isOuter ? OUTER_RADIUS_DP : RADIUS_DP) * density;
            float fraction = count == 1 ? 0.5f : (float) index / (count - 1);
            double angle =
                    Math.toRadians(
                            START_ANGLE_DEGREES
                                    + fraction * (END_ANGLE_DEGREES - START_ANGLE_DEGREES));
            itemX[i] = anchorX + (float) (radius * Math.cos(angle));
            itemY[i] = anchorY + (float) (radius * Math.sin(angle));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(ContextCompat.getColor(getContext(), R.color.toolWheelScrim));

        int tileColour = ContextCompat.getColor(getContext(), R.color.modeTileSelected);
        int pressedColour = ContextCompat.getColor(getContext(), R.color.modeTile);
        int ringColour = ContextCompat.getColor(getContext(), R.color.panelBackground);
        float itemRadius = ITEM_RADIUS_DP * density;

        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            tilePaint.setColor(pressed == i ? pressedColour : tileColour);
            canvas.drawCircle(itemX[i], itemY[i], itemRadius, tilePaint);
            if (item.id == selectedId) {
                ringPaint.setColor(ringColour);
                canvas.drawCircle(itemX[i], itemY[i], itemRadius, ringPaint);
            }
            drawIcon(canvas, item.icon, itemX[i], itemY[i], itemRadius * 1.3f);

            String label =
                    TextUtils.ellipsize(
                                    item.label,
                                    textPaint,
                                    2.4f * itemRadius,
                                    TextUtils.TruncateAt.END)
                            .toString();
            canvas.drawText(label, itemX[i], itemY[i] + itemRadius + 16 * density, textPaint);
        }

        float centreRadius = CENTRE_RADIUS_DP * density;
        tilePaint.setColor(pressed == CENTRE ? pressedColour : tileColour);
        canvas.drawCircle(anchorX, anchorY, centreRadius, tilePaint);
        ringPaint.setColor(ringColour);
        canvas.drawCircle(anchorX, anchorY, centreRadius, ringPaint);
        drawIcon(canvas, centreIcon, anchorX, anchorY, centreRadius * 1.2f);
        canvas.drawText(centreLabel, anchorX - 2 * centreRadius, anchorY + 4 * density, textPaint);
    }

    private void drawIcon(Canvas canvas, Drawable icon, float x, float y, float size) {
        if (icon == null) {
            return;
        }
        int half = Math.round(size / 2);
        icon.setBounds(
                Math.round(x) - half,
                Math.round(y) - half,
                Math.round(x) + half,
                Math.round(y) + half);
        icon.draw(canvas);
    }

    private int hitTest(float x, float y) {
        float itemRadius = ITEM_RADIUS_DP * density * 1.15f;
        for (int i = 0; i < items.size(); i++) {
            if (Math.hypot(x - itemX[i], y - itemY[i]) <= itemRadius) {
                return i;
            }
        }
        if (Math.hypot(x - anchorX, y - anchorY) <= CENTRE_RADIUS_DP * density * 1.15f) {
            return CENTRE;
        }
        return NONE;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                int hit = hitTest(event.getX(), event.getY());
                if (hit != pressed) {
                    pressed = hit;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                int chosen = hitTest(event.getX(), event.getY());
                pressed = NONE;
                if (chosen == CENTRE) {
                    if (listener != null) {
                        listener.onCentreSelected();
                    }
                } else if (chosen >= 0) {
                    int id = items.get(chosen).id;
                    close();
                    if (listener != null) {
                        listener.onItemSelected(id);
                    }
                } else {
                    close();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                pressed = NONE;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
