package ru.tapps.trackerblocker.stable

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray

/**
 * Ручное исключение целой компании из блокировки.
 *
 * По умолчанию блокируются все домены компании, попавшие в списки трекеров и
 * рекламы. Если пользователь выключает переключатель в карточке компании,
 * её домены перестают блокироваться списками — включая поддомены и адреса,
 * которых в списках ещё нет. Ручная блокировка конкретного хоста при этом
 * остаётся сильнее.
 *
 * Компания определяется так же, как в статистике: через
 * [BrandNames.companyName], а для неизвестных доменов — по корневому лейблу.
 */
object CompanyRules {

    private const val PREF_NAME = "company_rules"
    private const val KEY_ALLOWED = "allowed"

    private var prefs: SharedPreferences? = null
    private val lock = Any()

    @Volatile
    private var allowed: Set<String> = emptySet()

    fun init(context: Context) {
        synchronized(lock) {
            if (prefs != null) return
            prefs = context.applicationContext
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            allowed = load()
        }
    }

    private fun load(): Set<String> {
        val raw = prefs?.getString(KEY_ALLOWED, null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val name = arr.optString(i).trim()
                    if (name.isNotEmpty()) add(name)
                }
            }
        }.getOrElse { emptySet() }
    }

    private fun save() {
        val arr = JSONArray()
        allowed.sorted().forEach { arr.put(it) }
        prefs?.edit()?.putString(KEY_ALLOWED, arr.toString())?.apply()
    }

    /** Домен относится к компании, которую пользователь исключил. */
    fun isAllowed(host: String): Boolean = isAllowed(host, allowed)

    internal fun isAllowed(host: String, companies: Set<String>): Boolean {
        if (companies.isEmpty()) return false
        return BrandNames.companyName(host) in companies
    }

    fun isCompanyAllowed(name: String): Boolean = name in allowed

    fun setCompanyAllowed(name: String, allowedNow: Boolean) {
        synchronized(lock) {
            allowed = if (allowedNow) allowed + name else allowed - name
            save()
        }
    }

    fun allowedCompanies(): Set<String> = allowed

    /** Полностью заменяет список исключённых компаний (импорт резервной копии). */
    fun replaceAllowed(companies: Set<String>) {
        val normalized = companies.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        synchronized(lock) {
            allowed = normalized
            save()
        }
    }
}
