package app.reelvocab.feature.capture

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import java.io.File
import java.nio.ByteBuffer

object SegmentMerger {
    private const val TAG = "SegmentMerger"

    /**
     * Merges multiple MP4 segments into a single file.
     * @param segments List of MP4 segment files in chronological order.
     * @param outputFile The destination MP4 file.
     * @param trimTailMs Amount of time to trim from the end of each segment (except maybe the last one).
     */
    fun merge(segments: List<File>, outputFile: File, trimTailMs: Long): Boolean {
        if (segments.isEmpty()) return false
        if (segments.size == 1 && trimTailMs == 0L) {
            segments[0].copyTo(outputFile, overwrite = true)
            return true
        }

        var muxer: MediaMuxer? = null
        val extractors = mutableListOf<MediaExtractor>()
        
        try {
            outputFile.parentFile?.mkdirs()
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            
            // 1. Identify tracks from the first segment
            val firstExtractor = MediaExtractor().apply { setDataSource(segments[0].absolutePath) }
            val videoTrackIndexOrig = findTrack(firstExtractor, "video/")
            val audioTrackIndexOrig = findTrack(firstExtractor, "audio/")
            
            var videoTrackDest = -1
            var audioTrackDest = -1
            
            if (videoTrackIndexOrig >= 0) {
                videoTrackDest = muxer.addTrack(firstExtractor.getTrackFormat(videoTrackIndexOrig))
            }
            if (audioTrackIndexOrig >= 0) {
                audioTrackDest = muxer.addTrack(firstExtractor.getTrackFormat(audioTrackIndexOrig))
            }
            
            muxer.start()
            firstExtractor.release()

            var globalOffsetUs = 0L
            val buffer = ByteBuffer.allocate(2 * 1024 * 1024)
            val bufferInfo = android.media.MediaCodec.BufferInfo()

            for ((index, segmentFile) in segments.withIndex()) {
                val extractor = MediaExtractor().apply { setDataSource(segmentFile.absolutePath) }
                extractors.add(extractor)
                
                val videoTrackIdx = findTrack(extractor, "video/")
                val audioTrackIdx = findTrack(extractor, "audio/")
                
                // Determine the end time for this segment if we need to trim
                // We'll calculate the duration of the segment based on the last sample
                var segmentDurationUs = 0L
                if (videoTrackIdx >= 0) {
                    extractor.selectTrack(videoTrackIdx)
                    // Seek to the end to find duration (approximate)
                    extractor.seekTo(100_000_000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    while (extractor.advance()) {
                        segmentDurationUs = maxOf(segmentDurationUs, extractor.sampleTime)
                    }
                    // Rewind
                    extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                }

                val cutoffUs = if (trimTailMs > 0 && index < segments.size - 1) {
                    segmentDurationUs - (trimTailMs * 1000L)
                } else {
                    Long.MAX_VALUE
                }

                // Copy video samples
                var lastSegmentPtsUs = 0L
                if (videoTrackIdx >= 0 && videoTrackDest >= 0) {
                    extractor.selectTrack(videoTrackIdx)
                    while (true) {
                        val sampleTime = extractor.sampleTime
                        if (sampleTime < 0 || sampleTime > cutoffUs) break
                        
                        bufferInfo.size = extractor.readSampleData(buffer, 0)
                        if (bufferInfo.size < 0) break
                        
                        bufferInfo.presentationTimeUs = globalOffsetUs + sampleTime
                        bufferInfo.offset = 0
                        // Convert MediaExtractor flags to MediaCodec BufferInfo flags
                        bufferInfo.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                            MediaCodec.BUFFER_FLAG_KEY_FRAME
                        } else {
                            0
                        }
                        
                        muxer.writeSampleData(videoTrackDest, buffer, bufferInfo)
                        lastSegmentPtsUs = maxOf(lastSegmentPtsUs, sampleTime)
                        extractor.advance()
                    }
                    extractor.unselectTrack(videoTrackIdx)
                }

                // Copy audio samples
                if (audioTrackIdx >= 0 && audioTrackDest >= 0) {
                    extractor.selectTrack(audioTrackIdx)
                    while (true) {
                        val sampleTime = extractor.sampleTime
                        if (sampleTime < 0 || sampleTime > cutoffUs) break
                        
                        bufferInfo.size = extractor.readSampleData(buffer, 0)
                        if (bufferInfo.size < 0) break
                        
                        bufferInfo.presentationTimeUs = globalOffsetUs + sampleTime
                        bufferInfo.offset = 0
                        // Audio flags - pass 0 as MediaExtractor flags are not compatible
                        bufferInfo.flags = 0
                        
                        muxer.writeSampleData(audioTrackDest, buffer, bufferInfo)
                        extractor.advance()
                    }
                    extractor.unselectTrack(audioTrackIdx)
                }
                
                // Update global offset for next segment. 
                // Add a small gap or use the actual last PTS to avoid overlap.
                globalOffsetUs += (lastSegmentPtsUs + 10_000L) // 10ms gap between segments
            }

            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to merge segments", e)
            return false
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            extractors.forEach { runCatching { it.release() } }
        }
    }

    private fun findTrack(extractor: MediaExtractor, mimePrefix: String): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME)
            if (mime?.startsWith(mimePrefix) == true) return i
        }
        return -1
    }
}
