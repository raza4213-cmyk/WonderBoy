package com.wonderboy.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import com.wonderboy.model.*
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    private val vm: GameViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme { GameScreen(vm) }
        }
    }
}

// ── Colors ────────────────────────────────────────────────
private val SkyTop    = Color(0xFF87CEEB)
private val SkyBot    = Color(0xFFE0F4FF)
private val Ground    = Color(0xFF4CAF50)
private val GroundDark= Color(0xFF2E7D32)
private val Platform  = Color(0xFF8D6E63)
private val PlatformT = Color(0xFFA1887F)
private val PlayerCol = Color(0xFF1565C0)
private val SwordCol  = Color(0xFFFFD700)
private val SlimeCol  = Color(0xFF66BB6A)
private val BatCol    = Color(0xFF7B1FA2)
private val BossCol   = Color(0xFFB71C1C)
private val CoinCol   = Color(0xFFFFD700)
private val HpRed     = Color(0xFFE53935)
private val HpGreen   = Color(0xFF43A047)
private val ShieldCol = Color(0xFF29B6F6)

@Composable
fun GameScreen(vm: GameViewModel) {
    val state by vm.gameState.collectAsState()

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val W = constraints.maxWidth.toFloat()
        val H = constraints.maxHeight.toFloat()

        LaunchedEffect(W, H) { vm.init(W, H) }

        when (state.phase) {
            GamePhase.PLAYING, GamePhase.BOSS_FIGHT -> {
                GameCanvas(state, W, H)
                HUD(state)
                Controls(vm)
            }
            GamePhase.UPGRADE_SHOP -> UpgradeShop(state, vm)
            GamePhase.GAME_OVER    -> GameOverScreen(vm)
            GamePhase.WIN          -> WinScreen(state, vm)
        }
    }
}

// ── Game Canvas ───────────────────────────────────────────
@Composable
fun GameCanvas(state: GameState, W: Float, H: Float) {
    val tick = state.tick
    Canvas(Modifier.fillMaxSize()) {
        val cam = state.cameraX

        // Sky gradient
        drawRect(Brush.verticalGradient(listOf(SkyTop, SkyBot)))

        // Clouds (parallax)
        drawClouds(cam * 0.3f, W, H)

        // Platforms
        for (p in state.platforms) {
            val sx = p.x - cam
            if (sx > -p.width && sx < W + p.width) {
                if (p.isGround) {
                    drawRect(GroundDark, Offset(sx, p.y), Size(p.width, p.height + 200f))
                    drawRect(Ground, Offset(sx, p.y), Size(p.width, 16f))
                } else {
                    drawRoundRect(PlatformT, Offset(sx, p.y), Size(p.width, p.height), CornerRadius(6f))
                    drawRoundRect(Platform, Offset(sx, p.y + 6f), Size(p.width, p.height - 6f), CornerRadius(4f))
                }
            }
        }

        // Power-ups
        for (pu in state.powerUps.filter { !it.collected }) {
            val sx = pu.x - cam
            if (sx > -50f && sx < W + 50f) drawPowerUp(pu, sx, tick)
        }

        // Projectiles
        for (proj in state.projectiles.filter { it.isActive }) {
            val sx = proj.x - cam
            drawCircle(Color(0xFFFF6F00), 10f, Offset(sx + 8f, proj.y + 8f))
            drawCircle(Color(0xFFFFEB3B), 6f, Offset(sx + 8f, proj.y + 8f))
        }

        // Enemies
        for (e in state.enemies.filter { it.isAlive }) {
            val sx = e.x - cam
            if (sx > -100f && sx < W + 100f) drawEnemy(e, sx, tick)
        }

        // Player
        drawPlayer(state.player, state.player.x - cam, tick)
    }
}

