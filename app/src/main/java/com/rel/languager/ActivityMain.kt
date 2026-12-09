package com.rel.languager

import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ActivityMain : AppCompatActivity() {

    private lateinit var appListRecyclerView: RecyclerView
    private lateinit var searchView: SearchView
    private lateinit var loadingProgress: ProgressBar
    private lateinit var noAppsText: TextView
    private lateinit var globalLanguageText: TextView
    private val enabledApps = mutableListOf<ApplicationInfo>()
    private val languageMappings = mutableMapOf<String, String>()
    private var globalLanguage: String = Constants.DEFAULT_LANGUAGE
    private val mainScope = CoroutineScope(Dispatchers.Main)

    private val serviceListener = PreferencesRepository.ServiceStateListener { ready ->
        runOnUiThread { onServiceStateChanged(ready) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        initializeViews()
        setupListeners()

        if (!PreferencesRepository.isReady) {
            AlertDialog.Builder(this)
                .setMessage(R.string.module_not_enabled)
                .setPositiveButton(R.string.close) { _, _ -> finish() }
                .setCancelable(false)
                .show()
            return
        }

        loadPreferences()
        loadEnabledApps()
    }

    override fun onStart() {
        super.onStart()
        PreferencesRepository.addListener(serviceListener)
    }

    override fun onStop() {
        super.onStop()
        PreferencesRepository.removeListener(serviceListener)
    }

    private fun onServiceStateChanged(ready: Boolean) {
        if (!ready) {
            Snackbar.make(
                findViewById(R.id.root_view_for_snackbar),
                R.string.framework_disconnected,
                Snackbar.LENGTH_LONG
            ).show()
            return
        }
        // Re-read in case preferences changed while the service was away.
        loadPreferences()
        refreshGlobalLabel()
        if (appListRecyclerView.adapter == null) {
            // The service connected after onCreate showed the "not enabled" dialog.
            loadEnabledApps()
        } else {
            appListRecyclerView.adapter?.notifyDataSetChanged()
        }
    }

    private fun initializeViews() {
        appListRecyclerView = findViewById(R.id.app_list)
        searchView = findViewById(R.id.search_view)
        loadingProgress = findViewById(R.id.loading_progress)
        noAppsText = findViewById(R.id.no_apps_text)
        globalLanguageText = findViewById(R.id.global_language_text)

        appListRecyclerView.layoutManager = LinearLayoutManager(this)
    }

    private fun setupListeners() {
        searchView.apply {
            isSubmitButtonEnabled = false
            isFocusable = true
            isIconified = false
            clearFocus()

            val searchText = findViewById<EditText>(androidx.appcompat.R.id.search_src_text)
            searchText?.apply {
                setTextColor(ContextCompat.getColor(this@ActivityMain, android.R.color.white))
                setHintTextColor(ContextCompat.getColor(this@ActivityMain, R.color.teal_200))
                try {
                    val cursorDrawableField =
                        TextView::class.java.getDeclaredField("mCursorDrawableRes")
                    cursorDrawableField.isAccessible = true
                    cursorDrawableField.set(this, R.drawable.white_cursor)
                } catch (e: Exception) {
                }
            }

            setOnQueryTextListener(object : SearchView.OnQueryTextListener {
                override fun onQueryTextSubmit(query: String?): Boolean {
                    filterApps(query)
                    return true
                }

                override fun onQueryTextChange(newText: String?): Boolean {
                    filterApps(newText)
                    return true
                }
            })
        }

        findViewById<View>(R.id.global_language_card).setOnClickListener {
            val intent = Intent(this, LanguageSelectionActivity::class.java).apply {
                putExtra(LanguageSelectionActivity.EXTRA_SELECTION_MODE, LanguageSelectionActivity.MODE_GLOBAL)
                putExtra(LanguageSelectionActivity.EXTRA_CURRENT_LANGUAGE, globalLanguage)
            }
            startActivityForResult(intent, REQUEST_GLOBAL_LANGUAGE)
        }
    }

    private fun loadPreferences() {
        languageMappings.clear()
        val snapshot = PreferencesRepository.snapshot() ?: return
        for ((key, value) in snapshot) {
            if (value !is String) continue
            when (key) {
                Constants.PREF_GLOBAL_LANGUAGE -> globalLanguage = value
                else -> languageMappings[key] = value
            }
        }
        refreshGlobalLabel()
    }

    private fun refreshGlobalLabel() {
        globalLanguageText.text =
            LanguageUtils.getLanguageDisplayLabel(globalLanguage, getString(R.string.system_default))
    }

    private fun loadEnabledApps() {
        loadingProgress.visibility = View.VISIBLE
        appListRecyclerView.visibility = View.GONE
        noAppsText.visibility = View.GONE

        mainScope.launch {
            try {
                val enabledAppsList = withContext(Dispatchers.IO) {
                    getEnabledApps()
                }

                enabledApps.clear()
                enabledApps.addAll(enabledAppsList)

                if (enabledApps.isEmpty()) {
                    loadingProgress.visibility = View.GONE
                    noAppsText.visibility = View.VISIBLE
                    noAppsText.text = getString(R.string.no_apps_found)
                } else {
                    val adapter = AppLanguageAdapter(
                        this@ActivityMain,
                        enabledApps,
                        languageMappings,
                        globalLanguage
                    )
                    appListRecyclerView.adapter = adapter
                    loadingProgress.visibility = View.GONE
                    appListRecyclerView.visibility = View.VISIBLE
                }
            } catch (e: Exception) {
                loadingProgress.visibility = View.GONE
                noAppsText.visibility = View.VISIBLE
                noAppsText.text = getString(R.string.error_loading_apps)
            }
        }
    }

    private suspend fun getEnabledApps(): List<ApplicationInfo> = withContext(Dispatchers.IO) {
        val pm = packageManager
        val installedApps = pm.getInstalledApplications(0)

        return@withContext installedApps.filter { app ->
            app.enabled && !app.packageName.equals(packageName)
        }.sortedBy {
            pm.getApplicationLabel(it).toString().lowercase()
        }
    }

    private fun filterApps(query: String?) {
        val adapter = appListRecyclerView.adapter as? AppLanguageAdapter ?: return

        if (query.isNullOrBlank()) {
            adapter.updateList(enabledApps)
            return
        }

        val filteredApps = enabledApps.filter { appInfo ->
            val appName = packageManager.getApplicationLabel(appInfo).toString().lowercase()
            val packageName = appInfo.packageName.lowercase()
            val searchQuery = query.lowercase()

            appName.contains(searchQuery) || packageName.contains(searchQuery)
        }

        adapter.updateList(filteredApps)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != Activity.RESULT_OK || data == null) return

        val languageCode =
            data.getStringExtra(LanguageSelectionActivity.RESULT_LANGUAGE_CODE) ?: return

        when (requestCode) {
            REQUEST_GLOBAL_LANGUAGE -> {
                globalLanguage = languageCode
                PreferencesRepository.edit {
                    putString(Constants.PREF_GLOBAL_LANGUAGE, languageCode)
                }
                refreshGlobalLabel()
                notifySaved()
            }

            AppLanguageAdapter.REQUEST_LANGUAGE_SELECTION -> {
                val packageName =
                    data.getStringExtra(LanguageSelectionActivity.EXTRA_PACKAGE_NAME) ?: return
                if (languageCode == Constants.DEFAULT_LANGUAGE) {
                    // Resetting to system default removes the per-app override so it follows the global language.
                    languageMappings.remove(packageName)
                    PreferencesRepository.edit { remove(packageName) }
                } else {
                    languageMappings[packageName] = languageCode
                    PreferencesRepository.edit { putString(packageName, languageCode) }
                }
                appListRecyclerView.adapter?.notifyDataSetChanged()
                notifySaved()
            }
        }
    }

    private fun notifySaved() {
        val messageRes =
            if (PreferencesRepository.isReady) R.string.settings_saved else R.string.error_saving_settings
        Snackbar.make(
            findViewById(R.id.root_view_for_snackbar),
            messageRes,
            Snackbar.LENGTH_SHORT
        ).show()
    }

    companion object {
        private const val REQUEST_GLOBAL_LANGUAGE = 1002
    }
}
