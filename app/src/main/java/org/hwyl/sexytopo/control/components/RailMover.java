package org.hwyl.sexytopo.control.components;

import android.annotation.SuppressLint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.preferences.SketchPreferences;

/**
 * Lets the side buttons be put where they suit the person: dragging the grip, or the tab they fold
 * into, moves them up and down, and lets go on the left or the right edge, whichever is nearer. The
 * place is kept. The buttons never go lower than the controls at the bottom of the screen, nor
 * higher than the menu at the top.
 */
public class RailMover {

    private static final int LOWEST_MARGIN_DP = 140;
    private static final int TOP_CLEARANCE_DP = 72;
    private static final int SIDE_MARGIN_DP = 8;
    private static final int TAB_ABOVE_RAIL_DP = 160;

    private final View rail;
    private final View tab;
    private final ImageView foldButton;
    private final ImageView tabChevron;
    private final float density;

    private boolean isOnRight;
    private int bottomMarginPx;

    private float downX;
    private float downY;
    private boolean isDragging;

    public RailMover(View rail, View tab, ImageView foldButton, ImageView tabChevron) {
        this.rail = rail;
        this.tab = tab;
        this.foldButton = foldButton;
        this.tabChevron = tabChevron;
        this.density = rail.getResources().getDisplayMetrics().density;
        this.isOnRight = SketchPreferences.isRailOnRight();
        this.bottomMarginPx = toPixels(SketchPreferences.getRailBottomMarginDp(LOWEST_MARGIN_DP));
        apply();
    }

    /** Makes the view a handle: a drag on it moves the buttons, a tap on it does what it did. */
    @SuppressLint("ClickableViewAccessibility")
    public void addHandle(View handle) {
        int slop = ViewConfiguration.get(handle.getContext()).getScaledTouchSlop();
        handle.setOnTouchListener(
                (view, event) -> {
                    switch (event.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            downX = event.getRawX();
                            downY = event.getRawY();
                            isDragging = false;
                            return true;
                        case MotionEvent.ACTION_MOVE:
                            float dx = event.getRawX() - downX;
                            float dy = event.getRawY() - downY;
                            if (!isDragging && Math.hypot(dx, dy) > slop) {
                                isDragging = true;
                                view.getParent().requestDisallowInterceptTouchEvent(true);
                            }
                            if (isDragging) {
                                shift(dx, dy);
                            }
                            return true;
                        case MotionEvent.ACTION_UP:
                            if (isDragging) {
                                drop(event.getRawX() - downX, event.getRawY() - downY);
                            } else {
                                view.performClick();
                            }
                            isDragging = false;
                            return true;
                        case MotionEvent.ACTION_CANCEL:
                            shift(0, 0);
                            isDragging = false;
                            return true;
                        default:
                            return false;
                    }
                });
    }

    private void shift(float dx, float dy) {
        for (View view : new View[] {rail, tab}) {
            view.setTranslationX(dx);
            view.setTranslationY(dy);
        }
    }

    private void drop(float dx, float dy) {
        View visible = rail.getVisibility() == View.VISIBLE ? rail : tab;
        View parent = (View) visible.getParent();
        float centre = visible.getX() + visible.getWidth() / 2f;
        isOnRight = centre > parent.getWidth() / 2f;
        bottomMarginPx = clamp(bottomMarginPx - Math.round(dy), parent.getHeight());
        shift(0, 0);
        SketchPreferences.setRailPlacement(isOnRight, Math.round(bottomMarginPx / density));
        apply();
    }

    private int clamp(int marginPx, int parentHeight) {
        int highest = parentHeight - rail.getHeight() - toPixels(TOP_CLEARANCE_DP);
        int lowest = toPixels(LOWEST_MARGIN_DP);
        return Math.max(lowest, Math.min(Math.max(lowest, highest), marginPx));
    }

    /** Puts the buttons and the tab where they were left. */
    public void apply() {
        place(rail, 0);
        place(tab, toPixels(TAB_ABOVE_RAIL_DP));
        foldButton.setImageResource(isOnRight ? R.drawable.chevron_right : R.drawable.chevron_left);
        tabChevron.setImageResource(isOnRight ? R.drawable.chevron_left : R.drawable.chevron_right);
    }

    private void place(View view, int extraBottomPx) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (!(params instanceof FrameLayout.LayoutParams)) {
            return;
        }
        FrameLayout.LayoutParams frame = (FrameLayout.LayoutParams) params;
        int side = view == rail ? toPixels(SIDE_MARGIN_DP) : 0;
        frame.gravity = Gravity.BOTTOM | (isOnRight ? Gravity.END : Gravity.START);
        frame.bottomMargin = bottomMarginPx + extraBottomPx;
        frame.setMarginStart(isOnRight ? 0 : side);
        frame.setMarginEnd(isOnRight ? side : 0);
        view.setLayoutParams(frame);
    }

    private int toPixels(int dp) {
        return Math.round(dp * density);
    }
}
