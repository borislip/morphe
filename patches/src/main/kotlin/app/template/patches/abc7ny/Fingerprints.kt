package app.template.patches.abc7ny

import app.morphe.patcher.Fingerprint

/**
 * DmpMediaSourceFactory.wrapWithAdsIfNeeded(MediaItem, MediaSource): MediaSource
 *
 * Wraps the content HLS source in SgaiAdsMediaSource (server-guided ad insertion) when the
 * media item carries an AdsConfiguration. Class and method names are not obfuscated by R8;
 * the "dmp_sgai_adsid_01" default ads id string is used as an additional anchor.
 */
internal object WrapWithAdsIfNeededFingerprint : Fingerprint(
    definingClass = "Lcom/disney/dmp/media3/DmpMediaSourceFactory;",
    returnType = "Landroidx/media3/exoplayer/source/MediaSource;",
    parameters = listOf(
        "Landroidx/media3/common/MediaItem;",
        "Landroidx/media3/exoplayer/source/MediaSource;"
    ),
    strings = listOf("dmp_sgai_adsid_01")
)
