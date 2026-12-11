package com.w2sv.datastore.proto

import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.widget.WidgetConfigSource
import javax.inject.Inject
import kotlinx.coroutines.runBlocking

internal class WidgetConfigSourceImpl @Inject constructor(private val dataSource: WidgetConfigDataSourceImpl) : WidgetConfigSource {

    override val flow = dataSource.config
    override suspend fun snapshot(): WidgetConfig =
        dataSource.snapshot()

    override fun blockingSnapshot(): WidgetConfig =
        runBlocking { snapshot() }
}
