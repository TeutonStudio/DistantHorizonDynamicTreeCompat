package de.teutonstudio.dhdtcompat.mixin;

import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class CompatibilityPlugin implements IMixinConfigPlugin {
    private static final Map<String, String> DH_CLASSES = Map.of(
            "common/wrappers/block/ClientBlockStateTextureCache_neoforge", "f2828e0780cc9baba1a1037d09f635b6f889c9bcdfb15bde0ad9a9b9812fb21f",
            "common/wrappers/block/QuadWrapper_neoforge", "0ed289a68a2663202ea6e7b2c7f3d078fbe9f239dea7bc2429a0e518d64d3041",
            "common/render/openGl/glObject/shader/GlShader", "5332e64188bce290944501be25af1ad487a54371b43568b50ade71ebf0d20109",
            "core/dataObjects/render/textures/BlockRenderRegistry", "6ae9ffe417fab6452548516556f6e68c1dbc38cbfaadd26bb5bc0f60a5602b99",
            "core/dataObjects/render/bufferBuilding/ColumnModel", "b9c519e326887f3032677031e418d00b2c37dd87d11c8b3b831fa59c68612fb8"
    );
    private boolean supported;

    @Override
    public void onLoad(String mixinPackage) {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        var mods = LoadingModList.get();
        if (mods == null) return;
        String version = mods.getMods().stream().filter(mod -> mod.getModId().equals("distanthorizons"))
                .map(mod -> mod.getVersion().toString()).findFirst().orElse("");
        supported = (version.equals("3.4.0") || version.equals("3.4.1"))
                && DH_CLASSES.entrySet().stream().allMatch(pin ->
                matches(mods, "distanthorizons", "com/seibel/distanthorizons/" + pin.getKey(), pin.getValue()))
                && matches(mods, "distanthorizons", "com/seibel/distanthorizons/core/dataObjects/render/bufferBuilding/LodQuadBuilder",
                version.equals("3.4.0") ? "102d712ed58f72cb68a3004060d38d7a252946dde9986ef0b24ccce41204e45a"
                        : "b1ab52823986b890bc42f9265187ab863dbfe30bb3b5528dfb82470fd9617b5c")
                && matches(mods, "distanthorizons", "com/seibel/distanthorizons/core/dataObjects/render/bufferBuilding/ColumnRenderBufferBuilder",
                version.equals("3.4.0") ? "b5dad99bd66ddcbbe914e3910f32c0fe6b3e09707e2f59b736b53053d165fcef"
                        : "77d9ab008918b2319fabf17ee5707a8aa763eb920548b679890a4922873dc45e")
                && matches(mods, "distanthorizons", "com/seibel/distanthorizons/core/dataObjects/transformers/FullDataToRenderDataTransformer",
                version.equals("3.4.0") ? "fc13ad61b33da3fa92fed479121d2d732f95e25e788d107b1e1bf8daadad6437"
                        : "9972676e1759dd65e1aab3249fc17b89e1585b4d3319dac469ed07a0fc954123")
                && matches(mods, "dynamictrees", "com/dtteam/dynamictrees/model/baked/BasicBranchBlockBakedModel",
                "2282be506769649786f5b5f9e9c99b0e4393ece671d7693f98fed73da4c35fa0");
        if (supported) {
            LogUtils.getLogger().info("Dynamic Trees LOD compatibility enabled for Distant Horizons {}", version);
        } else {
            LogUtils.getLogger().warn("Dynamic Trees LOD compatibility could not verify the installed classes. Using native DH models.");
        }
    }

    private static boolean matches(LoadingModList mods, String mod, String resource, String expected) {
        try {
            var file = mods.getModFileById(mod);
            if (file == null) return false;
            String name = resource + ".class";
            var path = file.getFile().findResource(name);
            byte[] bytes = Files.readAllBytes(path);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)).equals(expected);
        } catch (Exception failure) {
            return false;
        }
    }

    @Override public boolean shouldApplyMixin(String target, String mixin) { return supported; }
    @Override public String getRefMapperConfig() { return null; }
    @Override public List<String> getMixins() { return null; }
    @Override public void acceptTargets(Set<String> own, Set<String> others) {}
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
