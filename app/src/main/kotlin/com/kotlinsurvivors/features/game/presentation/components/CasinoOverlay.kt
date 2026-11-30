package com.kotlinsurvivors.features.game.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kotlinsurvivors.R
import com.kotlinsurvivors.engine.CasinoCommand
import com.kotlinsurvivors.engine.CasinoResult
import com.kotlinsurvivors.engine.CasinoRules
import com.kotlinsurvivors.engine.CasinoRules.Symbol
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.random.Random

private val CsPanel = Color(0xF0160D1C)
private val CsFrame = Color(0xFF0A0910)
private val CsGold = Color(0xFFFFD740)
private val CsCream = Color(0xFFF4F0E6)
private val CsDim = Color(0xFF8A8D99)
private val CsGood = Color(0xFF7CE04A)
private val CsBad = Color(0xFFE0605A)
private val CsRed = Color(0xFFB22230)
private val CsBlack = Color(0xFF1B191D)
private val CsGreen = Color(0xFF1E8A4A)

private const val REEL_STOPS_MS = 700L
private const val REEL_STEP_MS = 330L
private const val WHEEL_MS = 1600L
private const val FLICKER_MS = 70L

/**
 * The casino: a slot machine and a roulette with their odds written on the screen. The engine decides every game
 * the moment it is played; this screen only shows it spinning and, when it stops, tells the engine it has been
 * seen so that a chest that was won comes out. The coins on show wait for the result too, so nothing is given away.
 */
@Composable
fun CasinoOverlay(coins: Int, result: CasinoResult, onCommand: (CasinoCommand) -> Unit) {
    var tab by remember { mutableIntStateOf(1) }
    var settled by remember { mutableStateOf(true) }
    val reels = remember { androidx.compose.runtime.mutableStateListOf(0, 0, 0) }
    var wheel by remember { mutableIntStateOf(0) }

    LaunchedEffect(result.spin) {
        if (result.spin == 0) return@LaunchedEffect
        settled = false
        tab = result.game
        val random = Random(result.spin)
        var elapsed = 0L
        val total = if (result.game == 1) REEL_STOPS_MS + 2 * REEL_STEP_MS else WHEEL_MS
        while (elapsed < total) {
            if (result.game == 1) {
                reels[0] = if (elapsed < REEL_STOPS_MS) random.nextInt(Symbol.values().size) else result.reel1
                reels[1] = if (elapsed < REEL_STOPS_MS + REEL_STEP_MS) random.nextInt(Symbol.values().size) else result.reel2
                reels[2] = random.nextInt(Symbol.values().size)
            } else {
                wheel = random.nextInt(CasinoRules.POCKETS)
            }
            delay(FLICKER_MS)
            elapsed += FLICKER_MS
        }
        if (result.game == 1) { reels[0] = result.reel1; reels[1] = result.reel2; reels[2] = result.reel3 } else wheel = result.number
        settled = true
        onCommand(CasinoCommand.Shown)
    }

    val shownCoins = if (settled) coins else coins - (result.payout - result.bet)

    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xCC000000)).clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .background(CsPanel, RoundedCornerShape(4.dp))
                .border(3.dp, CsFrame, RoundedCornerShape(4.dp))
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.casino_title), color = CsGold, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                CasinoTab(stringResource(R.string.casino_slots), tab == 1, settled) { tab = 1 }
                CasinoTab(stringResource(R.string.casino_roulette), tab == 2, settled) { tab = 2 }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    PixelIcon("coin", 16.dp)
                    Text("$shownCoins", color = CsGold, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
                CasinoButton(stringResource(R.string.casino_leave), Color(0xFF3A1A22), true) { onCommand(CasinoCommand.Leave) }
            }
            if (tab == 1) CasinoSlots(shownCoins, settled, reels, result, onCommand) else CasinoRoulette(shownCoins, settled, wheel, result, onCommand)
            CasinoOutcome(settled, result, tab)
        }
    }
}

