import Constants, { ExecutionEnvironment } from 'expo-constants';

// AdMob is a native module that is NOT available in Expo Go — touching it there
// crashes the app. We only ever require it in a real/dev build.
const isExpoGo = Constants.executionEnvironment === ExecutionEnvironment.StoreClient;

let initialized = false;

/**
 * Whether ad requests must be limited to non-personalized ads.
 *
 * Starts `true` (the safe default) and is narrowed to `false` once the consent
 * flow tells us personalization is allowed — either because GDPR does not apply
 * to this user, or because they granted the personalized-ads purpose in the UMP
 * form. Personalized ads earn materially more, so this must not stay pinned to
 * `true` for users who consented.
 */
let nonPersonalizedOnly = true;

type ConsentListener = () => void;
const listeners = new Set<ConsentListener>();

/** Current value, for `useSyncExternalStore`. */
export function getNonPersonalizedOnly(): boolean {
  return nonPersonalizedOnly;
}

/** Subscribe to consent resolution, for `useSyncExternalStore`. */
export function subscribeToConsent(listener: ConsentListener): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

function setNonPersonalizedOnly(value: boolean): void {
  if (value === nonPersonalizedOnly) return;
  nonPersonalizedOnly = value;
  listeners.forEach((listener) => listener());
}

/**
 * Gathers user consent via Google's UMP (User Messaging Platform) SDK, then
 * initializes the Mobile Ads SDK.
 *
 * Google requires a consent mechanism before serving ads to users in the
 * EEA/UK. `gatherConsent()` shows a consent form only when one is required and
 * available; for users outside those regions it resolves immediately without
 * showing anything. Ads are initialized afterwards regardless — when consent is
 * not granted, ads are still served as non-personalized.
 *
 * Safe to call more than once; the actual work runs only on the first call.
 */
export async function initializeAdsWithConsent(): Promise<void> {
  if (isExpoGo || initialized) return;
  initialized = true;

  // Lazy-require keeps the native module out of the Expo Go JS bundle path.
  const mobileAds = require('react-native-google-mobile-ads').default;
  const { AdsConsent } = require('react-native-google-mobile-ads');

  try {
    // Requests the latest consent info and presents the consent form if the
    // UMP SDK decides one is required (EEA/UK users).
    await AdsConsent.gatherConsent();

    // Outside the EEA/UK there is no GDPR consent to honour, so personalization
    // is allowed. Inside it, only the user's explicit choice counts.
    const gdprApplies = await AdsConsent.getGdprApplies();
    if (!gdprApplies) {
      setNonPersonalizedOnly(false);
    } else {
      const { selectPersonalisedAds } = await AdsConsent.getUserChoices();
      setNonPersonalizedOnly(!selectPersonalisedAds);
    }
  } catch (e) {
    // If consent gathering fails (e.g. no network), continue anyway — we keep
    // the non-personalized default, which is always safe to serve.
    console.warn('[ads] consent flow failed', e);
  }

  try {
    await mobileAds().initialize();
  } catch (e) {
    console.warn('[ads] initialize failed', e);
  }
}
