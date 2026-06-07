package com.wonderboy.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

// ── Direction ─────────────────────────────────────────────
enum class Direction { LEFT, RIGHT }
enum class EnemyType { SLIME, BAT, BOSS }
enum class PowerUpType { HEALTH, SPEED, SHIELD, EXTRA_LIFE }
enum class GamePhase { PLAYING, BOSS_FIGHT, UPGRADE_SHOP, GAME_OVER, WIN }

// ── Player ────────────────────────────────────────────────
data class Player(
    val x: Float = 200f,
    val y: Float = 400f,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val width: Float = 48f,
    val height: Float = 64f,
    val health: Int = 3,
    val maxHealth: Int = 5,
    val lives: Int = 3,
    val score: Int = 0,
    val coins: Int = 0,
    val isGrounded: Boolean = false,
    val isAttacking: Boolean = false,
    val attackTimer: Int = 0,
    val invincibleTimer: Int = 0,
    val direction: Direction = Direction.RIGHT,
    val hasShield: Boolean = false,
    val speedMultiplier: Float = 1f,
    val speedBoostTimer: Int = 0
) {
    val rect get() = Rect(x, y, x + width, y + height)
    val isInvincible get() = invincibleTimer > 0
    val attackRect get() = if (isAttacking) {
        if (direction == Direction.RIGHT)
            Rect(x + width, y + 8f, x + width + 40f, y + height - 8f)
        else
            Rect(x - 40f, y + 8f, x, y + height - 8f)
    } else Rect.Zero
}

// ── Platform ──────────────────────────────────────────────
data class Platform(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float = 24f,
    val isGround: Boolean = false
) {
    val rect get() = Rect(x, y, x + width, y + height)
}

// ── Enemy ─────────────────────────────────────────────────
data class Enemy(
    val id: Int,
    val type: EnemyType,
    val x: Float,
    val y: Float,
    val vx: Float = -1.5f,
    val vy: Float = 0f,
    val width: Float = if (type == EnemyType.BOSS) 96f else 48f,
    val height: Float = if (type == EnemyType.BOSS) 96f else 48f,
    val health: Int = if (type == EnemyType.BOSS) 10 else 1,
    val maxHealth: Int = if (type == EnemyType.BOSS) 10 else 1,
    val isAlive: Boolean = true,
    val direction: Direction = Direction.LEFT,
    val animTimer: Int = 0,
    val attackTimer: Int = 0
) {
    val rect get() = Rect(x, y, x + width, y + height)
    val coinDrop get() = when (type) {
        EnemyType.SLIME -> 5
        EnemyType.BAT   -> 8
        EnemyType.BOSS  -> 50
    }
}

// ── Power-up ──────────────────────────────────────────────
data class PowerUp(
    val id: Int,
    val type: PowerUpType,
    val x: Float,
    val y: Float,
    val width: Float = 32f,
    val height: Float = 32f,
    val collected: Boolean = false
) {
    val rect get() = Rect(x, y, x + width, y + height)
}

// ── Projectile (boss attack) ──────────────────────────────
data class Projectile(
    val id: Int,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val width: Float = 16f,
    val height: Float = 16f,
    val isActive: Boolean = true
) {
    val rect get() = Rect(x, y, x + width, y + height)
}

// ── Upgrade ───────────────────────────────────────────────
data class Upgrade(
    val name: String,
    val description: String,
    val cost: Int,
    val type: UpgradeType
)

enum class UpgradeType { MAX_HEALTH, ATTACK_RANGE, SPEED, EXTRA_LIFE }

val AVAILABLE_UPGRADES = listOf(
    Upgrade("Iron Heart", "+1 Max Health", 20, UpgradeType.MAX_HEALTH),
    Upgrade("Swift Boots", "+50% Speed", 25, UpgradeType.SPEED),
    Upgrade("Long Sword", "+Wider Attack", 30, UpgradeType.ATTACK_RANGE),
    Upgrade("Extra Life", "+1 Life", 35, UpgradeType.EXTRA_LIFE)
)

// ── Full game state ───────────────────────────────────────
data class GameState(
    val player: Player = Player(),
    val platforms: List<Platform> = emptyList(),
    val enemies: List<Enemy> = emptyList(),
    val powerUps: List<PowerUp> = emptyList(),
    val projectiles: List<Projectile> = emptyList(),
    val phase: GamePhase = GamePhase.PLAYING,
    val cameraX: Float = 0f,
    val levelWidth: Float = 4000f,
    val tick: Int = 0,
    val bossSpawned: Boolean = false,
    val purchasedUpgrades: List<UpgradeType> = emptyList()
)
