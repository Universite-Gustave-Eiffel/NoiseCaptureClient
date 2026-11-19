package org.noiseplanet.noisecapture.mock

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import org.noiseplanet.noisecapture.services.storage.StorageService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull


class MockStorageService<T : @Serializable Any> : StorageService<T> {

    // - Properties

    /**
     * Counts the number of time each entity was downloaded
     */
    val downloadCounts: MutableMap<String, Int> = mutableMapOf()

    private val store: MutableMap<String, T> = mutableMapOf()
    private val storeUpdates = MutableSharedFlow<Unit>(replay = 1)


    // - Lifecycle

    init {
        // Send one element to updates flow to initialize it.
        notifyUpdate()
    }


    // - Public functions

    override suspend fun getAll(): List<T> {
        return store.values.toList()
    }

    override suspend fun getIndex(): List<String> {
        return store.keys.toList()
    }

    override suspend fun get(uuid: String): T? {
        return store[uuid]
    }

    override suspend fun migrate(
        uuid: String,
        currentVersion: Int,
        storedVersion: Int?,
        storedData: JsonElement?,
    ): T? {
        // Does nothing
        return store[uuid]
    }

    override suspend fun getSize(uuid: String): Long? {
        // For now, use a constant size for mocked data, to avoid having to use reified methods
        return store[uuid]?.let { 1024L }
    }

    override fun subscribeAll(): Flow<List<T>> {
        return storeUpdates
            .map { store.values.toList() }
            .distinctUntilChanged()
    }

    override fun subscribeIndex(): Flow<List<String>> {
        return storeUpdates
            .map { store.keys.toList() }
            .distinctUntilChanged()
    }

    override fun subscribeOne(uuid: String): Flow<T?> {
        return storeUpdates
            .map { get(uuid) }
            .distinctUntilChanged()
    }

    override suspend fun set(uuid: String, newValue: T) {
        store[uuid] = newValue
        notifyUpdate()
    }

    override suspend fun delete(uuid: String) {
        store.remove(uuid)
        notifyUpdate()
    }

    override suspend fun download(uuid: String) {
        downloadCounts[uuid]?.let {
            downloadCounts[uuid] = it + 1
        } ?: run {
            downloadCounts[uuid] = 1
        }
    }


    // - Private functions

    private fun notifyUpdate() {
        storeUpdates.tryEmit(Unit)
    }
}


class MockStorageServiceTests {

    @Test
    fun testSyncStorage() = runTest {
        val service = MockStorageService<String>()

        assertEquals(emptyList(), service.getIndex())
        assertEquals(emptyList(), service.getAll())
        assertNull(service.get("test_uuid_1"))
        assertNull(service.get("test_uuid_2"))

        service.set("test_uuid_1", "test_value_1")
        service.set("test_uuid_2", "test_value_2")

        assertEquals(listOf("test_uuid_1", "test_uuid_2"), service.getIndex())
        assertEquals(listOf("test_value_1", "test_value_2"), service.getAll())
        assertEquals("test_value_1", service.get("test_uuid_1"))
        assertEquals("test_value_2", service.get("test_uuid_2"))

        service.set("test_uuid_1", "test_new_value_1")
        assertEquals("test_new_value_1", service.get("test_uuid_1"))

        service.download("test_uuid_1")
        service.download("test_uuid_2")
        service.download("test_uuid_2")
        assertEquals(1, service.downloadCounts["test_uuid_1"])
        assertEquals(2, service.downloadCounts["test_uuid_2"])
        assertNull(service.downloadCounts["test_unexisting_uuid"])

        service.delete("test_uuid_1")
        service.delete("test_uuid_2")
        assertEquals(emptyList(), service.getIndex())
        assertEquals(emptyList(), service.getAll())
        assertNull(service.get("test_uuid_1"))
        assertNull(service.get("test_uuid_2"))

    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun testAsyncStorage() = runTest {
        val service = MockStorageService<String>()

        val indexUpdates = mutableListOf<List<String>>()
        val allValuesUpdates = mutableListOf<List<String?>>()
        val valueUpdates = mutableListOf<String?>()

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            launch { service.subscribeIndex().toList(indexUpdates) }
            launch { service.subscribeAll().toList(allValuesUpdates) }
            launch { service.subscribeOne("test_uuid_1").toList(valueUpdates) }
        }

        assertEquals(emptyList(), indexUpdates.last())
        assertEquals(emptyList(), allValuesUpdates.last())
        assertEquals(null, valueUpdates.last())

        service.set("test_uuid_1", "test_value_1")
        assertEquals(listOf("test_uuid_1"), indexUpdates.last())
        assertEquals(listOf("test_value_1"), allValuesUpdates.last())
        assertEquals("test_value_1", valueUpdates.last())

        service.set("test_uuid_1", "test_new_value_1")
        assertEquals(listOf("test_uuid_1"), indexUpdates.last())
        assertEquals(listOf("test_new_value_1"), allValuesUpdates.last())
        assertEquals("test_new_value_1", valueUpdates.last())

        service.set("test_uuid_2", "test_value_2")
        assertEquals(listOf("test_uuid_1", "test_uuid_2"), indexUpdates.last())
        assertEquals(listOf("test_new_value_1", "test_value_2"), allValuesUpdates.last())
        assertEquals("test_new_value_1", valueUpdates.last())

        service.delete("test_uuid_1")
        assertEquals(listOf("test_uuid_2"), indexUpdates.last())
        assertEquals(listOf("test_value_2"), allValuesUpdates.last())
        assertEquals(null, valueUpdates.last())
    }
}
