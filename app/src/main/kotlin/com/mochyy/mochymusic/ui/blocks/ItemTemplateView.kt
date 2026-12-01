// chassis (row 3b): one item drawn from a look's template, with the player's own blocks.
// The template is parsed by the player's parser, so a designer writes the same JSON as for the
// player. This painter is the light one for lists: it reads the item (not the playing song), and in
// long lists draws glass and moving blocks simpler, unless the template is marked "hero".

package com.mochyy.mochymusic.ui.blocks

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.module.Item
import com.mochyy.mochymusic.modules.skin.ButtonKind
import com.mochyy.mochymusic.modules.skin.CoverShape
import com.mochyy.mochymusic.modules.skin.GradientKind
import com.mochyy.mochymusic.modules.skin.ModuleSkin
import com.mochyy.mochymusic.modules.skin.ShapeKind
import com.mochyy.mochymusic.modules.skin.SkinBlock
import com.mochyy.mochymusic.modules.skin.SkinColor
import com.mochyy.mochymusic.modules.skin.SkinTarget
import com.mochyy.mochymusic.modules.skin.SkinTemplate
import com.mochyy.mochymusic.modules.skin.SkinText
import com.mochyy.mochymusic.modules.skin.StackAlign
import com.mochyy.mochymusic.modules.skin.skinColor
import com.mochyy.mochymusic.ui.player.styles.textAlign

/** what one drawn item can do: a tap opens or plays it, the heart saves it, the dots open its menu */
class ItemActions(val tap: () -> Unit, val menu: () -> Unit, val save: () -> Unit)

/** what a template's blocks read for one item */
private class ItemScope(
    val item: Item,
    val cover: String?,
    val number: Int,
    val skin: ModuleSkin,
    val values: Map<String, String>,
    val actions: ItemActions,
    /** full effects (a hero template); false draws glass, blur and motion simpler for long lists */
    val full: Boolean,
    val ink: Color,
    val inkSoft: Color,
    val accent: Color,
    val chip: Color,
)

/** one item from a template; the whole item is the tap target, a long press opens its menu */
@Composable
fun ItemTemplateView(
    template: SkinTemplate,
    item: Item,
    cover: String?,
    number: Int,
    skin: ModuleSkin,
    values: Map<String, String>,
    actions: ItemActions,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val scope = ItemScope(
        item = item, cover = cover, number = number, skin = skin, values = values, actions = actions,
        full = template.hero,
        ink = scheme.onSurface, inkSoft = scheme.onSurfaceVariant, accent = scheme.primary, chip = scheme.surfaceVariant,
    )
    Column(
        modifier = modifier.then(if (template.width != null) Modifier.width(template.width) else Modifier),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        template.blocks.forEach { TemplateBlock(it, scope, Modifier, inRow = false) }
    }
}

private fun ItemScope.color(color: SkinColor): Color = when (color) {
    is SkinColor.Fixed -> color.color
    SkinColor.Ink -> ink
    SkinColor.InkSoft, SkinColor.Remaining -> inkSoft
    SkinColor.Played, SkinColor.Accent, SkinColor.Cover -> accent
    SkinColor.Chip -> chip
    // a setting can't point at another setting, so this never loops
    is SkinColor.Setting -> skinColor(values[color.key])?.takeIf { it !is SkinColor.Setting }?.let { color(it) } ?: color(color.fallback)
}

/** {title}, {subtitle}, {duration}, {kind}, {number} and the module's {$setting} values */
private fun ItemScope.fill(text: String): String {
    var out = text
        .replace("{title}", item.title, ignoreCase = true)
        .replace("{subtitle}", item.subtitle.orEmpty(), ignoreCase = true)
        .replace("{artist}", item.subtitle.orEmpty(), ignoreCase = true)
        .replace("{duration}", item.durationMs?.let(::clock).orEmpty(), ignoreCase = true)
        .replace("{kind}", item.kind, ignoreCase = true)
        .replace("{number}", number.toString(), ignoreCase = true)
    if ("{$" in out) out = SettingField.replace(out) { values[it.groupValues[1]].orEmpty() }
    return out
}

private val SettingField = Regex("""\{\$([A-Za-z0-9_.-]{1,40})\}""")

