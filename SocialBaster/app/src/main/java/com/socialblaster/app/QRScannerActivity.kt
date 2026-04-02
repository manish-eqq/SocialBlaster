package com.socialblaster.app

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.socialblaster.app.databinding.ActivityQrScannerBinding
import com.google.zxing.ResultPoint
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.journeyapps.barcodescanner.DefaultDecoderFactory
import com.journeyapps.barcodescanner.Size
import org.json.JSONObject

/**
 * Premium QR Scanner Activity with square viewfinder (like payment apps)
 * Scans QR code containing API key for device registration
 */
class QRScannerActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityQrScannerBinding
    private val TAG = "QRScannerActivity"
    
    private var scanningLineAnimator: ObjectAnimator? = null
    
    private val barcodeCallback = object : BarcodeCallback {
        override fun barcodeResult(result: BarcodeResult?) {
            if (result != null) {
                handleQRCodeScanned(result.text)
            }
        }

        override fun possibleResultPoints(resultPoints: MutableList<ResultPoint>?) {
            // Handle result points if needed for UI feedback
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Hide action bar for full screen
        supportActionBar?.hide()
        
        binding = ActivityQrScannerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupScanner()
        setupCloseButton()
        startScanningLineAnimation()
    }
    
    private fun setupScanner() {
        // Hide default viewfinder from DecoratedBarcodeView (we use custom one)
        binding.barcodeView.viewFinder.visibility = View.GONE
        
        // Configure scanner with square viewfinder
        binding.barcodeView.decodeContinuous(barcodeCallback)
        binding.barcodeView.setStatusText("")
        
        // Set decoder factory for QR code only
        val formats = listOf(com.google.zxing.BarcodeFormat.QR_CODE)
        binding.barcodeView.barcodeView.decoderFactory = DefaultDecoderFactory(formats)
        
        // Explicitly set camera to BACK camera (avoid front camera on older devices)
        // Camera ID: 0 = back camera, 1 = front camera (default)
        try {
            // Set camera to back camera (ID 0)
            binding.barcodeView.barcodeView.cameraSettings.requestedCameraId = 0
            Log.d(TAG, "Camera explicitly set to BACK camera (ID: 0)")
        } catch (e: Exception) {
            Log.w(TAG, "Could not set camera ID via cameraSettings: ${e.message}")
            // Alternative: Try setting before resume
            try {
                // Some ZXing versions require setting before initializing
                binding.barcodeView.setTorchOff()
            } catch (e2: Exception) {
                Log.w(TAG, "Could not configure camera: ${e2.message}")
            }
        }
        
        // Beep sound is enabled by default in DecoratedBarcodeView
        // No need to explicitly set it - it will beep automatically on successful scan
        
        // Configure framing rectangle after layout is measured
        binding.viewfinderContainer.post {
            val containerWidth = binding.viewfinderContainer.width
            val containerHeight = binding.viewfinderContainer.height
            
            if (containerWidth > 0 && containerHeight > 0) {
                // Ensure camera is set to back camera before starting
                try {
                    binding.barcodeView.barcodeView.cameraSettings.requestedCameraId = 0
                    Log.d(TAG, "Camera verified as BACK camera (ID: 0) before resume")
                } catch (e: Exception) {
                    Log.w(TAG, "Could not verify camera ID: ${e.message}")
                }
                
                // Calculate framing rectangle based on actual container size
                // Account for margins (48dp on each side)
                val dpToPx = resources.displayMetrics.density
                val marginPx = (48 * dpToPx).toInt()
                val screenWidth = resources.displayMetrics.widthPixels
                val framingSize = screenWidth - (2 * marginPx)
                
                // Set framing rectangle size to match our viewfinder container
                // setFramingRectSize now expects a Size object instead of two Int parameters
                try {
                    val size = Size(framingSize, framingSize)
                    binding.barcodeView.barcodeView.setFramingRectSize(size)
                    Log.d(TAG, "Framing rectangle set to: ${framingSize}x${framingSize}px (container: ${containerWidth}x${containerHeight})")
                } catch (e: Exception) {
                    Log.w(TAG, "Could not set framing rectangle size: ${e.message}")
                    // Framing rectangle is optional - scanner will still work without it
                }
            }
        }
        
        // Resume scanning (camera will open with back camera)
        binding.barcodeView.resume()
    }
    
    private fun setupCloseButton() {
        binding.btnClose.setOnClickListener {
            binding.barcodeView.pause()
            scanningLineAnimator?.cancel()
            setResult(RESULT_CANCELED)
            finish()
        }
    }
    
    private fun startScanningLineAnimation() {
        // Wait for layout to be measured before starting animation
        binding.viewfinderContainer.post {
            val containerHeight = binding.viewfinderContainer.height
            
            if (containerHeight > 0) {
                // Position scanning line at top initially
                binding.scanningLine.translationY = 0f
                
                // Animate the scanning line vertically
                scanningLineAnimator = ObjectAnimator.ofFloat(
                    binding.scanningLine,
                    "translationY",
                    0f,
                    containerHeight.toFloat() - binding.scanningLine.height
                ).apply {
                    duration = 2000 // 2 seconds for one full scan
                    repeatCount = ValueAnimator.INFINITE
                    repeatMode = ValueAnimator.RESTART
                    interpolator = LinearInterpolator()
                    start()
                }
                Log.d(TAG, "Scanning line animation started, height: $containerHeight")
            }
        }
    }
    
    override fun onResume() {
        super.onResume()
        binding.barcodeView.resume()
        scanningLineAnimator?.resume()
    }
    
    override fun onPause() {
        super.onPause()
        binding.barcodeView.pause()
        scanningLineAnimator?.pause()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        scanningLineAnimator?.cancel()
        binding.barcodeView.pause()
    }
    
    private fun handleQRCodeScanned(contents: String) {
        Log.d(TAG, "QR Code scanned: $contents")
        
        // Stop scanning
        binding.barcodeView.pause()
        scanningLineAnimator?.pause()
        
        try {
            // Parse JSON from QR code
            val jsonObject = JSONObject(contents)
            
            // Check if it's our device registration QR code
            val type = jsonObject.optString("type", "")
            if (type != "social_blaster_device_registration") {
                Toast.makeText(this, "Invalid QR code. Please scan a valid Social Blaster device registration QR code.", Toast.LENGTH_LONG).show()
                // Resume scanning after delay
                binding.viewfinderContainer.postDelayed({
                    binding.barcodeView.resume()
                    scanningLineAnimator?.resume()
                }, 2000)
                return
            }
            
            // Extract API key
            val apiKey = jsonObject.optString("api_key", "")
            val apiEndpoint = jsonObject.optString("api_endpoint", "")
            val apiKeyName = jsonObject.optString("api_key_name", "")
            
            if (apiKey.isEmpty()) {
                Toast.makeText(this, "QR code does not contain API key.", Toast.LENGTH_LONG).show()
                // Resume scanning after delay
                binding.viewfinderContainer.postDelayed({
                    binding.barcodeView.resume()
                    scanningLineAnimator?.resume()
                }, 2000)
                return
            }

            // Success feedback
            binding.tvInstructionsTitle.text = "✓ QR Code Scanned!"
            binding.tvInstructions.text = "Processing..."
            binding.tvInstructions.setTextColor(ContextCompat.getColor(this, android.R.color.holo_green_dark))

            val resultIntent = Intent()
            resultIntent.putExtra("api_key", apiKey)
            resultIntent.putExtra("api_key_name", apiKeyName)
            resultIntent.putExtra("api_endpoint", apiEndpoint)
            setResult(RESULT_OK, resultIntent)
            
            // Delay a bit for visual feedback
            binding.viewfinderContainer.postDelayed({
                finish()
            }, 500)
            
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing QR code: ${e.message}", e)
            Toast.makeText(this, "Error parsing QR code: ${e.message}", Toast.LENGTH_LONG).show()
            // Resume scanning after delay
            binding.viewfinderContainer.postDelayed({
                binding.barcodeView.resume()
                scanningLineAnimator?.resume()
            }, 2000)
        }
    }
}
