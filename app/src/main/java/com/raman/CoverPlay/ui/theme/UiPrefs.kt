package com.raman.CoverPlay.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Bottom navigation customization. */
enum class NavLabelMode(val label: String) { SELECTED("Selected"), ALWAYS("Always"), HIDDEN("Hidden") }
enum class NavIndicatorShape(val label: String) { PILL("Pill"), SQUIRCLE("Rounded") }
enum class NavSize(val label: String, val tabDp: Int) { COMPACT("Compact", 44), REGULAR("Regular", 52), LARGE("Large", 60) }

/** How the whole app animates. Chosen in Settings → Appearance → Motion. */
enum class MotionStyle(val label: String, val tagline: String) {
    SMOOTH("Smooth premium", "Springy, expressive Material 3 motion"),
    FAST("Simple & fast", "Short, crisp transitions with no bounce");

    companion object {
        fun fromName(name: String?): MotionStyle = entries.firstOrNull { it.name == name } ?: SMOOTH
    }
}

/**
 * Small, observable UI preferences that live outside [AppUiSettings].
 * Everything here is backed by SharedPreferences and exposed through Compose state,
 * so any composable that reads a value recomposes when the setting changes.
 */
object CoverPlayUiPrefs {
    private const val PREFS = "coverplay_ui_prefs_v1"
    private const val K_MOTION = "motion_style"
    // v2 keys: the bar is now a solid tonal Material 3 Expressive surface with a blur behind it, so the old
    // "glass" values (low opacity, heavy frost) must not carry over.
    private const val K_NAV_GLASS_OPACITY = "nav_surface_opacity_v4"
    private const val K_NAV_GLASS_BLUR = "nav_backdrop_blur_v4"
    private const val K_NAV_LABELS = "nav_label_mode"
    private const val K_NAV_SHAPE = "nav_indicator_shape"
    private const val K_NAV_SIZE = "nav_size"
    private const val K_EDGE_BLUR = "edge_blur"
    private const val K_NAV_HIDE_ON_SCROLL = "nav_hide_on_scroll"
    private const val K_AUTO_UPDATE = "auto_update_check"
    private const val K_LAST_UPDATE_CHECK = "last_update_check"
    private const val K_SKIPPED_VERSION = "skipped_update_version"

    // Only used while blur is on (with blur off the bar is a solid tonal surface), so it starts translucent
    // enough for the blur to be visible the moment it is switched on.
    const val DEFAULT_NAV_OPACITY = 0.78f
    const val DEFAULT_NAV_BLUR = 0f

    private var prefs: SharedPreferences? = null

    private var _motion by mutableStateOf(MotionStyle.SMOOTH)
    private var _navOpacity by mutableFloatStateOf(DEFAULT_NAV_OPACITY)
    private var _navBlur by mutableFloatStateOf(DEFAULT_NAV_BLUR)
    private var _navLabels by mutableStateOf(NavLabelMode.SELECTED)
    private var _navShape by mutableStateOf(NavIndicatorShape.PILL)
    private var _navSize by mutableStateOf(NavSize.REGULAR)
    private var _edgeBlur by mutableStateOf(true)
    private var _navHideOnScroll by mutableStateOf(true)
    private var _autoUpdate by mutableStateOf(true)

