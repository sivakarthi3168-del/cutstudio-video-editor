package com.editor.ui.audio

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Minimal RIFF/WAVE 16-bit PCM writer used as a fallback export format and for unit tests.
 */
object WavWriter {

    fun encodeStereoPcm16(
        interleavedSamples: ShortArray,
        sampleRateHz: Int = AudioRoutingGraph.TARGET_SAMPLE_RATE_HZ,
        channels: Int = AudioRoutingGraph.TARGET_CHANNELS
    ): ByteArray {
        val dataBytes = interleavedSamples.size * 2
        val totalSize = 44 + dataBytes
        val out = ByteArrayOutputStream(totalSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)

        val byteRate = sampleRateHz * channels * 2
        val blockAlign = (channels * 2).toShort()

        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataBytes)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)                      // PCM chunk size
        header.putShort(1.toShort())           // PCM format
        header.putShort(channels.toShort())
        header.putInt(sampleRateHz)
        header.putInt(byteRate)
        header.putShort(blockAlign)
        header.putShort(16.toShort())          // bits per sample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataBytes)

        out.write(header.array())
        val pcmBuffer = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in interleavedSamples) {
            pcmBuffer.putShort(sample)
        }
        out.write(pcmBuffer.array())
        return out.toByteArray()
    }

    fun writeToFile(
        target: File,
        interleavedSamples: ShortArray,
        sampleRateHz: Int = AudioRoutingGraph.TARGET_SAMPLE_RATE_HZ,
        channels: Int = AudioRoutingGraph.TARGET_CHANNELS
    ): File {
        target.parentFile?.mkdirs()
        FileOutputStream(target).use { fos ->
            fos.write(encodeStereoPcm16(interleavedSamples, sampleRateHz, channels))
        }
        return target
    }
}
