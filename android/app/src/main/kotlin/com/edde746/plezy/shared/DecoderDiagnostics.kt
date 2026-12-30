package com.edde746.plezy.shared

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import java.util.Locale

/**
 * Bounded, token-free video decoder inventory for the advanced logs page
 * (XGIMI Lite). Upstream moved its MediaCodecQuery into the mpv-android
 * library, so this projector-only report keeps its own small copy of the
 * hardware classification instead of relying on library internals.
 */
internal object DecoderDiagnostics {
  private val DIAGNOSTIC_VIDEO_MIME_TYPES = setOf(
    "video/avc",
    "video/hevc",
    "video/x-vnd.on2.vp9",
    "video/av01"
  )

  fun videoDecoderDiagnostics(): List<Map<String, Any?>> {
    val rows = ArrayList<Map<String, Any?>>()
    for (info in MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos) {
      if (info.isEncoder) continue
      for (type in info.supportedTypes) {
        val mime = type.lowercase(Locale.ROOT)
        if (mime !in DIAGNOSTIC_VIDEO_MIME_TYPES) continue
        val capabilities = try {
          info.getCapabilitiesForType(type)
        } catch (_: IllegalArgumentException) {
          null
        }
        val video = capabilities?.videoCapabilities
        rows.add(
          mapOf(
            "name" to info.name,
            "mime" to mime,
            "hardware" to isHardwareAccelerated(info),
            "secure" to (capabilities?.isFeatureSupported(MediaCodecInfo.CodecCapabilities.FEATURE_SecurePlayback) == true),
            "maxWidth" to video?.supportedWidths?.upper,
            "maxHeight" to video?.supportedHeights?.upper,
            "profiles" to (capabilities?.profileLevels?.map { profileName(mime, it.profile) }?.distinct() ?: emptyList<String>())
          )
        )
      }
    }
    return rows
  }

  private fun isHardwareAccelerated(info: MediaCodecInfo): Boolean {
    val software = isSoftwareCodecName(info.name)
    // MediaCodecInfo.isHardwareAccelerated() does not exist before API 29;
    // keep the call behind the version gate.
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) info.isHardwareAccelerated && !software else !software
  }

  private fun isSoftwareCodecName(name: String): Boolean {
    val normalized = name.lowercase(Locale.ROOT)
    return normalized.startsWith("omx.google.") ||
      normalized.startsWith("omx.ffmpeg.") ||
      normalized.startsWith("c2.android.") ||
      normalized.startsWith("c2.ffmpeg.") ||
      normalized.contains(".sw.")
  }

  private fun profileName(mime: String, profile: Int): String = when (mime) {
    "video/avc" -> when (profile) {
      MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline -> "Baseline"
      MediaCodecInfo.CodecProfileLevel.AVCProfileMain -> "Main"
      MediaCodecInfo.CodecProfileLevel.AVCProfileHigh -> "High"
      MediaCodecInfo.CodecProfileLevel.AVCProfileHigh10 -> "High10"
      else -> profile.toString()
    }
    "video/hevc" -> when (profile) {
      MediaCodecInfo.CodecProfileLevel.HEVCProfileMain -> "Main"
      MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10 -> "Main10"
      else -> profile.toString()
    }
    "video/x-vnd.on2.vp9" -> when (profile) {
      MediaCodecInfo.CodecProfileLevel.VP9Profile0 -> "Profile0"
      MediaCodecInfo.CodecProfileLevel.VP9Profile2 -> "Profile2"
      else -> profile.toString()
    }
    "video/av01" -> when (profile) {
      MediaCodecInfo.CodecProfileLevel.AV1ProfileMain8 -> "Main8"
      MediaCodecInfo.CodecProfileLevel.AV1ProfileMain10 -> "Main10"
      else -> profile.toString()
    }
    else -> profile.toString()
  }
}
