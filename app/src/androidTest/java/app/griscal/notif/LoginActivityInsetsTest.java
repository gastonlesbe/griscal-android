package app.griscal.notif;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.View;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import com.google.firebase.auth.FirebaseAuth;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Regression coverage for the targetSdk 36 edge-to-edge fix (see EdgeToEdgeUtils) on
 * LoginActivity: the email field, password field and Sign In button must stay fully inside
 * the visible display area — not drawn behind the status bar, the nav bar, or (while editing
 * the password field) the on-screen keyboard.
 */
@RunWith(AndroidJUnit4.class)
public class LoginActivityInsetsTest {

    private ActivityScenario<LoginActivity> scenario;

    @Before
    public void setUp() throws Exception {
        // Point FirebaseAuth at the local emulator and make sure we start logged out, so the
        // test deterministically lands on LoginActivity instead of auto-redirecting to
        // WebAppActivity because of a cached production session.
        FirebaseAuth auth = FirebaseAuth.getInstance();
        try {
            auth.useEmulator("127.0.0.1", 9099);
        } catch (IllegalStateException alreadyConfigured) {
            // Fine if a previous test in this process already pointed it at the emulator.
        }
        auth.signOut();

        // These AVDs are configured with hw.keyboard=yes (emulated hardware keyboard), which
        // suppresses the soft keyboard by default. Force it so focusing an EditText actually
        // raises the IME and produces a real inset to assert against.
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
            .executeShellCommand("settings put secure show_ime_with_hard_keyboard 1");

        scenario = ActivityScenario.launch(LoginActivity.class);
    }

    @After
    public void tearDown() {
        if (scenario != null) scenario.close();
    }

    @Test
    public void emailPasswordAndSignInButton_areFullyVisible_noSystemBarOverlap() {
        onView(withId(R.id.etEmail)).check(matches(isDisplayed()));
        onView(withId(R.id.etPassword)).check(matches(isDisplayed()));
        onView(withId(R.id.btnLogin)).check(matches(isDisplayed()));

        assertWithinSafeArea(R.id.etEmail, "etEmail");
        assertWithinSafeArea(R.id.etPassword, "etPassword");
        assertWithinSafeArea(R.id.btnLogin, "btnLogin");
    }

    @Test
    public void signInButton_staysAboveKeyboard_whenImeIsRaised() throws Exception {
        onView(withId(R.id.etPassword)).perform(click());

        boolean imeShown = waitForImeVisible(5000);
        assertTrue(
            "Expected the IME to become visible after focusing the password field — if this "
                + "fails, check the emulator's show_ime_with_hard_keyboard setting rather than "
                + "treating it as an app bug",
            imeShown);

        assertWithinSafeArea(R.id.btnLogin, "btnLogin");
    }

    private boolean waitForImeVisible(long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            AtomicReference<Boolean> visible = new AtomicReference<>(false);
            scenario.onActivity(activity -> {
                WindowInsetsCompat insets =
                    ViewCompat.getRootWindowInsets(activity.getWindow().getDecorView());
                visible.set(insets != null && insets.isVisible(WindowInsetsCompat.Type.ime()));
            });
            if (Boolean.TRUE.equals(visible.get())) return true;
            Thread.sleep(200);
        }
        return false;
    }

    private void assertWithinSafeArea(int viewId, String viewName) {
        AtomicReference<String> failure = new AtomicReference<>();
        scenario.onActivity(activity -> {
            View decor = activity.getWindow().getDecorView();
            View target = activity.findViewById(viewId);
            InsetTestUtils.BoundsCheck check =
                InsetTestUtils.computeBoundsCheck(decor, target, viewName);
            failure.set(check.failureReasonOrNull());
        });
        assertNull(failure.get(), failure.get());
    }
}
