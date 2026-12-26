package tv.orbit.home;

import android.service.notification.NotificationListenerService;

/** Android only tells an app what is playing if it may also read notifications. Orbit has no use for those, so it hangs up as soon as it is connected: no notification is ever delivered to it. */
public final class Ears extends NotificationListenerService {
    @Override public void onListenerConnected() { requestUnbind(); }
}
