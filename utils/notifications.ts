import Constants, { ExecutionEnvironment } from 'expo-constants';
import { NotificationSettings } from '../types';

/**
 * expo-notifications was removed from Expo Go on Android with SDK 53, and the
 * module throws the moment it is imported there. A top-level
 * `import * as Notifications` therefore takes the whole route file down with it
 * — a screen that imports this file ends up with no default export, and
 * expo-router fails with "Cannot read property 'ErrorBoundary' of undefined".
 *
 * So it is required lazily, behind the same Expo Go check used for AdMob, and
 * every entry point below degrades to a no-op there. Reminders then simply do
 * nothing in Expo Go (the UI still renders and can be tested); a development
 * build or a release build has the real module and behaves normally.
 */
const isExpoGo = Constants.executionEnvironment === ExecutionEnvironment.StoreClient;

type NotificationsModule = typeof import('expo-notifications');

let cached: NotificationsModule | null | undefined;

function getNotifications(): NotificationsModule | null {
  if (cached !== undefined) return cached;
  if (isExpoGo) {
    cached = null;
    return cached;
  }
  try {
    cached = require('expo-notifications') as NotificationsModule;
  } catch (e) {
    console.warn('[notifications] module unavailable', e);
    cached = null;
  }
  return cached;
}

/** True when reminders can actually be scheduled on this runtime. */
export function areNotificationsSupported(): boolean {
  return getNotifications() !== null;
}

const NOTIFICATION_MESSAGES = [
  '💧 Time to drink water!',
  '💧 Your body needs hydration.',
  '💧 One glass now, thank yourself later.',
  '💧 Stay on track with your daily goal!',
  '💧 You\'re one sip closer to your goal.',
  '💧 Hydration check! How much today?',
];

export async function requestNotificationPermissions(): Promise<boolean> {
  const N = getNotifications();
  if (!N) return false;

  const { status: existing } = await N.getPermissionsAsync();
  if (existing === 'granted') return true;
  const { status } = await N.requestPermissionsAsync();
  return status === 'granted';
}

export async function scheduleHydrationNotifications(settings: NotificationSettings): Promise<void> {
  const N = getNotifications();
  if (!N) return;

  await N.cancelAllScheduledNotificationsAsync();
  if (!settings.enabled) return;

  // Guard against a corrupted/zero interval — a 0 step would loop forever.
  const step = Math.max(1, Math.round(settings.intervalHours));

  // Rotate the starting message so a reschedule doesn't pin the same copy to
  // the same hour forever (a DAILY trigger's body is fixed when scheduled).
  const offset = Math.floor(Math.random() * NOTIFICATION_MESSAGES.length);

  let index = 0;
  for (let h = settings.startHour; h < settings.endHour; h += step) {
    await N.scheduleNotificationAsync({
      content: {
        title: 'Hydro',
        body: NOTIFICATION_MESSAGES[(offset + index) % NOTIFICATION_MESSAGES.length],
        sound: true,
        data: { screen: 'home' },
      },
      trigger: {
        type: N.SchedulableTriggerInputTypes.DAILY,
        hour: h,
        minute: 0,
      },
    });
    index++;
  }
}

export function configureNotificationHandler(): void {
  const N = getNotifications();
  if (!N) return;

  N.setNotificationHandler({
    // `shouldShowAlert` was deprecated in favour of the more granular
    // `shouldShowBanner` / `shouldShowList` pair — see the SDK 57 docs.
    handleNotification: async () => ({
      shouldPlaySound: true,
      shouldSetBadge: false,
      shouldShowBanner: true,
      shouldShowList: true,
    }),
  });
}

/**
 * Run `onTap` when the user opens the app by tapping a reminder — both when the
 * app is already running and when the tap cold-started it. Returns an
 * unsubscribe function; a no-op in Expo Go.
 *
 * Uses the listener API rather than the `useLastNotificationResponse` hook so
 * that nothing from expo-notifications has to be called at module or render
 * scope, which is what makes the Expo Go guard possible.
 */
export function addNotificationTapListener(onTap: () => void): () => void {
  const N = getNotifications();
  if (!N) return () => {};

  let cancelled = false;
  const isTap = (response: { actionIdentifier: string } | null) =>
    response?.actionIdentifier === N.DEFAULT_ACTION_IDENTIFIER;

  // Cold start: the app may have been launched by the tap itself, before any
  // listener could attach.
  N.getLastNotificationResponseAsync()
    .then((response) => {
      if (!cancelled && isTap(response)) onTap();
    })
    .catch(() => {});

  const subscription = N.addNotificationResponseReceivedListener((response) => {
    if (isTap(response)) onTap();
  });

  return () => {
    cancelled = true;
    subscription.remove();
  };
}
