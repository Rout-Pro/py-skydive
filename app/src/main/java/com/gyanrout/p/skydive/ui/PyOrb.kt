package com.gyanrout.p.skydive.ui

import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.gyanrout.p.skydive.data.PyState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Py flagship orb: small premium glass sphere.
 * Android 13+ uses an AGSL runtime shader (flowing domain-warped noise,
 * fresnel rim, luminous ribbons — the three.js preview feel, natively).
 * Older versions get a layered canvas fallback with the same states:
 * idle breathing, listening ripple, executing pulse.
 */
@Composable
fun PyOrb(
    state: PyState,
    modifier: Modifier = Modifier,
    onTap: () -> Unit = {}
) {
    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var start = 0L
        while (true) {
            withFrameNanos { frame ->
                if (start == 0L) start = frame
                timeSec = (frame - start) / 1_000_000_000f
            }
        }
    }

    val glowTarget = when (state) {
        PyState.LISTENING -> 1.45f
        PyState.WORKING, PyState.THINKING -> 1.3f
        PyState.DONE -> 1.2f
        PyState.PAUSED, PyState.ERROR -> 0.75f
        PyState.IDLE -> 0.95f
    }
    val flowTarget = when (state) {
        PyState.LISTENING -> 1.25f
        PyState.WORKING, PyState.THINKING -> 0.9f
        else -> 0.28f
    }
    val ampTarget = when (state) {
        PyState.LISTENING -> 0.05f
        PyState.WORKING, PyState.THINKING -> 0.035f
        else -> 0.012f
    }
    val glow by animateFloatAsState(glowTarget, tween(700), label = "orbGlow")
    val flow by animateFloatAsState(flowTarget, tween(700), label = "orbFlow")
    val amp by animateFloatAsState(ampTarget, tween(700), label = "orbAmp")

    val breatheSpeed = when (state) {
        PyState.LISTENING -> 5.2f
        PyState.WORKING, PyState.THINKING -> 3.4f
        else -> 1.45f
    }
    val breathe = 1f + sin(timeSec * breatheSpeed) * 0.022f

    Box(
        modifier = modifier
            .size(196.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onTap() }
    ) {
        Canvas(Modifier.size(196.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f * 0.78f * breathe

            // Listening ripple rings
            if (state == PyState.LISTENING) {
                for (i in 0..1) {
                    val phase = ((timeSec * 0.85f) + i * 0.5f) % 1f
                    drawCircle(
                        color = Color(0xFF5ABEFE).copy(alpha = (1f - phase) * 0.55f),
                        radius = radius * (1.04f + phase * 0.22f),
                        center = center,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
            }

            // Halo glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF006EFF).copy(alpha = 0.34f * glow),
                        Color(0xFF0046FF).copy(alpha = 0.14f * glow),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * 1.75f
                ),
                radius = radius * 1.75f,
                center = center
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                drawShaderOrb(center, radius, timeSec, glow, flow, amp)
            } else {
                drawCanvasOrb(center, radius, timeSec, glow, flow)
            }
        }
    }
}

