import { useEffect } from 'react';
import { AppState } from 'react-native';
import { Stack, router } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import * as SplashScreen from 'expo-splash-screen';
import { useHydrationStore } from '../store/hydrationStore';
import { configureNotificationHandler, addNotificationTapListener } from '../utils/notifications';
import { recordAppUsage, maybeAskForRating } from '../utils/rating';
import { initializeAdsWithConsent } from '../utils/ads';

SplashScreen.preventAutoHideAsync();
configureNotificationHandler();

export default function RootLayout() {
  const initStore = useHydrationStore((s) => s.initStore);
  const rollOverDay = useHydrationStore((s) => s.rollOverDay);
  const isLoading = useHydrationStore((s) => s.isLoading);

  useEffect(() => {
    initStore();
    // Gather ad consent (UMP) and initialize the Mobile Ads SDK. No-op in Expo Go.
    initializeAdsWithConsent();
    // Track usage and, once the user has used the app on 3+ days,
    // gently ask for a rating shortly after opening.
    recordAppUsage().then(() => {
      setTimeout(() => {
        maybeAskForRating();
      }, 2500);
    });
  }, []);

  // "Today" only advances when the store is told to re-evaluate it. Without
  // this, an app resumed the next morning — or simply left open past midnight —
  // keeps showing the previous day's ring, history and streak.
  useEffect(() => {
    const subscription = AppState.addEventListener('change', (state) => {
      if (state === 'active') rollOverDay();
    });

    let timer: ReturnType<typeof setTimeout>;
    const scheduleMidnight = () => {
      const now = new Date();
      const next = new Date(now);
      next.setHours(24, 0, 5, 0); // just after midnight, to avoid clock skew
      timer = setTimeout(() => {
        rollOverDay();
        scheduleMidnight();
      }, next.getTime() - now.getTime());
    };
    scheduleMidnight();

    return () => {
      subscription.remove();
      clearTimeout(timer);
    };
  }, [rollOverDay]);

  // When the user taps a reminder notification, take them to the home tab.
  // No-op in Expo Go, where expo-notifications is unavailable.
  useEffect(() => {
    return addNotificationTapListener(() => {
      router.navigate('/(tabs)');
    });
  }, []);

  // Hold the splash until the store has read from storage, so the first frame
  // is the real screen rather than a loading spinner.
  useEffect(() => {
    if (!isLoading) {
      SplashScreen.hideAsync();
    }
  }, [isLoading]);

  return (
    <>
      <StatusBar style="dark" />
      <Stack screenOptions={{ headerShown: false }}>
        <Stack.Screen name="index" />
        <Stack.Screen name="(onboarding)" />
        <Stack.Screen name="(tabs)" />
        <Stack.Screen
          name="modal/drinking"
          options={{
            presentation: 'modal',
            animation: 'slide_from_bottom',
          }}
        />
        <Stack.Screen
          name="modal/edit-profile"
          options={{
            presentation: 'modal',
            animation: 'slide_from_bottom',
          }}
        />
        <Stack.Screen name="legal/privacy" options={{ animation: 'slide_from_right' }} />
        <Stack.Screen name="legal/about" options={{ animation: 'slide_from_right' }} />
      </Stack>
    </>
  );
}
