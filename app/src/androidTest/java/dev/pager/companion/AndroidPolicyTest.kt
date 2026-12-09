package dev.pager.companion

import android.security.NetworkSecurityPolicy
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidPolicyTest {
    @Test fun androidAllowsCleartextOnlyForThePagerHost() {
        val policy = NetworkSecurityPolicy.getInstance()
        assertFalse(policy.isCleartextTrafficPermitted)
        assertTrue(policy.isCleartextTrafficPermitted("172.16.52.1"))
        if (BuildConfig.PAGER_LAN_HOST.isNotEmpty()) {
            assertTrue(policy.isCleartextTrafficPermitted(BuildConfig.PAGER_LAN_HOST))
        }
        assertFalse(policy.isCleartextTrafficPermitted("203.0.113.2"))
        assertFalse(policy.isCleartextTrafficPermitted("example.com"))
    }
}
