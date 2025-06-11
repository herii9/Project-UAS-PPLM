package com.kelompok4.eyewise.ui.scan

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.kelompok4.eyewise.data.AppDatabase
import com.kelompok4.eyewise.data.HistoryRepository
import com.kelompok4.eyewise.data.ScanHistory
import com.kelompok4.eyewise.databinding.FragmentScanBinding
import com.kelompok4.eyewise.result.ResultPositiveActivity
import com.kelompok4.eyewise.result.ResultNegativeActivity
import kotlinx.coroutines.launch
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScanFragment : Fragment() {
    private var _binding: FragmentScanBinding? = null
    private val binding get() = _binding!!

    private lateinit var scanHelper: ScanHelper
    private var isProcessing = false
    private lateinit var historyRepository: HistoryRepository

    // Activity result launcher for camera intent
    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val data: Intent? = result.data
            val imageBitmap = data?.extras?.get("data") as? Bitmap

            imageBitmap?.let {
                lifecycleScope.launch {
                    classifyFatigue(it)
                }
            } ?: run {
                Toast.makeText(context, "Failed to capture image", Toast.LENGTH_SHORT).show()
                updateUIProcessing(false)
                isProcessing = false
            }
        } else {
            updateUIProcessing(false)
            isProcessing = false
        }
    }

    // Camera permission request
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            openCamera()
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

        // Initialize database and repository
        val database = AppDatabase.getDatabase(requireContext())
        historyRepository = HistoryRepository(database.scanHistoryDao())

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initializeHelper()

        binding.btnCamera.setOnClickListener {
            if (!isProcessing) {
                openCamera()
            }
        }

        binding.backButton.setOnClickListener {
            requireActivity().onBackPressed()
        }
        binding.scannerOverlay.visibility = View.VISIBLE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (::scanHelper.isInitialized) {
            scanHelper.close()
        }
        _binding = null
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

    private fun openCamera() {
        if (isProcessing) return

        if (ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            isProcessing = true
            updateUIProcessing(true)

            val cameraIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            // Use front camera if available
            cameraIntent.putExtra("android.intent.extras.CAMERA_FACING", 1)

            try {
                cameraLauncher.launch(cameraIntent)
            } catch (e: Exception) {
                Log.e("ScanFragment", "Error launching camera intent", e)
                Toast.makeText(context, "Error opening camera", Toast.LENGTH_SHORT).show()
                updateUIProcessing(false)
                isProcessing = false
            }
        } else {
            requestPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private suspend fun classifyFatigue(bitmap: Bitmap) {
        if (!::scanHelper.isInitialized) {
            Toast.makeText(context, "Fatigue detector is not ready", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            // Convert the bitmap to ARGB_8888 format if needed
            val argbBitmap = if (bitmap.config != Bitmap.Config.ARGB_8888) {
                bitmap.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                bitmap
            }

            // Ensure the bitmap is not recycled
            if (argbBitmap.isRecycled) {
                Toast.makeText(context, "Image data is invalid", Toast.LENGTH_SHORT).show()
                updateUIProcessing(false)
                isProcessing = false
                return
            }

            val result = scanHelper.classifyImage(argbBitmap)

            result?.let {
                updateUIProcessing(false)
                isProcessing = false

                // Save to database before navigating
                saveScanResultToHistory(result)

                navigateToResult(it)
            } ?: run {
                Toast.makeText(context, "Classification failed", Toast.LENGTH_SHORT).show()
                updateUIProcessing(false)
                isProcessing = false
            }
        } catch (e: Exception) {
            Log.e("ScanFragment", "Classification error", e)
            Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            updateUIProcessing(false)
            isProcessing = false
        }
    }

    private suspend fun saveScanResultToHistory(result: ScanHelper.FatigueResult) {
        val currentDate = SimpleDateFormat("EEE, dd/MM", Locale.getDefault()).format(Date())
        val message = if (result.isTired) "You look tired" else "You look well-rested"

        val scanHistory = ScanHistory(
            date = currentDate,
            message = message,
            isTired = result.isTired,
            confidence = result.confidence
        )

        historyRepository.insert(scanHistory)
    }

    private fun navigateToResult(result: ScanHelper.FatigueResult) {
        val intent = if (result.isTired) {
            // If tired (1), go to negative result
            Intent(requireContext(), ResultNegativeActivity::class.java)
        } else {
            // If not tired (0), go to positive result
            Intent(requireContext(), ResultPositiveActivity::class.java)
        }

        intent.apply {
            putExtra("LABEL", result.label)
            putExtra("CONFIDENCE", result.confidence)
            putExtra("IS_TIRED", result.isTired)
        }

        startActivity(intent)
    }

    private fun updateUIProcessing(processing: Boolean) {
        lifecycleScope.launch {
            if (processing) {
                binding.btnCamera.isEnabled = false
                binding.btnCamera.text = "Processing..."
            } else {
                binding.btnCamera.isEnabled = true
                binding.btnCamera.text = "Capture"
            }
        }
    }
}