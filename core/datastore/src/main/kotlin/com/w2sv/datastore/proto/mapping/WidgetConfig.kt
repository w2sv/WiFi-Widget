package com.w2sv.datastore.proto.mapping

import com.w2sv.datastore.AccessPointNameProto
import com.w2sv.datastore.WidgetConfigProto
import com.w2sv.datastore.proto.registry.WifiPropertyProtoRegistry
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.networking.Ssid
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.widget.WidgetUtility
import com.w2sv.domain.wifiproperty.AccessPointName
import com.w2sv.domain.wifiproperty.AccessPointNames

internal fun WidgetConfig.toProto(): WidgetConfigProto =
    WidgetConfigProto.newBuilder()
        .also { builder ->
            propertyConfig.forEach { (property, config) ->
                builder.putProperties(
                    property.protoId,
                    config.toProto()
                )
            }
            builder.addAllOrder(propertyOrder.map { it.protoId })
            builder.appearance = appearance.toProto()
            builder.refreshing = refreshing.toProto()
            builder.putAllAccessPointNames(
                accessPointNames.entries.entries.associate { (bssid, entry) -> bssid.value to entry.toProto() }
            )
            utilities.forEach { (element, enabled) ->
                builder.putUtilities(element.protoId, enabled)
            }
        }
        .build()

internal fun WidgetConfigProto.toExternal(): WidgetConfig =
    WidgetConfig(
        propertyConfig = propertiesMap.entries.associate { (id, protoConfig) ->
            WifiPropertyProtoRegistry(id) to protoConfig.toExternal()
        },
        propertyOrder = orderList.map(WifiPropertyProtoRegistry::invoke),
        appearance = appearance.toExternal(),
        refreshing = refreshing.toExternal(),
        utilities = utilitiesMap.mapNotNull { (id, enabled) ->
            WidgetUtility.entries.find { it.protoId == id }?.let { it to enabled }
        }.toMap(),
        accessPointNames = AccessPointNames.from(
            accessPointNamesMap.entries.associate { (address, entry) ->
                Bssid(address) to entry.toExternal()
            }
        )
    )

private fun AccessPointName.toProto(): AccessPointNameProto =
    AccessPointNameProto.newBuilder()
        .setName(name)
        .also { builder -> ssid?.value?.let(builder::setSsid) }
        .build()

private fun AccessPointNameProto.toExternal(): AccessPointName =
    AccessPointName(name, ssid.takeIf { hasSsid() }?.let(::Ssid))
