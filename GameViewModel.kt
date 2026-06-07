package com.wonderboy.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wonderboy.engine.GameEngine
import com.wonderboy.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class GameViewModel : ViewModel() {

    private val _gameState = MutableStateFlow(GameState())
    val gameState: StateFlow<GameState> = _gameState

    private val _input = MutableStateFlow(GameEngine.Input())

    private var gameJob: Job? = null
    private var screenWidth = 1080f
    private var screenHeight = 2400f
    private var initialized = false

    fun init(width: Float, height: Float) {
        if (initialized) return
        initialized = true
        screenWidth = width
        screenHeight = height
        _gameState.value = GameEngine.buildLevel(width, height)
        startLoop()
    }

    private fun startLoop() {
        gameJob?.cancel()
        gameJob = viewModelScope.launch {
            // 60 FPS game loop
            while (isActive) {
                val frameStart = System.currentTimeMillis()
                val current = _gameState.value
                if (current.phase == GamePhase.PLAYING || current.phase == GamePhase.BOSS_FIGHT) {
                    _gameState.value = GameEngine.update(current, _input.value, screenWidth)
                }
                val elapsed = System.currentTimeMillis() - frameStart
                val delay = (16L - elapsed).coerceAtLeast(1L) // ~60fps
                delay(delay)
            }
        }
    }

    // ── Input handlers ─────────────────────────────────────
    fun onLeftDown()    { _input.value = _input.value.copy(left = true) }
    fun onLeftUp()      { _input.value = _input.value.copy(left = false) }
    fun onRightDown()   { _input.value = _input.value.copy(right = true) }
    fun onRightUp()     { _input.value = _input.value.copy(right = false) }
    fun onJumpDown()    { _input.value = _input.value.copy(jump = true) }
    fun onJumpUp()      { _input.value = _input.value.copy(jump = false) }
    fun onAttackDown()  {
        _input.value = _input.value.copy(attack = true)
        viewModelScope.launch {
            delay(100)
            _input.value = _input.value.copy(attack = false)
        }
    }

    fun buyUpgrade(upgrade: Upgrade) {
        _gameState.value = GameEngine.applyUpgrade(_gameState.value, upgrade)
    }

    fun restart() {
        initialized = false
        init(screenWidth, screenHeight)
    }

    override fun onCleared() {
        super.onCleared()
        gameJob?.cancel()
    }
}
