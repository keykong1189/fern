package com.vidlingo.core.storage

import android.Manifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstRunPermissionPolicyTest {
    @Test
    fun `new install and version change require self-check`() {
        assertTrue(FirstRunPermissionPolicy.shouldCheck(0, 46))
        assertTrue(FirstRunPermissionPolicy.shouldCheck(45, 46))
        assertTrue(FirstRunPermissionPolicy.shouldCheck(47, 46))
        assertFalse(FirstRunPermissionPolicy.shouldCheck(46, 46))
    }

    @Test
    fun `android 13 requests media and notification permissions`() {
        val required = FirstRunPermissionPolicy.requiredPermissions(33)
        assertTrue(Manifest.permission.READ_MEDIA_VIDEO in required)
        assertTrue(Manifest.permission.READ_MEDIA_AUDIO in required)
        assertTrue(Manifest.permission.POST_NOTIFICATIONS in required)
    }

    @Test
    fun `legacy android requests external storage only`() {
        assertEquals(
            listOf(Manifest.permission.READ_EXTERNAL_STORAGE),
            FirstRunPermissionPolicy.requiredPermissions(28),
        )
    }

    @Test
    fun `missing permissions are computed from grants`() {
        val required = FirstRunPermissionPolicy.requiredPermissions(34)
        val granted = required.associateWith { true }.toMutableMap()
        granted[Manifest.permission.READ_MEDIA_AUDIO] = false
        assertEquals(
            listOf(Manifest.permission.READ_MEDIA_AUDIO),
            FirstRunPermissionPolicy.missingPermissions(granted, 34),
        )
    }
}
