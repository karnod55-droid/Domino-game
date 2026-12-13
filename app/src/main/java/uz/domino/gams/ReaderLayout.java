package uz.domino.gams;

import android.content.Context;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/**
 * The built-in screen reader. While active it takes over all touches:
 * swipe right or left moves between items, double tap activates the focused item,
 * touching (or slowly sliding a finger) reads what is under it.
 */
class ReaderLayout extends FrameLayout {
    interface Listener {
        void onFocus(View item);
        void onSwipeUp();
        void onSwipeDown();
    }

    boolean active;
    LinearLayout list;
    Listener listener;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final float density;
    private final int slop;
    private float downX, downY, lastX, lastY;
    private long lastTapTime;
    private boolean exploring;
    private boolean cancelled;
    private int focus = -1;
    private Runnable pendingTap;

    private final Runnable startExploring = () -> {
        focus = -1;
        exploring = true;
        explore(lastX, lastY);
    };

    ReaderLayout(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(context).getScaledTouchSlop() * 2;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        return active;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!active) return super.onTouchEvent(event);
        lastX = event.getRawX();
        lastY = event.getRawY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX;
                downY = lastY;
                exploring = false;
                cancelled = false;
                handler.postDelayed(startExploring, 450);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                // A second finger silences the gesture.
                cancelled = true;
                handler.removeCallbacks(startExploring);
                break;
            case MotionEvent.ACTION_MOVE:
                if (exploring && !cancelled) explore(lastX, lastY);
                break;
            case MotionEvent.ACTION_UP:
                handler.removeCallbacks(startExploring);
                if (!exploring && !cancelled) finishGesture(event.getEventTime());
                break;
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(startExploring);
                break;
            default:
                break;
        }
        return true;
    }

    private void finishGesture(long time) {
        float dx = lastX - downX, dy = lastY - downY;
        float minSwipe = 50 * density;
        if (Math.abs(dx) > minSwipe || Math.abs(dy) > minSwipe) {
            cancelTap();
            if (Math.abs(dx) > Math.abs(dy)) step(dx > 0 ? 1 : -1);
            else if (listener != null) {
                if (dy < 0) listener.onSwipeUp();
                else listener.onSwipeDown();
            }
        } else if (Math.abs(dx) <= slop && Math.abs(dy) <= slop) {
            if (pendingTap != null && time - lastTapTime < 450) {
                cancelTap();
                activate();
            } else {
                lastTapTime = time;
                final float x = lastX, y = lastY;
                // Wait briefly: a double tap must not move the focus first.
                pendingTap = () -> {
                    pendingTap = null;
                    explore(x, y);
                };
                handler.postDelayed(pendingTap, 450);
            }
        }
    }

    private void cancelTap() {
        if (pendingTap != null) handler.removeCallbacks(pendingTap);
        pendingTap = null;
    }

    private void explore(float rawX, float rawY) {
        Rect r = new Rect();
        for (int i = 0; i < list.getChildCount(); i++) {
            if (list.getChildAt(i).getGlobalVisibleRect(r) && r.contains((int) rawX, (int) rawY)) {
                if (i != focus) setFocus(i);
                else if (!exploring) setFocus(i);
                return;
            }
        }
    }

    private void step(int direction) {
        int count = list.getChildCount();
        if (count == 0) return;
        if (focus < 0) setFocus(0);
        else setFocus((focus + direction + count) % count);
    }

    private void activate() {
        if (focus >= 0 && focus < list.getChildCount()) list.getChildAt(focus).performClick();
    }

    void setFocus(int index) {
        focus = index;
        highlight();
        View item = list.getChildAt(index);
        if (item == null) return;
        item.requestRectangleOnScreen(new Rect(0, 0, item.getWidth(), item.getHeight()), true);
        if (listener != null) listener.onFocus(item);
    }

    /** Call after the items change. */
    void refresh(boolean newScreen) {
        cancelTap();
        if (newScreen) focus = -1;
        else if (focus >= list.getChildCount()) focus = list.getChildCount() - 1;
        highlight();
    }

    private void highlight() {
        for (int i = 0; i < list.getChildCount(); i++) list.getChildAt(i).setSelected(active && i == focus);
    }
}
