package com.kelompok4.eyewise.auth

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.kelompok4.eyewise.R

class SplashActivity : AppCompatActivity() {

    // Waktu delay splash dalam milidetik (misalnya 3 detik)
    private val splashDelay: Long = 3000L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        Handler(Looper.getMainLooper()).postDelayed({
            // Intent ke MainActivity (ganti sesuai aktivitas utama kamu)
            val intent = Intent(this@SplashActivity, LoginActivity::class.java)
            startActivity(intent)
            finish() // Tutup SplashActivity agar tidak bisa kembali dengan tombol Back
        }, splashDelay)
    }
}