package org.noiseplanet.noisecapture.mock

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.noiseplanet.noisecapture.permission.Permission
import org.noiseplanet.noisecapture.permission.PermissionState
import org.noiseplanet.noisecapture.services.permission.PermissionService

class MockPermissionService : PermissionService {

    // - Properties

    private val permissionStates = mapOf(
        Permission.LOCATION_SERVICE_ON to MutableStateFlow(PermissionState.NOT_DETERMINED),
        Permission.LOCATION to MutableStateFlow(PermissionState.NOT_DETERMINED),
        Permission.RECORD_AUDIO to MutableStateFlow(PermissionState.NOT_DETERMINED),
        Permission.PERSISTENT_LOCAL_STORAGE to MutableStateFlow(PermissionState.NOT_DETERMINED),
        Permission.POST_NOTIFICATIONS to MutableStateFlow(PermissionState.NOT_DETERMINED),
    )


    // - Public functions

    override fun getPermissionStateFlow(permission: Permission): StateFlow<PermissionState> {
        return permissionStates[permission]!!
    }

    override fun getPermissionState(permission: Permission): PermissionState {
        return getPermissionStateFlow(permission).value
    }

    override fun refreshPermissionState(permission: Permission) {
        // Does nothing
    }

    override fun openSettingsForPermission(permission: Permission) {
        // Does nothing
    }

    override fun canOpenSettingsForPermission(permission: Permission): Boolean {
        return true
    }

    override fun requestPermission(permission: Permission) {
        // Does nothing
    }

    fun setPermissionState(permission: Permission, state: PermissionState) {
        permissionStates[permission]?.tryEmit(state)
    }
}
