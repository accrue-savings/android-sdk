package com.accruesavings.androidsdk

import android.os.Build
import android.os.Bundle

private const val KEY_REFERENCE_ID = "referenceId"
private const val KEY_EMAIL = "email"
private const val KEY_PHONE_NUMBER = "phoneNumber"
private const val KEY_ADDITIONAL_DATA = "additionalData"
private const val KEY_STABLE_REFERENCE_ID = "stableReferenceId"
private const val KEY_SHOULD_INHERIT_AUTHENTICATION = "shouldInheritAuthentication"

data class AccrueContextData(
    val userData: AccrueUserData = AccrueUserData(),
    val settingsData: AccrueSettingsData = AccrueSettingsData()
)

data class AccrueUserData(
    val referenceId: String? = null,
    val email: String? = null,
    val phoneNumber: String? = null,
    val additionalData: Map<String, String> = emptyMap(),
    val stableReferenceId: String? = null
)

data class AccrueSettingsData(
    val shouldInheritAuthentication: Boolean = true
)

data class AccrueDeviceContextData(
    val sdk: String = "Android",
    val sdkVersion: String? = "v1.3.8",
    val brand: String? = Build.BRAND,
    val deviceName: String? = Build.DEVICE,
    val deviceType: String? = Build.PRODUCT,
    val isDevice: Boolean = true,
    val manufacturer: String? = Build.MANUFACTURER,
    val modelName: String? = Build.MODEL,
    val osBuildId: String? = Build.ID,
    val osInternalBuildId: String? = Build.DISPLAY,
    val osName: String? = "Android",
    val osVersion: String? = Build.VERSION.RELEASE,
)

internal fun AccrueContextData.toBundle(): Bundle = Bundle().apply {
    putString(KEY_REFERENCE_ID, userData.referenceId)
    putString(KEY_EMAIL, userData.email)
    putString(KEY_PHONE_NUMBER, userData.phoneNumber)
    putBundle(KEY_ADDITIONAL_DATA, Bundle().apply {
        userData.additionalData.forEach { (key, value) -> putString(key, value) }
    })
    putString(KEY_STABLE_REFERENCE_ID, userData.stableReferenceId)
    putBoolean(KEY_SHOULD_INHERIT_AUTHENTICATION, settingsData.shouldInheritAuthentication)
}

internal fun Bundle.toAccrueContextData(): AccrueContextData {
    val additionalData = getBundle(KEY_ADDITIONAL_DATA) ?: Bundle()
    return AccrueContextData(
        userData = AccrueUserData(
            referenceId = getString(KEY_REFERENCE_ID),
            email = getString(KEY_EMAIL),
            phoneNumber = getString(KEY_PHONE_NUMBER),
            additionalData = additionalData.keySet().mapNotNull { key ->
                additionalData.getString(key)?.let { key to it }
            }.toMap(),
            stableReferenceId = getString(KEY_STABLE_REFERENCE_ID)
        ),
        settingsData = AccrueSettingsData(
            shouldInheritAuthentication = getBoolean(KEY_SHOULD_INHERIT_AUTHENTICATION, true)
        )
    )
}
