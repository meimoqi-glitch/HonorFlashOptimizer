package com.honor.flashoptimizer

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import androidx.preference.EditTextPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory

class SettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        supportFragmentManager.beginTransaction()
            .replace(R.id.settingsContainer, SettingsFragment())
            .commit()
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    class SettingsFragment : PreferenceFragmentCompat() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)
            
            // f2fs GC 设置
            findPreference<SwitchPreferenceCompat>("f2fs_gc_enabled")?.let { pref ->
                pref.setOnPreferenceChangeListener { _, newValue ->
                    FlashOptimizerEngine(requireContext()).setF2FSGCEnabled(newValue as Boolean)
                    true
                }
            }
            
            // I/O 队列设置
            findPreference<SwitchPreferenceCompat>("io_queue_enabled")?.let { pref ->
                pref.setOnPreferenceChangeListener { _, newValue ->
                    FlashOptimizerEngine(requireContext()).setIOQueueEnabled(newValue as Boolean)
                    true
                }
            }
            
            // 自动 TRIM 设置
            findPreference<SwitchPreferenceCompat>("auto_trim_enabled")?.let { pref ->
                pref.setOnPreferenceChangeListener { _, newValue ->
                    FlashOptimizerEngine(requireContext()).setAutoTrimEnabled(newValue as Boolean)
                    true
                }
            }
            
            // 内存优化设置
            findPreference<SwitchPreferenceCompat>("memory_opt_enabled")?.let { pref ->
                pref.setOnPreferenceChangeListener { _, newValue ->
                    FlashOptimizerEngine(requireContext()).setMemoryOptEnabled(newValue as Boolean)
                    true
                }
            }
            
            // TRIM 间隔设置
            findPreference<EditTextPreference>("fstrim_interval")?.let { pref ->
                pref.setOnBindEditTextListener { editText ->
                    editText.inputType = android.text.InputType.TYPE_CLASS_NUMBER
                }
                pref.setOnPreferenceChangeListener { _, newValue ->
                    val hours = (newValue as String).toIntOrNull() ?: 24
                    if (hours >= 1 && hours <= 168) {
                        FlashOptimizerEngine(requireContext()).setFstrimInterval(hours)
                        true
                    } else {
                        false
                    }
                }
            }
        }
    }
}