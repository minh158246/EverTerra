package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** Five bounded, native additive 3D motifs rendered around the wielder, rather than particle clouds. */
public final class OlympianWeaponAuras {
    public static final RenderStateDataKey<Integer> KIND=RenderStateDataKey.create(()->"everterra:olympian_aura");
    private static final int GOLD=0xFFBB4A, BLUE=0x83DBFF, TEAL=0x44DAD2, RED=0xF44242, VIOLET=0xB35AFF, WHITE=0xFFFFE8;
    private OlympianWeaponAuras(){}
    public static void submit(PoseStack pose,SubmitNodeCollector nodes,int kind,float age,float height){
        if(kind<2||kind>=5)return;
        nodes.submitCustomGeometry(pose,RenderTypes.lightning(),(p,v)->draw(p.pose(),v,kind,age,Math.max(.5f,height)));
    }
    private static Vec3 ring(double a,double r,double y){return new Vec3(Math.cos(a)*r,y,Math.sin(a)*r);}
    private static void draw(Matrix4fc m,VertexConsumer v,int kind,float t,float h){
        switch(kind){
            case 0 -> { // Golden segments sweep around the waist, with twelve radial time marks.
                double phase=t*.038;float a=.55f+.13f*(float)Math.sin(t*.09);
                for(int k=0;k<2;k++){
                    double y=h*(k==0?.42:.56),r=k==0?.68:.74,spin=phase*(k==0?1:-1.25);
                    for(int i=0;i<3;i++)arc(m,v,spin+i*2*Math.PI/3,1.32,r,y,.012f,GOLD,a,12,0);
                }
                for(int i=0;i<12;i++){double q=phase+i*Math.PI/6;segment(m,v,ring(q,.69,h*.42),ring(q,i%3==0?.81:.76,h*.42),.011f,GOLD,.47f);}
            }
            case 1 -> { // Three primordial currents spiral about a violet broken orbit.
                for(int i=0;i<3;i++){double a=t*(i==1?-.087:.068)+i*Math.PI*2/3;arc(m,v,a,1.8,.77,h*(.32+i*.19),.019f,new int[]{GOLD,TEAL,RED}[i],.65f,18,.07);}
                for(int i=0;i<4;i++)arc(m,v,-t*.041+i*Math.PI/2,.94,.62,h*.54,.012f,VIOLET,.6f,10,.05);
                for(int i=0;i<5;i++){double a=t*.06+i*2*Math.PI/5;Vec3 q=ring(a,.83,h*(.53+.11*Math.sin(a*2)));segment(m,v,q,q.add(.04,.08,.025),.028f,VIOLET,.45f);}
            }
            case 2 -> { // Actual jagged miniature lightning filaments; rapid seeded reroute.
                var rng=RandomSource.createThreadLocalInstance((long)Math.floor(t/3)*88291L+743L);
                for(int a=0;a<3;a++){
                    double angle=t*.075+a*2*Math.PI/3;Vec3 prev=ring(angle,.67,h*.34);
                    for(int j=1;j<=5;j++){double f=j/5.0,q=angle+f*.9+(rng.nextDouble()-.5)*.32;Vec3 next=ring(q,.66+(rng.nextDouble()-.5)*.17,h*(.34+.43*f));segment(m,v,prev,next,.027f*(1-.3f*(float)f),0xffa713,.75f);segment(m,v,prev,next,.012f*(1-.3f*(float)f),0xffec72,.95f);if(j==3)segment(m,v,next,next.add(Math.cos(q)*.20,.15,Math.sin(q)*.20),.011f,0xfff4b0,.85f);prev=next;}
                }
            }
            case 3 -> { // Twin moving waves with crest foam, unmistakable sea motif.
                for(int side=0;side<2;side++){
                    double phase=-t*.06+side*Math.PI;Vec3 prev=null;
                    for(int j=0;j<=20;j++){double f=j/20.0,q=phase+f*2.25,y=h*.19+.22*Math.sin(f*Math.PI)*Math.sin(t*.09+f*2.2);Vec3 p=ring(q,.75+.07*Math.sin(f*Math.PI),y);if(prev!=null)segment(m,v,prev,p,.024f,TEAL,.46f);if(j>10&&j%2==0)segment(m,v,p,p.add(0,.045,0),.010f,WHITE,.63f);prev=p;}
                }
            }
            case 4 -> { // Two sinister branching red ember crowns slowly rise.
                for(int side=0;side<2;side++){
                    double phase=t*.034+side*Math.PI;Vec3 prev=null;
                    for(int j=0;j<=12;j++){double f=j/12.0,q=phase+f*.8,r=.64+.13*Math.sin(f*Math.PI),y=h*(.22+.47*f)+.045*Math.sin(t*.12+f*7);Vec3 p=ring(q,r,y);if(prev!=null)segment(m,v,prev,p,.018f*(1-.45f*(float)f),side==0?0x63dbb3:0x914cda,.58f);if(j==5||j==8)segment(m,v,p,p.add(Math.cos(q)*.13,.12,Math.sin(q)*.13),.008f,0xB5FFD9,.5f);prev=p;}
                }
                for(int i=0;i<4;i++)arc(m,v,t*.022+i*Math.PI/2,.54,.69,h*.16,.01f,0x8750bc,.4f,5,0);
            }
        }
    }
    private static void arc(Matrix4fc m,VertexConsumer v,double start,double span,double r,double y,float width,int color,float intensity,int count,double wave){
        Vec3 p=ring(start,r,y);
        for(int i=1;i<=count;i++){double f=i/(double)count;Vec3 q=ring(start+span*f,r,y+wave*Math.sin(f*2*Math.PI));segment(m,v,p,q,width,color,intensity*(.65f+.35f*(float)Math.sin(Math.PI*f)));p=q;}
    }
    private static void segment(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,float size,int color,float opacity){
        Vec3 d=b.subtract(a);if(d.lengthSqr()<1e-8)return;
        Vec3 u=d.cross(Math.abs(d.y)>.92*d.length()?new Vec3(1,0,0):new Vec3(0,1,0)).normalize(),w=d.cross(u).normalize();
        float r=((color>>16)&255)/255f,g=((color>>8)&255)/255f,blue=(color&255)/255f;
        for(int layer=0;layer<2;layer++){
            float width=size*(layer==0?2.2f:1f),alpha=opacity*(layer==0?.18f:.72f);
            Vec3 q=u.scale(width),s=w.scale(width);Vec3[] cross={q.add(s),q.subtract(s),q.scale(-1).subtract(s),s.subtract(q)};
            for(int i=0;i<4;i++){Vec3 x=cross[i],y=cross[(i+1)%4];vertex(m,v,a.add(x),r,g,blue,alpha);vertex(m,v,a.add(y),r,g,blue,alpha);vertex(m,v,b.add(y),r,g,blue,alpha);vertex(m,v,b.add(x),r,g,blue,alpha);}
        }
    }
    private static void vertex(Matrix4fc m,VertexConsumer v,Vec3 p,float r,float g,float b,float a){v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(r,g,b,a);}
}