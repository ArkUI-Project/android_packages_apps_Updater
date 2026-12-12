/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-FileCopyrightText: 2026 The ArkUI Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.updater.data.source.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import org.lineageos.updater.data.Update
import org.lineageos.updater.data.UpdateChannel
import org.lineageos.updater.misc.Constants

@Suppress("PROVIDED_RUNTIME_TOO_LOW")
@Serializable
data class NetworkUpdate(
    @SerialName("datetime") val datetime: Long,
    @SerialName("files") val files: List<NetworkUpdateFile>,
    @SerialName("type") val type: String,
    @SerialName("channel") val channel: String,
    @SerialName("channel_number") val channelNumber: Int?,
    @SerialName("build_number") val buildNumber: String,
    @SerialName("version") val version: String,
) {
    val buildName: String
        get() {
            val label = UpdateChannel.fromStorageValue(channel)?.releaseLabel(channelNumber)
            return "ArkUI-$version-$type-$label-$buildNumber"
        }
}

@Suppress("PROVIDED_RUNTIME_TOO_LOW")
@Serializable
data class NetworkUpdateFile(
    @SerialName("filename") val filename: String,
    @SerialName("os_patch_level") val osPatchLevel: String,
    @SerialName("os_sdk_level") val osSdkLevel: Int,
    @SerialName("ota_property_files") val otaPropertyFiles: String? = null,
    @SerialName("sha256") val sha256: String,
    @SerialName("size") val size: Long,
    @SerialName("url") val url: String,
)

private data class PackageFileRange(
    val offset: Long,
    val size: Long,
)

private fun String.parsePackageFileRanges(fileSize: Long): Map<String, PackageFileRange> = buildMap {
    for (token in split(',')) {
        val parts = token.split(':', limit = 4)
        val name = parts.first().trim()
        val offset = parts.getOrNull(1)?.trim()?.toLongOrNull()
        val size = parts.getOrNull(2)?.trim()?.toLongOrNull()
        if (parts.size != 3 || name.isEmpty() || containsKey(name) ||
            offset == null || offset < 0 || size == null || size <= 0 || offset > fileSize - size
        ) {
            throw SerializationException("Invalid OTA property file range")
        }
        put(name, PackageFileRange(offset, size))
    }
}

fun NetworkUpdate.toUpdate(): Update {
    val file = files[0]
    val packageFileRanges = file.otaPropertyFiles?.parsePackageFileRanges(file.size).orEmpty()
    val payloadMetadataRange = packageFileRanges[Constants.AB_PAYLOAD_METADATA_PATH]
    val payloadRange = packageFileRanges[Constants.AB_PAYLOAD_BIN_PATH]
    val payloadPropertiesRange = packageFileRanges[Constants.AB_PAYLOAD_PROPERTIES_PATH]

    return Update(
        downloadId = file.sha256,
        name = file.filename,
        timestamp = datetime,
        type = type,
        channel = channel,
        fileSize = file.size,
        downloadUrl = file.url,
        version = buildName,
        osPatchLevel = file.osPatchLevel,
        osSdkLevel = file.osSdkLevel,
        payloadMetadataOffset = payloadMetadataRange?.offset,
        payloadMetadataSize = payloadMetadataRange?.size,
        payloadOffset = payloadRange?.offset,
        payloadSize = payloadRange?.size,
        payloadPropertiesOffset = payloadPropertiesRange?.offset,
        payloadPropertiesSize = payloadPropertiesRange?.size,
        isAvailableOnline = true,
    )
}
