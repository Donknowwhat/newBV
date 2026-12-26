@file:Suppress("UNCHECKED_CAST")

package dev.frost819.newbv.data.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.frost819.newbv.biliapi.entity.IpFamilyPreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Date
import java.util.concurrent.ConcurrentHashMap
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * 偏好设置委托。
 */
class PrefDelegate<T, P>(
    private val key: Preferences.Key<P>,
    private val defaultValue: T,
    private val save: (T) -> P = { it as P },
    private val restore: (P) -> T = { it as T },
) : ReadWriteProperty<Any?, T> {
    internal val flow: MutableStateFlow<Any?> = MutableStateFlow(save(defaultValue))

    override fun getValue(
        thisRef: Any?,
        property: KProperty<*>,
    ): T {
        val rawValue = flow.value as? P
        return if (rawValue != null) restore(rawValue) else defaultValue
    }

    override fun setValue(
        thisRef: Any?,
        property: KProperty<*>,
        value: T,
    ) {
        val persistValue = save(value)
        flow.value = persistValue
        val dataStore = Prefs.dataStore
        Prefs.launchPersist {
            dataStore.edit { prefs -> prefs[key] = persistValue }
        }
    }

    internal fun resetToDefault() {
        flow.value = save(defaultValue)
    }
}

/**
 * 偏好设置管理器。
 */
object Prefs {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val delegateMap = ConcurrentHashMap<Preferences.Key<*>, PrefDelegate<*, *>>()

    @Volatile
    private var dataStoreRef: DataStore<Preferences>? = null

    internal val dataStore: DataStore<Preferences>
        get() = dataStoreRef ?: error("Prefs 未初始化，请先调用 Prefs.init(dataStore)")

    @Volatile
    private var initialized = false

    private val persistMutex = Mutex()

    private fun <T> pref(
        key: Preferences.Key<T>,
        default: T,
    ): PrefDelegate<T, T> = PrefDelegate(key, default).also { registerDelegate(key, it) }

    private fun <T, P> pref(
        key: Preferences.Key<P>,
        default: T,
        save: (T) -> P,
        restore: (P) -> T,
    ): PrefDelegate<T, P> = PrefDelegate(key, default, save, restore).also { registerDelegate(key, it) }

    private fun <T, P> registerDelegate(
        key: Preferences.Key<P>,
        delegate: PrefDelegate<T, P>,
    ) {
        delegateMap[key] = delegate
    }

    // --- 账号 & 认证 ---

    var isLogin by pref(PrefKeys.isLogin, false)
    var uid by pref(PrefKeys.uid, 0L)
    var sid by pref(PrefKeys.sid, "")
    var sessData by pref(PrefKeys.sessData, "")
    var biliJct by pref(PrefKeys.biliJct, "")
    var uidCkMd5 by pref(PrefKeys.uidCkMd5, "")
    var tokenExpiredDate by pref(
        PrefKeys.tokenExpiredDate,
        Date(0),
        save = { it.time },
        restore = { Date(it) },
    )
    var accessToken by pref(PrefKeys.accessToken, "")
    var refreshToken by pref(PrefKeys.refreshToken, "")
    var buvid by pref(PrefKeys.buvid, "")
    var buvid3 by pref(PrefKeys.buvid3, "")
    var buvid3FromSpi by pref(PrefKeys.buvid3FromSpi, false)
    var deviceCookies by pref(PrefKeys.deviceCookies, "")
    var incognitoMode by pref(PrefKeys.incognitoMode, false)

    // --- 网络 & API ---

    var apiType by pref(
        PrefKeys.apiType,
        ApiType.Web,
        save = { it.ordinal },
        restore = { ApiType.fromOrdinal(it) },
    )

    var ipFamilyPreference by pref(
        PrefKeys.ipFamilyPreference,
        IpFamilyPreference.Auto,
        save = { it.ordinal },
        restore = { IpFamilyPreference.fromOrdinal(it) },
    )

    var crashReportEnabled by pref(PrefKeys.crashReportEnabled, false)

