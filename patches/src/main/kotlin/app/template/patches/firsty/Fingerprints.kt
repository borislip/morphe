package app.template.patches.firsty

import app.morphe.patcher.Fingerprint

/**
 * google_mobile_ads Flutter plugin classes are not obfuscated by R8, so we match by class + method.
 * Each overlay ad's show() normally displays the full-screen ad and later reports
 * "user earned reward" and "dismissed" back to Dart through AdInstanceManager.
 */
internal object RewardedAdShowFingerprint : Fingerprint(
    definingClass = "Lio/flutter/plugins/googlemobileads/FlutterRewardedAd;",
    name = "show",
    returnType = "V",
    parameters = listOf()
)

internal object RewardedInterstitialAdShowFingerprint : Fingerprint(
    definingClass = "Lio/flutter/plugins/googlemobileads/FlutterRewardedInterstitialAd;",
    name = "show",
    returnType = "V",
    parameters = listOf()
)