private const val ORB_AGSL = """
uniform float uTime;
uniform float2 uCenter;
uniform float uRadius;
uniform float uGlow;
uniform float uFlow;
uniform float uAmp;

float hash13(float3 p) {
    p = fract(p * 0.3183099 + float3(0.1, 0.17, 0.13));
    p *= 17.0;
    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}
float vnoise(float3 p) {
    float3 i = floor(p);
    float3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(mix(hash13(i), hash13(i + float3(1,0,0)), f.x),
            mix(hash13(i + float3(0,1,0)), hash13(i + float3(1,1,0)), f.x), f.y),
        mix(mix(hash13(i + float3(0,0,1)), hash13(i + float3(1,0,1)), f.x),
            mix(hash13(i + float3(0,1,1)), hash13(i + float3(1,1,1)), f.x), f.y),
        f.z);
}
float fbm(float3 p) {
    float a = 0.55;
    float f = 0.0;
    for (int i = 0; i < 4; i++) {
        f += a * vnoise(p);
        p = p * 2.03 + float3(1.7, 9.2, 4.1);
        a *= 0.5;
    }
    return f;
}
half4 main(float2 coord) {
    float2 uv = (coord - uCenter) / uRadius;
    float r = length(uv);
    if (r > 1.02) return half4(0.0);
    float z = sqrt(max(0.0, 1.0 - r * r));
    float3 n = float3(uv, z);
    float ndv = z;
    float fres = pow(1.0 - ndv, 3.4);
    float rim = pow(1.0 - ndv, 7.0);
    float t = uTime * uFlow;
    float3 q = n * 1.9 + float3(t * 0.45, t * 0.28, -t * 0.35);
    float3 warp = float3(fbm(q), fbm(q + float3(5.2, 1.3, 2.8)), fbm(q + float3(1.7, 8.3, 3.9)));
    float flow = fbm(q + (warp - 0.5) * 2.4);
    float ribbon = pow(clamp(1.0 - abs(flow - 0.5) * 3.4, 0.0, 1.0), 5.0);
    float ribbon2 = pow(clamp(1.0 - abs(fbm(q * 1.5 - (warp - 0.5) * 1.8 + t * 0.3) - 0.5) * 4.0, 0.0, 1.0), 7.0);
    float body = smoothstep(0.25, 0.85, flow);
    float3 deep = float3(0.004, 0.012, 0.055);
    float3 blue = float3(0.0, 0.26, 0.95);
    float3 cyan = float3(0.30, 0.86, 1.0);
    float3 violet = float3(0.42, 0.30, 1.0);
    float3 col = deep * (0.55 + 0.5 * ndv);
    col += blue * body * 0.20;
    col += cyan * ribbon * 1.5 * uGlow;
    col += mix(cyan, violet, 0.45) * ribbon2 * 0.95 * uGlow;
    col += cyan * fres * 1.45 * uGlow;
    col += violet * rim * 0.75;
    col += float3(0.75, 0.95, 1.0) * pow(1.0 - ndv, 14.0) * 1.35;
    float3 L = normalize(float3(-0.5, 0.78, 0.62));
    float spec = pow(max(dot(reflect(-L, n), float3(0.0, 0.0, 1.0)), 0.0), 110.0);
    col += float3(0.92, 0.98, 1.0) * spec * 1.25;
    float alpha = clamp(0.30 + fres * 0.85 + ribbon * 0.55 + body * 0.12, 0.0, 1.0);
    alpha *= smoothstep(1.02, 0.985, r);
    return half4(half3(col * alpha), half(alpha));
}
"""

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawShaderOrb(
    center: Offset,
    radius: Float,
    timeSec: Float,
    glow: Float,
    flow: Float,
    amp: Float
) {
    val shader = RuntimeShader(ORB_AGSL)
    shader.setFloatUniform("uTime", timeSec)
    shader.setFloatUniform("uCenter", center.x, center.y)
    shader.setFloatUniform("uRadius", radius * (1f + amp * sin(timeSec * 2.2f)))
    shader.setFloatUniform("uGlow", glow)
    shader.setFloatUniform("uFlow", flow)
    shader.setFloatUniform("uAmp", amp)
    val paint = Paint().apply {
        isAntiAlias = true
        this.shader = shader
    }
    drawContext.canvas.nativeCanvas.drawCircle(center.x, center.y, radius * 1.03f, paint)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCanvasOrb(
    center: Offset,
    radius: Float,
    timeSec: Float,
    glow: Float,
    flow: Float
) {
    // Deep glass body
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFBFE4FF),
                Color(0xFF1E90FF),
                Color(0xFF0033CC),
                Color(0xFF000E33)
            ),
            center = Offset(center.x - radius * 0.35f, center.y - radius * 0.4f),
            radius = radius * 1.65f
        ),
        radius = radius,
        center = center
    )
    // Flowing luminous arcs (canvas fallback for the shader ribbons)
    val rot = (timeSec * 18f * flow) % 360f
    for (i in 0..2) {
        drawArc(
            color = Color(0xFF4DD8FF).copy(alpha = 0.5f * glow),
            startAngle = rot + i * 120f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = Offset(center.x - radius * (0.72f - i * 0.14f), center.y - radius * (0.72f - i * 0.14f)),
            size = androidx.compose.ui.geometry.Size(
                radius * 2f * (0.72f - i * 0.14f),
                radius * 2f * (0.72f - i * 0.14f)
            ),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
    // Specular highlight + rim
    drawCircle(
        color = Color.White.copy(alpha = 0.75f),
        radius = radius * 0.13f,
        center = Offset(center.x - radius * 0.38f, center.y - radius * 0.44f)
    )
    drawCircle(
        color = Color(0xFF8FD0FF).copy(alpha = 0.8f * glow),
        radius = radius,
        center = center,
        style = Stroke(width = 1.4.dp.toPx())
    )
    // Orbiting spark
    val a = timeSec * (0.6f + flow) * (PI.toFloat() / 2f)
    drawCircle(
        color = Color(0xFFBFE4FF),
        radius = 2.4.dp.toPx(),
        center = Offset(center.x + cos(a) * radius * 1.12f, center.y + sin(a) * radius * 0.92f)
    )
}
