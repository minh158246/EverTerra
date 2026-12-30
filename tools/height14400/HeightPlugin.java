package com.everterra.height14400;
import java.util.*;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.extensibility.*;

/** Experimental ONLY. Changes packed coordinates globally; never load existing saves. */
public final class HeightPlugin implements IMixinConfigPlugin {
    public void onLoad(String p) { HeightProfileGuard.requireProfile(); }
    public String getRefMapperConfig(){return null;}
    public boolean shouldApplyMixin(String t,String m){return true;}
    public void acceptTargets(Set<String> a,Set<String> b){}
    public List<String> getMixins(){return null;}
    public void preApply(String t,ClassNode n,String m,IMixinInfo i){}
    public void postApply(String t,ClassNode n,String m,IMixinInfo i){
        int changed=0;
        if(t.equals("net.minecraft.core.BlockPos")){
            for(MethodNode method:n.methods) if(method.name.equals("<clinit>")) for(AbstractInsnNode ins:method.instructions.toArray()){
                if(ins instanceof LdcInsnNode ld && Integer.valueOf(30000000).equals(ld.cst)){ld.cst=8000000;changed++;}
            }
            if(changed!=1)throw new IllegalStateException("Height lab expected one BlockPos constant: "+changed);
                }else if(t.equals("net.minecraft.world.level.Level")){
            for(MethodNode method:n.methods) if(method.name.equals("isInWorldBoundsHorizontal")||method.name.equals("isInValidBoundsHorizontal")||method.name.equals("isInValidBounds")) for(AbstractInsnNode ins:method.instructions.toArray()) if(ins instanceof LdcInsnNode ld && ld.cst instanceof Integer v && Math.abs(v)==30000000){ld.cst=v<0?-8000000:8000000;changed++;}
            if(changed<4)throw new IllegalStateException("Height14400 missing Level bounds: "+changed);
        }else if(t.equals("net.minecraft.server.network.ServerGamePacketListenerImpl")){
            for(MethodNode method:n.methods) if(method.name.equals("clampHorizontal")) for(AbstractInsnNode ins:method.instructions.toArray()) if(ins instanceof LdcInsnNode ld && ld.cst instanceof Double v && Math.abs(v)==30000000d){ld.cst=v<0?-8000000d:8000000d;changed++;}
            if(changed!=2)throw new IllegalStateException("Height14400 missing packet bounds: "+changed);
        }else if(t.equals("net.minecraft.world.level.chunk.storage.SerializableChunkData")){
            for(MethodNode method:n.methods) for(AbstractInsnNode ins:method.instructions.toArray()) if(ins instanceof MethodInsnNode call && call.owner.equals("net/minecraft/nbt/CompoundTag")){
                if(method.name.equals("parse")&&call.name.equals("getByteOr")&&call.desc.equals("(Ljava/lang/String;B)B")){
                    AbstractInsnNode p=call.getPrevious(); while(p!=null&&p.getOpcode()<0)p=p.getPrevious();
                    AbstractInsnNode q=p==null?null:p.getPrevious();while(q!=null&&q.getOpcode()<0)q=q.getPrevious();
                    if(q instanceof LdcInsnNode ld&&"Y".equals(ld.cst)){call.name="getIntOr";call.desc="(Ljava/lang/String;I)I";changed++;}
                }
                if(method.name.equals("write")&&call.name.equals("putByte")&&call.desc.equals("(Ljava/lang/String;B)V")){
                    AbstractInsnNode p=call.getPrevious();while(p!=null&&p.getOpcode()<0)p=p.getPrevious();
                    if(p!=null&&p.getOpcode()==Opcodes.I2B){AbstractInsnNode field=p.getPrevious();while(field!=null&&field.getOpcode()<0)field=field.getPrevious();if(field instanceof FieldInsnNode f&&f.name.equals("y")&&f.owner.endsWith("$SectionData")){method.instructions.remove(p);call.name="putInt";call.desc="(Ljava/lang/String;I)V";changed++;}}
                }
            }
            if(changed!=2)throw new IllegalStateException("Height lab expected two section serialization patches: "+changed);
        }
        System.out.println("HEIGHT14400 PATCH "+t+" changes="+changed);
    }
}