    /** 起播前自动测速并选择最优 CDN（默认关闭，默认使用 B 站下发节点）。 */
    var autoSelectCdn by pref(PrefKeys.autoSelectCdn, false)

    /** 是否启用自定义 CDN 节点（默认关闭，关闭时使用 B 站下发节点）。 */
    var enableCustomCdn by pref(booleanPreferencesKey("enableCustomCdn"), false)

    /** 自定义 upos CDN 节点（如 upos-xxx.bilivideo.cn），留空不使用。 */
    var customCdn by pref(stringPreferencesKey("customCdn"), "")

    // --- 播放器 - 视频 ---

    var defaultQuality by pref(
        PrefKeys.defaultQuality,
        Resolution.R1080P,
        save = { it.code },
        restore = { Resolution.fromCode(it) },
    )

    var defaultVideoCodec by pref(
        PrefKeys.defaultVideoCodec,
        VideoCodec.AVC,
        save = { it.ordinal },
        restore = { VideoCodec.fromCode(it) },
    )

    var enableSoftwareVideoDecoder by pref(PrefKeys.enableSoftwareVideoDecoder, false)

    var actionAfterPlay by pref(
        PrefKeys.actionAfterPlay,
        ActionAfterPlay.PlayNext,
        save = { it.code },
        restore = { ActionAfterPlay.fromCode(it) },
    )

    var playerCustomShortcuts by pref(PrefKeys.playerCustomShortcuts, "")

    // --- 播放器 - 音频 ---

    var defaultAudio by pref(
        PrefKeys.defaultAudio,
        Audio.A192K,
        save = { it.code },
        restore = { Audio.fromCode(it) },
    )

    // --- 播放器 - 弹幕 ---

    var defaultDanmakuTypes by pref(
        PrefKeys.defaultDanmakuTypes,
        listOf(DanmakuType.All, DanmakuType.Rolling, DanmakuType.Top, DanmakuType.Bottom),
        save = { list -> list.joinToString(",") { it.ordinal.toString() } },
        restore = { str ->
            if (str.isEmpty()) {
                emptyList()
            } else {
                str
                    .split(",")
                    .mapNotNull { runCatching { DanmakuType.entries[it.toInt()] }.getOrNull() }
            }
        },
    )

    var defaultDanmakuScale by pref(PrefKeys.defaultDanmakuScale, 1.75f)
    var defaultDanmakuOpacity by pref(PrefKeys.defaultDanmakuOpacity, 0.7f)
    var defaultDanmakuSpeedFactor by pref(PrefKeys.defaultDanmakuSpeedFactor, 1f)
    var defaultDanmakuArea by pref(PrefKeys.defaultDanmakuArea, 0.5f)
    var defaultDanmakuMask by pref(PrefKeys.defaultDanmakuMask, false)
    var defaultDanmakuBlockColorfulEnabled by pref(PrefKeys.defaultDanmakuBlockColorfulEnabled, false)
    var defaultDanmakuBlockRepeatEnabled by pref(PrefKeys.defaultDanmakuBlockRepeatEnabled, false)
    var defaultDanmakuBlockByUserFilterEnabled by pref(PrefKeys.defaultDanmakuBlockByUserFilterEnabled, true)
    var defaultDanmakuAiCloudLevel by pref(PrefKeys.defaultDanmakuAiCloudLevel, 0)

    // --- 播放器 - 字幕 ---

    var defaultSubtitleFontSize by pref(PrefKeys.defaultSubtitleFontSize, 24)
    var defaultSubtitleBackgroundOpacity by pref(PrefKeys.defaultSubtitleBackgroundOpacity, 0.4f)
    var defaultSubtitleBottomPadding by pref(PrefKeys.defaultSubtitleBottomPadding, 12)

    // --- 播放器 - 界面 ---

    var defaultPlaySpeed by pref(
        PrefKeys.defaultPlaySpeed,
        PlaySpeed.X1,
        save = { it.code },
        restore = { PlaySpeed.fromCode(it) },
    )

