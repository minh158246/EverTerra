from assemble import *
p=home/'test'
s=read(abyss/'client.ps1').replace('root-abyss','mythic-split').replace('abyss_client_test','duel_client_test').replace('abyss.AbyssPlay','everterra.alpha.AlphaClientTest').replace('AbyssPlay.java','AlphaClientTest.java').replace('ABYSS CLIENT PASS','DUEL CLIENT PASS').replace('Abyss test','duel test')
s=cut(s,'& python tools','\$mods='.replace('\\',''),'''$release="$PSScriptRoot/build/$Tag"
if($Trial -like 'explore*' -or $Trial -like 'both*'){
    Copy-Item -LiteralPath "$release/everterra-structures-$Tag+mc26.3.jar" -Destination "$dir/mods"
}
if($Trial -notlike 'explore*'){
    Copy-Item -LiteralPath "$release/everterra-bosses-$Tag+mc26.3.jar" -Destination "$dir/mods"
}
$check=if($Trial -like 'explore*' -or $Trial -like 'both*'){'ExploreCheck'}else{'AlphaClientTest'}
''')
s=s.replace('test/AlphaClientTest.java','test/$check.java').replace(",'-Deverterra.alpha.profile=height14400','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true'",'')
s=s.replace("'"+'{"schemaVersion"',"'"+'{"schemaVersion"').replace("}' | Set-Content","}' -replace 'AlphaClientTest',$check | Set-Content")
put(home/'client.ps1',s)
s=read(root/'tools/alpha/olympian117/AlphaClientTest.java')
s=s.replace('everterra_next:everterra','minecraft:normal').replace('Preview117','Standalone').replace('P117','DUEL')
s=cut(s,'server.runCommand("gamemode spectator','Vec3[] vict','''server.runCommand("difficulty normal");server.runCommand("time set 6000");server.runCommand("weather clear 100000");
   server.runCommand("gamerule minecraft:spawn_mobs false");
   server.runCommand("setblock 0 159 0 stone");server.runCommand("tp @a 0.5 160 0.5");c.waitTicks(25);
   var sites=Battlefields.COURTS;
   Vec3[] vict'''.replace('Vec3[] vict',''))
s=cut(s,'server.runCommand("gamemode spectator','server.computeOnServer(s->{var l=', '''server.runCommand("gamemode spectator @a");
    server.runCommand("execute as @a at @s run bosses "+name);
    arrive(c,at.getX(),at.getZ()+16);
    ''')
s=cut(s,'    c.waitFor(mc->mc.level.getEntity(id)','    Vec3 where=', '''    c.waitFor(mc->mc.level.getEntity(id) instanceof OlympianMiniBossEntity b&&b.attackIndex()>=0&&b.attackTick()>=b.windupTicks()+2,300);
    shot(c,root.resolve(name+"-skill.png"));
''')
s=s.replace('temples.get(6)','Battlefields.TEMPLES.get(0)').replace('temples.get(5)','Battlefields.TEMPLES.get(1)')
for marker,cmd in [('cc','chronos'),('ch','chaos')]:
    s=re.sub(r'server\.runCommand\("tp @a "\+'+marker+r'.*?;arrive\(c,.*?;',f'server.runCommand("execute as @a at @s run bosses {cmd}");arrive(c,{marker}.getX(),{marker}.getZ()+8);',s)
s=s.replace('s.overworld()','s.getLevel(myth.travel.Passage.LAND)')
s=s.split('   System.out.println("ALPHA PASS')[0]+'''   System.out.println("DUEL Chaos PASS");
   server.runCommand("gamemode creative @a");
   server.runCommand("execute as @a at @s run bosses nidhogg");
   arrive(c,1032,542);
   server.runCommand("execute as @a at @s run nidhogg awaken");
   c.waitTicks(130);
   ck(server.computeOnServer(s->abyss.RootAbyss.find(s.getLevel(myth.travel.Passage.LAND),com.everterra.next.c9.NiflheimChamber.ORIGIN)!=null),"Dragon");
   shot(c,root.resolve("dragon.png"));
   server.runCommand("execute as @a at @s run bosses leave");
   c.waitFor(mc->mc.level!=null&&mc.level.dimension()==net.minecraft.world.level.Level.OVERWORLD&&mc.player.getBlockY()==160,1400);
   System.out.println("DUEL CLIENT PASS");
  }
 }
}
'''
put(p/'AlphaClientTest.java',s)
