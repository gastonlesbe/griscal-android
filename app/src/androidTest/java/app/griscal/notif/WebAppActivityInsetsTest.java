package app.griscal.notif;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertNull;

import android.Manifest;
import android.os.Build;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.GrantPermissionRule;
import androidx.test.uiautomator.UiDevice;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Regression coverage for the targetSdk 36 edge-to-edge fix on WebAppActivity — the screen
 * Gaston originally reported ("when you try to edit something does not fit the phone screen"),
 * where a WebView loads https://griscal.app for editing pets/medications/appointments.
 *
 * The WebView content itself is the real Studio web app and is out of scope to mock/assert on
 * here. This test only validates the native container contract the dev fix established:
 * {@code webAppRoot} (see activity_webview.xml) must carry top/bottom padding at least as tall
 * as the current system bar insets, via {@code EdgeToEdgeUtils.applyInsets(root, true, true)},
 * so the WebView itself isn't drawn under the status bar / nav bar.
 *
 * WebAppActivity redirects to LoginActivity when FirebaseAuth has no current user (same as
 * MainActivity), so this reaches it the same way MainActivityInsetsTest does: sign a throwaway
 * user into a local Firebase Auth emulator (no real project data touched) and launch the
 * activity directly through instrumentation.
 */
@RunWith(AndroidJUnit4.class)
public class WebAppActivityInsetsTest {

    @Rule
    public GrantPermissionRule permissionRule = Build.VERSION.SDK_INT >= 33
        ? GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
        : GrantPermissionRule.grant();

    private ActivityScenario<WebAppActivity> scenario;

    @Before
    public void setUp() throws Exception {
        // WebAppActivity.onCreate() also calls requestExactAlarmPermission() and
        // requestBatteryOptimizationExemption(), which (unlike MainActivity) can launch a
        // system Settings activity on top of it before setContentView() ever runs, stealing
        // focus and leaving no activity RESUMED for Espresso to assert against. Pre-grant both
        // via shell so those checks are already satisfied and no Settings screen appears.
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        device.executeShellCommand("dumpsys deviceidle whitelist +app.griscal.notif");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            device.executeShellCommand("appops set app.griscal.notif SCHEDULE_EXACT_ALARM allow");
        }

        FirebaseAuth auth = FirebaseAuth.getInstance();
        try {
            auth.useEmulator("127.0.0.1", 9099);
        } catch (IllegalStateException alreadyConfigured) {
            // Fine if a previous test in this process already pointed it at the emulator.
        }

        // Throwaway user in the local Auth emulator — never touches the real griscal project.
        String email = "qa-" + System.currentTimeMillis() + "@griscal-test.local";
        String password = "Qa-test-pass-1234";
        Tasks.await(auth.createUserWithEmailAndPassword(email, password), 20, TimeUnit.SECONDS);
        if (auth.getCurrentUser() == null) {
            Tasks.await(auth.signInWithEmailAndPassword(email, password), 20, TimeUnit.SECONDS);
        }

        scenario = ActivityScenario.launch(WebAppActivity.class);
    }

    @After
    public void tearDown() {
        if (scenario != null) scenario.close();
        FirebaseAuth.getInstance().signOut();
    }

    @Test
    public void webAppRoot_reservesPaddingForSystemBars_webViewNotDrawnUnderStatusOrNavBar() {
        onView(withId(R.id.webAppRoot)).check(matches(isDisplayed()));

        // EdgeToEdgeUtils.applyInsets(root, top=true, bottom=true) pads webAppRoot directly
        // (unlike MainActivity's toolbar/recyclerView split), so the contract here is simply:
        // reserved top/bottom padding must be at least as tall as the current system bar
        // (and, if up, IME) insets.
        AtomicReference<String> failure = new AtomicReference<>();
        scenario.onActivity(activity -> {
            View decor = activity.getWindow().getDecorView();
            View root = activity.findViewById(R.id.webAppRoot);

            WindowInsetsCompat windowInsets = ViewCompat.getRootWindowInsets(decor);
            if (windowInsets == null) {
                failure.set("No WindowInsetsCompat available on decor view yet");
                return;
            }
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime  = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            int requiredBottom = Math.max(bars.bottom, ime.bottom);

            if (root.getPaddingTop() < bars.top) {
                failure.set("webAppRoot top padding (" + root.getPaddingTop()
                    + ") is less than the status bar inset (" + bars.top
                    + ") — the WebView can be drawn behind the status bar");
                return;
            }
            if (root.getPaddingBottom() < requiredBottom) {
                failure.set("webAppRoot bottom padding (" + root.getPaddingBottom()
                    + ") is less than the nav bar/keyboard inset (" + requiredBottom
                    + ") — the WebView can be drawn behind the nav bar");
            }
        });
        assertNull(failure.get(), failure.get());
    }
}
