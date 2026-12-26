package com.dompetjatah.app.ui.components

import com.dompetjatah.app.t
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Which glass the app draws: set in Pengaturan, read by every glass surface. */
enum class GlassMode(val key: String, private val text: String) {
    Liquid("liquid", "Liquid Glass"),
    Hyper("hyper", "Hyperglass"),
    Off("off", "Mati");

    val label: String get() = t(text)

    companion object {
        fun of(key: String?): GlassMode = entries.firstOrNull { it.key == key } ?: Liquid
    }
}

val LocalGlassMode = compositionLocalOf { GlassMode.Liquid }

/** The page content that liquid glass refracts; null where nothing is recorded. */
val LocalGlassBackdrop = compositionLocalOf<GlassBackdrop?> { null }

/** Liquid glass needs AGSL; older phones get hyperglass instead. */
val liquidSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/**
 * A recording of the page under the glass. The source draws into [layer] every
 * frame it draws anyway; glass surfaces draw that layer by reference, so they see
 * the new frame without being redrawn themselves.
 */
@Stable
class GlassBackdrop(val layer: GraphicsLayer) {
    internal var coordinates: LayoutCoordinates? = null
}

/** Records the content for [LiquidGlass] surfaces, then draws it as usual. */
fun Modifier.liquidGlassSource(backdrop: GlassBackdrop): Modifier = this
    .then(
        object : ModifierNodeElement<SourceNode>() {
            override fun create() = SourceNode(backdrop)
            override fun update(node: SourceNode) { node.backdrop = backdrop }
            override fun hashCode() = backdrop.hashCode()
            override fun equals(other: Any?) = other is ModifierNodeElement<*> && other.hashCode() == hashCode()
            override fun InspectorInfo.inspectableProperties() { name = "liquidGlassSource" }
        },
    )

internal class SourceNode(var backdrop: GlassBackdrop) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        backdrop.coordinates = coordinates
    }

    override fun ContentDrawScope.draw() {
        backdrop.layer.record { this@draw.drawContent() }
        drawLayer(backdrop.layer)
    }
}

/**
 * Liquid glass, after iOS 26: the backdrop is blurred, bent inward along the
 * edge like the rim of a lens (a little more for red than blue), clamped and
 * tinted for contrast like hyperglass, then lit by a specular rim.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun Modifier.liquidGlass(
    backdrop: GlassBackdrop,
    shape: Shape,
    tint: Color,
    clamp: Color,
    light: Boolean,
    blurRadius: Dp,
): Modifier = this.then(LiquidElement(backdrop, shape, tint, clamp, light, blurRadius))

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private data class LiquidElement(
    val backdrop: GlassBackdrop,
    val shape: Shape,
    val tint: Color,
    val clamp: Color,
    val light: Boolean,
    val blurRadius: Dp,
) : ModifierNodeElement<LiquidNode>() {
    override fun create() = LiquidNode(this)
    override fun update(node: LiquidNode) {
        node.spec = this
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() { name = "liquidGlass" }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LiquidNode(var spec: LiquidElement) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    private var layer: GraphicsLayer? = null
    private val shader = RuntimeShader(LIQUID_SHADER)
    private var offset = Offset.Zero

    override fun onAttach() {
        layer = requireGraphicsContext().createGraphicsLayer()
    }

    override fun onDetach() {
        layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        layer = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val source = spec.backdrop.coordinates?.takeIf { it.isAttached } ?: return
        val now = coordinates.positionInWindow() - source.positionInWindow()
        if (now != offset) {
            offset = now
            invalidateDraw()
        }
    }

    override fun ContentDrawScope.draw() {
        val target = layer
        if (target == null || size.minDimension <= 0f) {
            drawContent()
            return
        }
        val corners = spec.shape as? CornerBasedShape
        val top = corners?.topStart?.toPx(size, this) ?: 0f
        val bottom = corners?.bottomStart?.toPx(size, this) ?: 0f
        val band = minOf(18.dp.toPx(), size.minDimension / 2f)
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("radii", top, bottom)
        shader.setFloatUniform("band", band)
        shader.setFloatUniform("strength", band * 0.9f)
        shader.setFloatUniform("rim", if (spec.light) 0.38f else 0.22f)
        shader.setFloatUniform("tint", spec.tint.red, spec.tint.green, spec.tint.blue, spec.tint.alpha)
        shader.setFloatUniform("clampColor", spec.clamp.red, spec.clamp.green, spec.clamp.blue)
        shader.setFloatUniform("lightMode", if (spec.light) 1f else 0f)
        val blur = spec.blurRadius.toPx()
        target.renderEffect = RenderEffect.createChainEffect(
            RenderEffect.createRuntimeShaderEffect(shader, "content"),
            RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP),
        ).asComposeRenderEffect()
        target.record {
            translate(-offset.x, -offset.y) { drawLayer(spec.backdrop.layer) }
        }
        drawLayer(target)
        drawContent()
    }
}

private const val LIQUID_SHADER = """
uniform shader content;
uniform float2 size;
uniform float2 radii;
uniform float band;
uniform float strength;
uniform float rim;
uniform float4 tint;
uniform float3 clampColor;
uniform float lightMode;

float edgeDistance(float2 p) {
    float2 b = size * 0.5;
    float r = p.y < 0.0 ? radii.x : radii.y;
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

half4 main(float2 coord) {
    float2 p = coord - size * 0.5;
    float d = edgeDistance(p);
    if (d > 0.5) return half4(0.0);
    float2 n = float2(
        edgeDistance(p + float2(1.0, 0.0)) - edgeDistance(p - float2(1.0, 0.0)),
        edgeDistance(p + float2(0.0, 1.0)) - edgeDistance(p - float2(0.0, 1.0)));
    n = n / max(length(n), 0.0001);
    // 0 deep inside, 1 on the edge: a lens is flat in the middle and bends at the rim.
    float t = clamp(1.0 + d / band, 0.0, 1.0);
    float2 bend = -n * strength * t * t * t;
    float3 c = float3(
        content.eval(coord + bend * 1.06).r,
        content.eval(coord + bend).g,
        content.eval(coord + bend * 0.94).b);
    c = lightMode > 0.5 ? max(c, clampColor) : min(c, clampColor);
    c = mix(c, tint.rgb, tint.a);
    float edge = smoothstep(-2.5, 0.0, d) + 0.35 * t * t;
    float key = pow(max(dot(n, float2(-0.6, -0.8)), 0.0), 2.0);
    float fill = 0.4 * pow(max(dot(n, float2(0.6, 0.8)), 0.0), 2.0);
    c += rim * edge * (key + fill);
    return half4(half3(clamp(c, 0.0, 1.0)), 1.0);
}
"""
