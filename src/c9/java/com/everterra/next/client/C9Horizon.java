package com.everterra.next.client;

import com.everterra.next.c9.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import static com.everterra.next.client.ApeironGeometry.*;

/** Low-detail geometry inside the far clip plane. Never loads the remote chunks.
 * A single uniform scale about the eye preserves the angular size of the landmark. */
public final class C9Horizon {
    private static ClientLevel active;
    private static C9View view;
    private static long start=-100;
    public static boolean hasBearer(ClientLevel level){return active==level&&view!=null&&view.bearer();}
    public static void register(){
        C9HorizonMesh.init();
        ClientPlayNetworking.registerGlobalReceiver(C9View.TYPE,(p,ctx)->{
            var level=ctx.client().level;
            if(level==null)return;
            if(active!=level)start=-100;
            view=p;active=level;
            if(p.event()==1)start=level.getGameTime();
            else if(p.event()<0)start=-100;
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->{
            active=null;view=null;start=-100;
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
            var mc=Minecraft.getInstance();var packet=view;
            if(packet==null||active==null||active!=mc.level||!active.dimension().equals(Level.OVERWORLD))return;
            var camera=ctx.levelState().cameraRenderState;Vec3 cam=camera.pos;
            if(chaosAt(active,cam))return;
            double age=active.getGameTime()+camera.cameraEntityPartialTicks-start;
            double x=packet.x()+.5-cam.x,z=packet.z()+.5-cam.z,d=Math.hypot(x,z);
            boolean overview=Boolean.getBoolean("c9.auditOverview")&&mc.player!=null&&mc.player.isSpectator();
            if(d>(overview&&packet.bearer()?21000:packet.bearer()?6500:4608))return;
            int y=(int)cam.y-packet.offset();
            double near=mc.options.renderDistance().get()*16;
            boolean distant=d>TreeScale.radius(y,Math.atan2(-z,-x))+near*.84;
            if(!distant&&(age<0||age>44||d>10))return;
            if(distant){
                boolean textured=d<1050||packet.bearer();
                double far=camera.depthFar;
                ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),textured?C9HorizonMesh.BACKGROUND:RenderTypes.debugQuads(),(pose,v)->{
                    var mesh=new C9HorizonMesh(pose,v,textured,HorizonProjection.of(d,near),far);
                    if(!mesh.replay(cam,packet,near,overview)){
                        horizon(mesh,cam,packet,x,z,d,near,overview);
                        mesh.finish();
                    }
                });
                return;
            }
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.debugQuads(),(pose,v)->{
                Mesh m=new Mesh(pose.pose(),v,1);
                {
                    double floor=packet.ground();
                    for(int id=0;id<=9;id++){
                        int test=C9.layout.layer(id).logicalCenterDepth()+packet.offset();
                        if(Math.abs(test-cam.y)<12)floor=test;
                    }
                    Vec3 center=new Vec3(x,floor+1.03-cam.y,z);Plane plane=basis(Y);
                    double intensity=ease(age/13.)*ease((44-age)/10.);
                    for(int k=0;k<3;k++){
                        Vec3 prev=null;
                        for(int t=0;t<=30;t++){
                            double f=t/30.,angle=f*TAU*1.6+age*.16+k*TAU/3;
                            double r=2.8+1.4*Math.sin(f*Math.PI)+.18*Math.sin(age*.2+f*7);
                            Vec3 vtx=center.add(plane.point(angle,r,0)).add(0,.2+f*(5+3*intensity),0);
                            if(prev!=null)m.beam(prev,vtx,.035+.045*Math.sin(f*Math.PI),k==1?GOLD:MINT,(float)(.75*intensity),6);
                            prev=vtx;
                        }
                    }
                    for(int i=0;i<9;i++){
                        double a=i*TAU/9+age*.035;
                        Vec3 mark=center.add(plane.point(a,4.05,0)).add(0,.10,0);
                        m.beam(mark,mark.add(plane.point(a+.8,.26,0)),.065,GOLD,(float)intensity,4);
                    }
                }
            });
        });
    }
    public static int skyTint(int id){return id>=0&&id<=9?C9SkyStyle.of(id).sky():0xa9bde1;}
    public static boolean chaosAt(ClientLevel l,Vec3 cam){
        var p=view;if(active!=l||p==null||!p.mythic())return false;
        int floor=C9MythicLayout.chaosFloor(p.offset());
        return floor!=Integer.MIN_VALUE&&cam.y>=floor-26&&Math.hypot(cam.x-p.x()-C9MythicLayout.CHAOS_X,cam.z-p.z()-C9MythicLayout.CHAOS_Z)<168;
    }
    public static int realmFor(ClientLevel level,Vec3 camera){
        var p=view;
        if(p==null||active!=level||!level.dimension().equals(Level.OVERWORLD))return -1;
        return C9SkyStyle.realmAt(camera.y-p.offset());
    }
    /** Only the aerial approach to physical branches needs the native fog edge
     * moved off the last loaded block. Ground weather and other realms stay unchanged. */
    public static boolean bearerGap(ClientLevel level,Vec3 camera){
        var p=view;
        if(p==null||!p.bearer()||active!=level||!level.dimension().equals(Level.OVERWORLD))return false;
        int realm=realmFor(level,camera);
        if(realm<0)return false;
        double x=camera.x-p.x(),z=camera.z-p.z(),d=Math.hypot(x,z);
        if(d>=6500)return false;
        double dy=camera.y-p.offset()-C9SkyStyle.center(realm);
        if(Math.abs(dy)>208)return true;
        // Towns sit on the playable boughs. Keep their exit roads visible
        // through the last loaded ring too. Away from the tree use normal fog.
        return d>=110&&d<TreeScale.length(realm)+72
            &&Math.abs(dy-C9BranchDistricts.roadY(realm,d))<76
            &&TreeScale.branch(realm,(int)Math.round(x),(int)Math.round(z),d)<80;
    }
    public static int cloudHeight(int id){var p=view;return C9SkyStyle.cloudHeight(id,p==null?0:p.offset());}
    public static C9RealmCycle cycle(ClientLevel level,int id){
        var p=view;
        if(id<0||p==null||level!=active)return null;
        return C9RealmCycle.sample(C9.layout.layer(id),p.x(),p.z(),level.getGameTime());
    }
    public static boolean sectionVisible(ClientLevel level,Vec3 camera,int sectionY){
        var p=view;
        if(p==null||active!=level||!level.dimension().equals(Level.OVERWORLD))return true;
        if(Boolean.getBoolean("c9.auditOverview")&&Minecraft.getInstance().player!=null&&Minecraft.getInstance().player.isSpectator())return true;
        if(chaosAt(level,camera)){int floor=C9MythicLayout.chaosFloor(p.offset());return sectionY+16>=floor-32&&sectionY<=floor+120;}
        return C9SkyStyle.sectionVisible(camera.y-p.offset(),sectionY+8-p.offset());
    }
    private static void horizon(C9HorizonMesh m,Vec3 eye,C9View q,double x,double z,double d,double near,boolean overview){
        var projection=HorizonProjection.of(d,near);
        double s=projection.scale();
        Vec3 center=new Vec3(x,q.offset()-eye.y,z).scale(s);
        int fog=0x9bbbc4;
        int skyRealm=C9SkyStyle.realmAt(eye.y-q.offset());
        if(skyRealm>=0)fog=C9SkyStyle.of(skyRealm).fog();
        double reach=q.bearer()?(overview?21000:6500):4608;
        double mist=overview?.045:.065+.34*ease(d/reach);
        float opacity=(float)(.98*ease((reach-d)/900));
        double logicalY=eye.y-q.offset();
        int realm=skyRealm;int detail=d>2000?0:d>900?1:2;int sectors=detail==0?24:detail==1?36:72,step=detail==0?144:detail==1?96:48;
        // Visible bole fades into the surrounding sky; do not draw far-away layer silhouettes.
        int trunkBottom=overview?-1728:(int)Math.max(-1728,logicalY-d*1.8-800);
        int crownTop=Math.min(14254,NineHeavens.MAX-q.offset()-10);
        int trunkTop=overview?crownTop:(int)Math.min(crownTop,logicalY+d*1.8+800);
        // The World Tree is continuous. Clip the worlds, never saw the trunk
        // off at the sky-band boundary. This proxy loads no foreign sections.
        if(!overview&&!q.bearer()){
            int centerY=realm<0?0:C9SkyStyle.center(realm);
            if(realm!=0)trunkBottom=Math.max(trunkBottom,centerY-768);
            if(realm!=9)trunkTop=Math.min(trunkTop,centerY+768);
        }
        for(int y=Math.max(-1728,trunkBottom);y<Math.min(crownTop,trunkTop);y+=step){
            if(Math.abs(y+q.offset()-eye.y)>d*2+800)continue;
            int top=Math.min(y+step,Math.min(crownTop,trunkTop));
            for(int i=0;i<sectors;i++){
                double a=i*TAU/sectors,b=(i+1)*TAU/sectors,twist=y*.00047;
                double v=twist+.00047*(top-y);
                double grain=.5+.5*Math.sin(a*9+twist*3+.42*Math.sin(y*.0031+a*3));
                double vertical=Math.abs(y-logicalY);
                double haze=overview?mist:Math.min(.94,mist+.72*ease(vertical/(d+1000)));
                if(q.bearer()&&!overview)haze=Math.max(haze,.91*ease((vertical-630)/(d*.55+440)));
                int dark=realm==0?0x352321:realm>=8?0x283b35:0x2c231c;
                int bark=realm==0?0x875b43:realm==1?0x68615b:realm>=8?0x756b53:0x947249;
                int c=mix(mix(dark,bark,grain*.72+.13*Math.sin(a*27+y*.0023)),fog,haze+.07*Math.sin(a+twist));
                if(q.bearer()&&(overview||d>990)){
                    m.quad(bole(center,y,a+twist,s),bole(center,top,a+v,s),bole(center,top,b+v,s),bole(center,y,b+twist,s),c,opacity,0);
                    continue;
                }
                m.quad(edge(center,y,a+twist,s),edge(center,top,a+v,s),edge(center,top,b+v,s),edge(center,y,b+twist,s),c,opacity,0);
                if(i%(sectors/6)==0&&Math.sin(a*5+y*.0016)>.18){
                    Vec3 low=edge(center,y,a+twist,s),high=edge(center,top,a+v,s);
                    m.beam(low,high,2.4*s,i%2==0?0x987445:0x437867,opacity,4);
                }
            }
        }
        // Ground roots are part of the real tree too; show their silhouettes while keeping other realms hidden.
        if(realm<0&&Math.abs(eye.y-q.ground())<420){
            for(int arm=0;arm<10;arm++){
                Vec3 prev=center.add(0,(q.ground()-q.offset()+108)*s,0);
                double pa=arm*TAU/10+TreeScale.bend(0,0),pr=53;
                int steps=detail==0?8:12;
                for(int k=1;k<=steps;k++){
                    double f=k/(double)steps,r=590*f,a=arm*TAU/10+TreeScale.bend(0,r);
                    double width=46*(1-f)+7;
                    Vec3 to=center.add(r*s*Math.cos(a),(q.ground()-q.offset()+108*(1-f)*(1-f)-26*f)*s,r*s*Math.sin(a));
                    if(projection.distant(to.horizontalDistance(),width))m.branch(prev,to,pa,a,pr*s,width*s,0x674931,fog,mist,opacity,detail==2?10:6,arm);
                    prev=to;pa=a;pr=width;
                }
            }
        }
        if(q.bearer())bearer(m,projection,center,realm,overview,detail,fog,mist,opacity,q.offset());
        for(var layer:C9.layout.layers){
            int id=layer.layerId(),y=layer.logicalCenterDepth();
            if((!overview&&id!=realm)||Math.abs(y+q.offset()-eye.y)>d*2+600)continue;
            int count=id==9?12:id==0?10:8;
            double length=TreeScale.length(id);
            // Render the floating realm around the bole as a broken shelf with a shaded underside.
            int tint=C9SkyStyle.of(id).fog();
            int earth=mix(id==3?0x483266:id==0?0x802920:0x352d39,tint,.19);
            int land=mix(switch(id){
                case 0->0xcd5625;case 1->0x745067;case 3->0x997bac;case 4->0xd6edf4;
                case 5->0x239ea7;case 6->0xf0d7b3;case 9->0x387965;default->0x598253;
            },fog,mist);
            double radius=C9.layout.settings.realmRadius();
            if(d>radius+near*.84&&(!q.bearer()||!overview&&d<1700)){
                for(int k=0;k<11;k++){
                    double a=k*TAU/11+id*2.9;
                    double f=hash(k,id);
                    if(id==3&&f<.25)continue;
                    Vec3 island=center.add(radius*.54*s*Math.cos(a),s*(y+f*25-10),radius*.54*s*Math.sin(a));
                    mass(m,island,(.33+f*.14)*radius*s,(id==4||id==7?105:50)*s*(1+f*.5),a,earth,land,opacity);
                }
            }
            if(q.bearer()&&(overview||d>2250))continue;
            // The two real districts per branch have distant roof silhouettes at their actual coordinates.
            for(int arm=0;arm<count;arm++)for(int site=0;site<2;site++){
                int sx=C9BranchDistricts.siteX(id,arm,site),sz=C9BranchDistricts.siteZ(id,arm,site);
                if((id==1||id==5||id==6)&&Math.hypot(sx-TreeScale.COURT,sz)<88)continue;
                int rr=C9BranchDistricts.siteRadius(id,site);
                Vec3 at=center.add(s*sx,s*(y+C9BranchDistricts.sectionY(id,rr)+5),s*sz);
                if(!projection.distant(at.horizontalDistance(),26))continue;
                mass(m,at,26*s,5*s,arm*1.03,mix(0x3e2824,fog,mist),mix(0x80634a,fog,mist),opacity);
                for(int h=-1;h<=1;h+=2){
                    Vec3 p=at.add(9*s*h,6*s,-8*s);
                    m.beam(p,p.add(0,9*s,0),5*s,mix(0xb79b6e,fog,mist),opacity,4);
                    mass(m,p.add(0,9*s,0),8*s,5*s,arm,0x413331,mix(id>=8?0x318680:0xb98754,fog,mist),opacity);
                }
            }
            for(int arm=0;arm<count;arm++){
                Vec3 prev=center.add(0,y*s,0);
                Vec3 lower=center.add(0,(y-118)*s,0);
                double previousAngle=arm*TAU/count+TreeScale.bend(id,0),previousRadius=(id==0?54:id>=8?34:23)+5,previousArchRadius=29;
                // A coarse ring used to skip up to 170 blocks whenever the far
                // endpoint landed inside the view radius. Refine the near arm
                // only, then let native blocks depth-test across the overlap.
                double heading=arm*TAU/count+TreeScale.bend(id,d);
                boolean local=q.bearer()&&Math.cos(heading-Math.atan2(-z,-x))>.84&&d<length+near+220;
                int divisions=local?(int)Math.ceil(length/120.):1;
                int steps=12*divisions;
                for(int k=1;k<=steps;k++){
                    double f=(double)k/steps,r=f*length;
                    double a=arm*TAU/count+TreeScale.bend(id,r);
                    Vec3 to=center.add(s*r*Math.cos(a),s*(y+(id==0?-56-65*f:55+90*f+11*Math.sin(r*.012+id))),s*r*Math.sin(a));
                    double branchRadius=(id==0?54:id>=8?34:23)*(1-f)+5;
                    if(local?Math.max(prev.horizontalDistance(),to.horizontalDistance())>s*Math.max(near*.48,branchRadius+5):
                        projection.distant(to.horizontalDistance(),branchRadius)){
                        m.branch(prev,to,previousAngle,a,previousRadius*s,branchRadius*s,switch(id){case 0->0x55342b;case 1->0x41403c;case 4->0x56534a;case 8,9->0x3b4d3e;default->0x483629;},fog,mist,opacity,detail==0?6:detail==1?8:10,arm);
                    }
                    if(id>0&&f<=.68){
                        double t=ease(Math.clamp((f-.06)/.62,0,1));
                        double nativeY=55+90*f;
                        Vec3 arch=center.add(s*r*Math.cos(a),s*(y-118*(1-t)+nativeY*t),s*r*Math.sin(a));
                        double nextArchRadius=7+29*(1-t);
                        if(local?Math.max(lower.horizontalDistance(),arch.horizontalDistance())>s*Math.max(near*.48,nextArchRadius+5):
                            projection.distant(arch.horizontalDistance(),nextArchRadius))
                            m.branch(lower,arch,previousAngle,a,previousArchRadius*s,nextArchRadius*s,0x4a3125,fog,mist*.85,opacity,detail==0?6:9,arm+17);
                        previousArchRadius=nextArchRadius;
                        lower=arch;
                    }
                    if((id==2||id==4||id==5||id==7)&&f>.35&&f<.92&&k%(2*divisions)==0&&hash(arm,k/divisions)>.40&&projection.distant(to.horizontalDistance(),65)){
                        int leaf=switch(id){case 4->0x355e53;case 5->0x64ad89;case 7->0x3e6e35;default->0x58874a;};
                        foliage(m,to.add(0,12*s,0),47*s,a,mix(0x234b37,fog,mist),mix(leaf,fog,mist),opacity,detail);
                    }
                    prev=to;previousAngle=a;previousRadius=branchRadius;
                }
                if(id>=8)C9Canopy.draw(m,projection,center,id,-1,arm,detail,q.offset(),fog,mist,opacity);
            }
            if(id==9)upperCrown(m,center,projection,fog,mist,opacity,detail,q.offset());
        }
    }
    // Reuse the physical spline control points, not a second set of painted branches.
    // All gameplay rendering is clipped to the camera's sky, including the gap.
    private static void bearer(C9HorizonMesh m,HorizonProjection projection,Vec3 origin,int realm,
                               boolean overview,int detail,int fog,double haze,float opacity,int offset){
        double s=projection.scale();
        int ceiling=NineHeavens.MAX-offset-2;
        for(var path:RealmBearer.LIMBS){
            // Keep complete forks together when the stem dips below the
            // half-gap. Do not expose another realm or its terrain.
            if(!overview&&path.realm()>=0&&path.realm()!=realm)continue;
            int lod=overview?0:detail==0?1:2;
            int brown=path.material()==RealmBearer.ROOT?0x633629:path.material()==RealmBearer.CROWN?0x695337:0x664128;
            if(!overview){
                for(int j=0;j<=8;j++){
                    if(origin.add(path.at(j/8.).scale(s)).horizontalDistance()/s<path.base()+projection.loaded()+260){
                        lod=3;
                        break;
                    }
                }
            }
            // Build the immutable logical rings only once per limb/LOD, rather
            // than evaluating splines, tangents and trigonometry every frame.
            var geometry=BearerMeshRings.of(path,lod);
            Vec3[] last=null;
            var rings=geometry.rings();
            int segments=geometry.segments();
            for(int j=0;j<rings.length;j++){
                if(geometry.heights()[j]>ceiling||(!overview&&path.realm()<0&&C9SkyStyle.realmAt(geometry.heights()[j])!=realm)){last=null;continue;}
                Vec3[] ring=new Vec3[segments];
                for(int k=0;k<segments;k++)ring[k]=origin.add(rings[j][k].scale(s));
                if(last!=null)for(int k=0;k<segments;k++){
                    int n=(k+1)%segments;
                    double grain=geometry.grain()[k];
                    m.quad(last[k],ring[k],ring[n],last[n],mix(mix(brown,0xb58b58,grain),fog,haze),opacity,0);
                }
                last=ring;
            }
        }
        for(var lobe:RealmBearer.LEAVES){
            var pt=lobe.center();
            if(pt.y>ceiling||(!overview&&lobe.realm()!=realm))continue;
            var at=origin.add(pt.scale(s));
            if(!projection.distant(at.horizontalDistance(),lobe.radius()))continue;
            int tint=switch(lobe.realm()){case 4->0x4f8477;case 5->0x4b926c;case 8->0xba7284;case 9->0x64934c;default->0x668939;};
            // The individual physical lobes already form branching crowns; a
            // more faceted mid-LOD ring preserves their rounded shoulders.
            int shade=mix(0x1c3929,tint,.25);
            mass(m,at,lobe.radius()*s,lobe.height()*s,pt.x*.016,mix(shade,fog,haze),mix(tint,fog,haze),opacity,overview?1:Math.max(1,detail));
        }
        for(int id=0;id<=9;id++){
            if(!overview&&realm!=id)continue;
            var q=RealmBearer.CORES.get(id);
            var at=origin.add(s*q.x(),s*RealmBearer.level(id),s*q.z());
            if(!projection.distant(at.horizontalDistance(),q.rx()*(overview?1.06:1.20)))continue;
            int surface=switch(id){case 0->0x954630;case 1->0x534653;case 2->0x78a24a;
                case 3->0x9485b0;case 4->0xd5e3ec;case 5->0x368ba1;case 6->0xe5d7ae;
                case 7->0x987039;case 8->0x57904c;default->0x5e8755;};
            // Deepest rock is a visual keel only. Playable terrain stays in 384 blocks.
            Vec3[] prev=null;
            int steps=overview?28:36;
            // Irregular stepped cliff bands and asymmetric continental relief.
            // A proxy, not a solid extra terrain layer; the playable band is unchanged.
            double[] widths={0,.28,.49,.78,.96,1,.84,.56,.27,0};
            double[] heights={-615,-486,-324,-196,-108,-12,22,57,94,79};
            double relief=switch(id){case 4,7->85;case 3,9->66;case 0,1,6->42;case 5->16;default->48;};
            for(int j=0;j<widths.length;j++){
                double width=widths[j],y=heights[j];
                Vec3[] ring=new Vec3[steps];
                for(int k=0;k<steps;k++){
                    double a=k*TAU/steps;
                    double noise=.10*Math.sin(3*a+id)+.06*Math.sin(7*a-id)+.035*Math.cos(11*a);
                    double f=width*(1+noise);
                    double ridge=.56*Math.sin(3*a+id+j*.5)+.32*Math.sin(7*a-id-j*.4);
                    double h=j<=5?y+width*noise*380:y+relief*ridge*width;
                    double lean=y*.35+Math.sin(id*2.1)*y*.22;
                    ring[k]=at.add((f*q.rx()*Math.cos(a+j*.022)+lean)*s,h*s,f*q.rz()*Math.sin(a+j*.022)*s);
                }
                if(prev!=null)for(int k=0;k<steps;k++){
                    int n=(k+1)%steps;
                    double mineral=.5+.5*Math.sin(k*.82+id*1.7);
                    int base=j<=5?mix(0x30242b,0x80684e,j*.105+.13*mineral):mix(surface,id==4?0xe8f1f7:0x263e28,.1+.16*mineral);
                    m.quad(prev[k],ring[k],ring[n],prev[n],mix(base,fog,haze),opacity,j<=5?2:1);
                }
                prev=ring;
            }
        }
    }
    // Distant tiers reproduce the shared native crown profile. Draw only from Layer9.
    private static void upperCrown(C9HorizonMesh m,Vec3 center,HorizonProjection projection,int fog,double mist,float opacity,int detail,int offset){
        double s=projection.scale();
        int floor=13824,limit=Math.min(NineHeavens.MAX-offset-10,floor+490);
        for(int tier=0;tier<TreeScale.UPPER_CROWN_TIERS;tier++){
            int arms=TreeScale.crownArms(tier),len=TreeScale.crownLength(tier),steps=detail==0?7:detail==1?9:12;
            if(floor+TreeScale.crownHeight(tier,0)>limit-6)continue;
            for(int arm=0;arm<arms;arm++){
                double a0=arm*TAU/arms+TreeScale.crownBend(tier,0);
                Vec3 prev=center.add(0,(floor+TreeScale.crownHeight(tier,0))*s,0);
                double pa=a0,pr=TreeScale.crownRadius(tier,0);
                for(int k=1;k<=steps;k++){
                    double f=k/(double)steps,r=len*f,a=arm*TAU/arms+TreeScale.crownBend(tier,r);
                    int yy=floor+TreeScale.crownHeight(tier,r);
                    if(yy>limit-6)break;
                    Vec3 pos=center.add(r*s*Math.cos(a),yy*s,r*s*Math.sin(a));
                    double radius=TreeScale.crownRadius(tier,r);
                    if(projection.distant(pos.horizontalDistance(),radius)){
                        m.branch(prev,pos,pa,a,pr*s,radius*s,0x594333,fog,mist,opacity,detail==0?5:8,arm+tier*31);
                    }
                    prev=pos;pa=a;pr=radius;
                }
                C9Canopy.draw(m,projection,center,9,tier,arm,detail,offset,fog,mist,opacity);
            }
        }
        // Irregular volumetric crowns correspond to the same actual, indexed leaf vaults.
        for(var g:com.everterra.next.c9.C9CrownGroves.all()){
            int h=g.fittedHeight(offset);if(h<12)continue;
            Vec3 p=center.add(g.x()*s,(floor+g.bottom()+h)*s,g.z()*s);
            if(!projection.distant(p.horizontalDistance(),g.radius()+10))continue;
            int shade=g.tier()==2?0x345147:0x1d4233;
            int sun=g.tier()==2?0xbcc986:g.tier()==1?0x7eaa64:0x578d58;
            double variation=hash(g.arm(),g.x()+g.z());
            mass(m,p,g.radius()*s,h*s,g.arm()*.73+g.tier(),
                mix(shade,fog,mist*.85),mix(mix(sun,0xc0d68c,variation*.16),fog,mist),opacity,2);
            Vec3 stem=center.add(g.x()*s,(floor+g.branchY()+4)*s,g.z()*s);
            m.beam(stem,p.add(0,-h*s*.72,0),9*s,mix(0x725943,fog,mist),opacity,7);
            for(int i=0;i<3;i++){
                double a=g.forkAngle(i),r=g.forkLength();
                Vec3 end=center.add((g.x()+Math.cos(a)*r)*s,(floor+g.bottom()+h*.5)*s,(g.z()+Math.sin(a)*r)*s);
                m.branch(stem,end,a,a,13*s,3*s,0x725943,fog,mist,opacity,6,g.arm()+i);
            }
        }
    }
    // Build an irregular volumetric crown out of overlapping shaded lobes, not a single flat disc.
    private static void foliage(C9HorizonMesh m,Vec3 c,double radius,double phase,int shade,int leaf,float alpha,int detail){
        mass(m,c,radius*.86,radius*.51,phase,shade,leaf,alpha,detail);int lobes=detail==0?2:detail==1?3:5;
        for(int j=0;j<lobes;j++){
            double a=phase+j*TAU/lobes;
            double h=.5+.5*Math.sin(phase*4+j*2.7);
            Vec3 p=c.add(Math.cos(a)*radius*.55,(-.09+.44*h)*radius,Math.sin(a)*radius*.55);
            mass(m,p,radius*(.42+.18*h),radius*(.24+.23*h),a*.73,
                mix(shade,leaf,.12),mix(leaf,0xd3e5a1,h*.18),alpha,detail);
        }
    }
    // Four irregular rings form a volumetric lobe with underside shading, rounded shoulders
    // and a flattened jagged crest, matching the solid/faceted Minecraft tree language.
    private static void mass(C9HorizonMesh m,Vec3 c,double radius,double height,double phase,int base,int top,float alpha){
        mass(m,c,radius,height,phase,base,top,alpha,1);
    }
    private static void mass(C9HorizonMesh m,Vec3 c,double radius,double height,double phase,int base,int top,float alpha,int detail){
        int n=detail==0?6:detail==1?8:12;
        double[] widths=detail==0?new double[]{.42,1,.48}:detail==1?new double[]{.28,.86,1,.43}:new double[]{.26,.73,1,.81,.34};
        double[] heights=detail==0?new double[]{-.78,0,.79}:detail==1?new double[]{-1,-.35,.25,.82}:new double[]{-1,-.58,-.02,.44,.83};
        int layers=widths.length;
        Vec3[][] rings=new Vec3[layers][n];
        for(int j=0;j<layers;j++)for(int i=0;i<n;i++){
            double a=i*TAU/n+phase+j*.05;
            double r=radius*widths[j]*(.91+.10*Math.sin(phase*3+a*5)+.05*Math.cos(a*9));
            rings[j][i]=c.add(Math.cos(a)*r,height*(heights[j]+.07*Math.sin(a*3+phase)),Math.sin(a)*r);
        }
        for(int j=0;j<layers-1;j++)for(int i=0;i<n;i++){
            int k=(i+1)%n;double a=i*TAU/n+phase;
            int col=mix(base,top,.12+j*.70/Math.max(1,layers-2)+.08*Math.sin(a+phase));
            m.q(rings[j][i],rings[j+1][i],rings[j+1][k],rings[j][k],col,alpha);
        }
        Vec3 low=c.add(0,-height*1.03,0),high=c.add(0,height*.88,0);
        for(int i=0;i<n;i++){
            int k=(i+1)%n;
            m.q(low,rings[0][i],rings[0][k],low,base,alpha);
            m.q(rings[layers-1][i],high,high,rings[layers-1][k],top,alpha);
        }
    }
    private static Vec3 bole(Vec3 c,int y,double a,double s){
        double r=BearerBole.radius(y,a)*s;
        return c.add(r*Math.cos(a),y*s,r*Math.sin(a));
    }
    private static Vec3 edge(Vec3 c,int y,double a,double s){
        double r=TreeScale.radius(y,a)*s;
        return c.add(r*Math.cos(a),y*s,r*Math.sin(a));
    }
}
