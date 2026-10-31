package app.griscal.notif;

import android.graphics.Rect;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.test.core.app.ActivityScenario;

/**
 * Shared helper for the edge-to-edge / {@link EdgeToEdgeUtils} regression tests.
 *
 * Captures a view's on-screen bounds together with the "safe area" implied by the current
 * {@link WindowInsetsCompat} (system bars + IME) and lets the test thread assert on it, since
 * assertions thrown from inside {@link ActivityScenario#onActivity} don't always propagate
 * cleanly back to the instrumentation thread.
 */
final class InsetTestUtils {

    private InsetTestUtils() {}

    static final class BoundsCheck {
        final String viewName;
        final Rect viewRect;
        final int safeTop;
        final int safeBottom;
        final int safeLeft;
        final int safeRight;
        final boolean imeVisible;

        BoundsCheck(String viewName, Rect viewRect, int safeTop, int safeBottom,
                    int safeLeft, int safeRight, boolean imeVisible) {
            this.viewName = viewName;
            this.viewRect = viewRect;
            this.safeTop = safeTop;
            this.safeBottom = safeBottom;
            this.safeLeft = safeLeft;
            this.safeRight = safeRight;
            this.imeVisible = imeVisible;
        }

        /** @return null if fully within the safe area, otherwise a human-readable failure reason. */
        String failureReasonOrNull() {
            if (viewRect.top < safeTop) {
                return viewName + " top (" + viewRect.top + ") is above the safe area top ("
                    + safeTop + ") — overlapped by the status bar / display cutout";
            }
            if (viewRect.bottom > safeBottom) {
                return viewName + " bottom (" + viewRect.bottom + ") is below the safe area bottom ("
                    + safeBottom + ") — overlapped by the nav bar" + (imeVisible ? " or keyboard" : "");
            }
            if (viewRect.left < safeLeft) {
                return viewName + " left (" + viewRect.left + ") is left of the safe area (" + safeLeft
                    + ") — overlapped by a side system bar / cutout";
            }
            if (viewRect.right > safeRight) {
                return viewName + " right (" + viewRect.right + ") is right of the safe area (" + safeRight
                    + ") — overlapped by a side system bar / cutout";
            }
            return null;
        }
    }

    /** Must be called from the main thread (e.g. inside {@code scenario.onActivity(...)}). */
    static BoundsCheck computeBoundsCheck(View decor, View target, String viewName) {
        WindowInsetsCompat windowInsets = ViewCompat.getRootWindowInsets(decor);
        if (windowInsets == null) {
            throw new IllegalStateException("No WindowInsetsCompat available on decor view yet");
        }

        Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
        Insets ime  = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
        boolean imeVisible = windowInsets.isVisible(WindowInsetsCompat.Type.ime());

        int[] decorLoc = new int[2];
        decor.getLocationOnScreen(decorLoc);
        int[] targetLoc = new int[2];
        target.getLocationOnScreen(targetLoc);

        Rect viewRect = new Rect(
            targetLoc[0], targetLoc[1],
            targetLoc[0] + target.getWidth(), targetLoc[1] + target.getHeight());

        int safeTop    = decorLoc[1] + bars.top;
        int safeBottom = decorLoc[1] + decor.getHeight() - Math.max(bars.bottom, ime.bottom);
        int safeLeft   = decorLoc[0] + bars.left;
        int safeRight  = decorLoc[0] + decor.getWidth() - bars.right;

        return new BoundsCheck(viewName, viewRect, safeTop, safeBottom, safeLeft, safeRight, imeVisible);
    }
}
