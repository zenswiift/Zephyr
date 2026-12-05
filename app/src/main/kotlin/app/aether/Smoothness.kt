package app.aether

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How far the app has softened itself because the phone couldn't keep up: 0 is everything on, 1 is
 * Simple glass and a steady 60 frames a second, 2 adds calmer motion. It only goes down while the app
 * is open, and each opening starts again at 0. MainActivity watches the frames and steps it down;
 * the screens read it.
 */
object Smoothness {
    private val _level = MutableStateFlow(0)
    val level: StateFlow<Int> = _level.asStateFlow()

    /** One step softer. False when it is already as soft as it goes. */
    fun stepDown(): Boolean {
        if (_level.value >= MaxLevel) return false
        _level.value = _level.value + 1
        return true
    }

    fun reset() {
        _level.value = 0
    }

    private const val MaxLevel = 2
}
