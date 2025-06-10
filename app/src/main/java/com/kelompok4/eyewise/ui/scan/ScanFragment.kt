package com.kelompok4.eyewise.ui.scan

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.kelompok4.eyewise.databinding.FragmentScanBinding
import com.kelompok4.eyewise.result.ResultPositiveActivity
import com.kelompok4.eyewise.result.ResultNegativeActivity
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class ScanFragment : Fragment() {
    private var _binding: FragmentScanBinding? = null
    private val binding get() = _binding!!

    private lateinit var cameraExecutor: ExecutorService
    private lateinit var scanHelper: ScanHelper
    private var imageCapture: ImageCapture? = null
    private var isProcessing = false

    // Camera permission request
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            startCamera()
        } else {
            Toast.makeText(context, "Camera permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentScanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        cameraExecutor = Executors.newSingleThreadExecutor()
        initializeHelper()

        binding.btnCamera.setOnClickListener {
            if (!isProcessing) {
                takePhotoAndClassify()
            }
        }

        // Check camera permission
        when {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED -> {
                startCamera()
            }
            else -> {
                requestPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    private fun initializeHelper() {
        lifecycleScope.launch {
            try {
                scanHelper = ScanHelper(requireContext())
                Log.d("ScanFragment", "ScanHelper initialized successfully")
            } catch (e: Exception) {
                Log.e("ScanFragment", "Failed to initialize ScanHelper", e)
                Toast.makeText(context, "Failed to initialize fatigue detector", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(requireContext())

        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            // Preview
            val preview = Preview.Builder()
                .build()
                .also {
                    it.setSurfaceProvider(binding.viewFinder.surfaceProvider)
                }

            // ImageCapture for taking photos
            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setTargetRotation(binding.viewFinder.display.rotation)
                .build()

            // Select front camera for face detection
            val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA

            try {
                // Unbind use cases before rebinding
                cameraProvider.unbindAll()

                // Bind use cases to camera
                cameraProvider.bindToLifecycle(
                    viewLifecycleOwner, cameraSelector, preview, imageCapture
                )

                Log.d("ScanFragment", "Camera started successfully")
            } catch(ex: Exception) {
                Log.e("ScanFragment", "Use case binding failed", ex)
                Toast.makeText(context, "Failed to start camera", Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(requireContext()))
    }

    private fun takePhotoAndClassify() {
        val imageCapture = imageCapture ?: return

        if (isProcessing) {
            return
        }

        isProcessing = true
        updateUIProcessing(true)

        imageCapture.takePicture(
            ContextCompat.getMainExecutor(requireContext()),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    super.onCaptureSuccess(image)

                    lifecycleScope.launch {
                        try {
                            // Convert ImageProxy to Bitmap
                            val bitmap = imageProxyToBitmap(image)
                            image.close()

                            // Classify the image using our helper
                            classifyFatigue(bitmap)
                        } catch (e: Exception) {
                            Log.e("ScanFragment", "Error processing image", e)
                            Toast.makeText(context, "Error processing image", Toast.LENGTH_SHORT).show()
                            updateUIProcessing(false)
                            isProcessing = false
                        }
                    }
                }

                override fun onError(exc: ImageCaptureException) {
                    Log.e("ScanFragment", "Photo capture failed: ${exc.message}", exc)
                    Toast.makeText(context, "Failed to capture photo", Toast.LENGTH_SHORT).show()
                    updateUIProcessing(false)
                    isProcessing = false
                }
            }
        )
    }

    private suspend fun classifyFatigue(bitmap: Bitmap) {
        if (!::scanHelper.isInitialized) {
            Toast.makeText(context, "Fatigue detector is not ready", Toast.LENGTH_SHORT).show()
            updateUIProcessing(false)
            isProcessing = false
            return
        }

        try {
            // Perform classification
            val result = scanHelper.classifyImage(bitmap)

            updateUIProcessing(false)
            isProcessing = false

            if (result != null) {
                // Navigate to appropriate result activity
                navigateToResult(result)
            } else {
                Toast.makeText(context, "Classification failed", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e("ScanFragment", "Classification error", e)
            Toast.makeText(context, "Classification error: ${e.message}", Toast.LENGTH_SHORT).show()
            updateUIProcessing(false)
            isProcessing = false
        }
    }

    private fun navigateToResult(result: ScanHelper.FatigueResult) {
        val intent = if (result.isTired) {
            // User is tired - show negative result
            Intent(requireContext(), ResultNegativeActivity::class.java)
        } else {
            // User is not tired - show positive result
            Intent(requireContext(), ResultPositiveActivity::class.java)
        }

        // Pass the result data
        intent.apply {
            putExtra("LABEL", result.label)
            putExtra("CONFIDENCE", result.confidence)
            putExtra("IS_TIRED", result.isTired)
        }

        startActivity(intent)

        Log.d("ScanFragment", "Navigating to result: ${result.label} (${result.confidence})")
    }

    private fun updateUIProcessing(processing: Boolean) {
        lifecycleScope.launch {
            if (processing) {
                binding.btnCamera.isEnabled = false
                binding.btnCamera.text = "Processing..."
                // You can add a progress indicator here if needed
            } else {
                binding.btnCamera.isEnabled = true
                binding.btnCamera.text = "Capture"
            }
        }
    }

    private fun imageProxyToBitmap(image: ImageProxy): Bitmap {
        val buffer: ByteBuffer = image.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)

        // Create YuvImage from the byte array
        val yuvImage = YuvImage(
            bytes,
            ImageFormat.NV21,
            image.width,
            image.height,
            null
        )

        val outputStream = ByteArrayOutputStream()
        yuvImage.compressToJpeg(
            Rect(0, 0, image.width, image.height),
            100,
            outputStream
        )
        val jpegBytes = outputStream.toByteArray()

        var bitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)

        // Handle front camera mirroring and rotation
        val matrix = Matrix().apply {
            postScale(-1f, 1f) // Mirror horizontally for front camera
            postRotate(90f) // Rotate based on orientation
        }

        bitmap = Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true
        )

        return bitmap
    }

    override fun onDestroyView() {
        super.onDestroyView()
        cameraExecutor.shutdown()
        if (::scanHelper.isInitialized) {
            scanHelper.close()
        }
        _binding = null
    }
}