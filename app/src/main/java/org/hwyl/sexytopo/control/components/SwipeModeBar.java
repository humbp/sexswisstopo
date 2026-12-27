package org.hwyl.sexytopo.control.components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.LinearLayout;

/**
 * The bottom bar of the sketch screen. A horizontal swipe across it, from anywhere on it, asks for
 * the next menu or the previous one. Taps on the buttons inside it work as usual: the swipe only
 * takes over once the finger has clearly moved sideways.
 */
public class SwipeModeBar extends LinearLayout {

    /** What to do when the bar is swiped. */
    public interface SwipeListener {
        /** Swiping left asks for the next menu, and swiping right for the previous one. */
        void onSwipe(boolean towardsNext);
    }

    private static final float MINIMUM_SWIPE_DP = 64;

    private final int touchSlop;
    private final float minimumSwipe;

    private SwipeListener listener;
    private float downX;
    private float downY;
    private boolean isSwiping;

    public SwipeModeBar(Context context, AttributeSet attrs) {
        super(context, attrs);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        minimumSwipe = MINIMUM_SWIPE_DP * context.getResources().getDisplayMetrics().density;
    }

    public void setSwipeListener(SwipeListener listener) {
        this.listener = listener;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                isSwiping = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (!isSwiping && isSidewaysMove(event)) {
                    isSwiping = true;
                    if (getParent() != null) {
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                }
                break;
            default:
                break;
        }
        return isSwiping;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                // nothing inside took the touch: keep it, so that a swipe from here still counts
                downX = event.getX();
                downY = event.getY();
                isSwiping = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!isSwiping && isSidewaysMove(event)) {
                    isSwiping = true;
                }
                return true;
            case MotionEvent.ACTION_UP:
                float distance = event.getX() - downX;
                boolean wasSwipe = isSwiping && Math.abs(distance) >= minimumSwipe;
                isSwiping = false;
                if (wasSwipe && listener != null) {
                    listener.onSwipe(distance < 0);
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                isSwiping = false;
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private boolean isSidewaysMove(MotionEvent event) {
        float dx = Math.abs(event.getX() - downX);
        float dy = Math.abs(event.getY() - downY);
        return dx > touchSlop * 2 && dx > 2 * dy;
    }
}
