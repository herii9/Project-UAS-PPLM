package com.kelompok4.eyewise.ui.scan

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.common.FileUtil
import org.tensorflow.lite.support.image.ImageProcessor
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.support.image.ops.ResizeOp
import org.tensorflow.lite.support.tensorbuffer.TensorBuffer
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ScanHelper(private val context: Context) {
    private var interpreter: Interpreter? = null
    private var inputImageBuffer: TensorBuffer? = null
    private var outputBuffer: TensorBuffer? = null
    private var imageProcessor: ImageProcessor? = null

    // Model specifications
    private val modelPath = "eyewise-4.tflite"
    private val inputSize = 64 // Based on your model input size
    private val pixelSize = 3 // RGB

    // Labels for fatigue detection
    private val labels = arrayOf("Not Tired", "Tired")

    init {
        setupModel()
    }

    private fun setupModel() {
        try {
            // Load the model
            val model = FileUtil.loadMappedFile(context, modelPath)
            interpreter = Interpreter(model)

            // Get input and output tensor info
            val inputShape = interpreter!!.getInputTensor(0).shape()
            val outputShape = interpreter!!.getOutputTensor(0).shape()

            Log.d("ScanHelper", "Input shape: ${inputShape.contentToString()}")
            Log.d("ScanHelper", "Output shape: ${outputShape.contentToString()}")

            // Initialize input buffer
            inputImageBuffer = TensorBuffer.createFixedSize(inputShape, DataType.FLOAT32)

            // Initialize output buffer
            outputBuffer = TensorBuffer.createFixedSize(outputShape, DataType.FLOAT32)

            // Setup image processor
            imageProcessor = ImageProcessor.Builder()
                .add(ResizeOp(inputSize, inputSize, ResizeOp.ResizeMethod.BILINEAR))
                .build()

            Log.d("ScanHelper", "Model loaded successfully")

        } catch (e: IOException) {
            Log.e("ScanHelper", "Error loading model", e)
        }
    }

    fun classifyImage(bitmap: Bitmap): FatigueResult? {
        if (interpreter == null || inputImageBuffer == null || outputBuffer == null) {
            Log.e("ScanHelper", "Model not properly initialized")
            return null
        }

        return try {
            // Preprocess the image
            val tensorImage = TensorImage(DataType.FLOAT32)
            tensorImage.load(bitmap)
            val processedImage = imageProcessor!!.process(tensorImage)

            // Load the processed image into input buffer
            inputImageBuffer!!.loadBuffer(processedImage.buffer)

            // Run inference
            interpreter!!.run(inputImageBuffer!!.buffer, outputBuffer!!.buffer)

            // Process the output
            val outputArray = outputBuffer!!.floatArray
            Log.d("ScanHelper", "Raw output: ${outputArray.contentToString()}")

            // Apply softmax to get probabilities
            val probabilities = softmax(outputArray)
            Log.d("ScanHelper", "Probabilities: ${probabilities.contentToString()}")

            // Get the predicted class
            val maxIndex = probabilities.indices.maxByOrNull { probabilities[it] } ?: 0
            val confidence = probabilities[maxIndex]
            val label = labels[maxIndex]

            Log.d("ScanHelper", "Prediction: $label with confidence: $confidence")

            FatigueResult(
                label = label,
                confidence = confidence,
                isTired = maxIndex == 1, // Index 1 is "Tired"
                rawOutput = outputArray
            )

        } catch (e: Exception) {
            Log.e("ScanHelper", "Error during classification", e)
            null
        }
    }

    private fun softmax(input: FloatArray): FloatArray {
        val result = FloatArray(input.size)
        var sum = 0.0f

        // Find max value for numerical stability
        val maxVal = input.maxOrNull() ?: 0f

        // Calculate exponentials
        for (i in input.indices) {
            result[i] = kotlin.math.exp(input[i] - maxVal)
            sum += result[i]
        }

        // Normalize
        for (i in result.indices) {
            result[i] /= sum
        }

        return result
    }

    fun close() {
        interpreter?.close()
        interpreter = null
    }

    data class FatigueResult(
        val label: String,
        val confidence: Float,
        val isTired: Boolean,
        val rawOutput: FloatArray
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as FatigueResult

            if (label != other.label) return false
            if (confidence != other.confidence) return false
            if (isTired != other.isTired) return false
            if (!rawOutput.contentEquals(other.rawOutput)) return false

            return true
        }

        override fun hashCode(): Int {
            var result = label.hashCode()
            result = 31 * result + confidence.hashCode()
            result = 31 * result + isTired.hashCode()
            result = 31 * result + rawOutput.contentHashCode()
            return result
        }
    }
}