import React, { useSyncExternalStore } from 'react';
import { fs } from '../../utils/responsive';

import { View, Text, StyleSheet } from 'react-native';
import Constants, { ExecutionEnvironment } from 'expo-constants';
import { getNonPersonalizedOnly, subscribeToConsent } from '../../utils/ads';

// ── AdMob configuration ──────────────────────────────────────────────────
// `USE_REAL_ADS` gates whether PRODUCTION builds serve the real ad unit below.
// Dev builds (__DEV__) ALWAYS serve Google's test unit regardless, so local
// development can never generate invalid traffic.
//
// NOTE: a closed-testing build is a release build, so with this set to `true`
// your testers DO see and can click your real ads — which Google counts as
// invalid traffic. Set it to `false` while a build is out on a testing track,
// and back to `true` for the production rollout.
//
// To go live:
//   1. Real banner Ad Unit ID in REAL_BANNER_AD_UNIT_ID below.
//   2. Real AdMob App ID as `androidAppId` / `iosAppId` in app.json.
//   3. USE_REAL_ADS = true.
const USE_REAL_ADS = true;

// Your real AdMob banner Ad Unit ID — "Main Banner" (looks like
// 'ca-app-pub-XXXXXXXXXXXXXXXX/YYYYYYYYYY'):
const REAL_BANNER_AD_UNIT_ID = 'ca-app-pub-7760368408975742/7161821631';
// ─────────────────────────────────────────────────────────────────────────

// AdMob is a native module that is NOT available in Expo Go — importing it
// there crashes the app. We only require it in a real/dev build.
const isExpoGo = Constants.executionEnvironment === ExecutionEnvironment.StoreClient;

export function AdBanner() {
  // Consent resolves asynchronously after launch, so subscribe rather than
  // reading once — a user who accepts personalized ads should get them without
  // having to restart the app.
  const nonPersonalizedOnly = useSyncExternalStore(
    subscribeToConsent,
    getNonPersonalizedOnly,
    getNonPersonalizedOnly
  );

  if (isExpoGo) {
    // Placeholder so the layout still reserves space while testing in Expo Go.
    return (
      <View style={styles.placeholder}>
        <Text style={styles.placeholderText}>Ad banner (visible in a dev build)</Text>
      </View>
    );
  }

  // Lazy-require keeps the native module out of the Expo Go JS bundle path.
  const {
    BannerAd,
    BannerAdSize,
    TestIds,
  } = require('react-native-google-mobile-ads');

  // Serve real ads only in a production build with USE_REAL_ADS enabled.
  // Dev builds always fall back to Google's official TEST unit.
  const adUnitId = USE_REAL_ADS && !__DEV__ ? REAL_BANNER_AD_UNIT_ID : TestIds.BANNER;

  const usingRealUnit = adUnitId === REAL_BANNER_AD_UNIT_ID;

  return (
    <View style={styles.container}>
      <BannerAd
        // Remount when consent resolves so the already-requested ad is replaced
        // by one matching the user's actual choice.
        key={nonPersonalizedOnly ? 'npa' : 'personalized'}
        unitId={adUnitId}
        size={BannerAdSize.ANCHORED_ADAPTIVE_BANNER}
        requestOptions={{ requestNonPersonalizedAdsOnly: nonPersonalizedOnly }}
        // Without these a failing banner is completely silent — no view, no
        // error, no way to tell a misconfigured unit from an empty one. The
        // most common failure on a brand-new unit is code 3 (no-fill), which
        // is normal for the first few hours/days and is NOT a config problem.
        onAdLoaded={() => {
          console.log(
            `[ads] banner loaded (${usingRealUnit ? 'REAL' : 'test'} unit, ` +
              `${nonPersonalizedOnly ? 'non-personalized' : 'personalized'})`
          );
        }}
        onAdFailedToLoad={(error: Error & { code?: string }) => {
          console.warn(
            `[ads] banner FAILED (${usingRealUnit ? 'REAL' : 'test'} unit):`,
            error?.code ?? '',
            error?.message
          );
        }}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    alignItems: 'center',
    justifyContent: 'center',
  },
  placeholder: {
    height: 50,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: 'rgba(0,0,0,0.04)',
  },
  placeholderText: {
    fontSize: fs(11),
    color: '#9CA3AF',
  },
});
