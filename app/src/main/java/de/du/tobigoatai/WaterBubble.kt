package de.du.tobigoatai

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.Spacer

/*
 * Shader core: no Android API calls.
 * Uses SkSL/AGSL-style syntax. A different platform still needs
 * its own shader compiler and drawing adapter.
 */
private const val WATER_SURFACE_SHADER = """
uniform float2 resolution;

float capsuleDistance(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - halfSize + float2(radius);
    return length(max(q, float2(0.0)))
        + min(max(q.x, q.y), 0.0) - radius;
}

half4 main(float2 coord) {
    float2 center = resolution * 0.5;
    float2 p = coord - center;

    float inset = min(resolution.x, resolution.y) * 0.055;
    float2 halfSize = center - float2(inset);
    float radius = min(halfSize.x, halfSize.y);
    float d = capsuleDistance(p, halfSize, radius);

    float coverage = 1.0 - smoothstep(-0.8, 0.8, d);

    // Rounded capsule surface normal.
    float2 straight = max(halfSize - float2(radius), float2(0.0));
    float2 local = p - clamp(p, -straight, straight);
    float2 uv = local / max(radius, 1.0);
    float r2 = min(dot(uv, uv), 0.999);
    float z = sqrt(max(1.0 - r2, 0.001));

    float3 normal = normalize(float3(uv * 0.82, z));
    float3 view = float3(0.0, 0.0, 1.0);

    float3 lightA = normalize(float3(-0.48, -0.72, 0.50));
    float3 lightB = normalize(float3(0.62, 0.65, 0.32));
    float3 halfwayA = normalize(lightA + view);
    float3 halfwayB = normalize(lightB + view);

    float highlightA = pow(max(dot(normal, halfwayA), 0.0), 24.0);
    float highlightB = pow(max(dot(normal, halfwayB), 0.0), 42.0);

    float facing = clamp(normal.z, 0.0, 1.0);
    float fresnel = pow(1.0 - facing, 2.2);

    float edgeWidth = max(radius * 0.04, 0.85);
    float edge = exp(-abs(d + edgeWidth) / edgeWidth);

    float directional = 0.40
        + 0.60 * pow(
            max(dot(normal, normalize(float3(-0.55, -0.75, 0.20))), 0.0),
            2.0
        );

    float innerReflection = exp(
        -pow((p.y / max(radius, 1.0) + 0.38) / 0.48, 2.0)
    );

    float base = 0.045 + innerReflection * 0.045 + fresnel * 0.10;
    float rim = edge * directional * 0.62;
    float specular = highlightA * 0.48 + highlightB * 0.24;

    float alpha = clamp(base + rim + specular, 0.0, 0.82) * coverage;
    float3 tint = mix(
        float3(0.94, 0.97, 0.98),
        float3(1.0),
        clamp(specular * 2.0 + rim, 0.0, 1.0)
    );

    // Premultiplied output for correct transparent blending.
    return half4(tint * alpha, alpha);
}
"""

@Composable
internal fun WaterBubble(modifier: Modifier = Modifier) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ShaderWaterBubble(modifier)
    } else {
        FallbackWaterBubble(modifier)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun ShaderWaterBubble(modifier: Modifier) {
    val shader = remember { RuntimeShader(WATER_SURFACE_SHADER) }
    val brush = remember(shader) { ShaderBrush(shader) }

    Spacer(
        modifier = modifier.drawWithCache {
            shader.setFloatUniform(
                "resolution",
                size.width,
                size.height
            )
            onDrawBehind {
                drawRect(brush = brush)
            }
        }
    )
}

@Composable
private fun FallbackWaterBubble(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val inset = size.minDimension * 0.055f
        val bubbleSize = Size(
            size.width - inset * 2f,
            size.height - inset * 2f
        )
        val corner = CornerRadius(
            bubbleSize.minDimension * 0.5f
        )

        drawRoundRect(
            color = Color.White.copy(alpha = 0.018f),
            topLeft = Offset(inset, inset),
            size = bubbleSize,
            cornerRadius = corner
        )

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.48f),
                    Color.White.copy(alpha = 0.035f),
                    Color.White.copy(alpha = 0.20f)
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            ),
            topLeft = Offset(inset, inset),
            size = bubbleSize,
            cornerRadius = corner,
            style = Stroke(width = 0.8f.dpToPx(density))
        )
    }
}

private fun Float.dpToPx(density: Float): Float = this * density