fun DrawScope.drawClouds(offsetX: Float, W: Float, H: Float) {
    val clouds = listOf(100f to 80f, 400f to 50f, 700f to 100f, 1000f to 60f,
        1300f to 90f, 1600f to 55f)
    for ((cx, cy) in clouds) {
        val x = ((cx - offsetX % 1800f + 1800f) % 1800f)
        drawCircle(Color.White.copy(alpha = 0.9f), 45f, Offset(x, cy))
        drawCircle(Color.White.copy(alpha = 0.9f), 35f, Offset(x - 35f, cy + 10f))
        drawCircle(Color.White.copy(alpha = 0.9f), 35f, Offset(x + 35f, cy + 10f))
    }
}

fun DrawScope.drawPlayer(p: Player, sx: Float, tick: Int) {
    val alpha = if (p.isInvincible && tick % 6 < 3) 0.4f else 1f
    val flip = p.direction == Direction.LEFT

    // Shield aura
    if (p.hasShield) {
        drawCircle(ShieldCol.copy(alpha = 0.3f), 40f, Offset(sx + p.width / 2, p.y + p.height / 2))
        drawCircle(ShieldCol.copy(alpha = 0.15f), 50f, Offset(sx + p.width / 2, p.y + p.height / 2))
    }

    // Body
    drawRoundRect(PlayerCol.copy(alpha = alpha), Offset(sx + 8f, p.y + 20f),
        Size(32f, 40f), CornerRadius(6f))

    // Head
    drawCircle(Color(0xFFFFCC80).copy(alpha = alpha), 18f, Offset(sx + p.width / 2, p.y + 16f))

    // Eyes
    val eyeX = if (flip) sx + 14f else sx + 26f
    drawCircle(Color.Black.copy(alpha = alpha), 4f, Offset(eyeX, p.y + 14f))

    // Sword
    if (p.isAttacking) {
        val swordX = if (flip) sx - 30f else sx + p.width
        drawRoundRect(SwordCol.copy(alpha = alpha), Offset(swordX, p.y + 20f),
            Size(36f, 8f), CornerRadius(3f))
        drawRoundRect(Color(0xFFBDBDBD).copy(alpha = alpha), Offset(swordX + 4f, p.y + 16f),
            Size(8f, 16f), CornerRadius(2f))
    }

    // Legs (animated)
    val legOffset = if (p.vx != 0f) sin(tick * 0.3f) * 6f else 0f
    drawRoundRect(Color(0xFF0D47A1).copy(alpha = alpha),
        Offset(sx + 10f, p.y + 56f + legOffset), Size(12f, 16f), CornerRadius(4f))
    drawRoundRect(Color(0xFF0D47A1).copy(alpha = alpha),
        Offset(sx + 26f, p.y + 56f - legOffset), Size(12f, 16f), CornerRadius(4f))
}

