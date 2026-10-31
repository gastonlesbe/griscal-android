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
import androidx.test.rule.GrantPermissionRule;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Regression coverage for the targetSdk 36 edge-to-edge fix on MainActivity: the AppBarLayout
 * (toolbar) must not be drawn behind the status bar and the RecyclerView must not be clipped by
 * the nav bar.
 *
 * MainActivity is exported="false" and normally only reachable post-login through
 * LoginActivity's real Firebase Auth flow, which the dev agent couldn't automate without a real
 * account. This test reaches it anyway by signing a throwaway user into a local Firebase
 * Auth + Firestore emulator (via FirebaseAuth/FirebaseFirestore#useEmulator — no real
 * project data is touched) and then launching MainActivity directly through
 * instrumentation, which runs in-process in the app's own UID and isn't blocked by
 * exported="false" (that attribute only gates *other* apps' launch intents).
 */
@RunWith(AndroidJUnit4.class)
public class MainActivityInsetsTest {

    @Rule
    public GrantPermissionRule permissionRule = Build.VERSION.SDK_INT >= 33
        ? GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
        : GrantPermissionRule.grant();

    private ActivityScenario<MainActivity> scenario;

    @Before
    public void setUp() throws Exception {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        try {
            auth.useEmulator("127.0.0.1", 9099);
        } catch (IllegalStateException alreadyConfigured) {
            // Fine if a previous test in this process already pointed it at the emulator.
        }
        try {
            db.useEmulator("127.0.0.1", 8089);
        } catch (IllegalStateException alreadyConfigured) {
            // Same as above.
        }

        // Throwaway user in the local Auth emulator — never touches the real griscal project.
        String email = "qa-" + System.currentTimeMillis() + "@griscal-test.local";
        String password = "Qa-test-pass-1234";
        Tasks.await(auth.createUserWithEmailAndPassword(email, password), 20, TimeUnit.SECONDS);
        if (auth.getCurrentUser() == null) {
            Tasks.await(auth.signInWithEmailAndPassword(email, password), 20, TimeUnit.SECONDS);
        }

        scenario = ActivityScenario.launch(MainActivity.class);
    }

    @After
    public void tearDown() {
        if (scenario != null) scenario.close();
        FirebaseAuth.getInstance().signOut();
    }

    @Test
    public void toolbarAndRecyclerView_areFullyVisible_noSystemBarOverlap() {
        onView(withId(R.id.toolbar)).check(matches(isDisplayed()));
        onView(withId(R.id.recyclerView)).check(matches(isDisplayed()));

        // EdgeToEdgeUtils.applyInsets(appBarLayout, top=true, bottom=false) pads the
        // *container*, not the Toolbar itself — appBarLayout's own outer bounds are meant to
        // span behind the status bar (so its background is edge-to-edge), while the top
        // padding pushes its child (the Toolbar, with the actual title content) down below
        // the status bar. So the real regression check is on the Toolbar's rendered position,
        // not appBarLayout's own view bounds.
        assertWithinSafeArea(R.id.toolbar, "toolbar");

        // EdgeToEdgeUtils.applyInsets(recyclerView, top=false, bottom=true) pads recyclerView
        // directly, but it's also clipToPadding="false" and match_parent height, so its own
        // outer view bounds intentionally still reach the bottom of the screen (that's what
        // lets it keep scrolling/drawing behind the nav bar). The real contract is that the
        // reserved bottom padding is at least as tall as the nav bar (or IME) inset, so laid
        // out item content isn't initially placed behind it.
        assertBottomPaddingCoversNavBarOrIme(R.id.recyclerView, "recyclerView");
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

    private void assertBottomPaddingCoversNavBarOrIme(int viewId, String viewName) {
        AtomicReference<String> failure = new AtomicReference<>();
        scenario.onActivity(activity -> {
            View decor = activity.getWindow().getDecorView();
            View target = activity.findViewById(viewId);

            WindowInsetsCompat windowInsets = ViewCompat.getRootWindowInsets(decor);
            if (windowInsets == null) {
                failure.set("No WindowInsetsCompat available on decor view yet");
                return;
            }
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime  = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            int required = Math.max(bars.bottom, ime.bottom);

            if (target.getPaddingBottom() < required) {
                failure.set(viewName + " bottom padding (" + target.getPaddingBottom()
                    + ") is less than the nav bar/keyboard inset (" + required
                    + ") — its content can be laid out behind the nav bar");
            }
        });
        assertNull(failure.get(), failure.get());
    }
}
