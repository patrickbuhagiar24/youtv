package com.liskovsoft.smartyoutubetv2.common.misc;

import android.app.Activity;
import android.os.Looper;
import android.view.WindowManager.LayoutParams;

import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The manager only owns the wake lock: the app never dims or blanks the screen itself anymore
 * (Screen dimming and Screen off were removed), so these tests check the keep-screen-on flag only.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class ScreensaverManagerTest {
    private static final long SCREENSAVER_TIMEOUT_MS = 1_000L;

    public static class HostActivity extends Activity {}

    public static class BrowseHostActivity extends MotherActivity {}

    @Before
    public void setUp() {
        Utils.sHandler.removeCallbacksAndMessages(null);
    }

    @After
    public void tearDown() {
        Utils.sHandler.removeCallbacksAndMessages(null);
    }

    @Test
    public void constructionHoldsTheWakeLock() {
        ActivityController<HostActivity> controller = Robolectric.buildActivity(HostActivity.class);
        HostActivity activity = controller.setup().get();
        configurePrefs(activity);

        new ScreensaverManager(activity);
        drainImmediateTasks();

        assertTrue(isScreenKeptOn(activity));
    }

    @Test
    public void idleTimeoutReleasesTheWakeLock() {
        ActivityController<HostActivity> controller = Robolectric.buildActivity(HostActivity.class);
        HostActivity activity = controller.setup().get();
        configurePrefs(activity);
        ScreensaverManager manager = new ScreensaverManager(activity);

        manager.disable();
        drainImmediateTasks();
        assertTrue(isScreenKeptOn(activity));

        advance(SCREENSAVER_TIMEOUT_MS + 100L);
        assertFalse(isScreenKeptOn(activity));
    }

    @Test
    public void pauseReleasesSuppressionAndKeepsItReleasedPastTimers() {
        ActivityController<HostActivity> controller = Robolectric.buildActivity(HostActivity.class);
        HostActivity activity = controller.setup().get();
        configurePrefs(activity);
        ScreensaverManager manager = new ScreensaverManager(activity);

        manager.disable();
        drainImmediateTasks();
        assertTrue(isScreenKeptOn(activity));

        manager.suspend();
        drainImmediateTasks();
        advance(SCREENSAVER_TIMEOUT_MS + 1_000L);

        assertFalse(isScreenKeptOn(activity));
    }

    @Test
    public void queuedCallbacksCannotReactivateSuppressionWhileSuspended() {
        ActivityController<HostActivity> controller = Robolectric.buildActivity(HostActivity.class);
        HostActivity activity = controller.setup().get();
        configurePrefs(activity);
        ScreensaverManager manager = new ScreensaverManager(activity);
        drainImmediateTasks();

        manager.disable();
        manager.suspend();

        manager.enableChecked();
        manager.disableChecked();
        drainImmediateTasks();
        advance(SCREENSAVER_TIMEOUT_MS + 1_000L);

        assertFalse(isScreenKeptOn(activity));
    }

    @Test
    public void resumeRestoresTheWakeLock() {
        ActivityController<HostActivity> controller = Robolectric.buildActivity(HostActivity.class);
        HostActivity activity = controller.setup().get();
        configurePrefs(activity);
        ScreensaverManager manager = new ScreensaverManager(activity);

        manager.disable();
        drainImmediateTasks();
        assertTrue(isScreenKeptOn(activity));

        manager.suspend();
        drainImmediateTasks();
        assertFalse(isScreenKeptOn(activity));

        manager.resume();
        drainImmediateTasks();
        assertTrue(isScreenKeptOn(activity));
    }

    @Test
    public void constructionTimeCallbacksAreCancelledOnPause() {
        ActivityController<HostActivity> controller = Robolectric.buildActivity(HostActivity.class);
        HostActivity activity = controller.setup().get();
        configurePrefs(activity);
        ScreensaverManager manager = new ScreensaverManager(activity);

        manager.suspend();
        drainImmediateTasks();
        advance(SCREENSAVER_TIMEOUT_MS + 1_000L);

        assertFalse(isScreenKeptOn(activity));
    }

    @Test
    public void rapidPauseResumeDoesNotLeaveStaleReleaseCallback() {
        ActivityController<HostActivity> controller = Robolectric.buildActivity(HostActivity.class);
        HostActivity activity = controller.setup().get();
        configurePrefs(activity);
        ScreensaverManager manager = new ScreensaverManager(activity);
        drainImmediateTasks();

        manager.enable();
        manager.suspend();
        manager.resume();
        drainImmediateTasks();

        advance(SCREENSAVER_TIMEOUT_MS / 2);
        assertTrue(isScreenKeptOn(activity));

        advance(SCREENSAVER_TIMEOUT_MS / 2 + 100L);
        assertFalse(isScreenKeptOn(activity));
    }

    @Test
    public void disabledScreensaverKeepsTheScreenOn() {
        ActivityController<HostActivity> controller = Robolectric.buildActivity(HostActivity.class);
        HostActivity activity = controller.setup().get();
        configurePrefs(activity);
        GeneralData.instance(activity).setScreensaverDisabled(true);
        ScreensaverManager manager = new ScreensaverManager(activity);

        manager.disable();
        drainImmediateTasks();
        advance(SCREENSAVER_TIMEOUT_MS + 1_000L);

        assertTrue(isScreenKeptOn(activity));
    }

    @Test
    public void motherActivityPauseReleasesSuppression() {
        ActivityController<BrowseHostActivity> controller =
                Robolectric.buildActivity(BrowseHostActivity.class);
        BrowseHostActivity activity = controller.create().start().resume().get();
        configurePrefs(activity);
        ScreensaverManager manager = activity.getScreensaverManager();
        assertNotNull(manager);

        manager.disable();
        drainImmediateTasks();
        assertTrue(isScreenKeptOn(activity));

        controller.pause();
        drainImmediateTasks();
        advance(SCREENSAVER_TIMEOUT_MS + 1_000L);

        assertFalse(isScreenKeptOn(activity));
    }

    @Test
    public void motherActivityDestroyStopsManagingTheScreen() {
        ActivityController<BrowseHostActivity> controller =
                Robolectric.buildActivity(BrowseHostActivity.class);
        BrowseHostActivity activity = controller.create().start().resume().get();
        configurePrefs(activity);
        ScreensaverManager manager = activity.getScreensaverManager();

        manager.disable();
        drainImmediateTasks();

        controller.pause();
        controller.destroy();
        drainImmediateTasks();
        advance(SCREENSAVER_TIMEOUT_MS + 1_000L);

        assertFalse(isScreenKeptOn(activity));
    }

    private static void configurePrefs(Activity activity) {
        GeneralData generalData = GeneralData.instance(activity);
        generalData.setScreensaverTimeoutMs((int) SCREENSAVER_TIMEOUT_MS);
        generalData.setScreensaverDisabled(false);
    }

    private static boolean isScreenKeptOn(Activity activity) {
        return (activity.getWindow().getAttributes().flags & LayoutParams.FLAG_KEEP_SCREEN_ON) != 0;
    }

    private static void drainImmediateTasks() {
        ShadowLooper.shadowMainLooper().idle();
        if (Looper.myLooper() == Looper.getMainLooper()) {
            // Helpers.enable/disableScreensaver posts to the activity UI thread.
            ShadowLooper.shadowMainLooper().idle();
        }
    }

    private static void advance(long delayMs) {
        ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(delayMs));
    }
}