@Composable
private fun CasinoSlots(coins: Int, settled: Boolean, reels: List<Int>, result: CasinoResult, onCommand: (CasinoCommand) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (i in 0..2) CasinoReel(reels[i])
    }
    val can = settled && coins >= CasinoRules.SLOTS_BET
    CasinoButton(stringResource(R.string.casino_pull, CasinoRules.SLOTS_BET), if (can) Color(0xFF6A1A3A) else Color(0xFF2A2630), can) { onCommand(CasinoCommand.PullLever) }
    Text(
        stringResource(R.string.casino_slots_odds, Symbol.CHERRY.threeOfAKind, Symbol.LEMON.threeOfAKind, Symbol.BELL.threeOfAKind, Symbol.BAR.threeOfAKind, Symbol.SEVEN.threeOfAKind),
        color = CsDim, fontSize = 9.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center, modifier = Modifier.width(330.dp)
    )
    Text(
        stringResource(R.string.casino_slots_odds2, percent(CasinoRules.slotsWinChance()), percent(CasinoRules.slotsChestChance()), percent(CasinoRules.slotsCoinReturn())),
        color = CsDim, fontSize = 9.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center, modifier = Modifier.width(330.dp)
    )
}

@Composable
private fun CasinoRoulette(coins: Int, settled: Boolean, number: Int, result: CasinoResult, onCommand: (CasinoCommand) -> Unit) {
    val color = when (CasinoRules.colorOf(number)) { CasinoRules.Color.RED -> CsRed; CasinoRules.Color.BLACK -> CsBlack; CasinoRules.Color.GREEN -> CsGreen }
    Box(
        modifier = Modifier.size(84.dp).background(color, RoundedCornerShape(42.dp)).border(4.dp, CsGold, RoundedCornerShape(42.dp)),
        contentAlignment = Alignment.Center
    ) { Text("$number", color = CsCream, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace) }
    val can = settled && coins >= CasinoRules.ROULETTE_BET
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CasinoButton(stringResource(R.string.casino_spin_red, CasinoRules.ROULETTE_BET), if (can) CsRed else Color(0xFF2A2630), can) { onCommand(CasinoCommand.Spin(CasinoRules.Color.RED)) }
        CasinoButton(stringResource(R.string.casino_spin_black, CasinoRules.ROULETTE_BET), if (can) Color(0xFF34303C) else Color(0xFF2A2630), can) { onCommand(CasinoCommand.Spin(CasinoRules.Color.BLACK)) }
        CasinoButton(stringResource(R.string.casino_spin_green, CasinoRules.ROULETTE_BET), if (can) CsGreen else Color(0xFF2A2630), can) { onCommand(CasinoCommand.Spin(CasinoRules.Color.GREEN)) }
    }
    Text(
        stringResource(R.string.casino_roulette_odds, CasinoRules.pocketsFor(CasinoRules.Color.RED)),
        color = CsDim, fontSize = 9.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center, modifier = Modifier.width(330.dp)
    )
}

/** What the last game gave, once it has stopped. */
@Composable
private fun CasinoOutcome(settled: Boolean, result: CasinoResult, tab: Int) {
    val line: String
    val color: Color
    when {
        !settled || result.spin == 0 || result.game != tab -> { line = " "; color = CsDim }
        result.chest -> { line = stringResource(R.string.casino_chest); color = CsGold }
        result.payout > result.bet -> { line = stringResource(R.string.casino_won, result.payout); color = CsGood }
        result.payout == result.bet -> { line = stringResource(R.string.casino_refund, result.bet); color = CsCream }
        else -> { line = stringResource(R.string.casino_lost); color = CsBad }
    }
    Text(line, color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.height(20.dp))
}

