package app.carhome.launcher;

import android.service.notification.NotificationListenerService;

/** Exists only so Android allows reading what is playing. It never looks at a notification. */
public class MediaAccess extends NotificationListenerService {}
