package com.example.newyearpopup
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
class MainActivity : AppCompatActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private var dialog: AlertDialog? = null
    private var isActive = false
    private val popupRunnable = object : Runnable {
        override fun run() {
            if (!isActive || isFinishing || isDestroyed) return
            showNewYearDialog()
            handler.postDelayed(this, 5000L) } }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = TextView(this).apply {
            text = "Окно с Новым годом появляется каждые 5 секунд"
            textSize = 20f
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32) }
        setContentView(tv) }
    override fun onResume() {
        super.onResume()
        isActive = true
        handler.removeCallbacks(popupRunnable)
        handler.postDelayed(popupRunnable, 5000L) }
    override fun onPause() {
        isActive = false
        handler.removeCallbacks(popupRunnable)
        dialog?.dismiss()
        dialog = null
        super.onPause()
    }
    private fun showNewYearDialog() {
        dialog?.dismiss()
        dialog = AlertDialog.Builder(this)
            .setTitle("С Новым годом!")
            .setMessage("Счастья, тепла и удачи в новом году.")
            .setPositiveButton("Спасибо", null)
            .show() } }
