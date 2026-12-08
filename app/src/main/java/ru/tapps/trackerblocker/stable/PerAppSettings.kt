package ru.tapps.trackerblocker.stable

import android.content.Context
import android.content.SharedPreferences

/**
 * Приложения, исключённые из VPN.
 *
 * По умолчанию через VPN проходят все приложения и фильтруются целиком:
 * и трекеры, и реклама. Выключенный переключатель в диалоге статистики
 * добавляет пакет в список исключений — его трафик идёт напрямую и никак
 * не фильтруется.
 */
object PerAppSettings {

    private const val PREF_NAME = "per_app_settings"
    /**
     * Исторический префикс ключа: раньше здесь хранилось «блокировать трекеры».
     * Значение `false` по-прежнему означает «приложение исключено из VPN»,
     * поэтому старые настройки читаются без миграции.
     */
    private const val KEY_EXCLUDED_PREFIX = "block_trackers_"

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        }
    }

    /** Приложение проходит через VPN и фильтруется. */
    fun isFiltered(packageName: String): Boolean {
        val p = prefs ?: return true
        return p.getBoolean(KEY_EXCLUDED_PREFIX + packageName, true)
    }

    fun setFiltered(packageName: String, filtered: Boolean) {
        val p = prefs ?: return
        val editor = p.edit()
        if (filtered) editor.remove(KEY_EXCLUDED_PREFIX + packageName)
        else editor.putBoolean(KEY_EXCLUDED_PREFIX + packageName, false)
        editor.apply()
    }

    /** Пакеты, которые пользователь исключил из VPN. */
    fun excludedPackages(): Set<String> {
        val all = prefs?.all ?: return emptySet()
        return all.asSequence()
            .filter { (key, value) -> key.startsWith(KEY_EXCLUDED_PREFIX) && value == false }
            .map { (key, _) -> key.removePrefix(KEY_EXCLUDED_PREFIX) }
            .toSet()
    }

    /** Полностью заменяет список исключённых приложений (импорт резервной копии). */
    fun replaceExcludedPackages(packages: Set<String>) {
        val p = prefs ?: return
        val editor = p.edit()
        for (key in p.all.keys) {
            if (key.startsWith(KEY_EXCLUDED_PREFIX)) editor.remove(key)
        }
        for (pkg in packages) {
            if (pkg.isNotBlank()) editor.putBoolean(KEY_EXCLUDED_PREFIX + pkg, false)
        }
        editor.apply()
    }
}
