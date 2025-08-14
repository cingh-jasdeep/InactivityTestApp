package `in`.wybor.inactivitytestapp

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.DurationUnit
import kotlin.time.toDuration


class MainActivity : AppCompatActivity() {
    private lateinit var statusTextView: TextView
    private var invisibleOverlayView: View? = null
    private var onPause: Boolean = false
    private var inactivityJob: Job? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        statusTextView = findViewById(R.id.text_interact_status)

        findViewById<View>(R.id.main).setOnTouchListener { _, _ ->
            Log.d("MainActivity", "Launching intent on touch")
            statusTextView.text = getString(R.string.message_status, "Launching intent on touch")
            val launchIntent = packageManager.getLaunchIntentForPackage("com.android.chrome")
            if (launchIntent != null) {
                startActivity(launchIntent) //null pointer check in case package name was not found
            }
            true
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onResume() {
        super.onResume()
        Log.d("MainActivity", "onResume")
        onPause = false
        inactivityJob?.cancel()

        statusTextView.text = getString(
            R.string.message_status,
            if (Settings.canDrawOverlays(this)) "Can Draw Overlays" else "Cannot Draw Overlays"
        )

        if (Settings.canDrawOverlays(this) && (invisibleOverlayView == null)) {
            Log.d("MainActivity", "Setting up overlayView")
            //add overlay and detect touches for inactivity
            val params = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,  // or TYPE_SYSTEM_ALERT depending on Android version
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                    PixelFormat.TRANSLUCENT
                )
            } else {
                WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                    PixelFormat.TRANSLUCENT
                )
            }


            // Set layout gravity and position as needed
            params.gravity = Gravity.START


            // Inflate your layout for the overlay view
            val li = applicationContext.getSystemService(LAYOUT_INFLATER_SERVICE) as LayoutInflater
            invisibleOverlayView = li.inflate(R.layout.overlay_view, null)


            // Add the view to the WindowManager
            windowManager.addView(invisibleOverlayView, params)
            invisibleOverlayView?.setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE) {
                    if (onPause) {
                        Log.d("MainActivity", "Touch Activity Detected after onPause")
                        restartInactivityJob()
                        return@setOnTouchListener true
                    }
                    return@setOnTouchListener false
                }
                false
            }
        }

    }

    override fun onPause() {
        Log.d("MainActivity", "onPause")
        onPause = true
        restartInactivityJob()
        super.onPause()
    }

    private fun restartInactivityJob() {
        inactivityJob?.cancel()
        inactivityJob = lifecycleScope.launch {
            delay(10.toDuration(DurationUnit.SECONDS))
            if (onPause) {
                bringAppToForeground()
            }
        }
    }

    private fun bringAppToForeground() {
        Log.d("MainActivity", "bringAppToForeground")
        val intent = Intent(
            this@MainActivity,
            MainActivity::class.java
        ) // Replace MainActivity.class with your desired Activity
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        startActivity(intent)
    }
}