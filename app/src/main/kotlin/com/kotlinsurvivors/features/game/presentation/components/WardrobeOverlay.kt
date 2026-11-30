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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kotlinsurvivors.R
import com.kotlinsurvivors.engine.Wardrobe
import com.kotlinsurvivors.engine.WardrobeCommand
import com.kotlinsurvivors.engine.rendering.SpriteAtlas

private val WdPanel = Color(0xF0141018)
private val WdFrame = Color(0xFF0A0910)
private val WdGold = Color(0xFFFFD740)
private val WdCream = Color(0xFFF4F0E6)
private val WdDim = Color(0xFF8A8D99)
private val WdGood = Color(0xFF7CE04A)

/** The colour shown on the chip of each hoodie. */
private val WdHoodSwatch = listOf(
    Color(0xFF1B191D), Color(0xFFB22230), Color(0xFF2C60CD), Color(0xFF7E3EBE),
    Color(0xFFDE7622), Color(0xFFB0B4C2), Color(0xFF1EA0A0), Color(0xFFE2609C)
)

private val WdHoodNames = listOf(
    R.string.wardrobe_hood_black, R.string.wardrobe_hood_crimson, R.string.wardrobe_hood_cobalt, R.string.wardrobe_hood_violet,
    R.string.wardrobe_hood_orange, R.string.wardrobe_hood_ash, R.string.wardrobe_hood_teal, R.string.wardrobe_hood_pink
)
private val WdHeadNames = listOf(R.string.wardrobe_none, R.string.wardrobe_cap, R.string.wardrobe_headphones)
private val WdFaceNames = listOf(R.string.wardrobe_none, R.string.wardrobe_sunglasses, R.string.wardrobe_mask)

/**
 * The fitting room of the clothes shop: the character as he looks now on the left, what the shop has on the
 * right. Tapping something he owns puts it on, tapping something he does not own buys it (when the coins are
 * enough) and puts it on. The game waits behind it.
 */
@Composable
fun WardrobeOverlay(
    coins: Int,
    hood: Int, head: Int, face: Int,
    ownedHoods: Int, ownedHeads: Int, ownedFaces: Int,
    atlas: SpriteAtlas?,
    shop: Wardrobe,
    onCommand: (WardrobeCommand) -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xCC000000)).clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .background(WdPanel, RoundedCornerShape(4.dp))
                .border(3.dp, WdFrame, RoundedCornerShape(4.dp))
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.wardrobe_title), color = WdGold, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                WardrobePreview(atlas, hood, head, face)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelIcon("coin", 16.dp)
                    Text("$coins", color = WdGold, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
                Text(
                    stringResource(R.string.wardrobe_leave), color = WdCream, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .background(Color(0xFF3A1A22), RoundedCornerShape(3.dp))
                        .border(2.dp, WdFrame, RoundedCornerShape(3.dp))
                        .clickable { onCommand(WardrobeCommand.Leave) }
                        .padding(horizontal = 22.dp, vertical = 8.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WardrobeSection(stringResource(R.string.wardrobe_hood)) {
                    for (i in 0 until Wardrobe.Slot.HOOD.count) WardrobeItem(
                        label = stringResource(WdHoodNames[i]), swatch = WdHoodSwatch[i], price = shop.price(Wardrobe.Slot.HOOD, i),
                        owned = (ownedHoods shr i) and 1 == 1, worn = hood == i, affordable = coins >= shop.price(Wardrobe.Slot.HOOD, i)
                    ) { act(onCommand, Wardrobe.Slot.HOOD, i, (ownedHoods shr i) and 1 == 1) }
                }
                WardrobeSection(stringResource(R.string.wardrobe_head)) {
                    for (i in 0 until Wardrobe.Slot.HEAD.count) WardrobeItem(
                        label = stringResource(WdHeadNames[i]), swatch = null, price = shop.price(Wardrobe.Slot.HEAD, i),
                        owned = (ownedHeads shr i) and 1 == 1, worn = head == i, affordable = coins >= shop.price(Wardrobe.Slot.HEAD, i)
                    ) { act(onCommand, Wardrobe.Slot.HEAD, i, (ownedHeads shr i) and 1 == 1) }
                }
                WardrobeSection(stringResource(R.string.wardrobe_face)) {
                    for (i in 0 until Wardrobe.Slot.FACE.count) WardrobeItem(
                        label = stringResource(WdFaceNames[i]), swatch = null, price = shop.price(Wardrobe.Slot.FACE, i),
                        owned = (ownedFaces shr i) and 1 == 1, worn = face == i, affordable = coins >= shop.price(Wardrobe.Slot.FACE, i)
                    ) { act(onCommand, Wardrobe.Slot.FACE, i, (ownedFaces shr i) and 1 == 1) }
                }
            }
        }
    }
}

