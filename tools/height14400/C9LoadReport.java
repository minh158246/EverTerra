import jdk.jfr.consumer.*;
import java.util.*;
import java.nio.file.*;

/** Summarise the native JFR from run-c9-client -ProfileLoad. No game dependency. */
class C9LoadReport {
    static String key(RecordedFrame f) {
        String s=f.getMethod().getType().getName();
        return s.substring(s.lastIndexOf('.')+1)+"."+f.getMethod().getName();
    }
    static Map<String,Map<String,Long>> stats=new TreeMap<>();
    static void add(String g,String k,long n){
        stats.computeIfAbsent(g,t->new HashMap<>()).merge(k,n,Long::sum);
    }
    public static void main(String[] args)throws Exception{
        double from=Double.parseDouble(args[1]),to=args.length==3?Double.parseDouble(args[2]):1e6;
        long t0=0,stop=0;double gc=0;
        try(var r=new RecordingFile(Path.of(args[0]))){
            while(r.hasMoreEvents()){
                var e=r.readEvent();long t=e.getStartTime().toEpochMilli();if(t0==0)t0=t;
                long dt=t-t0;
                if(dt<1000*from||dt>1000*to)continue;
                stop=Math.max(stop,dt);
                String type=e.getEventType().getName();
                if(type.equals("jdk.GarbageCollection"))gc+=e.getDuration("sumOfPauses").toNanos()/1e6;
                if(!type.equals("jdk.ExecutionSample")&&!type.equals("jdk.ThreadPark")&&!type.equals("jdk.ObjectAllocationSample"))continue;
                if(e.getStackTrace()==null)continue;
                var frames=e.getStackTrace().getFrames();if(frames.isEmpty())continue;
                var sampled=type.equals("jdk.ExecutionSample")?e.getThread("sampledThread"):e.getThread();
                if(sampled==null)continue;
                String th=sampled.getJavaName();
                if(type.equals("jdk.ObjectAllocationSample")){
                    long bytes=e.getLong("weight");
                    add("Alloc MiB",e.getClass("objectClass").getName(),bytes>>10);
                    for(var f:frames)if(f.getMethod().getType().getName().startsWith("net.minecraft.")){add("Alloc Minecraft",key(f),bytes>>10);break;}
                }else if(type.equals("jdk.ThreadPark")){
                    if(!th.equals("Server thread")||e.getDuration().toMillis()<1)continue;
                    var chain=frames.stream().filter(f->f.getMethod().getType().getName().startsWith("net.minecraft.")).limit(5).map(C9LoadReport::key).toList();
                    add("Server wait ms",chain.toString(),e.getDuration().toMillis());
                }else{
                    String cat=th.equals("Server thread")?"Server":th.startsWith("Worker")?"Worker":th.contains("Render thread")?"Render":"Other";
                    add("Samples",cat,1);
                    Set<String> seen=new HashSet<>();
                    for(var f:frames) {
                        String k=key(f);
                        if(f.getMethod().getType().getName().startsWith("com.everterra.")&&seen.add("Mod"))add("EverTerra",k,1);
                        if(!seen.add(k))continue;
                        add(cat,k,1);
                        if(seen.size()==1)add(cat+" self",k,1);
                    }
                }
            }
        }
        System.out.printf("Recorded end=%.1fs GC pauses=%.2fms%n",stop/1e3,gc);
        stats.forEach((k,m)->{System.out.print(k+": ");m.entrySet().stream().sorted(Map.Entry.<String,Long>comparingByValue().reversed()).limit(k.equals("Server wait ms")?5:9)
            .forEach(i->System.out.print(i.getKey()+"="+(k.startsWith("Alloc")?i.getValue()/1024:i.getValue())+" "));System.out.println();});
    }
}
