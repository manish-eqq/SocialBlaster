package com.socialblaster.app.utils

import android.content.Context
import android.provider.Settings
import android.util.Log
import com.socialblaster.app.api.ApiService
import com.socialblaster.app.api.RetrofitClient
import com.socialblaster.app.models.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Device Manager - Handles device registration, heartbeat, and API key validation
 * Similar to RCSReplier DeviceManager but for Social Blaster
 */
object DeviceManager {
    private const val TAG = "DeviceManager"
    
    /**
     * Get unique device ID (Android ID)
     */
    fun getDeviceUniqueId(context: Context): String {
        return Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: "unknown-device-${System.currentTimeMillis()}"
    }
    
    /**
     * Get auto-generated device name from Build.MODEL and Build.DEVICE
     * Format: "MANUFACTURER MODEL" or "MODEL" if MODEL contains MANUFACTURER
     */
    fun getAutoDeviceName(): String {
        val model = android.os.Build.MODEL ?: "Unknown"
        val device = android.os.Build.DEVICE ?: ""
        val manufacturer = android.os.Build.MANUFACTURER ?: ""
        
        // Combine manufacturer, model, and device
        val parts = mutableListOf<String>()
        
        if (manufacturer.isNotEmpty() && !model.contains(manufacturer, ignoreCase = true)) {
            parts.add(manufacturer)
        }
        
        if (model.isNotEmpty()) {
            parts.add(model)
        }
        
        if (device.isNotEmpty() && device != model && !model.contains(device, ignoreCase = true)) {
            parts.add("($device)")
        }
        
        return if (parts.isNotEmpty()) {
            parts.joinToString(" ")
        } else {
            "Android Device"
        }
    }
    
    /**
     * Register device with server using API key
     * Returns DeviceRegistrationResponse if successful, throws exception otherwise
     */
    suspend fun registerDevice(
        context: Context,
        apiKey: String,
        fcmToken: String,
        deviceName: String? = null
    ): DeviceRegistrationResponse = withContext(Dispatchers.IO) {
        try {
            val deviceUniqueId = getDeviceUniqueId(context)
            val deviceDisplayName = deviceName ?: getAutoDeviceName()
            val deviceModel = android.os.Build.MODEL ?: ""
            val deviceManufacturer = android.os.Build.MANUFACTURER ?: ""
            val androidVersion = android.os.Build.VERSION.RELEASE ?: ""
            
            Log.d(TAG, "Registering device: $deviceUniqueId with API key")
            
            val request = DeviceRegistrationRequest(
                apiKey = apiKey,
                deviceUniqueId = deviceUniqueId,
                deviceName = deviceDisplayName,
                deviceModel = deviceModel,
                deviceManufacturer = deviceManufacturer,
                androidVersion = androidVersion,
                fcmToken = fcmToken
            )
            
            val apiService = RetrofitClient.getApiService()
            val response = apiService.registerDevice(request)
            
            if (response.isSuccessful && response.body() != null) {
                val registrationResponse = response.body()!!
                val device = registrationResponse.device
                
                // Save device info to SharedPreferences
                SharedPreferencesHelper.setApiKey(context, apiKey)
                SharedPreferencesHelper.setDeviceUniqueId(context, deviceUniqueId)
                SharedPreferencesHelper.setDeviceName(context, device.deviceName ?: deviceDisplayName)
                SharedPreferencesHelper.setDeviceId(context, device.id)
                SharedPreferencesHelper.setDeviceVerified(context, device.isVerified)
                SharedPreferencesHelper.setDeviceActive(context, device.isActive)
                SharedPreferencesHelper.setFcmToken(context, fcmToken)
                
                // Save user name if available
                registrationResponse.userName?.let { userName ->
                    SharedPreferencesHelper.setUserName(context, userName)
                }
                
                Log.d(TAG, "Device registered successfully: ${device.id}")
                Log.d(TAG, "Device verified: ${device.isVerified}, Active: ${device.isActive}")
                
                registrationResponse
            } else {
                val errorBody = response.errorBody()?.string()
                Log.e(TAG, "Device registration failed: ${response.code()}, $errorBody")
                throw Exception("Registration failed: ${response.code()}\n$errorBody")
            }
        } catch (e: java.net.SocketTimeoutException) {
            Log.e(TAG, "Connection timeout: ${e.message}", e)
            throw Exception("Connection timeout. Please check:\n1. Internet connection is active\n2. Server is accessible\n3. Try again later")
        } catch (e: java.net.ConnectException) {
            Log.e(TAG, "Connection failed: ${e.message}", e)
            throw Exception("Cannot connect to server.\n\nPlease check:\n1. Internet connection is active\n2. Server is running\n3. Try again later")
        } catch (e: Exception) {
            Log.e(TAG, "Error registering device: ${e.message}", e)
            throw e
        }
    }
    
