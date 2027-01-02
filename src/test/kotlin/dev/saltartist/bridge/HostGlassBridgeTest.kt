package dev.saltartist.bridge

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** 单元测试环境没有 SaltUI 3.1：桥必须安静地降级为插件玻璃，不能抛出。 */
class HostGlassBridgeTest {
    @Test fun missingHostGlassFallsBackToPluginGlass() {
        assertFailsWith<IllegalStateException> { HostGlassBridge.resolveContract() }
        assertNull(HostGlassBridge.contract(null))
    }
}
