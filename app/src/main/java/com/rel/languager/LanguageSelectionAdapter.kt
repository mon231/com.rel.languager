package com.rel.languager

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.RadioButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.Locale

class LanguageSelectionAdapter(
    private val context: Context,
    private var languages: List<Locale>,
    private val currentLanguageCode: String,
    private val defaultLabel: String,
    private val onLanguageSelected: (String) -> Unit
) : RecyclerView.Adapter<LanguageSelectionAdapter.ViewHolder>() {

    inner class ViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val languageName: TextView = view.findViewById(R.id.language_name)
        val languageCode: TextView = view.findViewById(R.id.language_code)
        val radioButton: RadioButton = view.findViewById(R.id.radio_button)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(context)
            .inflate(R.layout.item_language_selection, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val locale = languages[position]
        val languageTag = locale.toLanguageTag()

        // The first entry always represents the default option (system default / follow global).
        if (position == 0) {
            holder.languageName.text = defaultLabel
            holder.languageCode.text = "(${locale.displayName})"
        } else {
            holder.languageName.text = locale.displayName
            holder.languageCode.text = languageTag
        }

        val isSelected = if (position == 0) {
            currentLanguageCode == Constants.DEFAULT_LANGUAGE
        } else {
            languageTag == currentLanguageCode
        }
        holder.radioButton.isChecked = isSelected

        holder.itemView.setOnClickListener {
            val code = if (position == 0) Constants.DEFAULT_LANGUAGE else languageTag
            onLanguageSelected(code)
        }
    }

    override fun getItemCount() = languages.size

    fun updateLanguages(newLanguages: List<Locale>) {
        languages = newLanguages
        notifyDataSetChanged()
    }
}
