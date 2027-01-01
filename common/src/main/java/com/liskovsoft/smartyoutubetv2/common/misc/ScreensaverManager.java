package com.liskovsoft.smartyoutubetv2.common.misc;

import android.app.Activity;

import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SignInPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;

import java.lang.ref.WeakReference;

/**
 * Keeps the screen awake while the app is in use and releases that wake lock once playback is
 * paused or the UI has been idle for the screensaver timeout.
 *
 * <p>The app no longer draws anything over the screen itself: the "Screen dimming" and "Screen off"
 * features were removed, so what happens to the display after the wake lock is released is decided
 * by the TV (its own screen timeout or screensaver), not by this app.
 */
public class ScreensaverManager {
    private static final String TAG = ScreensaverManager.class.getSimpleName();
    private final WeakReference<Activity> mActivity;
    private final Runnable mReleaseWakeLock = this::releaseWakeLock;
    private final Runnable mHoldWakeLock = this::holdWakeLock;
    // Lifecycle suspension stops all screen management while the host activity isn't in the
    // foreground, so a backgrounded activity can't keep the screen on or fight another one.
    private boolean mIsSuspended;

    public ScreensaverManager(Activity activity) {
        mActivity = new WeakReference<>(activity);
        enable();
    }

    /**
     * Release the wake lock only when nothing is waiting for the user: a visible dialog keeps the
     * screen on so it doesn't vanish mid-choice.
     */
    public void enableChecked() {
        if (getAppDialogPresenter().isDialogShown()) {
            return;
        }

        enable();
    }

    public void disableChecked() {
        disable();
    }

    /**
     * Keep the screen awake now and let it sleep again after the screensaver timeout.
     */
    public void enable() {
        if (mIsSuspended) {
            return;
        }

        Log.d(TAG, "Enable screensaver");

        disable();
        Utils.postDelayed(mReleaseWakeLock, getScreensaverTimeoutMs());
    }

    /**
     * Keep the screen awake and cancel a pending idle release.
     */
    public void disable() {
        if (mIsSuspended) {
            return;
        }

        Log.d(TAG, "Disable screensaver");

        Utils.removeCallbacks(mReleaseWakeLock);
        Utils.postDelayed(mHoldWakeLock, 0);
    }

    /**
     * Stop managing the screen while the host activity is not in the foreground, and hand the
     * screensaver back to the system.
     */
    public void suspend() {
        mIsSuspended = true;
        Utils.removeCallbacks(mReleaseWakeLock, mHoldWakeLock);
        enableSystemScreensaver();
    }

    /**
     * Resume the wake lock policy after the host activity returns to the foreground.
     */
    public void resume() {
        mIsSuspended = false;
        enable();
    }

    /**
     * Idempotent cleanup for activity destruction.
     */
    public void cleanup() {
        suspend();
    }

    private void releaseWakeLock() {
        showHideScreensaver(true);
    }

    private void holdWakeLock() {
        showHideScreensaver(false);
    }

    private void showHideScreensaver(boolean show) {
        Activity activity = mActivity.get();

        if (activity == null) {
            return;
        }

        // Keep the screen awake while playing, signing in, or when the user disabled the screensaver
        if (show && (isPlaying() || isSigning() || getGeneralData().isScreensaverDisabled())) {
            Helpers.disableScreensaver(activity);
            return;
        }

        if (show) {
            Helpers.enableScreensaver(activity);
        } else {
            Helpers.disableScreensaver(activity);
        }
    }

    private int getScreensaverTimeoutMs() {
        int timeoutMs = getGeneralData().getScreensaverTimeoutMs();

        return timeoutMs == GeneralData.SCREENSAVER_TIMEOUT_NEVER ? 10_000 : timeoutMs;
    }

    private boolean isPlaying() {
        Activity activity = mActivity.get();

        if (activity == null) {
            return false;
        }

        PlaybackView playbackView = PlaybackPresenter.instance(activity).getView();
        return playbackView != null && !playbackView.isEmbedMuted() && playbackView.isPlaying();
    }

    private boolean isSigning() {
        Activity activity = mActivity.get();

        if (activity == null) {
            return false;
        }

        return SignInPresenter.instance(activity).getView() != null;
    }

    private void enableSystemScreensaver() {
        Activity activity = mActivity.get();

        if (activity != null) {
            Helpers.enableScreensaver(activity);
        }
    }

    private AppDialogPresenter getAppDialogPresenter() {
        return AppDialogPresenter.instance(mActivity.get());
    }

    private GeneralData getGeneralData() {
        return GeneralData.instance(mActivity.get());
    }
}
