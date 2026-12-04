package com.nexusomega.app

import org.junit.Assert.assertEquals
import org.junit.Test

class EngineRouterTest {
    @Test fun autoWithFallbackTriesLocalThenCloud() {
        assertEquals(EngineRoute.TryLocalThenCloud, EngineRouter.route(EngineMode.AUTO, true))
    }

    @Test fun autoWithoutFallbackNeverRoutesToCloud() {
        assertEquals(EngineRoute.LocalOnly, EngineRouter.route(EngineMode.AUTO, false))
    }

    @Test fun localOnlyNeverRoutesToCloud() {
        assertEquals(EngineRoute.LocalOnly, EngineRouter.route(EngineMode.LOCAL_ONLY, true))
    }

    @Test fun cloudOnlyUsesCloud() {
        assertEquals(EngineRoute.CloudOnly, EngineRouter.route(EngineMode.CLOUD_ONLY, false))
    }
}
