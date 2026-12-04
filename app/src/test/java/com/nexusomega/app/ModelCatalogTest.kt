package com.nexusomega.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelCatalogTest {
    @Test
    fun stableFallbackIsPresentAndValid() {
        val fallback = ModelCatalog.byId(ModelCatalog.DEFAULT_MODEL_ID)
        assertEquals("Qwen2_0.5B_Instruct.litertlm", fallback.fileName)
        assertTrue(fallback.isDefault)
        assertTrue(fallback.isValid())
    }

    @Test
    fun unknownSelectionFallsBackToStableModel() {
        assertEquals(
            ModelCatalog.DEFAULT_MODEL_ID,
            ModelCatalog.byId("not-a-real-model").id
        )
        assertEquals(0, ModelCatalog.indexOf("not-a-real-model"))
    }

    @Test
    fun everyPublishedCatalogEntryHasPinnedIntegrityMetadata() {
        assertTrue(ModelCatalog.models.isNotEmpty())
        assertTrue(ModelCatalog.models.all { it.isValid() })
        assertEquals(1, ModelCatalog.models.count { it.isDefault })
    }
}
