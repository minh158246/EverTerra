package com.everterra.next.client;

import com.everterra.next.worldgen.geography.water.OceanSwellWorld;
import com.everterra.next.worldgen.geography.water.SwellField;
import com.everterra.next.worldgen.geography.water.WindWavePayload;
import com.everterra.next.worldgen.geography.water.MarineWorld;
import com.everterra.next.worldgen.geography.water.MarineDynamics;
import com.everterra.next.worldgen.geography.water.MarineCoast;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.ChunkPos;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.util.Arrays;

/** Animated replacement for the real exposed top faces of ocean water blocks.
 * Vanilla/Sodium skip those faces; this uses the game's own water atlas, tint
 * and light to tessellate a continuous grid at world-space wave heights.
 * No texture decal, no extra flat water under the waves, no block-state edits.
 */
public final class OceanSwellAnimation {
    private static final int SIZE=48,N=SIZE+1;
    // FluidRenderer subtracts this epsilon from exposed top corners.
    private static final double WATER_TOP=8.0/9.0-0.001;
    private static final Map<Long,SwellField.Node> NODES=new HashMap<>();
    private static ClientLevel active;
    private static volatile Grid grid;
    private static volatile int renderedQuads,shoreSplashes,runupQuads,exposedQuads;
    private static final Identifier STILL=Identifier.withDefaultNamespace("block/water_still");
    private static final Identifier FLOW=Identifier.withDefaultNamespace("block/water_flow");
    private record Grid(int x,int z,int y,long tick,boolean[] faces,int[] colors,int[] lights,
                        float[] edge,List<BlockPos> shore,MarineCoast.Site[] sites,boolean hasMarine,float upShade) {}
    private OceanSwellAnimation(){}
    public static int renderedQuads(){return renderedQuads;}
    public static int shoreSplashes(){return shoreSplashes;}
    public static int runupQuads(){return runupQuads;}
    public static int exposedQuads(){return exposedQuads;}

    static void register(){
        OceanSwellWorld.setClient((level,x,z,time)->level==active?rawHeight(x,z,time):0);
        ClientTickEvents.END_CLIENT_TICK.register(OceanSwellAnimation::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(context->{
            var mc=Minecraft.getInstance();var g=grid;
            if(g==null||active==null||mc.level!=active||!g.hasMarine()){renderedQuads=0;runupQuads=0;exposedQuads=0;return;}
            var camera=context.levelState().cameraRenderState;
            // Always render replacement faces from below as well as above.
            double time=active.getGameTime()+camera.cameraEntityPartialTicks;
            float[] h=new float[N*N];
            float[] runup=new float[SIZE*SIZE];Arrays.fill(runup,Float.NaN);
            long salt=MarineWorld.salt(active);
            for(int j=0;j<SIZE;j++)for(int i=0;i<SIZE;i++){
                int f=j*SIZE+i;var s=g.sites()[f];
                if(s!=null&&!s.wet())runup[f]=(float)MarineCoast.surface(active,s,salt,g.x()+i+.5,g.z()+j+.5,time,OceanSwellAnimation::rawHeight);
            }
            for(int j=0;j<N;j++)for(int i=0;i<N;i++){
                int k=j*N+i;if(g.edge()[k]<=0)continue;
                double total=0;int count=0,wet=0;
                for(int b=-1;b<=0;b++)for(int a=-1;a<=0;a++){
                    int ix=i+a,iz=j+b;if(ix<0||iz<0||ix>=SIZE||iz>=SIZE)continue;
                    int f=iz*SIZE+ix;
                    if(g.faces()[f])wet++;
                    else if(Float.isFinite(runup[f])){total+=runup[f];count++;}
                }
                if(wet>0){total+=rawHeight(g.x()+i,g.z()+j,time)*wet;count+=wet;}
                if(count>0)h[k]=(float)(total/count*g.edge()[k]);
            }
            var atlas=mc.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
            var still=atlas.getSprite(STILL);var flow=atlas.getSprite(FLOW);
            var cam=camera.pos;
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(),
                RenderTypes.translucentMovingBlock(),
                (pose,vertices)->render(pose,vertices,still,flow,g,h,runup,cam.x,cam.y,cam.z));
        });
    }

