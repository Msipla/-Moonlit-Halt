package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import org.joml.*;
import org.lwjgl.opengl.GL20;
import org.valkyrienskies.core.api.ships.ClientShip;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

// Terrain is cached by chunk, so moving a ship must not rebake that mesh.
// Transform fragment positions into ship coordinates instead. The atlas check keeps windows intact.
public final class Waterline {
    static final Set<Drive> visible=Collections.newSetFromMap(new WeakHashMap<>());
    private static final int LIMIT=4;
    private static final String MAIN="void main() {";
    private static final String FRAGMENT="""
        in vec3 wfPosition;
        uniform int wfCount;
        uniform mat4 wfLocal[4];
        uniform vec3 wfBounds[4];
        uniform vec4 wfSprite[WF_SIZE];
        bool wfMarine(vec2 uv) {
            for(int i=0;i<WF_SIZE;i++) {
                if (all(greaterThanEqual(uv,wfSprite[i].xy)) && all(lessThanEqual(uv,wfSprite[i].zw))) return true;
            }
            return false;
        }
        void main() {
            if(wfCount>0 && wfMarine(texCoord0)) {
                for(int i=0;i<wfCount;i++) {
                    vec3 local = (wfLocal[i]*vec4(wfPosition,1.0)).xyz;
                    if(all(lessThan(abs(local),wfBounds[i]))) discard;
                }
            }
        """;
    private static final Waterline WATER=new Waterline("water_still","water_flow","water_overlay");
    private static final Waterline PLANTS=new Waterline("kelp","kelp_plant","seagrass","tall_seagrass_top","tall_seagrass_bottom","lily_pad");
    private final String[] sprites;
    private Waterline(String... sprites) { this.sprites=sprites; }

    public static Waterline layer(String name) {
        return switch(name) {
            case "rendertype_translucent" -> WATER;
            case "rendertype_cutout" -> PLANTS;
            default -> null;
        };
    }
    private ShaderInstance current;
    private int count;
    private final int[] matrices=new int[LIMIT], bounds=new int[LIMIT];
    private static final float[] scratch=new float[16];

    public String patch(String source,boolean vertex) {
        if(!source.contains(MAIN))return source;
        if(vertex && source.contains("in vec3 Position;") && source.contains("uniform vec3 ChunkOffset;"))
            return source.replace(MAIN,"out vec3 wfPosition;\n"+MAIN+"\nwfPosition=Position+ChunkOffset;\n");
        if(!vertex && source.contains("in vec2 texCoord0;"))return source.replace(MAIN,FRAGMENT.replace("WF_SIZE",Integer.toString(sprites.length)));
        return source;
    }

    private void bind(ShaderInstance shader) {
        current=shader;
        int id=shader.getId();
        count=GL20.glGetUniformLocation(id,"wfCount");
        if(count<0)return;
        for(int i=0;i<LIMIT;i++) {
            matrices[i]=GL20.glGetUniformLocation(id,"wfLocal["+i+"]");
            bounds[i]=GL20.glGetUniformLocation(id,"wfBounds["+i+"]");
        }
        var atlas=Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS);
        for(int i=0;i<sprites.length;i++) {
            var sprite=atlas.apply(new ResourceLocation("minecraft","block/"+sprites[i]));
            GL20.glUniform4f(GL20.glGetUniformLocation(id,"wfSprite["+i+"]"),sprite.getU0(),sprite.getV0(),sprite.getU1(),sprite.getV1());
        }
    }

    public void upload(ShaderInstance shader) {
        if(shader!=current) bind(shader);
        if(count<0)return;
        Minecraft mc=Minecraft.getInstance();
        var eye=mc.gameRenderer.getMainCamera().getPosition();
        int n=0;
        for(var d:visible) {
            if(d.isRemoved() || d.getLevel()!=mc.level || !d.isSealed())continue;
            var pos=d.getBlockPos();
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(mc.level,pos);
            if(ship==null)continue;
            var a=d.room.min();var b=d.room.max();
            var local=new Matrix4d().translation(-pos.getX()-(a.getX()+b.getX()+1)*.5,
                    -pos.getY()-(a.getY()+b.getY()+1)*.5,-pos.getZ()-(a.getZ()+b.getZ()+1)*.5)
                .mul(ship.getRenderTransform().getWorldToShip()).translate(eye.x,eye.y,eye.z);
            if(local.getTranslation(new Vector3d()).lengthSquared()>128*128)continue;
            GL20.glUniformMatrix4fv(matrices[n],false,local.get(scratch));
            GL20.glUniform3f(bounds[n],(b.getX()-a.getX())*.5f+.48f,
                (b.getY()-a.getY())*.5f+.48f,(b.getZ()-a.getZ())*.5f+.48f);
            if(++n==LIMIT) break;
        }
        GL20.glUniform1i(count,n);
    }
}
