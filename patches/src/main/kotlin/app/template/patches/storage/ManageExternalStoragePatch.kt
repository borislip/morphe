package app.template.patches.storage

import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml

private const val MANAGE_EXTERNAL_STORAGE_PERMISSION = "android.permission.MANAGE_EXTERNAL_STORAGE"

@Suppress("unused")
val manageExternalStoragePatch = patch(
    name = "Add manage external storage permission",
    description = "Adds the MANAGE_EXTERNAL_STORAGE permission to the app manifest, if not already declared.",
    default = false
) {
    // No compatibleWith(): this patch applies to any app.

    execute {
        resourceXml("AndroidManifest.xml").use { manifest ->
            val alreadyDeclared = manifest.elements("uses-permission").any {
                it.attribute("android:name") == MANAGE_EXTERNAL_STORAGE_PERMISSION
            }

            if (!alreadyDeclared) {
                manifest.root.appendChild("uses-permission") {
                    setAttribute("android:name", MANAGE_EXTERNAL_STORAGE_PERMISSION)
                }
            }
        }
    }
}
