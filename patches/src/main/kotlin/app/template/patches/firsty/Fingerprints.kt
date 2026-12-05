package app.template.patches.firsty

import app.morphe.patcher.Fingerprint

/**
 * google_mobile_ads Flutter plugin classes are not obfuscated by R8, so we match by class + method.
 */
private const val REWARDED = "Lio/flutter/plugins/googlemobileads/FlutterRewardedAd;"
private const val REWARDED_INTERSTITIAL = "Lio/flutter/plugins/googlemobileads/FlutterRewardedInterstitialAd;"

internal object RewardedAdShowFingerprint : Fingerprint(
    definingClass = REWARDED, name = "show", returnType = "V", parameters = listOf()
)

internal object RewardedAdEarnedFingerprint : Fingerprint(
    definingClass = REWARDED, name = "onUserEarnedReward", returnType = "V"
)

internal object RewardedInterstitialAdShowFingerprint : Fingerprint(
    definingClass = REWARDED_INTERSTITIAL, name = "show", returnType = "V", parameters = listOf()
)

internal object RewardedInterstitialAdEarnedFingerprint : Fingerprint(
    definingClass = REWARDED_INTERSTITIAL, name = "onUserEarnedReward", returnType = "V"
)
