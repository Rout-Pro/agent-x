package com.gyan.agentx.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalModelCatalogTest {

    @Test
    fun catalogHasFourModelsWithUniqueIdsAndFiles() {
        val models = LocalModelCatalog.models
        assertEquals(4, models.size)
        assertEquals(4, models.map { it.id }.toSet().size)
        assertEquals(4, models.map { it.fileName }.toSet().size)
    }

    @Test
    fun everyDownloadUrlIsAVerifiedHttpsGgufLink() {
        // No network in tests: assert on the catalog data only. Every URL was
        // verified HTTP 200 before it was added to the catalog.
        for (model in LocalModelCatalog.models) {
            assertTrue(model.id, model.downloadUrl.startsWith("https://huggingface.co/"))
            assertTrue(model.id, model.downloadUrl.endsWith(".gguf"))
            assertTrue(model.id, model.fileName.endsWith(".gguf"))
            assertTrue(model.id, model.downloadUrl.contains(model.fileName))
        }
    }

    @Test
    fun sizesAndRamRequirementsAreSane() {
        for (model in LocalModelCatalog.models) {
            assertTrue(model.id, model.sizeBytes > 0)
            assertTrue(model.id, model.minTotalRamBytes > 0)
            assertTrue(model.id, model.estimatedLoadRamBytes > 0)
            assertTrue(
                model.id,
                model.estimatedLoadRamBytes < model.minTotalRamBytes
            )
            assertTrue(model.id, model.license.isNotBlank())
        }
    }

    @Test
    fun formatSizeLabelsMatchKnownSizes() {
        assertEquals("369 MB", LocalModelCatalog.formatSize(386_404_992L))
        assertEquals("469 MB", LocalModelCatalog.formatSize(491_400_032L))
        assertEquals("1.0 GB", LocalModelCatalog.formatSize(1_117_320_736L))
        assertEquals("2.0 GB", LocalModelCatalog.formatSize(2_104_932_768L))
        assertEquals("512 B", LocalModelCatalog.formatSize(512L))
    }

    @Test
    fun formatRamLabelsMatch() {
        assertEquals("3 GB", LocalModelCatalog.formatRam(3L * 1024L * 1024L * 1024L))
        assertEquals("6 GB", LocalModelCatalog.formatRam(6L * 1024L * 1024L * 1024L))
    }

    @Test
    fun byIdFindsModelsAndReturnsNullForUnknown() {
        assertEquals("smollm2-360m-q8", LocalModelCatalog.byId("smollm2-360m-q8")?.id)
        assertEquals("qwen2.5-3b-q4", LocalModelCatalog.byId("qwen2.5-3b-q4")?.id)
        assertNull(LocalModelCatalog.byId("does-not-exist"))
    }
}
