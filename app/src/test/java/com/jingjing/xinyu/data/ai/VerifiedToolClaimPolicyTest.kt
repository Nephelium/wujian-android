package com.jingjing.xinyu.data.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VerifiedToolClaimPolicyTest {
    @Test
    fun `detects unsupported local write success claim`() {
        assertTrue(VerifiedToolClaimPolicy.claimsLocalWriteSucceeded("已经加入日历：明天下午开会"))
        assertTrue(VerifiedToolClaimPolicy.claimsLocalWriteSucceeded("日程已创建，可以放心啦"))
    }

    @Test
    fun `does not flag discussion or future intent`() {
        assertFalse(VerifiedToolClaimPolicy.claimsLocalWriteSucceeded("你希望我帮你创建日程吗？"))
        assertFalse(VerifiedToolClaimPolicy.claimsLocalWriteSucceeded("我可以先整理一下日期"))
    }
}