private fun clock(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

@Composable
private fun TemplateBlock(block: SkinBlock, scope: ItemScope, modifier: Modifier, inRow: Boolean) {
    when (block) {
        is SkinBlock.Styled -> {
            if (block.condition?.holdsFor(scope.values) == false) return
            var styled = modifier
                .offset(block.x, block.y)
                .alpha(block.opacity.coerceIn(0f, 1f))
            if (block.rotate != 0f) styled = styled.rotate(block.rotate)
            if (block.scale != 1f) styled = styled.scale(block.scale)
            // a blur costs a layer per row, so only a hero template keeps it
            if (scope.full && block.blur > 0f) styled = styled.blur(block.blur.dp)
            TemplateBlock(block.inner, scope, styled, inRow)
        }
        is SkinBlock.Title -> ItemText(scope.item.title, block.text, scope, modifier, inRow)
        is SkinBlock.Artist, is SkinBlock.Album -> {
            val text = if (block is SkinBlock.Artist) block.text else (block as SkinBlock.Album).text
            scope.item.subtitle?.takeIf { it.isNotBlank() }?.let { ItemText(it, text, scope, modifier, inRow) }
        }
        is SkinBlock.Label -> ItemText(scope.fill(block.value), block.text, scope, modifier, inRow)
        is SkinBlock.Time -> scope.item.durationMs?.let { ItemText(clock(it), block.text, scope, modifier, inRow) }
        is SkinBlock.Cover -> ItemCover(block, scope, modifier)
        is SkinBlock.Picture -> {
            val image = if (block.image.equals("{cover}", ignoreCase = true)) scope.cover else scope.skin.resolve(block.image)
            AsyncImage(
                model = image,
                contentDescription = null,
                contentScale = if (block.fit) ContentScale.Fit else ContentScale.Crop,
                colorFilter = block.tint?.let { ColorFilter.tint(scope.color(it)) },
                modifier = modifier
                    .then(if (block.width != null) Modifier.width(block.width) else Modifier.fillMaxWidth())
                    .height(block.height)
                    .clip(RoundedCornerShape(block.corner)),
            )
        }
        is SkinBlock.Shape -> {
            val shape: Shape = when (block.kind) {
                ShapeKind.Circle -> CircleShape
                ShapeKind.Pill -> RoundedCornerShape(50)
                ShapeKind.Line, ShapeKind.Rect -> RoundedCornerShape(block.corner)
            }
            val colors = block.colors.map { scope.color(it) }
            Box(
                modifier
                    .then(if (block.width != null) Modifier.width(block.width) else Modifier.fillMaxWidth())
                    .height(block.height)
                    .then(
                        if (block.stroke != null) Modifier.border(block.stroke, colors.firstOrNull() ?: scope.chip, shape)
                        else Modifier.background(brush(colors, GradientKind.Horizontal), shape),
                    ),
            )
        }
        is SkinBlock.Button -> ItemButton(block, scope, modifier)
        is SkinBlock.Box -> ItemBox(block, scope, modifier)
        is SkinBlock.Row -> Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(block.gap),
            verticalAlignment = Alignment.CenterVertically,
        ) { block.blocks.forEach { child -> RowChild(child, scope) } }
        is SkinBlock.Column -> Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(block.gap)) {
            block.blocks.forEach { child -> ColumnChild(child, scope) }
        }
        is SkinBlock.Stack -> Box(
            modifier = modifier.fillMaxWidth().then(if (block.height != null) Modifier.height(block.height) else Modifier),
            contentAlignment = when (block.align) {
                StackAlign.Center -> Alignment.Center
                StackAlign.Top -> Alignment.TopCenter
                StackAlign.Bottom -> Alignment.BottomCenter
                StackAlign.Start -> Alignment.CenterStart
                StackAlign.End -> Alignment.CenterEnd
            },
        ) { block.blocks.forEach { child -> TemplateBlock(child, scope, Modifier, inRow = false) } }
        is SkinBlock.Space -> if (!block.grow) Spacer(modifier.size(block.size))
        // the player's live blocks (progress, lyrics, controls, queue, visualizer, shaders) have no
        // meaning for one item in a list, so a template leaves them out
        else -> Unit
    }
}

