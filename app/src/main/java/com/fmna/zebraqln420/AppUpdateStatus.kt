package com.fmna.zebraqln420

enum class AppUpdateState { NOT_CHECKED, CHECKING, CURRENT, AVAILABLE, FAILED, DEVELOPMENT }

data class AppUpdateStatus(val state: AppUpdateState, val latestVersionName: String? = null) {
    companion object {
        /** Android's monotonically increasing version code decides update availability. */
        fun fromVersions(installedVersionCode: Long, latestVersionCode: Long, latestVersionName: String): AppUpdateStatus {
            require(latestVersionCode > 0 && latestVersionName.isNotBlank()) { "Invalid update version" }
            val state = if (latestVersionCode > installedVersionCode) AppUpdateState.AVAILABLE else AppUpdateState.CURRENT
            return AppUpdateStatus(state, latestVersionName)
        }
    }
}