fun DrawScope.drawEnemy(e: Enemy, sx: Float, tick: Int) {
    when (e.type) {
        EnemyType.SLIME -> {
            val bounce = sin(tick * 0.15f) * 4f
            // Body
            drawOval(SlimeCol, Offset(sx + 4f, e.y + 10f + bounce), Size(40f, 32f))
            drawOval(Color(0xFF81C784), Offset(sx + 8f, e.y + 6f + bounce), Size(32f, 28f))
            // Eyes
            drawCircle(Color.White, 6f, Offset(sx + 16f, e.y + 16f + bounce))
            drawCircle(Color.White, 6f, Offset(sx + 30f, e.y + 16f + bounce))
            drawCircle(Color.Black, 3f, Offset(sx + 16f, e.y + 17f + bounce))
            drawCircle(Color.Black, 3f, Offset(sx + 30f, e.y + 17f + bounce))
        }
        EnemyType.BAT -> {
            val wingFlap = sin(tick * 0.4f) * 12f
            // Wings
            drawOval(BatCol, Offset(sx - 16f, e.y + wingFlap), Size(30f, 16f))
            drawOval(BatCol, Offset(sx + e.width - 14f, e.y - wingFlap), Size(30f, 16f))
            // Body
            drawOval(Color(0xFF9C27B0), Offset(sx + 8f, e.y + 8f), Size(32f, 28f))
            // Eyes
            drawCircle(Color(0xFFFF1744), 5f, Offset(sx + 16f, e.y + 18f))
            drawCircle(Color(0xFFFF1744), 5f, Offset(sx + 30f, e.y + 18f))
        }
        EnemyType.BOSS -> {
            val pulse = sin(tick * 0.1f) * 4f
            // Glow
            drawCircle(BossCol.copy(alpha = 0.2f), 70f + pulse,
                Offset(sx + e.width / 2, e.y + e.height / 2))
            // Body
            drawRoundRect(BossCol, Offset(sx, e.y), Size(e.width, e.height), CornerRadius(12f))
            drawRoundRect(Color(0xFFE53935), Offset(sx + 6f, e.y + 6f),
                Size(e.width - 12f, e.height - 12f), CornerRadius(8f))
            // Eyes
            drawCircle(Color(0xFFFFEB3B), 14f, Offset(sx + 28f, e.y + 30f))
            drawCircle(Color(0xFFFFEB3B), 14f, Offset(sx + 68f, e.y + 30f))
            drawCircle(Color.Black, 7f, Offset(sx + 28f, e.y + 30f))
            drawCircle(Color.Black, 7f, Offset(sx + 68f, e.y + 30f))
            // Horns
            drawLine(Color(0xFF4A148C), Offset(sx + 20f, e.y), Offset(sx + 10f, e.y - 24f), 8f)
            drawLine(Color(0xFF4A148C), Offset(sx + 76f, e.y), Offset(sx + 86f, e.y - 24f), 8f)
            // Boss health bar
            val bossHpWidth = (e.health.toFloat() / e.maxHealth) * e.width
            drawRoundRect(Color.DarkGray, Offset(sx, e.y - 16f), Size(e.width, 10f), CornerRadius(4f))
            drawRoundRect(HpRed, Offset(sx, e.y - 16f), Size(bossHpWidth, 10f), CornerRadius(4f))
        }
    }
}

fun DrawScope.drawPowerUp(pu: PowerUp, sx: Float, tick: Int) {
    val bob = sin(tick * 0.1f) * 4f
    val color = when (pu.type) {
        PowerUpType.HEALTH     -> Color(0xFFEF5350)
        PowerUpType.SPEED      -> Color(0xFFFFD740)
        PowerUpType.SHIELD     -> ShieldCol
        PowerUpType.EXTRA_LIFE -> Color(0xFFAB47BC)
    }
    // Glow
    drawCircle(color.copy(alpha = 0.3f), 24f, Offset(sx + 16f, pu.y + 16f + bob))
    drawRoundRect(color, Offset(sx, pu.y + bob), Size(32f, 32f), CornerRadius(8f))

    // Icon hint
    val icon = when (pu.type) {
        PowerUpType.HEALTH     -> Color.White
        PowerUpType.SPEED      -> Color.White
        PowerUpType.SHIELD     -> Color.White
        PowerUpType.EXTRA_LIFE -> Color.White
    }
    drawCircle(icon.copy(alpha = 0.8f), 8f, Offset(sx + 16f, pu.y + 16f + bob))
}

