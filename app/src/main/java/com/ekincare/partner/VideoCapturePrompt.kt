package com.ekincare.partner

import android.webkit.PermissionRequest
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/** Handles the WebView's live camera requests, such as getUserMedia for vial scanning. */
class VideoCapturePrompt(
    activity: ComponentActivity,
    private val permissions: AppPermissions,
    private val onPermissionsChanged: () -> Unit,
) {
    private val pending = mutableListOf<PermissionRequest>()
    private var permissionInFlight = false

    private val requestCamera =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            permissionInFlight = false
            if (granted) permissions.markGranted(AppPermissions.CAMERA)
            finishPending(granted)
            onPermissionsChanged()
        }

    fun onRequest(request: PermissionRequest) {
        val origin = request.origin
        if (!AppConfig.isAppUrl(origin) || origin.port !in listOf(-1, 443) ||
            !request.resources.contentEquals(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE))
        ) {
            request.deny()
            return
        }

        if (permissions.has(AppPermissions.CAMERA)) {
            permissions.markGranted(AppPermissions.CAMERA)
            grantCamera(request)
            return
        }

        pending += request
        if (permissionInFlight) return
        permissionInFlight = true
        permissions.withPermanentChoiceHint(AppPermissions.CAMERA, R.string.permission_camera) {
            if (pending.isEmpty()) {
                permissionInFlight = false
                return@withPermanentChoiceHint
            }
            permissions.markAsked(AppPermissions.CAMERA)
            requestCamera.launch(AppPermissions.CAMERA)
        }
    }

    fun onCanceled(request: PermissionRequest) {
        pending.remove(request)
    }

    fun cancel() = finishPending(granted = false)

    private fun finishPending(granted: Boolean) {
        val requests = pending.toList()
        pending.clear()
        requests.forEach { request ->
            if (granted) grantCamera(request) else request.deny()
        }
    }

    private fun grantCamera(request: PermissionRequest) {
        request.grant(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE))
    }
}
