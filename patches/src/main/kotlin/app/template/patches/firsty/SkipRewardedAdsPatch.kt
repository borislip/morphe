package app.template.patches.firsty

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.template.patches.shared.Constants.COMPATIBILITY_FIRSTY

private const val PKG = "Lio/flutter/plugins/googlemobileads"
private const val EXT = "Lapp/template/extension/firsty/AdAutoClose;"

/**
 * At the start of show() (`.locals 4`, p0 = this): mute the SDK and register ad-activity tracking.
 * The ad then plays for real, so Google sends the genuine server-side-verification callback.
 */
private fun beforeShowSmali(adClass: String) = """
    new-instance v0, $PKG/FlutterMobileAdsWrapper;
    invoke-direct {v0}, $PKG/FlutterMobileAdsWrapper;-><init>()V
    const/4 v1, 0x1
    invoke-virtual {v0, v1}, $PKG/FlutterMobileAdsWrapper;->setAppMuted(Z)V
    iget-object v0, p0, $PKG/$adClass;->manager:$PKG/AdInstanceManager;
    invoke-virtual {v0}, $PKG/AdInstanceManager;->getActivity()Landroid/app/Activity;
    move-result-object v0
    invoke-static {v0}, $EXT->prepare(Landroid/app/Activity;)V
"""

private const val GUARD = "Lapp/template/extension/firsty/GuardedActivity;"

private const val ON_EARNED_SMALI = "invoke-static {}, $EXT->onRewardEarned()V"

@Suppress("unused")
val skipRewardedAdsPatch = patch(
    name = "Auto-play rewarded ads",
    description = "Plays rewarded ads muted, closes them automatically once the reward is earned, and blocks ads from opening Google Play install prompts."
) {
    compatibleWith(COMPATIBILITY_FIRSTY)

    extendWith("extensions/extension.mpe")

    execute {
        RewardedAdShowFingerprint.method.addInstructions(0, beforeShowSmali("FlutterRewardedAd"))
        RewardedAdEarnedFingerprint.method.addInstructions(0, ON_EARNED_SMALI)
        RewardedInterstitialAdShowFingerprint.method.addInstructions(0, beforeShowSmali("FlutterRewardedInterstitialAd"))
        RewardedInterstitialAdEarnedFingerprint.method.addInstructions(0, ON_EARNED_SMALI)

        // Make AdActivity extend GuardedActivity so Play Store / install-overlay launches are swallowed.
        val adActivity = mutableClassDefBy("Lcom/google/android/gms/ads/AdActivity;")
        adActivity.setSuperClass(GUARD)
        adActivity.methods.first { it.name == "<init>" }
            .replaceInstruction(0, "invoke-direct {p0}, $GUARD-><init>()V")
    }
}