    /**
     * Send heartbeat to keep device active - requires API key
     * Returns true if successful, false otherwise
     */
    suspend fun sendHeartbeat(
        context: Context,
        isActive: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val apiKey = SharedPreferencesHelper.getApiKey(context)
            
            if (apiKey.isEmpty()) {
                Log.w(TAG, "API key not set, cannot send heartbeat")
                return@withContext false
            }
            
            val deviceUniqueId = getDeviceUniqueId(context)
            
            val request = DeviceHeartbeatRequest(
                apiKey = apiKey,
                deviceUniqueId = deviceUniqueId
            )
            
            val apiService = RetrofitClient.getApiService()
            val response = apiService.sendHeartbeat(request)
            
            if (response.isSuccessful && response.body() != null) {
                val heartbeatResponse = response.body()!!
                
                // Update device active status if needed
                SharedPreferencesHelper.setDeviceActive(context, isActive)
                
                Log.d(TAG, "Heartbeat sent successfully")
                true
            } else {
                val errorBody = response.errorBody()?.string()
                Log.e(TAG, "Heartbeat failed: ${response.code()}, $errorBody")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error sending heartbeat: ${e.message}", e)
            false
        }
    }
    
    /**
     * Validate API key and auto-register device
     * Returns ApiKeyValidationResponse if successful, null otherwise
     * Throws exception with user-friendly message if connection fails
     * @param customDeviceName Optional device name; if null or blank, model name is used
     */
    suspend fun validateApiKey(
        context: Context,
        apiKey: String,
        fcmToken: String,
        customDeviceName: String? = null
    ): ApiKeyValidationResponse? = withContext(Dispatchers.IO) {
        try {
            // Device name: use custom if provided and non-empty, else model name
            val deviceName = customDeviceName?.trim()?.takeIf { it.isNotEmpty() } ?: getAutoDeviceName()
            val deviceUniqueId = getDeviceUniqueId(context)
            val deviceModel = android.os.Build.MODEL ?: ""
            val deviceManufacturer = android.os.Build.MANUFACTURER ?: ""
            val androidVersion = android.os.Build.VERSION.RELEASE ?: ""
            
            val request = ApiKeyValidationRequest(
                apiKey = apiKey,
                deviceUniqueId = deviceUniqueId,
                deviceName = deviceName,
                deviceModel = deviceModel,
                deviceManufacturer = deviceManufacturer,
                androidVersion = androidVersion,
                fcmToken = fcmToken
            )
            
            val apiService = RetrofitClient.getApiService()
            val response = apiService.validateApiKey(request)
            
            if (response.isSuccessful && response.body() != null) {
                val validationResponse = response.body()!!
                if (validationResponse.valid) {
                    Log.d(TAG, "API key is valid")
                    
                    // Save user name if available
                    validationResponse.userName?.let { userName ->
                        SharedPreferencesHelper.setUserName(context, userName)
                        Log.d(TAG, "User name saved: $userName")
                    }
                    
                    // If device was auto-registered, save device info
                    if (validationResponse.deviceRegistered == true && validationResponse.device != null) {
                        val device = validationResponse.device
                        SharedPreferencesHelper.setApiKey(context, apiKey)
                        SharedPreferencesHelper.setDeviceUniqueId(context, device.deviceUniqueId)
                        SharedPreferencesHelper.setDeviceName(context, device.deviceName ?: deviceName ?: "")
                        SharedPreferencesHelper.setDeviceId(context, device.id)
                        SharedPreferencesHelper.setDeviceVerified(context, device.isVerified)
                        SharedPreferencesHelper.setDeviceActive(context, device.isActive)
                        SharedPreferencesHelper.setFcmToken(context, fcmToken)
                        // CampaignDetailActivity (and legacy checks) use this flag; validate-only flow must set it.
                        SharedPreferencesHelper.setDeviceRegistered(context, true)
                        Log.d(TAG, "Device auto-registered during validation: ${device.id}")
                    }
                    
                    return@withContext validationResponse
                } else {
                    Log.w(TAG, "API key is invalid")
                    return@withContext null
                }
            } else {
                val errorBody = response.errorBody()?.string()
                Log.e(TAG, "API key validation failed: ${response.code()}, $errorBody")
                return@withContext null
            }
        } catch (e: java.net.SocketTimeoutException) {
            Log.e(TAG, "Connection timeout: ${e.message}", e)
            throw Exception("Connection timeout. Please check:\n1. Internet connection is active\n2. Server is accessible\n3. Try again later")
        } catch (e: java.net.ConnectException) {
            Log.e(TAG, "Connection failed: ${e.message}", e)
            throw Exception("Cannot connect to server. Please check:\n1. Internet connection is active\n2. Server is running\n3. Try again later")
        } catch (e: java.net.UnknownHostException) {
            Log.e(TAG, "Unknown host: ${e.message}", e)
            throw Exception("Cannot reach server. Please check:\n1. Internet connection is active\n2. Server URL is correct\n3. DNS is working properly")
        } catch (e: Exception) {
            Log.e(TAG, "Error validating API key: ${e.message}", e)
            throw Exception("Error: ${e.message}\n\nPlease check:\n1. Internet connection\n2. Server is accessible\n3. Try again later")
        }
    }
    
    /**
     * Check if device is registered
     */
    fun isDeviceRegistered(context: Context): Boolean {
        val apiKey = SharedPreferencesHelper.getApiKey(context)
        val deviceId = SharedPreferencesHelper.getDeviceId(context)
        return apiKey.isNotEmpty() && deviceId.isNotEmpty()
    }
    
    /**
     * Check if device is verified
     */
    fun isDeviceVerified(context: Context): Boolean {
        return SharedPreferencesHelper.isDeviceVerified(context)
    }
    
    /**
     * Check if device is active
     */
    fun isDeviceActive(context: Context): Boolean {
        return SharedPreferencesHelper.isDeviceActive(context)
    }
}
