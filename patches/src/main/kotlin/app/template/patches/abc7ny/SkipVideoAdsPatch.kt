package app.template.patches.abc7ny

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch
import app.template.patches.shared.Constants.COMPATIBILITY_ABC7NY

@Suppress("unused")
val skipVideoAdsPatch = patch(
    name = "Skip video ads",
    description = "Removes server-guided ad insertion from on-demand video playback."
) {
    compatibleWith(COMPATIBILITY_ABC7NY)

    execute {
        // p0 = this, p1 = MediaItem, p2 = content MediaSource.
        // Return the plain content source so SgaiAdsMediaSource never wraps it and no ad pods are inserted.
        WrapWithAdsIfNeededFingerprint.method.addInstructions(
            0,
            "return-object p2"
        )
    }
}
