/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.animation.ValueAnimator
import android.content.res.Resources
import android.service.quicksettings.Tile
import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.systemui.animation.Expandable
import com.android.systemui.brightness.domain.model.GammaBrightness
import com.android.systemui.brightness.ui.viewmodel.BrightnessSliderViewModel
import com.android.systemui.brightness.ui.viewmodel.Drag
import com.android.systemui.qs.footer.ui.viewmodel.FooterActionsButtonViewModel
import com.android.systemui.qs.panels.ui.compose.TileListener
import com.android.systemui.qs.panels.ui.compose.infinitegrid.SmallTileContent
import com.android.systemui.qs.panels.ui.compose.infinitegrid.getTileIcon
import com.android.systemui.qs.panels.ui.viewmodel.QuickQuickSettingsViewModel
import com.android.systemui.qs.panels.ui.viewmodel.TileViewModel
import com.android.systemui.qs.panels.ui.viewmodel.toIconProvider
import com.android.systemui.qs.panels.ui.viewmodel.toUiState
import com.android.systemui.qs.pipeline.shared.TileSpec
import com.android.systemui.res.R
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.cobogos.brise.resources.R as BriseR

private const val COLUMNS = 4

/**
 * The top of the Action Center: the date, the Quick Controls, the brightness. The arrow shows the
 * controls beyond the first row, on the same screen.
 */
@Composable
fun ActionCenterControls(
    controls: QuickQuickSettingsViewModel,
    brightness: BrightnessSliderViewModel,
    visible: () -> Boolean,
    settings: Flow<FooterActionsButtonViewModel?>,
    media: @Composable () -> Unit,
) {
    val openSettings by settings.collectAsStateWithLifecycle(null)
    // It opens with one row, however it was left.
    val open = visible()
    LaunchedEffect(open) { if (!open) controls.showsAll = false }

    Column(verticalArrangement = Arrangement.spacedBy(dimensionResource(BriseR.dimen.brise_space_4))) {
        Header(open, controls.showsAll) { controls.showsAll = !controls.showsAll }
        QuickControls(controls)
        Brightness(brightness) { openSettings?.onClick?.invoke(Expandable(mutableSetOf())) }
        media()
    }
    TileListener(controls.tileViewModels.map { it.tile }, visible)
}

@Composable
private fun Header(visible: Boolean, expanded: Boolean, onExpand: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    // Read again each time the Action Center opens.
    val date =
        remember(visible, locale) {
            DateFormat.format(DateFormat.getBestDateTimePattern(locale, "EEEEMMMMd"), Date())
                .toString()
                .uppercase(locale)
        }
    val turn by animateFloatAsState(if (expanded) 180f else 0f, flip(), label = "arrow")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            date,
            Modifier.weight(1f),
            color = Brise.textPrimary,
            style = Brise.type(BriseR.style.Brise_Type_Overline),
        )
        IconAction(
            BriseR.drawable.brise_icon_down,
            stringResource(
                if (expanded) R.string.accessibility_quick_settings_collapse
                else R.string.accessibility_quick_settings_expand
            ),
            onExpand,
            Modifier.graphicsLayer { rotationZ = turn },
        )
    }
}

@Composable
private fun IconAction(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        Modifier.size(dimensionResource(BriseR.dimen.brise_size_touch_target))
            .clip(RoundedCornerShape(dimensionResource(BriseR.dimen.brise_radius_control)))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            modifier = modifier.size(dimensionResource(BriseR.dimen.brise_size_icon)),
            tint = Brise.textPrimary,
        )
    }
}

