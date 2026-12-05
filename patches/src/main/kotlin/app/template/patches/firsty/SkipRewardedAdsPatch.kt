package app.template.patches.firsty

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch
import app.template.patches.shared.Constants.COMPATIBILITY_FIRSTY

private const val PKG = "Lio/flutter/plugins/googlemobileads"

/**
 * show() has `.locals 4` (v0..v3, p0 = v4). Instead of displaying the ad, report the same events
 * Dart would normally receive: shown -> user earned reward -> dismissed.
 * [adClass] is the class that owns the `manager` field.
 */
private fun fakeShowSmali(adClass: String) = """
    iget-object v0, p0, $PKG/$adClass;->manager:$PKG/AdInstanceManager;
    iget v1, p0, $PKG/FlutterAd;->adId:I
    invoke-virtual {v0, v1}, $PKG/AdInstanceManager;->onAdShowedFullScreenContent(I)V
    new-instance v2, $PKG/FlutterRewardedAd${'$'}FlutterRewardItem;
    const/4 v3, 0x1
    invoke-static {v3}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;
    move-result-object v3
    const-string v0, "reward"
    invoke-direct {v2, v3, v0}, $PKG/FlutterRewardedAd${'$'}FlutterRewardItem;-><init>(Ljava/lang/Integer;Ljava/lang/String;)V
    iget-object v0, p0, $PKG/$adClass;->manager:$PKG/AdInstanceManager;
    invoke-virtual {v0, v1, v2}, $PKG/AdInstanceManager;->onRewardedAdUserEarnedReward(ILio/flutter/plugins/googlemobileads/FlutterRewardedAd${'$'}FlutterRewardItem;)V
    invoke-virtual {v0, v1}, $PKG/AdInstanceManager;->onAdDismissedFullScreenContent(I)V
    return-void
"""

@Suppress("unused")
val skipRewardedAdsPatch = patch(
    name = "Skip rewarded ads",
    description = "Never shows rewarded ads; the reward is granted immediately as if the ad was watched."
) {
    compatibleWith(COMPATIBILITY_FIRSTY)

    execute {
        RewardedAdShowFingerprint.method.addInstructions(0, fakeShowSmali("FlutterRewardedAd"))
        RewardedInterstitialAdShowFingerprint.method.addInstructions(0, fakeShowSmali("FlutterRewardedInterstitialAd"))
    }
}