@Composable
private fun CasinoTab(text: String, selected: Boolean, enabled: Boolean, onTap: () -> Unit) {
    Text(
        text, color = if (selected) CsGold else CsDim, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
        modifier = Modifier
            .background(if (selected) Color(0xFF2E2038) else Color(0xFF1C1624), RoundedCornerShape(3.dp))
            .border(2.dp, if (selected) CsGold else CsFrame, RoundedCornerShape(3.dp))
            .clickable(enabled = enabled, onClick = onTap)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

@Composable
private fun CasinoButton(text: String, fill: Color, enabled: Boolean, onTap: () -> Unit) {
    Text(
        text, color = if (enabled) CsCream else CsDim, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center,
        modifier = Modifier
            .background(fill, RoundedCornerShape(3.dp))
            .border(2.dp, CsFrame, RoundedCornerShape(3.dp))
            .clickable(enabled = enabled, onClick = onTap)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

private fun percent(v: Double): String = String.format(Locale.US, "%.1f", v * 100.0)

/** One reel: a dark window with the symbol drawn inside. */
@Composable
private fun CasinoReel(symbol: Int) {
    Canvas(
        modifier = Modifier.size(width = 64.dp, height = 72.dp)
            .background(Color(0xFF0F0A14), RoundedCornerShape(3.dp))
            .border(3.dp, CsGold, RoundedCornerShape(3.dp))
    ) { drawSymbol(Symbol.values()[symbol.coerceIn(0, Symbol.values().size - 1)], size) }
}

private fun DrawScope.drawSymbol(symbol: Symbol, box: Size) {
    val cx = box.width / 2f
    val cy = box.height / 2f
    val u = box.width / 10f
    when (symbol) {
        Symbol.CHERRY -> {
            drawLine(Color(0xFF3E8A3A), Offset(cx - 2 * u, cy + u), Offset(cx + u, cy - 3 * u), strokeWidth = u * 0.6f)
            drawLine(Color(0xFF3E8A3A), Offset(cx + 2 * u, cy + 1.5f * u), Offset(cx + u, cy - 3 * u), strokeWidth = u * 0.6f)
            drawCircle(Color(0xFFD02030), u * 1.9f, Offset(cx - 2 * u, cy + 1.5f * u))
            drawCircle(Color(0xFFD02030), u * 1.9f, Offset(cx + 2 * u, cy + 2f * u))
            drawCircle(Color(0xFFFF8088), u * 0.5f, Offset(cx - 2.6f * u, cy + 0.9f * u))
        }
        Symbol.LEMON -> {
            drawOval(Color(0xFFF2D230), Offset(cx - 3.5f * u, cy - 2.2f * u), Size(7f * u, 4.4f * u))
            drawOval(Color(0xFFFFF2A0), Offset(cx - 2f * u, cy - 1.6f * u), Size(2.2f * u, 1.2f * u))
        }
        Symbol.BELL -> {
            val p = Path().apply {
                moveTo(cx - 3f * u, cy + 2.5f * u); lineTo(cx - 2f * u, cy - 1.5f * u)
                lineTo(cx, cy - 3f * u); lineTo(cx + 2f * u, cy - 1.5f * u); lineTo(cx + 3f * u, cy + 2.5f * u); close()
            }
            drawPath(p, Color(0xFFE8B028))
            drawCircle(Color(0xFF8A5A10), u * 0.9f, Offset(cx, cy + 3f * u))
        }
        Symbol.BAR -> {
            drawRect(Color(0xFF1A1A22), Offset(cx - 4f * u, cy - 1.6f * u), Size(8f * u, 3.2f * u))
            drawRect(Color(0xFFF4F0E6), Offset(cx - 3.4f * u, cy - 1f * u), Size(6.8f * u, 0.5f * u))
            drawRect(Color(0xFFF4F0E6), Offset(cx - 3.4f * u, cy + 0.2f * u), Size(6.8f * u, 0.5f * u))
        }
        Symbol.SEVEN -> {
            val p = Path().apply {
                moveTo(cx - 3f * u, cy - 3.2f * u); lineTo(cx + 3f * u, cy - 3.2f * u); lineTo(cx + 3f * u, cy - 2f * u)
                lineTo(cx - 0.6f * u, cy + 3.4f * u); lineTo(cx - 2.2f * u, cy + 3.4f * u); lineTo(cx + 1.2f * u, cy - 1.6f * u)
                lineTo(cx - 3f * u, cy - 1.6f * u); close()
            }
            drawPath(p, Color(0xFFE02838))
        }
        Symbol.CHEST -> {
            drawRect(Color(0xFF8A5A2A), Offset(cx - 3.6f * u, cy - 1.2f * u), Size(7.2f * u, 4.2f * u))
            drawRect(Color(0xFFA8742E), Offset(cx - 3.6f * u, cy - 3.2f * u), Size(7.2f * u, 2.2f * u))
            drawRect(Color(0xFFFFD740), Offset(cx - 0.5f * u, cy - 3.2f * u), Size(1f * u, 6.2f * u))
            drawRect(Color(0xFFFFD740), Offset(cx - 3.6f * u, cy - 1.2f * u), Size(7.2f * u, 0.5f * u))
        }
    }
}