private fun act(onCommand: (WardrobeCommand) -> Unit, slot: Wardrobe.Slot, index: Int, owned: Boolean) {
    onCommand(if (owned) WardrobeCommand.Wear(slot, index) else WardrobeCommand.Buy(slot, index))
}

@Composable
private fun WardrobeSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = WdDim, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

@Composable
private fun WardrobeItem(label: String, swatch: Color?, price: Int, owned: Boolean, worn: Boolean, affordable: Boolean, onTap: () -> Unit) {
    val border = if (worn) WdGood else WdFrame
    val usable = owned || affordable
    Column(
        modifier = Modifier
            .width(64.dp)
            .background(Color(0xFF211B2A), RoundedCornerShape(3.dp))
            .border(2.dp, border, RoundedCornerShape(3.dp))
            .clickable(enabled = usable, onClick = onTap)
            .padding(vertical = 6.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(Modifier.size(22.dp).background(swatch ?: Color(0xFF2E3242), RoundedCornerShape(2.dp)).border(2.dp, WdFrame, RoundedCornerShape(2.dp)))
        Text(label, color = if (usable) WdCream else WdDim, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1)
        val line = when {
            worn  -> stringResource(R.string.wardrobe_worn)
            owned -> stringResource(R.string.wardrobe_owned)
            else  -> "$price"
        }
        Text(line, color = when { worn -> WdGood; owned -> WdDim; affordable -> WdGold; else -> Color(0xFFB04A50) }, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

/** The character on the standing frame facing the viewer, with the hoodie and the pieces he wears now. */
@Composable
private fun WardrobePreview(atlas: SpriteAtlas?, hood: Int, head: Int, face: Int) {
    val sheets = remember(atlas) { atlas?.let { a -> a.hoods.map { it.asImageBitmap() } } }
    val gear = remember(atlas) { atlas?.gear?.asImageBitmap() }
    Canvas(modifier = Modifier.width(104.dp).height(136.dp).background(Color(0xFF1C2230), RoundedCornerShape(3.dp)).border(2.dp, WdFrame, RoundedCornerShape(3.dp))) {
        if (atlas == null || sheets == null) return@Canvas
        val cw = atlas.playerCellW
        val ch = atlas.playerCellH
        val scale = (size.height * 0.92f / ch).toInt().coerceAtLeast(1)
        val w = cw * scale
        val h = ch * scale
        val at = IntOffset(((size.width - w) / 2f).toInt(), ((size.height - h) / 2f).toInt())
        drawCellOf(sheets[hood.coerceIn(0, sheets.size - 1)], 0, cw, ch, at, w, h)
        if (gear != null) {
            if (face == 1) drawCellOf(gear, SpriteAtlas.gearColumn(SpriteAtlas.GEAR_SUNGLASSES), cw, ch, at, w, h)
            if (face == 2) drawCellOf(gear, SpriteAtlas.gearColumn(SpriteAtlas.GEAR_MASK), cw, ch, at, w, h)
            if (head == 1) drawCellOf(gear, SpriteAtlas.gearColumn(SpriteAtlas.GEAR_CAP), cw, ch, at, w, h)
            if (head == 2) drawCellOf(gear, SpriteAtlas.gearColumn(SpriteAtlas.GEAR_HEADPHONES), cw, ch, at, w, h)
        }
    }
}

private fun DrawScope.drawCellOf(sheet: ImageBitmap, column: Int, cw: Int, ch: Int, at: IntOffset, w: Int, h: Int) {
    drawImage(
        image = sheet,
        srcOffset = IntOffset(column * cw, 0),
        srcSize = IntSize(cw, ch),
        dstOffset = at,
        dstSize = IntSize(w, h),
        filterQuality = FilterQuality.None
    )
}
