package app.griscal.notif;

import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Shared helper for handling {@link WindowInsetsCompat} now that edge-to-edge drawing is
 * enforced by the system (targetSdk 35+ / Android 15+). Without this, views that used to rely
 * on {@code android:fitsSystemWindows="true"} to automatically reserve space for the status
 * bar / navigation bar / keyboard end up drawn partially behind them.
 *
 * Captures each view's existing ("base") padding once and re-applies it on every inset
 * dispatch, adding the relevant system bar / IME inset on top — so padding doesn't keep
 * accumulating across repeated callbacks.
 */
final class EdgeToEdgeUtils {

    private EdgeToEdgeUtils() {}

    /**
     * @param top    reserve space for the status bar (and display cutout) above this view
     * @param bottom reserve space for the navigation bar OR the on-screen keyboard (IME),
     *               whichever is taller, below this view
     */
    static void applyInsets(View view, boolean top, boolean bottom) {
        final int baseTop = view.getPaddingTop();
        final int baseBottom = view.getPaddingBottom();
        final int baseLeft = view.getPaddingLeft();
        final int baseRight = view.getPaddingRight();

        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime  = insets.getInsets(WindowInsetsCompat.Type.ime());

            int newTop    = baseTop + (top ? bars.top : 0);
            int newBottom = baseBottom + (bottom ? Math.max(bars.bottom, ime.bottom) : 0);

            v.setPadding(baseLeft, newTop, baseRight, newBottom);
            return insets;
        });
    }
}