/** Small Tiles, four to a row. Holding one and dragging it changes the order, as on the Tile Grid. */
@Composable
private fun QuickControls(viewModel: QuickQuickSettingsViewModel) {
    val tiles = viewModel.tileViewModels.map { it.tile }
    val specs = tiles.map { it.spec }
    var order by remember(specs) { mutableStateOf(specs) }
    var held by remember { mutableStateOf<TileSpec?>(null) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var step by remember { mutableFloatStateOf(1f) }
    val gap = dimensionResource(BriseR.dimen.brise_tile_gap)
    val perspective = dimensionResource(BriseR.dimen.brise_motion_turnstile_perspective)
    val angle = Brise.number(BriseR.dimen.brise_motion_turnstile_angle)
    val rowsShown by animateFloatAsState(((tiles.size + COLUMNS - 1) / COLUMNS).toFloat(), flip(), label = "rows")
    val receded = remember { mutableStateOf(1f) }.also { it.value = if (held == null) 1f else RECEDED }

    val slots =
        tiles.map { tile ->
            key(tile.spec) {
                val slot = order.indexOf(tile.spec).coerceAtLeast(0)
                val column = animateFloatAsState((slot % COLUMNS).toFloat(), flip(), label = "column")
                val row = animateFloatAsState((slot / COLUMNS).toFloat(), flip(), label = "row")
                column to row
            }
        }

    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            tiles.forEach { tile ->
                key(tile.spec) {
                    val isHeld = held == tile.spec
                    val currentOrder by rememberUpdatedState(order)
                    val away = arrival(order.indexOf(tile.spec))
                    QuickControl(
                        tile,
                        Modifier.zIndex(if (isHeld) 1f else 0f)
                            .graphicsLayer {
                                val turned = away()
                                alpha = (if (isHeld) 1f else receded.value) * (1 - turned)
                                if (turned > 0f) {
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                    cameraDistance = perspective.value / CAMERA_UNIT
                                    rotationY = -angle * turned
                                    translationX = -(order.indexOf(tile.spec) % COLUMNS) * step * turned
                                }
                                if (isHeld) {
                                    translationX = offset.x
                                    translationY = offset.y
                                }
                            }
                            .pointerInput(tile.spec) {
                                var from = 0
                                var moved = false
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        held = tile.spec
                                        from = currentOrder.indexOf(tile.spec)
                                        offset = Offset.Zero
                                        moved = false
                                    },
                                    onDragCancel = {
                                        held = null
                                        order = specs
                                    },
                                    onDragEnd = {
                                        held = null
                                        if (moved) viewModel.arrange(currentOrder)
                                        else tile.settingsClick(null)
                                    },
                                ) { change, amount ->
                                    change.consume()
                                    offset += amount
                                    if (offset.getDistance() > viewConfiguration.touchSlop) moved = true
                                    // The Tile is drawn from the slot it has now, so the way
                                    // already gone is taken from the offset at each change.
                                    val slot = currentOrder.indexOf(tile.spec)
                                    val column = (slot % COLUMNS + (offset.x / step).roundToInt()).coerceIn(0, COLUMNS - 1)
                                    val row = (slot / COLUMNS + (offset.y / step).roundToInt()).coerceAtLeast(0)
                                    val target = (row * COLUMNS + column).coerceIn(0, currentOrder.lastIndex)
                                    if (target != slot) {
                                        offset -= Offset(
                                            (target % COLUMNS - slot % COLUMNS) * step,
                                            (target / COLUMNS - slot / COLUMNS) * step,
                                        )
                                        order = currentOrder.toMutableList().apply { add(target, removeAt(slot)) }
                                    }
                                }
                            },
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val space = gap.roundToPx()
        val side = (constraints.maxWidth - space * (COLUMNS - 1)) / COLUMNS
        step = (side + space).toFloat()
        val placeables = measurables.map { it.measure(Constraints.fixed(side, side)) }
        // What is below follows the rows as they come and go.
        layout(constraints.maxWidth, (rowsShown * step - space).roundToInt().coerceAtLeast(0)) {
            placeables.forEachIndexed { index, placeable ->
                val (column, row) = slots[index]
                placeable.place((column.value * step).roundToInt(), (row.value * step).roundToInt())
            }
        }
    }
}

/** How much the other controls recede while one is held. */
private const val RECEDED = 0.4f

@Composable
private fun QuickControl(tile: TileViewModel, modifier: Modifier) {
    val resources = LocalResources.current
    val state by
        produceState(tile.currentState, tile) { tile.state.collect { value = it } }
    val ui = remember(state, resources) { state.toUiState(resources) }
    val on = ui.visualState == Tile.STATE_ACTIVE
    val available = ui.visualState != Tile.STATE_UNAVAILABLE
    val color = if (on) Brise.onAccent else Brise.textPrimary.copy(alpha = if (available) 1f else RECEDED)
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) Brise.number(BriseR.dimen.brise_motion_press_scale_tile) else 1f, tween(integerResource(BriseR.integer.brise_motion_duration_tilt), easing = Brise.easing), label = "press")
    val name = briseName(tile.spec, resources) ?: ui.label

    Column(
        Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(modifier)
            .clip(RoundedCornerShape(dimensionResource(BriseR.dimen.brise_radius_surface)))
            .background(if (on) Brise.accentFill else Brise.surfaceRaised)
            .clickable(interactions, indication = null, enabled = available) {
                if (ui.handlesToggleClick) tile.toggleClick() else tile.mainClick(null)
            }
            .semantics(mergeDescendants = true) {
                contentDescription = name
                stateDescription = ui.accessibilityUiState.stateDescription
                role = ui.accessibilityUiState.accessibilityRole
                ui.accessibilityUiState.toggleableState?.let { toggleableState = it }
                onLongClick {
                    tile.settingsClick(null)
                    true
                }
            }
            .padding(dimensionResource(BriseR.dimen.brise_space_1)),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(BriseR.dimen.brise_space_1), Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val icon = briseIcon(tile.spec)
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(dimensionResource(BriseR.dimen.brise_size_icon)), tint = color)
        } else {
            SmallTileContent(
                iconProvider = { getTileIcon(state.toIconProvider()) },
                color = color,
                size = { dimensionResource(BriseR.dimen.brise_size_icon) },
            )
        }
        Text(
            name,
            color = color,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = Brise.type(BriseR.style.Brise_Type_Caption).copy(lineBreak = LineBreak.Heading),
        )
    }
}

