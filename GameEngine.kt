package com.wonderboy.engine

import com.wonderboy.model.*
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object GameEngine {

    private const val GRAVITY = 0.6f
    private const val JUMP_FORCE = -14f
    private const val MOVE_SPEED = 5f
    private const val GROUND_Y = 600f
    private var nextId = 100

    // ── Input state ───────────────────────────────────────
    data class Input(
        val left: Boolean = false,
        val right: Boolean = false,
        val jump: Boolean = false,
        val attack: Boolean = false
    )

    // ── Level generation ──────────────────────────────────
    fun buildLevel(screenWidth: Float, screenHeight: Float): GameState {
        val groundY = screenHeight - 80f
        val platforms = mutableListOf<Platform>()

        // Ground spanning full level
        platforms.add(Platform(0f, groundY, 4000f, 40f, isGround = true))

        // Floating platforms
        val floatData = listOf(
            300f to (groundY - 140f), 300f,
            600f to (groundY - 200f), 200f,
            900f to (groundY - 160f), 250f,
            1200f to (groundY - 220f), 200f,
            1500f to (groundY - 180f), 300f,
            1800f to (groundY - 250f), 200f,
            2100f to (groundY - 160f), 250f,
            2400f to (groundY - 200f), 200f,
            2700f to (groundY - 240f), 300f,
            3000f to (groundY - 180f), 250f,
            3300f to (groundY - 220f), 200f
        )
        var i = 0
        while (i < floatData.size - 1) {
            val (pos, _) = floatData[i] as Pair<*, *>
            val (x, y) = pos as Pair<Float, Float>
            val w = floatData[i + 1] as Float
            platforms.add(Platform(x, y, w))
            i += 2
        }

        // Enemies
        val enemies = mutableListOf<Enemy>()
        val enemyPositions = listOf(
            Triple(500f, groundY - 48f, EnemyType.SLIME),
            Triple(800f, groundY - 48f, EnemyType.SLIME),
            Triple(1100f, groundY - 48f, EnemyType.BAT),
            Triple(1400f, groundY - 48f, EnemyType.SLIME),
            Triple(1700f, groundY - 48f, EnemyType.BAT),
            Triple(2000f, groundY - 48f, EnemyType.SLIME),
            Triple(2300f, groundY - 48f, EnemyType.BAT),
            Triple(2600f, groundY - 48f, EnemyType.SLIME),
            Triple(2900f, groundY - 48f, EnemyType.BAT),
            Triple(3200f, groundY - 48f, EnemyType.SLIME)
        )
        enemyPositions.forEachIndexed { idx, (x, y, type) ->
            enemies.add(Enemy(idx, type, x, y))
        }

        // Power-ups
        val powerUps = mutableListOf<PowerUp>()
        val puPositions = listOf(
            Triple(400f, groundY - 50f, PowerUpType.HEALTH),
            Triple(900f, groundY - 210f, PowerUpType.SPEED),
            Triple(1500f, groundY - 230f, PowerUpType.SHIELD),
            Triple(2100f, groundY - 210f, PowerUpType.HEALTH),
            Triple(2700f, groundY - 290f, PowerUpType.EXTRA_LIFE)
        )
        puPositions.forEachIndexed { idx, (x, y, type) ->
            powerUps.add(PowerUp(idx, type, x, y))
        }

        return GameState(
            player = Player(x = 100f, y = groundY - 80f),
            platforms = platforms,
            enemies = enemies,
            powerUps = powerUps,
            levelWidth = 4000f
        )
    }

    // ── Main update (called every frame) ──────────────────
    fun update(state: GameState, input: Input, screenWidth: Float): GameState {
        if (state.phase == GamePhase.GAME_OVER || state.phase == GamePhase.WIN) return state

        var player = updatePlayer(state, input, screenWidth)
        var enemies = updateEnemies(state, player, screenWidth)
        var projectiles = updateProjectiles(state.projectiles, player)
        var powerUps = state.powerUps.toMutableList()
        var phase = state.phase
        var bossSpawned = state.bossSpawned

        // ── Spawn boss near end of level ──────────────────
        if (!bossSpawned && player.x > state.levelWidth - 800f) {
            bossSpawned = true
            val groundY = state.platforms.first { it.isGround }.y
            enemies = enemies + Enemy(
                id = 999, type = EnemyType.BOSS,
                x = state.levelWidth - 400f,
                y = groundY - 96f,
                vx = 0f, health = 10, maxHealth = 10
            )
            phase = GamePhase.BOSS_FIGHT
        }

        // ── Boss shoots projectiles ────────────────────────
        val boss = enemies.find { it.type == EnemyType.BOSS && it.isAlive }
        val newProjectiles = mutableListOf<Projectile>()
        if (boss != null && state.tick % 90 == 0) {
            val dx = player.x - boss.x
            val speed = if (dx > 0) 6f else -6f
            newProjectiles.add(
                Projectile(nextId++, boss.x + boss.width / 2f, boss.y + boss.height / 2f, speed, -2f)
            )
        }
        projectiles = projectiles + newProjectiles

        // ── Attack hits enemies ────────────────────────────
        if (player.isAttacking) {
            enemies = enemies.map { enemy ->
                if (enemy.isAlive && player.attackRect.overlaps(enemy.rect)) {
                    val newHp = enemy.health - 1
                    if (newHp <= 0) {
                        player = player.copy(
                            score = player.score + enemy.coinDrop * 10,
                            coins = player.coins + enemy.coinDrop
                        )
                        enemy.copy(health = 0, isAlive = false)
                    } else enemy.copy(health = newHp)
                } else enemy
            }
        }

        // ── Enemy collision with player ────────────────────
        if (!player.isInvincible) {
            val hitByEnemy = enemies.any { it.isAlive && it.rect.overlaps(player.rect) }
            val hitByProjectile = projectiles.any { it.isActive && it.rect.overlaps(player.rect) }

            if (hitByEnemy || hitByProjectile) {
                if (player.hasShield) {
                    player = player.copy(hasShield = false, invincibleTimer = 60)
                } else {
                    val newHp = player.health - 1
                    player = if (newHp <= 0) {
                        val newLives = player.lives - 1
                        if (newLives <= 0) {
                            phase = GamePhase.GAME_OVER
                            player.copy(health = 0, lives = 0)
                        } else {
                            player.copy(health = player.maxHealth, lives = newLives,
                                x = 100f, invincibleTimer = 120)
                        }
                    } else {
                        player.copy(health = newHp, invincibleTimer = 60)
                    }
                }
                // Deactivate hit projectile
                projectiles = projectiles.map {
                    if (it.isActive && it.rect.overlaps(player.rect)) it.copy(isActive = false) else it
                }
            }
        }

        // ── Power-up collection ────────────────────────────
        powerUps = powerUps.map { pu ->
            if (!pu.collected && pu.rect.overlaps(player.rect)) {
                player = applyPowerUp(player, pu.type)
                pu.copy(collected = true)
            } else pu
        }.toMutableList()

        // ── Boss defeated → show shop ──────────────────────
        if (boss != null && !boss.isAlive && phase == GamePhase.BOSS_FIGHT) {
            phase = GamePhase.UPGRADE_SHOP
        }

        // ── Camera follows player ──────────────────────────
        val cameraX = max(0f, min(player.x - screenWidth / 3f, state.levelWidth - screenWidth))

        return state.copy(
            player = player,
            enemies = enemies,
            powerUps = powerUps,
            projectiles = projectiles,
            phase = phase,
            cameraX = cameraX,
            tick = state.tick + 1,
            bossSpawned = bossSpawned
        )
    }

    // ── Player physics ────────────────────────────────────
    private fun updatePlayer(state: GameState, input: Input, screenWidth: Float): Player {
        var p = state.player
        val speed = MOVE_SPEED * p.speedMultiplier

        // Horizontal movement
        val vx = when {
            input.left  -> -speed
            input.right ->  speed
            else        ->  0f
        }
        val direction = when {
            input.left  -> Direction.LEFT
            input.right -> Direction.RIGHT
            else        -> p.direction
        }

        // Jump
        var vy = p.vy + GRAVITY
        if (input.jump && p.isGrounded) vy = JUMP_FORCE

        // Move
        var x = p.x + vx
        var y = p.y + vy

        // Clamp to level
        x = x.coerceIn(0f, state.levelWidth - p.width)

        // Platform collision
        var isGrounded = false
        for (platform in state.platforms) {
            val pRect = com.wonderboy.model.Platform(x, y, p.width, p.height).let {
                androidx.compose.ui.geometry.Rect(x, y, x + p.width, y + p.height)
            }
            if (pRect.overlaps(platform.rect) && p.vy >= 0) {
                val prevBottom = p.y + p.height
                if (prevBottom <= platform.y + 4f) {
                    y = platform.y - p.height
                    vy = 0f
                    isGrounded = true
                }
            }
        }

        // Attack timer
        var isAttacking = p.isAttacking
        var attackTimer = p.attackTimer
        if (input.attack && !isAttacking) {
            isAttacking = true
            attackTimer = 15
        }
        if (attackTimer > 0) attackTimer-- else isAttacking = false

        // Timers
        val invincibleTimer = max(0, p.invincibleTimer - 1)
        val speedBoostTimer = max(0, p.speedBoostTimer - 1)
        val speedMultiplier = if (speedBoostTimer > 0) 1.6f else 1f

        return p.copy(
            x = x, y = y, vx = vx, vy = vy,
            isGrounded = isGrounded,
            isAttacking = isAttacking,
            attackTimer = attackTimer,
            direction = direction,
            invincibleTimer = invincibleTimer,
            speedBoostTimer = speedBoostTimer,
            speedMultiplier = speedMultiplier
        )
    }

    // ── Enemy AI ──────────────────────────────────────────
    private fun updateEnemies(state: GameState, player: Player, screenWidth: Float): List<Enemy> {
        return state.enemies.map { enemy ->
            if (!enemy.isAlive) return@map enemy

            var x = enemy.x
            var vy = enemy.vy
            var vx = enemy.vx
            var direction = enemy.direction

            when (enemy.type) {
                EnemyType.SLIME -> {
                    // Walk back and forth, reverse at edges
                    x += vx
                    val groundY = state.platforms.first { it.isGround }.y
                    if (x < 50f || x > state.levelWidth - 100f) vx = -vx
                    direction = if (vx < 0) Direction.LEFT else Direction.RIGHT
                    enemy.copy(x = x, vx = vx, direction = direction,
                        animTimer = (enemy.animTimer + 1) % 20)
                }
                EnemyType.BAT -> {
                    // Fly toward player
                    val dx = player.x - enemy.x
                    val dy = player.y - enemy.y
                    vx = (dx / abs(dx).coerceAtLeast(1f)) * 2.5f
                    vy = (dy / abs(dy).coerceAtLeast(1f)) * 1.5f
                    direction = if (dx < 0) Direction.LEFT else Direction.RIGHT
                    enemy.copy(x = x + vx, y = enemy.y + vy, vx = vx, vy = vy,
                        direction = direction, animTimer = (enemy.animTimer + 1) % 16)
                }
                EnemyType.BOSS -> {
                    // Boss charges at player periodically
                    val dx = player.x - enemy.x
                    vx = if (state.tick % 120 < 30) (dx / 60f).coerceIn(-6f, 6f) else 0f
                    direction = if (dx < 0) Direction.LEFT else Direction.RIGHT
                    enemy.copy(x = (enemy.x + vx).coerceIn(state.levelWidth - 600f, state.levelWidth - 100f),
                        vx = vx, direction = direction, animTimer = (enemy.animTimer + 1) % 20)
                }
            }
        }
    }

    // ── Projectiles ───────────────────────────────────────
    private fun updateProjectiles(projectiles: List<Projectile>, player: Player): List<Projectile> {
        return projectiles
            .map { it.copy(x = it.x + it.vx, y = it.y + it.vy) }
            .filter { it.isActive && it.x > -100f && it.x < 5000f && it.y < 1500f }
    }

    // ── Power-up effects ──────────────────────────────────
    private fun applyPowerUp(player: Player, type: PowerUpType): Player = when (type) {
        PowerUpType.HEALTH     -> player.copy(health = min(player.health + 1, player.maxHealth))
        PowerUpType.SPEED      -> player.copy(speedBoostTimer = 300, speedMultiplier = 1.6f)
        PowerUpType.SHIELD     -> player.copy(hasShield = true)
        PowerUpType.EXTRA_LIFE -> player.copy(lives = player.lives + 1)
    }

    // ── Apply shop upgrade ────────────────────────────────
    fun applyUpgrade(state: GameState, upgrade: Upgrade): GameState {
        if (state.player.coins < upgrade.cost) return state
        val p = state.player
        val newPlayer = when (upgrade.type) {
            UpgradeType.MAX_HEALTH -> p.copy(maxHealth = p.maxHealth + 1, health = p.health + 1,
                coins = p.coins - upgrade.cost)
            UpgradeType.SPEED      -> p.copy(speedMultiplier = 1.5f, coins = p.coins - upgrade.cost)
            UpgradeType.ATTACK_RANGE -> p.copy(coins = p.coins - upgrade.cost) // handled in render
            UpgradeType.EXTRA_LIFE -> p.copy(lives = p.lives + 1, coins = p.coins - upgrade.cost)
        }
        return state.copy(
            player = newPlayer,
            purchasedUpgrades = state.purchasedUpgrades + upgrade.type,
            phase = GamePhase.WIN
        )
    }
}
