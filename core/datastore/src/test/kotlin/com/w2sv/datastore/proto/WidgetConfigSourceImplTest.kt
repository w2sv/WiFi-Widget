package com.w2sv.datastore.proto

import androidx.datastore.core.DataStore
import com.w2sv.datastore.WidgetConfigProto
import com.w2sv.datastore.proto.mapping.toProto
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.networking.Ssid
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.wifiproperty.AccessPointNames
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetConfigSourceImplTest {
    @Test
    fun `snapshot sees applied access point names before the config flow publishes them`() =
        runTest {
            val dataStore = object : DataStore<WidgetConfigProto> {
                override val data = MutableStateFlow(WidgetConfig.default.toProto())

                override suspend fun updateData(transform: suspend (WidgetConfigProto) -> WidgetConfigProto): WidgetConfigProto =
                    transform(data.value).also { data.value = it }
            }
            val dataSource = WidgetConfigDataSourceImpl(dataStore, backgroundScope)
            val source = WidgetConfigSourceImpl(dataSource)
            val names = AccessPointNames.Empty.with(Bssid("02:00:00:12:34:56"), "Office", Ssid("Work Wi-Fi"))

            assertEquals(AccessPointNames.Empty, source.flow.first().accessPointNames)
            dataSource.update { it.copy(accessPointNames = names) }

            assertEquals(names, source.snapshot().accessPointNames)
        }
}