/** The Brise icon of a control. One that another app offers has the icon that app gives it. */
@DrawableRes
private fun briseIcon(spec: TileSpec): Int? =
    when (spec.spec) {
        "wifi", "internet" -> BriseR.drawable.brise_icon_wifi
        "bt" -> BriseR.drawable.brise_icon_bluetooth
        "dnd" -> BriseR.drawable.brise_icon_dnd
        "flashlight" -> BriseR.drawable.brise_icon_torch
        "cell" -> BriseR.drawable.brise_icon_data
        "airplane" -> BriseR.drawable.brise_icon_plane
        "rotation" -> BriseR.drawable.brise_icon_rotation
        "location" -> BriseR.drawable.brise_icon_location
        "battery" -> BriseR.drawable.brise_icon_saver
        "hotspot" -> BriseR.drawable.brise_icon_hotspot
        "dark" -> BriseR.drawable.brise_icon_theme
        else -> null
    }

/** Android calls it Modes, and it turns on Do Not Disturb. */
private fun briseName(spec: TileSpec, resources: Resources): String? =
    if (spec.spec == "dnd") resources.getString(R.string.quick_settings_dnd_label) else null

@Composable
private fun Brightness(viewModel: BrightnessSliderViewModel, onSettings: () -> Unit) {
    val label = stringResource(R.string.quick_settings_brightness_dialog_title)
    Column {
        Text(label, color = Brise.textSecondary, style = Brise.type(BriseR.style.Brise_Type_Caption))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(BriseR.dimen.brise_space_3)),
        ) {
            BrightnessSlider(viewModel, label, Modifier.weight(1f))
            IconAction(
                BriseR.drawable.brise_icon_gear,
                stringResource(R.string.accessibility_quick_settings_settings),
                onSettings,
            )
        }
    }
}

