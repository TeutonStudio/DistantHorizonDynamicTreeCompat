package de.teutonstudio.dhdtcompat.mixin;

import com.seibel.distanthorizons.common.render.openGl.glObject.shader.GlShader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GlShader.class, remap = false)
abstract class TerrainShaderMixin {
    @Inject(method = "loadFile", at = @At("RETURN"), cancellable = true)
    private static void dhdtcompat$projectBark(String path, boolean external, CallbackInfoReturnable<String> result) {
        if (external) return;
        switch (path) {
            case "assets/distanthorizons/shaders/terrain/gl/vert.vert" -> result.setReturnValue(
                    result.getReturnValue()
                            .replace("out vec2 vModelUv;", "out vec2 vModelUv;\nout vec2 vBarkAcross;")
                            .replace("vModelUv = vec2(0.0);", "vModelUv = vec2(0.0);\n    vBarkAcross = vec2(0.0, 1.0);")
                            .replace("vUsesModelUv = offsetData.w & 1u;", """
                            vUsesModelUv = offsetData.w & 1u;
                            if ((offsetData.w & 4u) != 0u)
                            {
                                uint axes = (offsetData.w >> 3u) & 7u;
                                uint lengthAxis = axes >> 1u;
                                uint widthAxis = axes & 1u;
                                if (widthAxis >= lengthAxis) widthAxis++;
                                float localWidthPosition = float(offsetData[widthAxis]) / 256.0
                                    + float(offsetData.w >> 6u) - 1.0;
                                float halfWidth = abs(localWidthPosition - 0.5);
                                vBarkAcross = vec2((vModelUv.x * 2.0 - 1.0) * halfWidth, halfWidth);
                                vModelUv.y = 1.0 - position[lengthAxis];
                                vUsesModelUv = 2u;
                            }"""));
            case "assets/distanthorizons/shaders/terrain/gl/frag.frag" -> result.setReturnValue(
                    result.getReturnValue()
                            .replace("in vec2 vModelUv;", "in vec2 vModelUv;\nin vec2 vBarkAcross;")
                            .replace("vec2 faceUv = (vUsesModelUv != 0u) ? min(vModelUv, vec2(0.999)) : blockFaceUv();", """
                                    vec2 faceUv = vUsesModelUv == 0u ? blockFaceUv()
                                        : min(vModelUv, vec2(0.999));
                                    // Recover a full tile across the interpolated width of this trapezoid.
                                    // The unwrapped longitudinal UV keeps the repeats in phase at joins.
                                    if (vUsesModelUv == 2u)
                                        faceUv = vec2(clamp(0.5 + 0.5 * (vBarkAcross.x / vBarkAcross.y), 0.0, 0.999), vModelUv.y);
                                    vec2 tileUv = fract(faceUv);""")
                            .replace("fract(faceUv) * tileScale", "tileUv * tileScale")
                            .replace("tileOrigin + faceUv * 16.0", "tileOrigin + tileUv * 16.0"));
            default -> { }
        }
    }
}
