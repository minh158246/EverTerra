package com.everterra.next.c9;

import java.util.*;

/** Optional, deterministic, player-local expedition tasks. Pure state machine:
 * no tick loop, no world loads, no requirement to unlock a realm or summon a god.
 * Three physical stations and a separate altar. Reset never grants loot. */
final class C9ExpeditionChallenge {
    static final int CLAIMED=127, TICK_MASK=(1<<30)-1;
    record Profile(String title,String[] station,String reward,int rewardCount,String mode,int crouchMask,int limitTicks) {}
    static final Profile[] PROFILES={
        new Profile("Cinder cooling valves",new String[]{"Furnace","Vent","Cistern"},"minecraft:blaze_powder",2,"ordered",0,0),
        new Profile("Styx burial rites",new String[]{"Grave","Ferryman","Ossuary"},"minecraft:crying_obsidian",3,"survey",7,0),
        new Profile("Waystation supplies",new String[]{"Granary","Forge","Archive"},"minecraft:iron_ingot",4,"survey",0,0),
        new Profile("Echo reversal",new String[]{"Origin","Echo","Future"},"minecraft:echo_shard",2,"reverse",0,0),
        new Profile("Mountain pilgrimage",new String[]{"Trail","Frost","Refuge"},"everterra_next:stormshard",2,"ordered",2,0),
        new Profile("Tidal treasury valves",new String[]{"Intake","Sluice","Outlet"},"everterra_next:cloudjade_shard",2,"timed",0,1200),
        new Profile("Oracle's conductors",new String[]{"Dawn","Zenith","Dusk"},"everterra_next:aether_crystal",1,"ordered",0,0),
        new Profile("Fossil survey",new String[]{"Track","Fang","Rib"},"minecraft:diamond",2,"survey",4,0),
        new Profile("Spirit spring rite",new String[]{"Moss","Blossom","Spring"},"minecraft:golden_apple",1,"survey",4,0),
        new Profile("Astral orbit",new String[]{"Axis","Star","Crown"},"everterra_next:adamant_ingot",1,"orbit",0,0)
    };
    record Task(Profile profile,int[] clue,int[] order,int goal) {
        boolean survey(){return profile.mode.equals("survey");}
        String list(int[] route){var j=new StringJoiner(" → ");for(int k:route)j.add(profile.station[k]);return j.toString();}
        String instructions(){
            return survey()?"Visit all three stations in any order."
                :profile.mode.equals("reverse")?"Reverse this remembered path: "+list(clue)+"."
                :profile.mode.equals("timed")?"Open in this order within "+profile.limitTicks/20+"s: "+list(order)+"."
                :profile.mode.equals("orbit")?"Complete one orbit: "+list(order)+"."
                :"Activate in order: "+list(order)+".";
        }
        boolean mustCrouch(int station){return (profile.crouchMask&(1<<station))!=0;}
        boolean complete(int state){return state==goal;}
        String status(int state){return survey()?Integer.bitCount(state&7)+"/3":Math.min(goal,Math.max(state,0))+"/"+goal;}
    }
    record Result(int state,int start,String code) {}
    static Task task(int realm,long seed){
        var profile=PROFILES[realm];var route=new int[]{0,1,2};var rng=new SplittableRandom(seed^0x16A7L);
        for(int i=2;i>0;i--){int k=rng.nextInt(i+1),v=route[i];route[i]=route[k];route[k]=v;}
        int[] order=route.clone();if(profile.mode.equals("reverse"))order=new int[]{route[2],route[1],route[0]};
        if(profile.mode.equals("orbit"))order=new int[]{route[0],route[1],route[2],route[0]};
        return new Task(profile,route,order,profile.mode.equals("survey")?7:order.length);
    }
    static int elapsed(int now,int start){return (now-start)&TICK_MASK;}
    static Result activate(Task t,int state,int start,int station,boolean sneaking,int tick){
        if(station<0||station>=3)throw new IllegalArgumentException("station");
        if(state==CLAIMED)return new Result(state,start,"claimed");
        if(t.complete(state))return new Result(state,start,"ready");
        if(state<0||state>t.goal)state=0;
        boolean expired=t.profile.limitTicks>0&&state!=0&&elapsed(tick,start)>t.profile.limitTicks;
        if(expired){state=0;start=tick;}
        if(t.mustCrouch(station)&&!sneaking)return new Result(state,start,"crouch");
        if(t.survey()){
            int n=state|1<<station;
            return new Result(n,start,n==t.goal?"ready":n==state?"repeat":"accepted");
        }
        if(station!=t.order[state]){
            // A second click on the previous valve (network/repeated hand) should
            // not erase valid progress. Any other incorrect step clears the run.
            if(state>0&&station==t.order[state-1])return new Result(state,start,"repeat");
            return new Result(0,tick,expired?"expired":"wrong");
        }
        int n=state+1;return new Result(n,state==0?tick:start,n==t.goal?"ready":"accepted");
    }
    static String[] sign(Task task,int index){
        if(index<0)return new String[]{"Expedition","Use stone below","Visit the marks","Claim reward"};
        return new String[]{"Station "+(char)('A'+index),task.profile.station[index],task.mustCrouch(index)?"Sneak + use":"Right-click","Stone below"};
    }
    public static void main(String[] args){
        int cases=0,attempts=0;Set<String> modes=new HashSet<>();
        for(int realm=0;realm<10;realm++)for(int seed=0;seed<160;seed++){
            Task t=task(realm,seed*17289L);modes.add(t.profile.mode);
            int state=0,start=0,now=TICK_MASK-300;
            if(t.survey()){
                for(int station:t.clue){var r=activate(t,state,start,station,true,now++);state=r.state;start=r.start;attempts++;}
            } else {
                for(int station:t.order){var r=activate(t,state,start,station,true,now);state=r.state;start=r.start;now=(now+200)&TICK_MASK;attempts++;}
            }
            if(!t.complete(state)||activate(t,CLAIMED,start,0,true,now).state!=CLAIMED)throw new AssertionError("cannot solve/duplicate realm "+realm);
            for(int i=0;i<3;i++)if(t.mustCrouch(i)&&activate(t,0,0,i,false,0).state!=0)throw new AssertionError("crouch leak");
            if(t.profile.limitTicks>0){
                int first=t.order[0],second=t.order[1];start=TICK_MASK-100;
                var r=activate(t,1,start,second,true,(start+t.profile.limitTicks+1)&TICK_MASK);
                if(r.state!=0||!r.code.equals("expired"))throw new AssertionError("timer rollover");
                if(activate(t,0,0,first,true,start).state!=1)throw new AssertionError("restart");
            }
            cases++;
        }
        if(modes.size()!=5)throw new AssertionError("missing patterns");
        System.out.println("EXPEDITION CHALLENGE PASS variants="+cases+" actions="+attempts+" modes="+modes.size());
    }
}
