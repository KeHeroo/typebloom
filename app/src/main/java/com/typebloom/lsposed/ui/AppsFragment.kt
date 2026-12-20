package com.typebloom.lsposed.ui

import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import com.typebloom.lsposed.R
import com.typebloom.lsposed.config.BloomConfig
import com.typebloom.lsposed.config.PrefsManager
import java.util.Locale
import java.util.concurrent.Executors

class AppsFragment : Fragment() {

    private lateinit var adapter: AppsAdapter
    private lateinit var progressBar: ProgressBar
    private var allApps: List<AppEntry> = emptyList()
    private var showSystemApps = false
    private var searchQuery = ""
    private val executor = Executors.newSingleThreadExecutor()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_apps, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val ctx = requireContext()
        val cfg = PrefsManager.load(ctx)

        progressBar = view.findViewById(R.id.progress_apps)
        val rv = view.findViewById<RecyclerView>(R.id.rv_apps)
        rv.layoutManager = LinearLayoutManager(ctx)

        adapter = AppsAdapter { entry, checked ->
            PrefsManager.update(ctx) { current ->
                val mutable = current.enabledPackages.toMutableSet()
                if (checked) mutable.add(entry.packageName) else mutable.remove(entry.packageName)
                current.copy(enabledPackages = mutable)
            }
        }
        rv.adapter = adapter

        val swWhitelist = view.findViewById<MaterialSwitch>(R.id.switch_use_whitelist)
        swWhitelist.isChecked = cfg.useWhitelist
        swWhitelist.setOnCheckedChangeListener { _, checked ->
            PrefsManager.update(ctx) { it.copy(useWhitelist = checked) }
        }

        val swSystem = view.findViewById<MaterialSwitch>(R.id.switch_show_system)
        swSystem.isChecked = showSystemApps
        swSystem.setOnCheckedChangeListener { _, checked ->
            showSystemApps = checked
            applyFilter()
        }

        val etSearch = view.findViewById<TextInputEditText>(R.id.et_search_apps)
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                searchQuery = s?.toString()?.trim()?.lowercase(Locale.getDefault()) ?: ""
                applyFilter()
            }
        })

        loadInstalledApps()
    }

    private fun loadInstalledApps() {
        val ctx = context ?: return
        progressBar.visibility = View.VISIBLE
        val enabledSet = PrefsManager.load(ctx).enabledPackages
        val pm = ctx.packageManager

        executor.execute {
            val installed = pm.getInstalledApplications(0)
            val entries = installed
                .filter { it.packageName != BloomConfig.MODULE_PACKAGE }
                .map { info ->
                    val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                        (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                    val label = runCatching { pm.getApplicationLabel(info).toString() }
                        .getOrDefault(info.packageName)
                    val icon = runCatching { pm.getApplicationIcon(info) }
                        .getOrElse { pm.defaultActivityIcon }
                    AppEntry(
                        label = label,
                        packageName = info.packageName,
                        icon = icon,
                        isSystem = isSys,
                        enabled = enabledSet.contains(info.packageName)
                    )
                }
                .sortedWith(compareByDescending<AppEntry> { it.enabled }.thenBy { it.label.lowercase(Locale.getDefault()) })

            activity?.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                allApps = entries
                progressBar.visibility = View.GONE
                applyFilter()
            }
        }
    }

    private fun applyFilter() {
        val filtered = allApps.filter { app ->
            val passSystem = showSystemApps || !app.isSystem || app.enabled
            val passQuery = searchQuery.isEmpty() ||
                app.label.lowercase(Locale.getDefault()).contains(searchQuery) ||
                app.packageName.lowercase(Locale.getDefault()).contains(searchQuery)
            passSystem && passQuery
        }
        adapter.submitList(filtered)
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdownNow()
    }
}
