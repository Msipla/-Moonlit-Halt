package dev.mispla.wayfarer.mixin;

import com.mojang.blaze3d.preprocessor.GlslPreprocessor;
import com.mojang.blaze3d.shaders.Program;
import dev.mispla.wayfarer.Waterline;
import java.io.InputStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(Program.class)
abstract class WaterProgramMixin {
    @ModifyVariable(method="compileShaderInternal", at=@At("STORE"), index=5, require=0)
    private static String wayfarer$clip(String source, Program.Type type, String name,
                                         InputStream stream, String origin, GlslPreprocessor processor) {
        if(!"rendertype_translucent".equals(name)) return source;
        return Waterline.patch(source,type==Program.Type.VERTEX);
    }
}
