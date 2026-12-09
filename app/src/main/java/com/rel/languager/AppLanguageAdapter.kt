package com.rel.languager

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class AppLanguageAdapter(
    private val context: Context,
    private var appList: List<ApplicationInfo>,
    private val languageMappings: Map<String, String>,
    private var globalLanguage: String
) : RecyclerView.Adapter<AppLanguageAdapter.ViewHolder>() {

    companion object {
        const val REQUEST_LANGUAGE_SELECTION = 1001
    }

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val appIcon: ImageView = view.findViewById(R.id.app_icon)
        val appName: TextView = view.findViewById(R.id.app_name)
        val packageName: TextView = view.findViewById(R.id.package_name)
        val languageText: TextView = view.findViewById(R.id.language_text)
    }

    /** The global language can change while the adapter stays alive; rebind visible rows. */
    fun updateGlobalLanguage(code: String) {
        globalLanguage = code
        notifyItemRangeChanged(0, itemCount)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(context).inflate(R.layout.item_app_language, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val app = appList[position]
        val packageManager = context.packageManager

        holder.appIcon.setImageDrawable(app.loadIcon(packageManager))
        holder.appName.text = app.loadLabel(packageManager)
        holder.packageName.text = app.packageName

        val override = languageMappings[app.packageName]
        holder.languageText.text = if (override == null) {
            // No per-app override: the app follows the global language.
            val globalLabel = LanguageUtils.getLanguageDisplayLabel(
                globalLanguage,
                context.getString(R.string.system_default)
            )
            "${context.getString(R.string.follow_global)} · $globalLabel"
        } else {
            LanguageUtils.getLanguageDisplayLabel(
                override,
                context.getString(R.string.system_default)
            )
        }

        holder.itemView.setOnClickListener {
            if (context is Activity) {
                val current = languageMappings[app.packageName] ?: Constants.DEFAULT_LANGUAGE
                val intent = Intent(context, LanguageSelectionActivity::class.java).apply {
                    putExtra(
                        LanguageSelectionActivity.EXTRA_SELECTION_MODE,
                        LanguageSelectionActivity.MODE_PER_APP
                    )
                    putExtra(LanguageSelectionActivity.EXTRA_PACKAGE_NAME, app.packageName)
                    putExtra(
                        LanguageSelectionActivity.EXTRA_APP_NAME,
                        app.loadLabel(packageManager).toString()
                    )
                    putExtra(LanguageSelectionActivity.EXTRA_CURRENT_LANGUAGE, current)
                }
                context.startActivityForResult(intent, REQUEST_LANGUAGE_SELECTION)
            }
        }
    }

    override fun getItemCount() = appList.size

    fun updateList(newList: List<ApplicationInfo>) {
        appList = newList
        notifyDataSetChanged()
    }
}
