package com.kelompok4.eyewise.result

import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.kelompok4.eyewise.R

class ResultNegativeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_result_negative)
        // Display result information if available
        displayResults()
    }

    private fun displayResults() {
        try {
            val label = intent.getStringExtra("LABEL") ?: "Tired"
            val confidence = intent.getFloatExtra("CONFIDENCE", 0f)
            val isTired = intent.getBooleanExtra("IS_TIRED", true)

            Log.d("ResultNegative", "Label: $label, Confidence: $confidence, Is Tired: $isTired")

            // You can add TextViews to display this information if needed
            // For now, the static layout handles the display

        } catch (e: Exception) {
            Log.e("ResultNegative", "Error displaying results", e)
        }
    }
}