    val motionStyle: MotionStyle get() = _motion
    /** Opacity of the bar's tonal container. 1 = solid, lower lets the blurred content show through. */
    val navGlassOpacity: Float get() = _navOpacity
    /** Blur radius (dp) applied to the content behind the bar. 0 = off. */
    val navGlassBlur: Float get() = _navBlur
    val navLabelMode: NavLabelMode get() = _navLabels
    val navIndicatorShape: NavIndicatorShape get() = _navShape
    val navSize: NavSize get() = _navSize
    val edgeBlur: Boolean get() = _edgeBlur
    /** true = the bottom bar slides away while scrolling down; false = it always stays on screen. */
    val navHideOnScroll: Boolean get() = _navHideOnScroll
    val autoUpdateCheck: Boolean get() = _autoUpdate

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        _motion = MotionStyle.fromName(p.getString(K_MOTION, null))
        _navOpacity = p.getFloat(K_NAV_GLASS_OPACITY, DEFAULT_NAV_OPACITY).coerceIn(0f, 1f)
        _navBlur = p.getFloat(K_NAV_GLASS_BLUR, DEFAULT_NAV_BLUR).coerceIn(0f, 60f)
        _navLabels = NavLabelMode.entries.firstOrNull { it.name == p.getString(K_NAV_LABELS, null) } ?: NavLabelMode.SELECTED
        _navShape = NavIndicatorShape.entries.firstOrNull { it.name == p.getString(K_NAV_SHAPE, null) } ?: NavIndicatorShape.PILL
        _navSize = NavSize.entries.firstOrNull { it.name == p.getString(K_NAV_SIZE, null) } ?: NavSize.REGULAR
        _edgeBlur = p.getBoolean(K_EDGE_BLUR, true)
        _navHideOnScroll = p.getBoolean(K_NAV_HIDE_ON_SCROLL, true)
        _autoUpdate = p.getBoolean(K_AUTO_UPDATE, true)
    }

    fun setMotionStyle(style: MotionStyle) {
        _motion = style
        prefs?.edit()?.putString(K_MOTION, style.name)?.apply()
    }

    fun setNavGlassOpacity(value: Float) {
        _navOpacity = value.coerceIn(0f, 1f)
        prefs?.edit()?.putFloat(K_NAV_GLASS_OPACITY, _navOpacity)?.apply()
    }

    fun setNavGlassBlur(value: Float) {
        _navBlur = value.coerceIn(0f, 60f)
        prefs?.edit()?.putFloat(K_NAV_GLASS_BLUR, _navBlur)?.apply()
    }

    fun resetNavGlass() {
        setNavLabelMode(NavLabelMode.SELECTED)
        setNavIndicatorShape(NavIndicatorShape.PILL)
        setNavSize(NavSize.REGULAR)
        setNavGlassOpacity(DEFAULT_NAV_OPACITY)
        setNavGlassBlur(DEFAULT_NAV_BLUR)
        setNavHideOnScroll(true)
    }

    fun setNavLabelMode(m: NavLabelMode) { _navLabels = m; prefs?.edit()?.putString(K_NAV_LABELS, m.name)?.apply() }
    fun setNavIndicatorShape(m: NavIndicatorShape) { _navShape = m; prefs?.edit()?.putString(K_NAV_SHAPE, m.name)?.apply() }
    fun setNavSize(m: NavSize) { _navSize = m; prefs?.edit()?.putString(K_NAV_SIZE, m.name)?.apply() }

    fun setNavHideOnScroll(enabled: Boolean) {
        _navHideOnScroll = enabled
        prefs?.edit()?.putBoolean(K_NAV_HIDE_ON_SCROLL, enabled)?.apply()
    }

    fun setEdgeBlur(enabled: Boolean) {
        _edgeBlur = enabled
        prefs?.edit()?.putBoolean(K_EDGE_BLUR, enabled)?.apply()
    }

    fun setAutoUpdateCheck(enabled: Boolean) {
        _autoUpdate = enabled
        prefs?.edit()?.putBoolean(K_AUTO_UPDATE, enabled)?.apply()
    }

    var lastUpdateCheck: Long
        get() = prefs?.getLong(K_LAST_UPDATE_CHECK, 0L) ?: 0L
        set(v) { prefs?.edit()?.putLong(K_LAST_UPDATE_CHECK, v)?.apply() }

    var skippedUpdateVersion: String?
        get() = prefs?.getString(K_SKIPPED_VERSION, null)
        set(v) { prefs?.edit()?.putString(K_SKIPPED_VERSION, v)?.apply() }
}

/**
 * Motion tokens that follow the user's [MotionStyle]. Every spec reads Compose state, so
 * animations pick up a change of style immediately.
 *
 * Material 3 Expressive naming: "spatial" specs move things around the screen (position,
 * size, shape), "effects" specs change colour/alpha and must never overshoot.
 */
object CoverPlayMotion {
    val isSmooth: Boolean get() = CoverPlayUiPrefs.motionStyle == MotionStyle.SMOOTH

    // Pre-existing tokens, now style-aware.
    val standardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val standardTween: androidx.compose.animation.core.TweenSpec<Float>
        get() = tween(durationMillis = ms(300), easing = standardEasing)
    val sheetEnterMillis: Int get() = ms(420)
    val cardLiftSpring: androidx.compose.animation.core.SpringSpec<Float>
        get() = if (isSmooth) spring(dampingRatio = 0.8f, stiffness = 700f) else spring(dampingRatio = 1f, stiffness = 1200f)
    val tabSelectionSpring: androidx.compose.animation.core.SpringSpec<Float>
        get() = if (isSmooth) spring(dampingRatio = 0.85f, stiffness = 800f) else spring(dampingRatio = 1f, stiffness = 1400f)

    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Duration scaled to the active style: smooth keeps it, fast trims it by ~45%. */
    fun ms(smooth: Int): Int = if (isSmooth) smooth else (smooth * 0.55f).toInt().coerceAtLeast(90)

    /** Fast-moving spatial spring (small things: chips, switches, press feedback). */
    fun <T> spatialFast(): FiniteAnimationSpec<T> =
        if (isSmooth) spring(dampingRatio = 0.75f, stiffness = 1000f)
        else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1500f)

    /** Default spatial spring (cards, sheets, indicators). */
    fun <T> spatialDefault(): FiniteAnimationSpec<T> =
        if (isSmooth) spring(dampingRatio = 0.9f, stiffness = 650f)
        else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1100f)

    /** Slow spatial spring (full-screen moves). */
    fun <T> spatialSlow(): FiniteAnimationSpec<T> =
        if (isSmooth) spring(dampingRatio = 0.9f, stiffness = 380f)
        else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f)

    /** M3E expressive effects springs (alpha, colour, blur): critically damped, never overshoot. fast 3800 / default 1600 / slow 800. */
    fun <T> effectsFast(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = if (isSmooth) 3800f else 5000f)
    fun <T> effectsDefault(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = if (isSmooth) 1600f else 3000f)
    fun <T> effectsSlow(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = if (isSmooth) 800f else 1800f)

    /** Colour / alpha changes. No overshoot in either style. */
    fun <T> effects(smoothMs: Int = 300): FiniteAnimationSpec<T> =
        tween(durationMillis = ms(smoothMs), easing = Standard)

    /** Enter transitions decelerate, exit transitions accelerate. */
    fun <T> enter(smoothMs: Int = 420): FiniteAnimationSpec<T> =
        tween(durationMillis = ms(smoothMs), easing = EmphasizedDecelerate)

    fun <T> exit(smoothMs: Int = 240): FiniteAnimationSpec<T> =
        tween(durationMillis = ms(smoothMs), easing = EmphasizedAccelerate)
}