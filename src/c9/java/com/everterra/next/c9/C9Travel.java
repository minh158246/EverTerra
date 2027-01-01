package com.everterra.next.c9;
import net.minecraft.commands.*;
import net.minecraft.network.chat.Component;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.minecraft.sounds.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.*;

public final class C9Travel {
    record Ride(int from,int to,long started){}
    static final Map<UUID,Ride> rides=new HashMap<>();
    static final Map<UUID,Integer> choices=new HashMap<>();
    static final Map<UUID,Long> next=new HashMap<>();
    static final Set<UUID> moving=new HashSet<>();
    record Viewpoint(BlockPos pos,float yaw,float pitch){}
    record Request(int id,long deadline,Viewpoint vista){}
    private static final Map<UUID,Request> pending=new HashMap<>();
    static final Map<UUID,Long> returns=new HashMap<>();
    static void disconnect(UUID id){C9ChaosTravel.disconnect(id);pending.remove(id);returns.remove(id);rides.remove(id);choices.remove(id);next.remove(id);moving.remove(id);}
    static void clear(){C9ChaosTravel.clear();pending.clear();returns.clear();rides.clear();choices.clear();next.clear();moving.clear();}
    public static boolean relocating(ServerPlayer p){return moving.contains(p.getUUID());}
    private static void say(ServerPlayer p,String s){p.sendOverlayMessage(Component.literal(s));}
    static String name(C9World w,int id){return id<0?"World Tree Heart":w.layout.layer(id).displayName();}
    private static boolean ready(ServerPlayer p,long t){
        if(next.getOrDefault(p.getUUID(),-1L)>t)return false;
        next.put(p.getUUID(),t+6);return true;
    }
    public static BlockPos landing(C9World w,ServerLevel l,int id){
        var origin=w.node(id);
        if(!l.hasChunkAt(origin)||!l.getBlockState(origin).is(C9.HEART))return null;
        for(int r=0;r<=4;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
            var base=origin.offset(x,0,z);
            if(!l.getBlockState(base).is(C9.HEART)&&!l.getBlockState(base).is(C9.APERTURE))continue;
            var pos=base.above();
            if(l.getBlockState(pos).isAir()&&l.getBlockState(pos.above()).isAir()&&
                l.getWorldBorder().isWithinBounds(pos)&&l.noCollision(null,new AABB(pos).expandTowards(0,1,0))&&
                l.players().stream().noneMatch(p->p.isAlive()&&p.distanceToSqr(Vec3.atBottomCenterOf(pos))<1.0))return pos;
        }
        return null;
    }
    static boolean land(C9World w,ServerPlayer p,int id){
        if(!p.isAlive()||p.isRemoved()||p.isPassenger()||p.isVehicle())return false;
        var l=p.level();var target=landing(w,l,id);if(target==null)return false;
        var u=p.getUUID();moving.add(u);
        try{
            if(!p.teleportTo(l,target.getX()+.5,target.getY(),target.getZ()+.5,Set.of(),p.getYRot(),0,false))return false;
            w.state.put("last:"+u,id);C9ChaosTravel.reset(w,u);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);p.extinguishFire();
            l.playSound(null,target,C9Sounds.cue("ascension_arrive"),SoundSource.PLAYERS,1.05f,.86f+Math.max(0,id)*.012f);
            l.sendParticles(ParticleTypes.END_ROD,p.getX(),p.getY()+1,p.getZ(),24,1,.6,1,.05);
            say(p,name(w,id));return true;
        }finally{moving.remove(u);}
    }
    public static boolean begin(ServerPlayer p,int id){
        var w=C9World.of(p.level());if(w==null||id< -1||id>9||!p.isAlive()||p.isRemoved()||p.isSpectator())return false;
        var u=p.getUUID();int from=w.nodeAt(p.blockPosition());
        if(from== -2||!p.level().getBlockState(w.node(from)).is(C9.HEART)){say(p,"Stand on a Yggdrasil node.");return false;}
        if(!p.isCreative()&&w.state.last(u)!=from)return false;
        if(id==from||rides.containsKey(u))return false;
        if(p.isPassenger()||p.isVehicle()){say(p,"Dismount before ascension.");return false;}
        if(id>=0&&(w.state.unlocked(u)&(1<<id))==0){
            say(p,"Locked. Attune a Norn Sigil in "+name(w,w.layout.layer(id).rule().requiredUnlock())+".");return false;
        }
        if(landing(w,p.level(),id)==null){say(p,"Destination obstructed. Stay at the current node.");return false;}
        C9View.send(w,p,1);
        rides.put(u,new Ride(from,id,p.level().getGameTime()));
        say(p,"Ascension to "+name(w,id)+" · stay on the dais");
        p.level().playSound(null,p.blockPosition(),C9Sounds.cue("ascension_charge"),SoundSource.PLAYERS,.95f,.9f);
        return true;
    }
    public static void interact(ServerPlayer p,BlockPos pos,boolean shrine){
        var l=p.level();var w=C9World.of(l);if(w==null||!p.isAlive()||!ready(p,l.getGameTime()))return;
        UUID u=p.getUUID();int id=w.layout.realm(pos.getY());
        if(C9ChaosTravel.allowed(w,u,p.getX(),p.getY(),p.getZ())){
            var site=w.mythic.named("chaos");
            if(site!=null&&pos.equals(w.mythic.worldPos(site).offset(0,0,72))&&!p.isShiftKeyDown())C9ChaosTravel.leave(p);
            return;
        }
        if(shrine){
            if(id<0||(w.state.unlocked(u)&(1<<id))==0)return;
            String k="sigil:"+u+":"+id;
            if(w.state.get(k,0)>0){say(p,"Already attuned.");return;}
            w.state.put(k,1);
            var opened=new ArrayList<String>();
            for(var q:w.layout.layers)if(q.rule().requiredUnlock()==id){
                w.state.unlock(u,q.layerId());opened.add(q.displayName());
            }
            int health=Math.min(100,w.state.get("vitality",60)+4);
            w.state.put("vitality",health);w.state.put("sap:"+id,Math.min(100,w.state.get("sap:"+id,35)+18));
            if(id==9)w.state.put("ragnarok",1);
            award(p,w);
            p.sendSystemMessage(Component.literal("Norn Sigil · "+(opened.isEmpty()?"World Tree restored":String.join(", ",opened))+" · Vitality "+health));
            return;
        }
        if(w.nodeAt(p.blockPosition())!=id)return;
        if(p.isShiftKeyDown()){
            int n=choices.getOrDefault(u,id);
            for(int i=0;i<11;i++){
                n=n==10?-1:n==9?(id==9&&w.mythic.named("chaos")!=null?10:-1):n+1;
                if(n==10)break;
                if(n!=id&&(n<0||(w.state.unlocked(u)&(1<<n))!=0))break;
            }
            choices.put(u,n);if(n==10){say(p,"Next: Primordial Void - right click to travel");return;}say(p,"Next · "+name(w,n)+" · Use to travel");return;
        }
        int to=choices.getOrDefault(u,id<0?2:-1);
        if(to==id)to=id<0?2:-1;
        choices.remove(u);if(to==10){C9ChaosTravel.enter(p);return;}begin(p,to);
    }
    private static void award(ServerPlayer p,C9World w){
        UUID id=p.getUUID();int n=w.state.fragments(id);
        if(n<9&&p.getInventory().add(new ItemStack(C9.FRAGMENT)))w.state.put("clues:"+id,n+1);
    }
    public static void compass(ServerPlayer p){
        var l=p.level();var w=C9World.of(l);if(w==null||!ready(p,l.getGameTime()))return;
        int realm=w.layout.realm(p.getBlockY());
        // Sneak + right-click gives a physical expedition bearing, never teleport.
        if(p.isShiftKeyDown()&&realm>=0&&(w.state.unlocked(p.getUUID())&(1<<realm))!=0){
            for(var e:w.expeditions)if(e.realm()==realm){
                double ex=w.tree.x()+e.worldX(0)-p.getX(),ez=w.tree.z()+e.worldZ(-C9BranchExpedition.R)-p.getZ();
                int compass=Math.floorMod((int)Math.round(Math.atan2(ex,-ez)*16/Math.TAU),16);
                String heading="N NNE NE ENE E ESE SE SSE S SSW SW WSW W WNW NW NNW".split(" ")[compass];
                int vertical=e.top()+1-p.getBlockY();
                String step=vertical>8?" · up "+vertical:vertical< -8?" · down "+(-vertical):"";
                say(p,C9ExpeditionChallenge.task(realm,e.seed()).profile().title()+" · "+heading+" "+Math.round(Math.hypot(ex,ez))+" blocks"+step);
                return;
            }
        }
        int bits=w.state.fragments(p.getUUID()),q=bits<2?4:bits<5?8:16;
        double x=w.tree.x()-p.getX(),z=w.tree.z()-p.getZ();
        int idx=Math.floorMod((int)Math.round(Math.atan2(x,-z)*q/Math.TAU),q)*16/q;
        String dir="N NNE NE ENE E ESE SE SSE S SSW SW WSW W WNW NW NNW".split(" ")[idx];
        say(p,"World Tree "+dir+" · "+(x*x+z*z<512*512?"Roots nearby":x*x+z*z<4096*4096?"Resonating":"Distant")+" · Fragments "+bits);
        // Surface echoes are physical relics, not free currency from repeated compass use.
        if(bits<5&&w.layout.realm(p.getBlockY())<0&&p.getBlockY()>=60)
            l.sendParticles(ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY()+1,p.getZ(),4,1,1,1,.02);
    }
    static void tick(ServerLevel l){
        var w=C9World.of(l);
        if(w==null||l.players().isEmpty())return;
        long t=l.getGameTime();
        if(t%20==0)C9Market.traders(l,w);
        for(var p:l.players()){
            UUID u=p.getUUID();var ride=rides.get(u);int y=p.getBlockY();
            if(!p.isAlive()||p.isRemoved()){disconnect(u);continue;}
            if((t+p.getId())%40==0)C9View.send(w,p,0);
            if(C9ChaosTravel.tick(w,p,t))continue;
            var request=pending.get(u);
            if(request!=null&&request.vista()!=null){
                var dest=request.vista().pos();
                if(!canView(p)||request.deadline()<t){
                    pending.remove(u);say(p,"Yggdrasil view cancelled.");
                }else if(l.hasChunkAt(dest)){
                    pending.remove(u);
                    if(!viewTree(p,w,request.vista()))say(p,"No clear viewpoint.");
                }else if(t%20==0)requestChunk(l,dest);
                continue;
            }
            if(p.isSpectator()){disconnect(u);continue;}
            if(request!=null){
                if(request.deadline()<t){pending.remove(u);say(p,"The roots are busy. Try again.");}
                else if(l.hasChunkAt(w.node(-1))){
                    pending.remove(u);
                    if(!land(w,p,request.id()))say(p,"Destination obstructed.");
                    continue;
                }else if(t%20==0)requestChunk(l,w.node(-1));
            }
            if(returns.containsKey(u)){
                if(returns.get(u)<t){returns.remove(u);say(p,"The roots are busy. Try again.");}
                else if(l.hasChunkAt(w.node(-1))){returns.remove(u);rescue(p,w);continue;}
            }
            if(ride!=null){
                long age=t-ride.started();
                if(w.nodeAt(p.blockPosition())!=ride.from()||p.isPassenger()||p.isVehicle()){
                    rides.remove(u);C9View.send(w,p,-1);l.playSound(null,p.blockPosition(),C9Sounds.cue("ascension_cancel"),SoundSource.PLAYERS,.75f,1);say(p,"Ascension cancelled.");
                }else if(age>=44){
                    rides.remove(u);
                    if(!land(w,p,ride.to()))say(p,"Destination blocked. Still at the original node.");
                }else if(age%2==0){
                    if(age==22)l.playSound(null,p.blockPosition(),C9Sounds.cue("ascension_flow"),SoundSource.PLAYERS,.9f,1);
                    for(int i=0;i<3;i++){
                        double a=age*.3+i*Math.TAU/3;
                        l.sendParticles(ParticleTypes.END_ROD,p.getX()+Math.cos(a)*1.5,p.getY()+age*.09,p.getZ()+Math.sin(a)*1.5,1,.02,.04,.02,.012);
                    }
                }
                continue;
            }
            if(!p.isCreative()&&!CelestialSeal.allowed(w.layout,w.state.last(u),y)){
                p.stopRiding();p.ejectPassengers();p.resetFallDistance();
                p.setDeltaMovement(Vec3.ZERO);p.syncVelocity=true;
                if(l.hasChunkAt(w.node(-1))||t%20==0)rescue(p,w);
                continue;
            }
            if(y>320||y< -128){
                int id=w.layout.realm(y);
                if(C9RealmCycle.active(w.layout.settings.realmRadius(),id,w.tree.squared(p.getBlockX(),p.getBlockZ())))
                    C9Environment.apply(l,w,p,id,t);
            }
        }
    }
    private static BlockPos lookout(C9World w){
        return new BlockPos(w.tree.x()+450,Math.max(192,w.tree.ground()+92),w.tree.z());
    }
    private static int vista(CommandSourceStack source,int id,int number) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p=source.getPlayerOrException();var w=require(source);
        if(!canView(p)){
            source.sendFailure(Component.literal("Use Creative or Spectator for the aerial view."));return 0;
        }
        if(rides.containsKey(p.getUUID())||returns.containsKey(p.getUUID())){
            source.sendFailure(Component.literal("Finish the current journey first."));return 0;
        }
        Viewpoint view;
        if(id<0)view=new Viewpoint(lookout(w),90,4);
        else{
            var places=w.fields.in(id);
            if(number>places.size()){
                source.sendFailure(Component.literal(name(w,id)+" · land sites: "+places.size()));return 0;
            }
            var s=places.get(number-1);
            var at=w.node(id).offset(s.x()-s.radius()*s.v(1,0),s.y()+6,s.z()-s.radius()*s.v(0,1));
            view=new Viewpoint(at,s.turn()*90f,15);
            send(source,name(w,id)+" · "+C9Outposts.name(id)+" · "+number+"/"+places.size()+" · "+at.toShortString());
        }
        pending.remove(p.getUUID());
        if(p.level().hasChunkAt(view.pos()))return viewTree(p,w,view)?1:0;
        pending.put(p.getUUID(),new Request(id,p.level().getGameTime()+1200,view));
        requestChunk(p.level(),view.pos());
        return send(source,"Loading viewpoint...");
    }
    private static boolean canView(ServerPlayer p){
        return p.isAlive()&&!p.isRemoved()&&(p.isSpectator()||p.isCreative()&&p.getAbilities().mayfly);
    }
    private static boolean viewTree(ServerPlayer p,C9World w,Viewpoint camera){
        var dest=camera.pos();
        var l=p.level();
        if(!l.getWorldBorder().isWithinBounds(dest))return false;
        for(int y=dest.getY();y<=dest.getY()+96;y++){
            var at=dest.atY(y);
            if(!l.getBlockState(at).isAir()||!l.getBlockState(at.above()).isAir()||!l.getBlockState(at.above(2)).isAir())continue;
            if(!p.teleportTo(l,at.getX()+.5,y,at.getZ()+.5,Set.of(),camera.yaw(),camera.pitch(),false))return false;
            p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);
            if(p.isCreative()){p.getAbilities().flying=true;p.onUpdateAbilities();}
            C9View.send(w,p,0);
            say(p,"Yggdrasil · "+at.toShortString());
            return true;
        }
        return false;
    }
    private static void requestChunk(ServerLevel l,BlockPos dest){
        l.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL,
            new net.minecraft.world.level.ChunkPos(dest.getX()>>4,dest.getZ()>>4),1);
    }
    static boolean rescue(ServerPlayer p,C9World w){
        if(rides.containsKey(p.getUUID())||!p.isAlive())return false;
        var l=p.level();var dest=w.node(w.state.last(p.getUUID()));
        if(!l.hasChunkAt(dest)){
            requestChunk(l,dest);
            returns.putIfAbsent(p.getUUID(),l.getGameTime()+200);
            say(p,"Calling the roots...");return false;
        }
        return land(w,p,w.state.last(p.getUUID()))||land(w,p,-1);
    }
    private static int send(CommandSourceStack s,String line){
        s.sendSuccess(()->Component.literal(line),false);return 1;
    }
    private static C9World require(CommandSourceStack s) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var w=C9World.of(s.getLevel());
        if(w==null)throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(Component.literal("Create a new Nine Heavens (C9) world.")).create();
        return w;
    }
    public static void commands(){
        CommandRegistrationCallback.EVENT.register((d,access,env)->{
            var root=Commands.literal("c9");
            root.then(Commands.literal("resources").executes(c->{
                var w=require(c.getSource());int id=w.layout.realm(BlockPos.containing(c.getSource().getPosition()).getY());
                return send(c.getSource(),id<0?"Surface: Nephrite, Stormvein, Cloudjade and Aether in their original biomes. /c9 resources <0-9>":C9Progression.GUIDE[id]);
            }).then(Commands.argument("id",IntegerArgumentType.integer(0,9)).executes(c->
                send(c.getSource(),C9Progression.GUIDE[IntegerArgumentType.getInteger(c,"id")]))));

            root.then(Commands.literal("return").executes(c->{
                var p=c.getSource().getPlayerOrException();var w=require(c.getSource());
                if(w.state.last(p.getUUID())<0)return send(c.getSource(),"Use a Norn Compass to find the Heart.");
                return rescue(p,w)?1:0;
            }));
            root.then(Commands.literal("travel").then(Commands.argument("id",IntegerArgumentType.integer(-1,9)).executes(c->
                begin(c.getSource().getPlayerOrException(),IntegerArgumentType.getInteger(c,"id"))?1:0)));
            root.then(Commands.literal("inspect").executes(c->{
                var w=require(c.getSource());var here=BlockPos.containing(c.getSource().getPosition());
                int id=w.layout.realm(here.getY());
                String where="Surface";
                if(id>=0){
                    where=name(w,id);
                    if(C9RealmCycle.active(w.layout.settings.realmRadius(),id,w.tree.squared(here.getX(),here.getZ()))){
                        var layer=w.layout.layer(id);
                        var local=C9RealmCycle.sample(layer,w.tree.x(),w.tree.z(),c.getSource().getLevel().getGameTime());
                        where+=" · "+local.describe(layer);
                    }else where+=" · outside branch region";
                }
                return send(c.getSource(),"C9 · "+where+" · Vitality "+w.state.get("vitality",60)+" · Shift-use to select · use to travel");
            }));
            java.util.function.Predicate<CommandSourceStack> op=Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);
            root.then(Commands.literal("vista").requires(op).executes(c->vista(c.getSource(),-1,1))
                .then(Commands.argument("id",IntegerArgumentType.integer(0,9))
                    .executes(c->vista(c.getSource(),IntegerArgumentType.getInteger(c,"id"),1))
                    .then(Commands.argument("number",IntegerArgumentType.integer(1))
                        .executes(c->vista(c.getSource(),IntegerArgumentType.getInteger(c,"id"),IntegerArgumentType.getInteger(c,"number"))))));
            var sites=Commands.literal("site");
            var siteId=Commands.argument("id",IntegerArgumentType.integer(0,9));
            for(var scale:C9Sites.Scale.values()){
                siteId.then(Commands.literal(scale.name().toLowerCase(Locale.ROOT)).executes(c->{
                    var w=require(c.getSource());var here=c.getSource().getPosition();
                    int id=IntegerArgumentType.getInteger(c,"id");
                    var nearest=w.sites.all().stream().filter(p->p.id()==id&&p.scale()==scale)
                        .min(Comparator.comparingDouble(p->Math.hypot(w.tree.x()+p.x()-here.x,w.tree.z()+p.z()-here.z)));
                    if(nearest.isEmpty())return send(c.getSource(),"No suitable site in this realm.");
                    var p=nearest.get();
                    var landing=w.node(id).offset(p.x(),p.y()+1,p.z());
                    return send(c.getSource(),name(w,id)+" · "+scale+" · "+landing.toShortString());
                }));
            }
            var district=Commands.argument("id",IntegerArgumentType.integer(0,9));
            district.then(Commands.argument("arm",IntegerArgumentType.integer(0,11)).executes(c->{
                var w=require(c.getSource());
                int id=IntegerArgumentType.getInteger(c,"id"),arm=IntegerArgumentType.getInteger(c,"arm");
                if(arm>=C9BranchDistricts.arms(id))return send(c.getSource(),"Last arm here is "+(C9BranchDistricts.arms(id)-1));
                int radius=C9BranchDistricts.siteRadius(id,1);
                var at=w.node(id).offset(C9BranchDistricts.siteX(id,arm,1),
                    C9BranchDistricts.sectionY(id,radius)+5,C9BranchDistricts.siteZ(id,arm,1));
                return send(c.getSource(),name(w,id)+" · "+C9Outposts.name(id)+" · "+at.toShortString());
            }));
            root.then(Commands.literal("locate").requires(op).then(sites.then(siteId))
                 .then(Commands.literal("district").then(district))
                .then(Commands.literal("expedition").then(Commands.argument("id",IntegerArgumentType.integer(0,9)).executes(c->{
                    var w=require(c.getSource());int id=IntegerArgumentType.getInteger(c,"id");
                    for(var s:w.expeditions)if(s.realm()==id){
                        var at=new BlockPos(w.tree.x()+s.worldX(0),s.top()+1,w.tree.z()+s.worldZ(-C9BranchExpedition.R));
                        return send(c.getSource(),C9ExpeditionChallenge.task(id,s.seed()).profile().title()+" - "+at.toShortString());
                    }
                    return send(c.getSource(),"Expeditions require a new P144.22 Nine Heavens world.");
                })))
                .then(Commands.literal("frontier").then(Commands.argument("id",IntegerArgumentType.integer(1,9)).executes(c->{
                    var w=require(c.getSource());var pos=c.getSource().getPosition();
                    int id=IntegerArgumentType.getInteger(c,"id");
                    var q=Frontier.findSite(w,id,(int)Math.floor(pos.x)-w.tree.x(),(int)Math.floor(pos.z)-w.tree.z());
                    if(q==null)return send(c.getSource(),"No outer landmark nearby; explore farther or use a new Nine Heavens world.");
                    var at=w.node(id).offset(q.x(),q.y()+1,q.z());
                    return send(c.getSource(),q.kind()+" · "+(2*q.radius()+1)+" blocks · "+at.toShortString());
                })))
                .then(Commands.literal("yggdrasil").executes(c->send(c.getSource(),"Yggdrasil Heart "+require(c.getSource()).node(-1).toShortString())))
                .then(Commands.literal("layer").then(Commands.argument("id",IntegerArgumentType.integer(0,9)).executes(c->
                    send(c.getSource(),"C9 layer "+require(c.getSource()).node(IntegerArgumentType.getInteger(c,"id")).above().toShortString())))));
            for(String cmd:List.of("layer","unlock"))root.then(Commands.literal(cmd).requires(op)
              .then(Commands.argument("id",IntegerArgumentType.integer(-1,9)).executes(c->{
                int id=IntegerArgumentType.getInteger(c,"id");var p=c.getSource().getPlayerOrException();var w=require(c.getSource());
                if(id>=0)w.state.unlock(p.getUUID(),id);
                if(cmd.equals("unlock"))return send(c.getSource(),"Unlocked "+name(w,id));
                if(!p.level().hasChunkAt(w.node(id))){
                    if(p.isSpectator())return send(c.getSource(),"Switch to Creative or Survival before travel.");
                    pending.put(p.getUUID(),new Request(id,p.level().getGameTime()+1200,null));
                    requestChunk(p.level(),w.node(id));return send(c.getSource(),"Loading Yggdrasil...");
                }
                return land(w,p,id)?1:0;
              })));
            for(String cmd:List.of("validate_geometry","validate_tree","validate_seals","test_travel"))
                root.then(Commands.literal(cmd).requires(op).executes(c->{
                    var s=c.getSource();var w=require(s);w.layout.validate();
                    if(!cmd.equals("validate_geometry")){
                        var l=s.getLevel();var t=w.tree;
                        if(!l.hasChunkAt(w.node(-1))){requestChunk(l,w.node(-1));s.sendFailure(Component.literal("Loading Yggdrasil. Run the check again at the Heart."));return 0;}
                        for(int id=-1;id<=9;id++){
                            var center=w.node(id);
                            if(!l.getBlockState(center).is(C9.HEART)||!l.getBlockState(center.above()).isAir()||
                              !l.getBlockState(center.east(3)).is(C9.APERTURE)||id>=0&&
                              !l.getBlockState(new BlockPos(t.x()-8,w.layout.layer(id).lowerBoundaryY(),t.z())).is(C9.SEAL)){
                                s.sendFailure(Component.literal("Invalid C9 node "+id));return 0;}
                        }
                    }
                    if(cmd.equals("test_travel")){
                        var p=s.getPlayerOrException();return begin(p,w.nodeAt(p.blockPosition())==2?-1:2)?1:0;
                    }
                    return send(s,"PASS "+cmd+" · 9 tiers + Nether Root");
                }));
            // The original module can register an operator-only "everterra" root
            // before this callback. A standalone root provides the same scoped
            // commands to Survival, without weakening any legacy permissions.
            d.register(root);
            d.register(Commands.literal("everterra").then(root));
        });
    }
}
