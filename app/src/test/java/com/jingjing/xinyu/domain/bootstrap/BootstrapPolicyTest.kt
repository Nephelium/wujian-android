package com.jingjing.xinyu.domain.bootstrap

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BootstrapPolicyTest {
    @Test
    fun `fresh empty install receives demo content once`() {
        assertTrue(BootstrapPolicy.shouldSeedDemoContent(false, false, 0))
    }

    @Test
    fun `existing install that deleted all entries is not reseeded`() {
        assertFalse(BootstrapPolicy.shouldSeedDemoContent(false, true, 0))
        assertFalse(BootstrapPolicy.shouldSeedDemoContent(true, true, 0))
    }

    @Test
    fun `nonempty database is never overlaid with demo content`() {
        assertFalse(BootstrapPolicy.shouldSeedDemoContent(false, false, 1))
    }
}

