package com.marketsayar.app.scanner

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.marketsayar.app.model.OcrLine
import com.marketsayar.app.model.ParsedTag
import com.marketsayar.app.parser.PriceTagParser
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Real-time CameraX ImageAnalysis.Analyzer backed by ML Kit On-Device Text Recognition.
 * Restricts OCR lines to the central viewfinder region to ignore neighboring shelf labels.
 */
class PriceTagAnalyzer(
    private val minFrameIntervalMs: Long = 160L,
    private val onTagDetected: (ParsedTag?) -> Unit
) : ImageAnalysis.Analyzer {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val isProcessing = AtomicBoolean(false)
    @Volatile
    private var lastAnalyzedTimestampMs: Long = 0L

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val now = System.currentTimeMillis()
        if (now - lastAnalyzedTimestampMs < minFrameIntervalMs || !isProcessing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            isProcessing.set(false)
            imageProxy.close()
            return
        }

        lastAnalyzedTimestampMs = now
        val rotation = imageProxy.imageInfo.rotationDegrees
        val inputImage = InputImage.fromMediaImage(mediaImage, rotation)

        val uprightWidth = if (rotation == 90 || rotation == 270) imageProxy.height else imageProxy.width
        val uprightHeight = if (rotation == 90 || rotation == 270) imageProxy.width else imageProxy.height

        // Central viewfinder ROI matching the on-screen scanning box
        val roiLeft = uprightWidth * 0.08f
        val roiRight = uprightWidth * 0.92f
        val roiTop = uprightHeight * 0.14f
        val roiBottom = uprightHeight * 0.86f

        recognizer.process(inputImage)
            .addOnSuccessListener { visionText ->
                val ocrLines = mutableListOf<OcrLine>()
                for (block in visionText.textBlocks) {
                    for (line in block.lines) {
                        val box = line.boundingBox ?: continue
                        val cx = (box.left + box.right) / 2f
                        val cy = (box.top + box.bottom) / 2f
                        if (cx in roiLeft..roiRight && cy in roiTop..roiBottom) {
                            ocrLines.add(
                                OcrLine(
                                    text = line.text,
                                    left = box.left,
                                    top = box.top,
                                    right = box.right,
                                    bottom = box.bottom
                                )
                            )
                        }
                    }
                }
                val parsed = PriceTagParser.parse(ocrLines)
                onTagDetected(parsed)
            }
            .addOnFailureListener {
                onTagDetected(null)
            }
            .addOnCompleteListener {
                isProcessing.set(false)
                imageProxy.close()
            }
    }

    fun close() {
        recognizer.close()
    }
}
