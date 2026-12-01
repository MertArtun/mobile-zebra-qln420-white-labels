package com.fmna.zebraqln420

import org.junit.Assert.assertEquals
import org.junit.Test

class AppUpdateStatusTest {
    @Test fun newerBuildShowsAvailableEvenWhenTheDisplayNameHasNotChanged() {
        assertEquals(AppUpdateStatus(AppUpdateState.AVAILABLE, "4.4"), AppUpdateStatus.fromVersions(16, 17, "4.4"))
    }

    @Test fun installedBuildMatchingPublishedBuildIsCurrent() {
        assertEquals(AppUpdateState.CURRENT, AppUpdateStatus.fromVersions(16, 16, "4.4").state)
    }

    @Test fun newlyInstalledBuildIsCurrentWhileTheServerStillPublishesThePreviousBuild() {
        assertEquals(AppUpdateState.CURRENT, AppUpdateStatus.fromVersions(16, 15, "4.3").state)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidPublishedVersionCannotBeReportedAsCurrent() {
        AppUpdateStatus.fromVersions(16, 0, "4.4")
    }

    @Test(expected = IllegalArgumentException::class)
    fun missingPublishedVersionNameCannotBeReportedAsCurrent() {
        AppUpdateStatus.fromVersions(16, 16, " ")
    }
}