@Composable
private fun BrightnessSlider(viewModel: BrightnessSliderViewModel, label: String, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val least = viewModel.minBrightness.value
    val most = viewModel.maxBrightness.value
    var dragged by remember { mutableStateOf<Float?>(null) }
    val fraction =
        dragged ?: ((viewModel.currentBrightness.value - least).toFloat() / (most - least)).coerceIn(0f, 1f)
    val current by rememberUpdatedState(fraction)
    fun brightness(at: Float) = GammaBrightness((least + at * (most - least)).roundToInt())
    fun set(at: Float) = scope.launch { viewModel.onDrag(Drag.Stopped(brightness(at))) }

    val track = dimensionResource(BriseR.dimen.brise_size_slider)
    val thumb = dimensionResource(BriseR.dimen.brise_size_slider_thumb)
    val radius = dimensionResource(BriseR.dimen.brise_radius_inner)
    val border = Brise.border
    val accent = Brise.accentFill
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl

    Box(
        modifier
            .height(dimensionResource(BriseR.dimen.brise_size_touch_target))
            .graphicsLayer { scaleX = if (mirrored) -1f else 1f }
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                setProgress { target ->
                    set(target.coerceIn(0f, 1f))
                    true
                }
            }
            .pointerInput(viewModel) {
                detectTapGestures {
                    viewModel.emitBrightnessTouchForFalsing()
                    set(((it.x - thumb.toPx() / 2) / (size.width - thumb.toPx())).coerceIn(0f, 1f))
                }
            }
            .pointerInput(viewModel) {
                fun stop() {
                    viewModel.emitBrightnessTouchForFalsing()
                    dragged?.let(::set)
                    dragged = null
                }
                detectHorizontalDragGestures(
                    onDragStart = { dragged = current },
                    onDragEnd = ::stop,
                    onDragCancel = ::stop,
                ) { change, amount ->
                    change.consume()
                    val next = ((dragged ?: current) + amount / (size.width - thumb.toPx())).coerceIn(0f, 1f)
                    dragged = next
                    scope.launch { viewModel.onDrag(Drag.Dragging(brightness(next))) }
                }
            }
            .drawSlider({ fraction }, track, thumb, radius, border, accent)
    )
}

private fun Modifier.drawSlider(
    fraction: () -> Float,
    track: Dp,
    thumb: Dp,
    radius: Dp,
    trackColor: Color,
    thumbColor: Color,
) =
    drawBehind {
        val middle = size.height / 2
        val side = thumb.toPx()
        drawRoundRect(
            trackColor,
            Offset(0f, middle - track.toPx() / 2),
            Size(size.width, track.toPx()),
            CornerRadius(radius.toPx().coerceAtMost(track.toPx() / 2)),
        )
        drawRoundRect(
            thumbColor,
            Offset(fraction() * (size.width - side), middle - side / 2),
            Size(side, side),
            CornerRadius(radius.toPx()),
        )
    }

@Composable
private fun flip() = tween<Float>(integerResource(BriseR.integer.brise_motion_duration_flip), easing = Brise.easing)

/**
 * How far a control beyond the first row is from its place, from 1 to 0: they turn in from the left
 * edge one just after another, as the Tiles do on arriving at the Tile Grid.
 */
@Composable
private fun arrival(index: Int): () -> Float {
    val moves = index >= COLUMNS && ValueAnimator.areAnimatorsEnabled()
    val away = remember { Animatable(if (moves) 1f else 0f) }
    val step = integerResource(BriseR.integer.brise_motion_duration_feather_step)
    val turn = tween<Float>(
        integerResource(BriseR.integer.brise_motion_duration_turnstile),
        delayMillis = (index - COLUMNS).coerceAtLeast(0) * step,
        easing = Brise.easing,
    )
    LaunchedEffect(Unit) { away.animateTo(0f, turn) }
    return away::value
}

/** What graphicsLayer calls one unit of distance, in dp. */
private const val CAMERA_UNIT = 72f