    var showVideoInfo by pref(PrefKeys.showVideoInfo, true)
    var showPersistentSeek by pref(PrefKeys.showPersistentSeek, false)
    var showPlayerDebugInfo by pref(PrefKeys.showPlayerDebugInfo, false)

    // --- 应用界面 ---

    var density by pref(PrefKeys.density, 2f)
    var homeLeftNavItem by pref(
        PrefKeys.homeLeftNavItem,
        LeftNaviItem.Home,
        save = { it.ordinal },
        restore = { LeftNaviItem.fromOrdinal(it) },
    )

    var firstHomeTopNavItem by pref(
        PrefKeys.firstHomeTopNavItem,
        HomeTopNavItem.Dynamics,
        save = { it.code },
        restore = { HomeTopNavItem.fromCode(it) },
    )

    var firstPersonalTopNavItem by pref(
        PrefKeys.firstPersonalTopNavItem,
        PersonalTopNavItem.ToView,
        save = { it.ordinal },
        restore = { PersonalTopNavItem.fromOrdinal(it) },
    )

    var showHotword by pref(PrefKeys.showHotword, true)
    var themeMode by pref(
        PrefKeys.themeMode,
        ThemeMode.FollowSystem,
        save = { it.ordinal },
        restore = { ThemeMode.fromOrdinal(it) },
    )

    // --- 存储设置 ---

    var cacheThreshold by pref(PrefKeys.cacheThreshold, 0)
    var cacheAutoClean by pref(PrefKeys.cacheAutoClean, true)

    // ===== Flow 属性 =====

    val themeModeFlow: StateFlow<ThemeMode>
        get() =
            (delegateMap[PrefKeys.themeMode] as? PrefDelegate<ThemeMode, Int>)
                ?.flow
                ?.map { ThemeMode.fromOrdinal(it as? Int ?: 0) }
                ?.stateIn(scope, SharingStarted.Eagerly, ThemeMode.FollowSystem)
                ?: MutableStateFlow(ThemeMode.FollowSystem)

    val densityFlow: StateFlow<Float>
        get() =
            (delegateMap[PrefKeys.density] as? PrefDelegate<Float, Float>)
                ?.flow
                ?.map { it as? Float ?: 2f }
                ?.stateIn(scope, SharingStarted.Eagerly, 2f)
                ?: MutableStateFlow(2f)

    // ===== 初始化 =====

    fun init(dataStore: DataStore<Preferences>) {
        check(!initialized) { "Prefs 已经初始化，禁止重复调用 init()" }
        dataStoreRef = dataStore
        initialized = true

        val initialPrefs = runBlocking { dataStore.data.first() }
        delegateMap.forEach { (key, delegate) ->
            if (initialPrefs.contains(key)) {
                (delegate as PrefDelegate<Any?, Any?>).flow.value = initialPrefs[key]
            }
        }
        checkAndInitBuvid(initialPrefs)
    }

    private fun checkAndInitBuvid(prefs: Preferences) {
        if (!prefs.contains(PrefKeys.buvid) || prefs[PrefKeys.buvid].isNullOrEmpty()) {
            buvid = BuvidGenerator.generateBuvid()
        }
        if (!prefs.contains(PrefKeys.buvid3) || prefs[PrefKeys.buvid3].isNullOrEmpty()) {
            buvid3 = BuvidGenerator.generateBuvid3()
        }
    }

    internal fun launchPersist(block: suspend () -> Unit) {
        scope.launch {
            persistMutex.withLock { block() }
        }
    }

    suspend fun clear() {
        check(initialized) { "Prefs 未初始化，无法 clear" }
        dataStore.edit { it.clear() }
        delegateMap.forEach { (_, delegate) -> delegate.resetToDefault() }
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> flowOf(key: Preferences.Key<T>): MutableStateFlow<Any?>? = delegateMap[key]?.flow

    @androidx.annotation.VisibleForTesting
    fun resetForTesting() {
        initialized = false
        dataStoreRef = null
        delegateMap.forEach { (_, delegate) -> delegate.resetToDefault() }
    }
}
