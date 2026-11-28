package com.hotsteel.aurapulse.data.discovery

import android.content.Context
import androidx.core.content.edit

/** Persisted user-configured custom HTTPS JSON discovery endpoint metadata. */
data class CustomDiscoverySource(
  val name: String = "",
  val template: String = "",
)

/**
 * Dedicated SharedPreferences store for custom discovery API settings.
 * Replaces raw preference reads previously scattered in AuraViewModel.
 */
class DiscoveryPreferences(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun loadCustomSource(): CustomDiscoverySource = CustomDiscoverySource(
    name = prefs.getString(KEY_CUSTOM_NAME, "").orEmpty(),
    template = prefs.getString(KEY_CUSTOM_TEMPLATE, "").orEmpty(),
  )

  fun saveCustomSource(name: String, template: String): CustomDiscoverySource {
    val cleanName = name.trim()
    val cleanTemplate = template.trim()
    prefs.edit {
      putString(KEY_CUSTOM_NAME, cleanName)
      putString(KEY_CUSTOM_TEMPLATE, cleanTemplate)
    }
    return CustomDiscoverySource(cleanName, cleanTemplate)
  }

  private companion object {
    const val PREFS_NAME = "aurapulse_discovery"
    const val KEY_CUSTOM_NAME = "custom_name"
    const val KEY_CUSTOM_TEMPLATE = "custom_template"
  }
}