    static void update(ClientLevel level,ChunkPos chunk,List<WindWavePayload.Murky> samples){
        use(level);unload(chunk);
        for(var m:samples){
            var p=m.wave().water();
            if(p.getY()==level.getSeaLevel()-1&&level.isLoaded(p)&&OceanSwellWorld.marine(level,p)){
                var node=SwellField.from(m);
                if(node!=null&&node.amplitude()>=0.018)NODES.put(key(p.getX(),p.getZ()),node);
            }
        }
    }
    static void unload(ChunkPos c){
        for(int dx:new int[]{4,12})for(int dz:new int[]{4,12})
            NODES.remove(key(c.getMinBlockX()+dx,c.getMinBlockZ()+dz));
    }
    private static void use(ClientLevel level){
        if(active!=level){active=level;NODES.clear();grid=null;renderedQuads=0;shoreSplashes=0;runupQuads=0;exposedQuads=0;}
    }
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    public static double height(double x,double z,double tick){
        if(active==null||OceanWhirlpoolAnimation.at(x,z,2)!=null)return 0;
        var site=MarineCoast.site(active,(int)Math.floor(x),(int)Math.floor(z));
        double h=MarineCoast.surface(active,site,MarineWorld.salt(active),x,z,tick,OceanSwellAnimation::rawHeight);
        return Double.isFinite(h)?h:0;
    }
    private static double rawHeight(double x,double z,double tick){
        if(active==null||OceanWhirlpoolAnimation.at(x,z,2)!=null||MarineWorld.salt(active)==0)return 0;
        var w=MarineWorld.weather(active,x,z,tick);
        return MarineDynamics.tide(MarineWorld.salt(active),x,z,tick).height()
                +SwellField.height((a,b)->NODES.get(key(a,b)),x,z,tick,w.rain(),w.thunder())
                +OlympianSeaControlClient.heightOffset(active,x,z,tick)
                +OlympianWaterLiftClient.drawdown(active,x,z,tick)
                +OlympianPoseidonRebornVisual.heightOffset(active,x,z,tick);
    }
    /** Read-only snapshot usable by asynchronous chunk meshing workers. */
    public static boolean replaces(BlockPos p){
        var g=grid;
        if(g==null||p.getY()!=g.y())return false;
        int i=p.getX()-g.x(),j=p.getZ()-g.z();
        return i>=0&&j>=0&&i<SIZE&&j<SIZE&&g.faces()[j*SIZE+i]
                &&OceanWhirlpoolAnimation.at(p.getX()+0.5,p.getZ()+0.5,2)==null;
    }
    private static boolean wet(ClientLevel level,int x,int y,int z){
        var p=new BlockPos(x,y,z);
        return level.isLoaded(p)&&level.getFluidState(p).is(FluidTags.WATER)
                &&level.getFluidState(p).isSource()&&level.getBlockState(p.above()).isAir();
    }
    private static boolean bank(ClientLevel l,BlockPos p){
        return l.isLoaded(p)&&!l.getFluidState(p).is(FluidTags.WATER)&&!l.getBlockState(p).isAir();
    }
    private static boolean face(boolean[] f,int i,int j){
        return i>=0&&i<SIZE&&j>=0&&j<SIZE&&f[j*SIZE+i];
    }
    private static boolean owned(Grid g,int wx,int y,int wz){
        if(g==null||g.y()!=y)return false;
        return face(g.faces(),wx-g.x(),wz-g.z());
    }
    private static void collectSections(Grid g,java.util.Set<Long> sections){
        if(g==null)return;
        for(int j=0;j<SIZE;j+=16)for(int i=0;i<SIZE;i+=16)
            sections.add(key((g.x()+i)>>4,(g.z()+j)>>4));
    }
    private static void setGrid(Grid next){
        var old=grid;grid=next;
        if(old==null&&next==null)return;
        // Mesh ownership is atomic, but chunk rebuilds are asynchronous.
        // Rebuild only sections with actual ownership changes, not the six
        // overlapping chunks on every player chunk crossing.
        var sections=new java.util.HashSet<Long>();
        collectSections(old,sections);
        collectSections(next,sections);
        int y=next!=null?next.y():old.y();
        for(long section:sections){
            int cx=(int)(section>>32),cz=(int)section;
            boolean changed=false;
            for(int j=0;j<16&&!changed;j++)for(int i=0;i<16;i++){
                int wx=(cx<<4)+i,wz=(cz<<4)+j;
                if(owned(old,wx,y,wz)!=owned(next,wx,y,wz)){changed=true;break;}
            }
            if(changed)active.setSectionRangeDirty(cx,y>>4,cz,cx,y>>4,cz);
        }
        if(old!=null&&next!=null&&old.y()!=next.y())
            active.setSectionRangeDirty(old.x()>>4,old.y()>>4,old.z()>>4,(old.x()+SIZE-1)>>4,old.y()>>4,(old.z()+SIZE-1)>>4);
    }
    private static void tick(Minecraft mc){
        use(mc.level);
        if(active==null)return;
        if(mc.player==null||MarineWorld.salt(active)==0){setGrid(null);return;}
        long time=active.getGameTime();int sea=active.getSeaLevel()-1;
        if(Math.abs(mc.player.getY()-sea)>70){setGrid(null);return;}
        int x=(mc.player.blockPosition().getX()>>4)*16-16,z=(mc.player.blockPosition().getZ()>>4)*16-16;
        if(grid==null||grid.x()!=x||grid.z()!=z||time-grid.tick()>=16){
            boolean[] faces=new boolean[SIZE*SIZE];int[] colors=new int[faces.length],lights=new int[faces.length];
            float[] edge=new float[N*N];var shore=new ArrayList<BlockPos>();var sites=new MarineCoast.Site[SIZE*SIZE];boolean hasMarine=false;
            for(int j=0;j<SIZE;j++)for(int i=0;i<SIZE;i++){
                int k=j*SIZE+i,wx=x+i,wz=z+j;
                var p=new BlockPos(wx,sea,wz);
                if(OceanWhirlpoolAnimation.at(wx+0.5,wz+0.5,2)!=null)continue;
                var site=MarineCoast.site(active,wx,wz);
                if(site==null)continue;
                sites[k]=site;hasMarine=true;
                faces[k]=site.wet();
                colors[k]=BiomeColors.getAverageWaterColor(active,p);
                lights[k]=LightCoordsUtil.max(LightCoordsUtil.getLightCoords(active,p),LightCoordsUtil.getLightCoords(active,p.above()));
                if(site.wet()&&(bank(active,p.north())||bank(active,p.south())||bank(active,p.east())||bank(active,p.west())))
                    shore.add(p);
            }
            for(int j=0;j<N;j++)for(int i=0;i<N;i++){
                // Pin the boundary to the actual vanilla water line. Adjacent dynamic
                // quads share exactly the same vertex (including chunk seams).
                if(face(faces,i,j)||face(faces,i-1,j)||face(faces,i,j-1)||face(faces,i-1,j-1)
                      ||(i<SIZE&&j<SIZE&&sites[j*SIZE+i]!=null)
                      ||(i>0&&j<SIZE&&sites[j*SIZE+i-1]!=null)
                      ||(i<SIZE&&j>0&&sites[(j-1)*SIZE+i]!=null)
                      ||(i>0&&j>0&&sites[(j-1)*SIZE+i-1]!=null)){
                    float dist=Math.min(Math.min(i,SIZE-i),Math.min(j,SIZE-j));
                    float fade=Math.clamp(dist/6,0,1);
                    edge[j*N+i]=fade*fade*(3-2*fade);
                }
            }
            setGrid(new Grid(x,z,sea,time,faces,colors,lights,edge,List.copyOf(shore),sites,hasMarine,active.cardinalLighting().up()));
        }
        var g=grid;
        if(g!=null&&time%3==0&&!g.shore().isEmpty()){
            int limit=Math.min(24,g.shore().size());
            for(int i=0;i<limit;i++){
                var p=g.shore().get(Math.floorMod((int)(time*7+i*13),g.shore().size()));
                double h=height(p.getX()+0.5,p.getZ()+0.5,time);
                if(h>0.18){
                    active.addParticle(ParticleTypes.SPLASH,p.getX()+0.5,sea+0.96+Math.min(0.7,h),p.getZ()+0.5,
                            0,0.14+0.09*h,0);
                    shoreSplashes++;
                }
            }
        }
    }
    private static void render(PoseStack.Pose pose,VertexConsumer v,TextureAtlasSprite still,TextureAtlasSprite flow,
                               Grid g,float[] h,float[] runup,double camX,double camY,double camZ){
        int count=0,flooded=0,exposed=0;
        for(int j=0;j<SIZE;j++)for(int i=0;i<SIZE;i++){
            int f=j*SIZE+i,k=j*N+i;
            var site=g.sites()[f];
            if(site==null)continue;
            boolean wet=g.faces()[f];
            if(!wet&&!Float.isFinite(runup[f]))continue;
            double wx=g.x()+i,wz=g.z()+j;
            if(wet&&!replaces(new BlockPos((int)wx,g.y(),(int)wz)))continue;
            float a=h[k],b=h[k+N],c=h[k+N+1],d=h[k+1];
            float floor=(float)(site.floor()-(g.y()+WATER_TOP)+0.018);
            if(Math.max(Math.max(a,b),Math.max(c,d))<=floor){if(wet)exposed++;continue;}
            a=Math.max(a,floor);b=Math.max(b,floor);c=Math.max(c,floor);d=Math.max(d,floor);
            if(!wet)flooded++;
            float x=(float)(wx-camX),z=(float)(wz-camZ),base=(float)(g.y()+WATER_TOP-camY);
            float dx=(d+c-a-b)*0.5f,dz=(b+c-a-d)*0.5f;
            float norm=(float)Math.sqrt(1+dx*dx+dz*dz);
            float nx=-dx/norm,ny=1/norm,nz=-dz/norm;
            // Raised tide is not a flowing fluid state. A positive wave used
            // to switch the whole tile to darker water_flow, even in still
            // source ocean. Native exposure always uses water_still here.
            float boundary=Math.min(Math.min(g.edge()[k],g.edge()[k+N]),Math.min(g.edge()[k+N+1],g.edge()[k+1]));
            float shade=g.upShade()*Math.clamp(1.0f+0.18f*(nz-nx)*boundary,0.82f,1.12f);
            // Match native tint alpha, cardinal top light and still-sprite UVs.
            // The true mesh displacement, not a material change, creates waves.
            int rgb=ARGB.scaleRGB(g.colors()[f],shade);
            var s=wet?still:flow; // only actual run-up uses moving-water texture
            float u0=s.getU0(),u1=s.getU1(),v0=s.getV0(),v1=s.getV1();
            int l=g.lights()[f];
            vertex(pose,v,x,base+a,z,u0,v0,rgb,l,nx,ny,nz);
            vertex(pose,v,x,base+b,z+1,u0,v1,rgb,l,nx,ny,nz);
            vertex(pose,v,x+1,base+c,z+1,u1,v1,rgb,l,nx,ny,nz);
            vertex(pose,v,x+1,base+d,z,u1,v0,rgb,l,nx,ny,nz);
            if(camY<g.y()+1.0+Math.max(Math.max(a,b),Math.max(c,d))){
                vertex(pose,v,x+1,base+d,z,u1,v0,rgb,l,-nx,-ny,-nz);
                vertex(pose,v,x+1,base+c,z+1,u1,v1,rgb,l,-nx,-ny,-nz);
                vertex(pose,v,x,base+b,z+1,u0,v1,rgb,l,-nx,-ny,-nz);
                vertex(pose,v,x,base+a,z,u0,v0,rgb,l,-nx,-ny,-nz);
            }
            count++;
        }
        renderedQuads=count;runupQuads=flooded;exposedQuads=exposed;
    }
    private static void vertex(PoseStack.Pose pose,VertexConsumer v,float x,float y,float z,float u,float w,
                               int color,int light,float nx,float ny,float nz){
        v.addVertex(pose,x,y,z).setColor(color).setUv(u,w)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,nx,ny,nz);
    }
}