// ── HUD ───────────────────────────────────────────────────
@Composable
fun HUD(state: GameState) {
    val p = state.player
    Column(
        Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            // Health
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(p.maxHealth) { i ->
                    Text(if (i < p.health) "❤️" else "🖤", fontSize = 18.sp)
                }
            }
            // Score + Coins
            Column(horizontalAlignment = Alignment.End) {
                Text("⭐ ${p.score}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("🪙 ${p.coins}", color = CoinCol, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(p.lives) { Text("🔴", fontSize = 14.sp) }
            if (p.hasShield) Text("🛡️", fontSize = 14.sp)
            if (p.speedBoostTimer > 0) Text("⚡", fontSize = 14.sp)
        }
        if (state.phase == GamePhase.BOSS_FIGHT) {
            Text("⚠️ BOSS FIGHT!", color = Color(0xFFFF1744),
                fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}

// ── Touch Controls ────────────────────────────────────────
@Composable
fun Controls(vm: GameViewModel) {
    Box(Modifier.fillMaxSize()) {
        // Left / Right buttons
        Row(
            Modifier.align(Alignment.BottomStart).padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GameButton("◀", Color(0x99000000)) { vm.onLeftDown() }
            GameButton("▶", Color(0x99000000)) { vm.onRightDown() }
        }
        // Jump / Attack buttons
        Row(
            Modifier.align(Alignment.BottomEnd).padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GameButton("⚔️", Color(0x99CC0000)) { vm.onAttackDown() }
            GameButton("🔼", Color(0x9900AA00)) { vm.onJumpDown() }
        }
    }
}

@Composable
fun GameButton(label: String, color: Color, onPress: () -> Unit) {
    Box(
        Modifier
            .size(70.dp)
            .background(color, RoundedCornerShape(50))
            .pointerInput(Unit) {
                detectTapGestures(onPress = { onPress() })
            },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 26.sp, color = Color.White)
    }
}

// ── Upgrade Shop ──────────────────────────────────────────
@Composable
fun UpgradeShop(state: GameState, vm: GameViewModel) {
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1A237E), Color(0xFF283593)))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Text("🏆 BOSS DEFEATED!", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFD700))
            Text("🪙 Coins: ${state.player.coins}", fontSize = 20.sp, color = CoinCol)
            Text("Choose an Upgrade", fontSize = 18.sp, color = Color.White)
            Spacer(Modifier.height(8.dp))

            for (upgrade in AVAILABLE_UPGRADES) {
                val canAfford = state.player.coins >= upgrade.cost
                val purchased = upgrade.type in state.purchasedUpgrades
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (purchased) Color(0xFF1B5E20)
                        else if (canAfford) Color(0xFF0D47A1) else Color(0xFF37474F)
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(upgrade.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(upgrade.description, color = Color(0xFFB0BEC5), fontSize = 13.sp)
                        }
                        if (!purchased) {
                            Button(
                                onClick = { vm.buyUpgrade(upgrade) },
                                enabled = canAfford,
                                colors = ButtonDefaults.buttonColors(containerColor = CoinCol)
                            ) {
                                Text("${upgrade.cost}🪙", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text("✅", fontSize = 22.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { vm.buyUpgrade(Upgrade("Skip", "", 0, UpgradeType.EXTRA_LIFE).copy(cost = 0))
                    // just advance to win
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37474F))
            ) { Text("Skip →", color = Color.White) }
        }
    }
}

// ── Game Over ─────────────────────────────────────────────
@Composable
fun GameOverScreen(vm: GameViewModel) {
    Box(
        Modifier.fillMaxSize().background(Color(0xDD000000)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text("💀 GAME OVER", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = HpRed)
            Button(onClick = { vm.restart() },
                colors = ButtonDefaults.buttonColors(containerColor = HpGreen)) {
                Text("▶ Try Again", fontSize = 18.sp, color = Color.White)
            }
        }
    }
}

// ── Win Screen ────────────────────────────────────────────
@Composable
fun WinScreen(state: GameState, vm: GameViewModel) {
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1B5E20), Color(0xFF2E7D32)))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("🎉 YOU WIN!", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFFFD700))
            Text("Score: ${state.player.score}", fontSize = 24.sp, color = Color.White)
            Text("Coins earned: ${state.player.coins}", fontSize = 18.sp, color = CoinCol)
            Spacer(Modifier.height(8.dp))
            Button(onClick = { vm.restart() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD700))) {
                Text("🔄 Play Again", fontSize = 18.sp, color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
    }
}
