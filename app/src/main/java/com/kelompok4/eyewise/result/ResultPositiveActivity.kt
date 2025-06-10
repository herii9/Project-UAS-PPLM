package com.kelompok4.eyewise.result

import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.kelompok4.eyewise.R

class ResultPositiveActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_result_positive)
        displayResults()
    }

    private fun displayResults() {
        try {
            val label = intent.getStringExtra("LABEL") ?: "Not Tired"
            val confidence = intent.getFloatExtra("CONFIDENCE", 0f)
            val isTired = intent.getBooleanExtra("IS_TIRED", false)

            Log.d("ResultPositive", "Label: $label, Confidence: $confidence, Is Tired: $isTired")

            // You can add TextViews to display this information if needed
            // For now, the static layout handles the display

        } catch (e: Exception) {
            Log.e("ResultPositive", "Error displaying results", e)
        }
    }
}