// a space that grows takes the room left in a row; anything else hugs itself
@Composable
private fun androidx.compose.foundation.layout.RowScope.RowChild(child: SkinBlock, scope: ItemScope) {
    val inner = (child as? SkinBlock.Styled)?.inner ?: child
    when {
        inner is SkinBlock.Space && inner.grow -> Spacer(Modifier.weight(1f))
        inner is SkinBlock.Column || inner is SkinBlock.Title || inner is SkinBlock.Label || inner is SkinBlock.Artist || inner is SkinBlock.Album ->
            TemplateBlock(child, scope, Modifier.weight(1f), inRow = true)
        else -> TemplateBlock(child, scope, Modifier, inRow = true)
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.ColumnChild(child: SkinBlock, scope: ItemScope) {
    val inner = (child as? SkinBlock.Styled)?.inner ?: child
    if (inner is SkinBlock.Space && inner.grow) Spacer(Modifier.weight(1f)) else TemplateBlock(child, scope, Modifier, inRow = false)
}

@Composable
private fun ItemText(value: String, text: SkinText, scope: ItemScope, modifier: Modifier, inRow: Boolean) {
    if (value.isEmpty()) return
    Text(
        text = if (text.upper) value.uppercase() else value,
        color = scope.color(text.color),
        fontSize = text.size,
        fontWeight = text.weight,
        maxLines = text.lines,
        overflow = TextOverflow.Ellipsis,
        textAlign = text.align?.textAlign,
        letterSpacing = if (text.spacing != 0f) text.spacing.em else TextUnit.Unspecified,
        modifier = modifier.then(if (inRow || text.wrap) Modifier else Modifier.fillMaxWidth()),
    )
}

@Composable
private fun ItemCover(block: SkinBlock.Cover, scope: ItemScope, modifier: Modifier) {
    val shape: Shape = when (block.shape) {
        CoverShape.Circle -> CircleShape
        CoverShape.Square -> RectangleShape
        CoverShape.Rounded -> RoundedCornerShape(block.corner)
    }
    // in a line, a cover without a width is a small square; in a card it fills the card's width
    val sized = when {
        block.width != null -> Modifier.width(block.width).then(if (block.height != null) Modifier.height(block.height) else Modifier.aspectRatio(block.aspect))
        block.height != null -> Modifier.height(block.height).aspectRatio(block.aspect)
        else -> Modifier.fillMaxWidth(block.size).aspectRatio(block.aspect)
    }
    AsyncImage(
        model = scope.cover,
        contentDescription = null,
        contentScale = if (block.fit) ContentScale.Fit else ContentScale.Crop,
        modifier = modifier
            .then(sized)
            .then(if (block.shadow && scope.full) Modifier.shadow(8.dp, shape) else Modifier)
            .clip(shape)
            .background(scope.chip),
    )
}

@Composable
private fun ItemButton(block: SkinBlock.Button, scope: ItemScope, modifier: Modifier) {
    // a template's buttons are the player's own kinds, read for an item: like saves it, menu opens its
    // menu, anything else opens or plays it
    val kind = (block.target as? SkinTarget.Control)?.kind
    val (icon, action) = when (kind) {
        ButtonKind.Like -> (if (scope.item.saved == true) R.drawable.favorite else R.drawable.favorite_border) to scope.actions.save
        ButtonKind.Menu, ButtonKind.OtherMenu -> R.drawable.more_vert to scope.actions.menu
        else -> R.drawable.play to scope.actions.tap
    }
    val tint = block.color?.let { scope.color(it) } ?: scope.ink
    val size = block.size.coerceAtMost(56.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .then(if (block.fill != null) Modifier.background(scope.color(block.fill)) else Modifier)
            .clickable(onClick = action),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(icon), contentDescription = null, colorFilter = ColorFilter.tint(tint), modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
private fun ItemBox(block: SkinBlock.Box, scope: ItemScope, modifier: Modifier) {
    val shape = RoundedCornerShape(block.corner)
    val colors = block.fill.map { scope.color(it) }
    // glass costs a captured backdrop per row; a long list draws it as a soft see-through fill instead
    val fill = when {
        colors.isNotEmpty() -> brush(colors, block.gradient)
        block.glass != null -> Brush.linearGradient(listOf(scope.chip.copy(alpha = 0.55f), scope.chip.copy(alpha = 0.55f)))
        else -> null
    }
    val boxModifier = modifier
        .then(if (block.width != null) Modifier.width(block.width) else Modifier.fillMaxWidth())
        .then(if (block.height != null) Modifier.height(block.height) else Modifier)
        .then(if (block.shadow && scope.full) Modifier.shadow(10.dp, shape) else Modifier)
        .clip(shape)
        .then(if (fill != null) Modifier.background(fill) else Modifier)
        .then(if (block.stroke != null) Modifier.border(block.stroke, scope.color(block.strokeColor), shape) else Modifier)
        .padding(block.padding)
    if (block.row) {
        Row(boxModifier, horizontalArrangement = Arrangement.spacedBy(block.gap), verticalAlignment = Alignment.CenterVertically) {
            block.blocks.forEach { RowChild(it, scope) }
        }
    } else {
        Column(boxModifier, verticalArrangement = Arrangement.spacedBy(block.gap)) {
            block.blocks.forEach { ColumnChild(it, scope) }
        }
    }
}

private fun brush(colors: List<Color>, gradient: GradientKind): Brush {
    val list = if (colors.size == 1) listOf(colors[0], colors[0]) else colors
    return when (gradient) {
        GradientKind.Horizontal -> Brush.horizontalGradient(list)
        GradientKind.Radial -> Brush.radialGradient(list)
        GradientKind.Diagonal -> Brush.linearGradient(list)
        GradientKind.Vertical -> Brush.verticalGradient(list)
    }
}
