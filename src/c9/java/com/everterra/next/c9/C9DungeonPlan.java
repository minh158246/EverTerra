package com.everterra.next.c9;
import java.util.*;
/** Pure site-local dungeon geometry: deterministic, no chunk loads, game state or dependencies. */
public final class C9DungeonPlan {
 public static final int FLOOR=-12;
 public enum Shape{BOX,OCTAGON,ELLIPSE,CROSS}
 public enum Role{NATURAL,AIR,FLOOR,WALL,CEILING,RIB,LIGHT,ALTAR,CACHE,FLOOR_TRIM,PILLAR,FURNISHING,STATION,STATION_SIGN,ALTAR_SIGN,WALL_TRIM}
 public enum Purpose{HUB,CHALLENGE,CACHE,SANCTUM}
 public record Theme(String name,Shape hub,Shape wing,int height,int wingZ,int width,int depth,int sanctumWidth,String encounter,String palette){}
 static final Theme[] THEMES={
 new Theme("Magma cistern",Shape.OCTAGON,Shape.ELLIPSE,7,2,4,5,5,"heat vents / basalt crossings","blackstone, basalt, copper, magma"),
 new Theme("Styx burial catacombs",Shape.ELLIPSE,Shape.BOX,7,1,4,5,5,"soul seals / crypt custodians","deepslate, bone, soul lantern"),
 new Theme("Old root waystation",Shape.BOX,Shape.BOX,5,3,4,4,6,"resupply / lost caravan relics","stone brick, spruce, moss"),
 new Theme("Fractured echo archive",Shape.CROSS,Shape.OCTAGON,7,0,4,4,5,"rift anchors / gravity anomalies","purpur, obsidian, amethyst"),
 new Theme("Ice-vein monastery crypt",Shape.OCTAGON,Shape.BOX,6,3,4,4,5,"warmth pockets / frost sentinel","granite, dark timber, blue ice"),
 new Theme("Drowned tide treasury",Shape.ELLIPSE,Shape.OCTAGON,7,2,4,4,6,"tidal locks / dry air refuges","prismarine, copper, sea lantern"),
 new Theme("Oracle's adyton",Shape.BOX,Shape.CROSS,6,2,4,4,6,"thunder conductors / oracle trial","quartz, stone, bronze"),
 new Theme("Fossil hollow",Shape.ELLIPSE,Shape.ELLIPSE,8,3,5,4,5,"bone bridges / beast spoor","bone, rooted dirt, tuff"),
 new Theme("Hidden spirit grotto",Shape.CROSS,Shape.ELLIPSE,6,0,4,5,6,"spring restoration / spirit gathering","moss, cherry, calcite"),
 new Theme("Astral root observatory",Shape.OCTAGON,Shape.CROSS,8,2,5,4,6,"constellation route / root resonance","blackstone, gold, amethyst")};
 public record Room(int x,int z,int rx,int rz,int ceiling,Shape shape,Purpose purpose){
 boolean contains(int u,int v){int a=Math.abs(u-x),b=Math.abs(v-z);if(a>rx||b>rz)return false;return switch(shape){case BOX->true;case OCTAGON->a+b<=rx+rz-Math.min(rx,rz)/2;case ELLIPSE->(long)a*a*rz*rz+(long)b*b*rx*rx<=(long)rx*rx*rz*rz;case CROSS->a<=Math.max(2,rx/2)||b<=Math.max(2,rz/2);};}}
 public record Passage(int x1,int z1,int x2,int z2){boolean contains(int x,int z){return x>=Math.min(x1,x2)-1&&x<=Math.max(x1,x2)+1&&z>=Math.min(z1,z2)-1&&z<=Math.max(z1,z2)+1;}}
 private final int realm,radius,mirror,variant;private final Theme theme;private final List<Room> rooms;private final List<Passage> passages;
 private C9DungeonPlan(int realm,int radius,long seed){
 if(realm<0||realm>=10||radius<19||radius>48)throw new IllegalArgumentException();this.realm=realm;this.radius=radius;theme=THEMES[realm];var rng=new SplittableRandom(seed^realm*0x9e3779b97f4a7c15L);mirror=rng.nextBoolean()?1:-1;variant=rng.nextInt(3);
 int hz=-radius+14,sz=radius-6,wx=radius-7,wz=theme.wingZ()+variant-1;
 rooms=List.of(new Room(0,hz,7,5,theme.height(),theme.hub(),Purpose.HUB),new Room(-wx,wz,theme.width(),theme.depth(),theme.height()-1,theme.wing(),Purpose.CHALLENGE),new Room(wx,wz+2,theme.width(),theme.depth(),theme.height()-1,theme.wing(),Purpose.CACHE),new Room(0,sz,theme.sanctumWidth(),4,theme.height(),theme.hub(),Purpose.SANCTUM));
 var p=new ArrayList<Passage>();p.add(new Passage(0,-radius+12,0,sz));p.add(new Passage(-wx,wz,0,wz));p.add(new Passage(0,wz+2,wx,wz+2));if(variant!=0){p.add(new Passage(-wx,wz,-wx,sz));p.add(new Passage(-wx,sz,0,sz));}passages=List.copyOf(p);}
 public static C9DungeonPlan create(int realm,int radius,long seed){return new C9DungeonPlan(realm,radius,seed);}
 public record Point(int u,int v){}
 public Point station(int index){var r=rooms.get(index);return new Point(worldU(r.x()+2),r.z()-1);}
 public Point altar(){var r=rooms.get(3);return new Point(worldU(r.x()),r.z()+r.rz()-1);}
 public int stationAt(int u,int v){for(int i=0;i<3;i++){var p=station(i);if(p.u==u&&p.v==v)return i;}return -1;}
 public Theme theme(){return theme;}public List<Room> rooms(){return rooms;}public int worldU(int u){return u*mirror;}
 private boolean inside(int u,int v){for(var r:rooms)if(r.contains(u,v))return true;for(var p:passages)if(p.contains(u,v))return true;return false;}
 private int ceiling(int u,int v){int h=4;for(var r:rooms)if(r.contains(u,v)){
   double edge=Math.max(Math.abs(u-r.x())/(double)r.rx(),Math.abs(v-r.z())/(double)r.rz());
   h=Math.max(h,r.ceiling()-(edge>.75?2:edge>.46?1:0));}return h;}
 private boolean beside(int u,int v){for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if((dx!=0||dz!=0)&&inside(u+dx,v+dz))return true;return false;}
 public int walkFloor(int u,int v){u*=mirror;if(Math.abs(u)<=1&&v>=-radius&&v<=-radius+12)return -(v+radius);return inside(u,v)?FLOOR:Integer.MIN_VALUE;}
 public boolean entrance(int u,int v){return Math.abs(u)<=2&&v>=-radius&&v<=-radius+4;}
 private boolean edge(int u,int v){return !inside(u-1,v)||!inside(u+1,v)||!inside(u,v-1)||!inside(u,v+1);}
 private boolean onPassage(int u,int v){for(var p:passages)if(p.contains(u,v))return true;return false;}
 private boolean trim(int u,int v){return switch(realm){
  case 0->Math.floorMod(u+v,7)==0;case 1->Math.abs(u)%4==0&&Math.abs(v)%4==0;
  case 2->v%5==0;case 3->Math.floorMod(u*3+v,11)==0;
  case 4->u%4==0||v%6==0;case 5->Math.floorMod(u-v,6)==0;
  case 6->Math.floorMod(u+v,4)==0;case 7->Math.floorMod(u*u+v*v,13)==0;
  case 8->Math.floorMod(u-v,7)==0&&Math.floorMod(u+v,3)==0;
  default->Math.abs(u)%5==0||Math.abs(v)%5==0;};}
 public static boolean floorRole(Role r){return r==Role.FLOOR||r==Role.FLOOR_TRIM;}
 public Role role(int u,int dy,int v){
 if(Math.abs(u)>radius||Math.abs(v)>radius||dy<-14||dy>3)return Role.NATURAL;
 if(dy>0)return entrance(u,v)&&Math.abs(u)<=1&&dy<=3-(v+radius)?Role.AIR:Role.NATURAL;
 if(dy==FLOOR+1||dy==FLOOR+2){
   int station=stationAt(u,v);if(station>=0)return dy==FLOOR+1?Role.STATION:Role.STATION_SIGN;
   if(dy==FLOOR+2){var altar=altar();if(altar.u()==u&&altar.v()==v)return Role.ALTAR_SIGN;}
 }
 u*=mirror;
 if(v>=-radius&&v<=-radius+12&&Math.abs(u)<=2){int f=-(v+radius);if(Math.abs(u)<=1&&dy>=f){if(dy==f)return Role.FLOOR;if(dy<=f+3)return Role.AIR;if(dy==f+4)return Role.CEILING;}if(Math.abs(u)==2&&dy>=f&&dy<=f+3)return Role.WALL;}
 if(inside(u,v)){int h=ceiling(u,v);if(dy==FLOOR)return trim(u,v)?Role.FLOOR_TRIM:Role.FLOOR;if(dy>FLOOR&&dy<FLOOR+h){for(var r:rooms){if(dy==FLOOR+1&&u==r.x()&&v==r.z()+r.rz()-1&&r.purpose()==Purpose.SANCTUM)return Role.ALTAR;if(dy==FLOOR+1&&u==r.x()+1&&v==r.z()+r.rz()-1&&r.purpose()==Purpose.CACHE)return Role.CACHE;}if(dy==FLOOR+h-1&&(Math.floorMod(u+v,5)==0&&edge(u,v)||Math.floorMod(u+v,9)==0&&onPassage(u,v)))return Role.LIGHT;
 if(!onPassage(u,v)&&edge(u,v)){
   for(var r:rooms)if(r.contains(u,v)){
      int a=Math.abs(u-r.x()),b=Math.abs(v-r.z());
      if(a>=2&&b>=2&&Math.floorMod(u+v,4)==0&&dy<=FLOOR+Math.min(3,h-2))return Role.PILLAR;
      if(dy==FLOOR+1&&a>=2&&b>=1&&Math.floorMod(u-v,7)==0)return Role.FURNISHING;
   }
 }
 return Role.AIR;}if(dy==FLOOR+h)return Math.floorMod(u+v+variant,5)==0?Role.RIB:Role.CEILING;
 if(dy>FLOOR+h&&dy<=FLOOR+theme.height()+1)return Role.CEILING;}
 else if(dy>=FLOOR&&dy<=FLOOR+theme.height()+1&&beside(u,v)){
 if(dy==FLOOR+1||dy==FLOOR+4&&Math.floorMod(u+v,3)==0)return Role.WALL_TRIM;
 return Math.floorMod(u+v,5)==0?Role.RIB:Role.WALL;}
 return Role.NATURAL;}
 public static void main(String[] args){int count=0,cells=0,altars=0,caches=0;Set<String> footprints=new HashSet<>();record Point(int x,int z){};
 for(int id=0;id<10;id++)for(int radius:new int[]{19,23,31})for(int seed=0;seed<40;seed++){
 var p=create(id,radius,seed*38713L);count++;if(radius==19&&seed==0){var fp=new StringBuilder();for(int u=-radius;u<=radius;u++)for(int v=-radius;v<=radius;v++)fp.append(p.role(u,FLOOR+1,v).ordinal());footprints.add(fp.toString());}
 Set<Point> seen=new HashSet<>();var q=new ArrayDeque<Point>();var first=new Point(0,-radius);q.add(first);seen.add(first);
 while(!q.isEmpty()){var a=q.remove();int f=p.walkFloor(a.x(),a.z());cells++;if(!floorRole(p.role(a.x(),f,a.z())))throw new AssertionError("floor "+a);for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){var b=new Point(a.x()+d[0],a.z()+d[1]);int g=p.walkFloor(b.x(),b.z());if(g==Integer.MIN_VALUE||Math.abs(f-g)>1||!floorRole(p.role(b.x(),g,b.z())))continue;if(g<0&&p.role(b.x(),g+1,b.z())!=Role.AIR||g<-1&&p.role(b.x(),g+2,b.z())!=Role.AIR)continue;if(seen.add(b))q.add(b);}}
 for(var r:p.rooms)if(!seen.contains(new Point(p.worldU(r.x()),r.z())))throw new AssertionError("unreachable "+id+" "+radius+" "+seed+" "+r);
 int altar=0,cache=0;
 for(int u=-radius;u<=radius;u++)for(int v=-radius;v<=radius;v++){
  if(p.role(u,-15,v)!=Role.NATURAL||p.role(u,4,v)!=Role.NATURAL)throw new AssertionError("depth leak");
  var role=p.role(u,FLOOR+1,v);if(role==Role.ALTAR||role==Role.CACHE||role==Role.STATION){
    boolean access=false;for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}})access|=seen.contains(new Point(u+d[0],v+d[1]));
    if(!access)throw new AssertionError("unreachable furnishing "+id+" "+seed+" "+role);
    if(role==Role.ALTAR)altar++;else if(role==Role.CACHE)cache++;else if(p.role(u,FLOOR+2,v)!=Role.STATION_SIGN)throw new AssertionError("station sign");
  }
 }
 if(altar!=1||cache!=1)throw new AssertionError("missing or duplicate loot/altar "+id+" "+radius+" "+seed+" "+altar+" "+cache);
 altars+=altar;caches+=cache;}
 if(footprints.size()!=10)throw new AssertionError("same silhouettes");System.out.println("DUNGEON PLAN PASS plans="+count+" connectedCells="+cells+" realmFootprints="+footprints.size()+" reachableAltars="+altars+" reachableCaches="+caches);}
}
