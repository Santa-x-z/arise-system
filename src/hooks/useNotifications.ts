import { useCallback, useEffect, useState } from 'react';

export interface NotificationPrefs {
  enabled: boolean;
  hydrationIntervalMin: number;
  workoutReminderHour: number;
  questReminders: boolean;
}

const PREF_KEY = 'arise_notification_prefs_v1';

const DEFAULT_PREFS: NotificationPrefs = {
  enabled: false,
  hydrationIntervalMin: 90,
  workoutReminderHour: 18,
  questReminders: true,
};

export function useNotifications() {
  const [prefs, setPrefs] = useState<NotificationPrefs>(() => {
    try {
      const raw = localStorage.getItem(PREF_KEY);
      return raw ? { ...DEFAULT_PREFS, ...(JSON.parse(raw) as Partial<NotificationPrefs>) } : DEFAULT_PREFS;
    } catch {
      return DEFAULT_PREFS;
    }
  });

  const [permission, setPermission] = useState<NotificationPermission>(
    typeof Notification !== 'undefined' ? Notification.permission : 'default',
  );

  useEffect(() => {
    try {
      localStorage.setItem(PREF_KEY, JSON.stringify(prefs));
    } catch {
      // Ignore storage error
    }
  }, [prefs]);

  const requestPermission = useCallback(async () => {
    if (typeof Notification === 'undefined') return 'denied' as NotificationPermission;
    const result = await Notification.requestPermission();
    setPermission(result);
    if (result === 'granted') {
      setPrefs((p) => ({ ...p, enabled: true }));
    }
    return result;
  }, []);

  const sendSystemNotification = useCallback(
    (title: string, body: string) => {
      if (!prefs.enabled) return;
      if (typeof Notification !== 'undefined' && Notification.permission === 'granted') {
        new Notification(title, {
          body,
          icon: '/pwa-192x192.png',
        });
      }
    },
    [prefs.enabled],
  );

  useEffect(() => {
    if (!prefs.enabled || prefs.hydrationIntervalMin <= 0) return;
    const ms = prefs.hydrationIntervalMin * 60 * 1000;
    const timer = window.setInterval(() => {
      sendSystemNotification('ARISE Hydration Protocol', 'Log your next serving of water to stay on target.');
    }, ms);
    return () => window.clearInterval(timer);
  }, [prefs.enabled, prefs.hydrationIntervalMin, sendSystemNotification]);

  return {
    prefs,
    setPrefs,
    permission,
    requestPermission,
    sendSystemNotification,
  };
}
