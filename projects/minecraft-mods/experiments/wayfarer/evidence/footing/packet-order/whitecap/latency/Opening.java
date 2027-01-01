import jdk.jfr.consumer.RecordingFile;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Set;
import java.util.regex.Pattern;

public class Opening {
    private static final Pattern HIDDEN=Pattern.compile("\\+0x[0-9A-Fa-f]+(?:\\.[0-9]+)?");
    private static final Set<String> events=Set.of("jdk.NativeMethodSample","jdk.ExecutionSample",
            "jdk.ThreadPark","jdk.ThreadSleep","jdk.JavaMonitorEnter","jdk.JavaMonitorWait",
            "jdk.FileRead","jdk.FileWrite","jdk.GCPhasePause","jdk.GarbageCollection","jdk.ClassLoad");

    public static void main(String[] args) throws Exception {
        long start=Long.parseLong(args[1]),end=Long.parseLong(args[2]);
        try(var file=new RecordingFile(Path.of(args[0]))){
            while(file.hasMoreEvents()){
                var e=file.readEvent();
                String kind=e.getEventType().getName();
                if(!events.contains(kind))continue;
                long t=e.getStartTime().toEpochMilli();
                if(e.getEndTime().toEpochMilli()<start||t>end)continue;
                boolean sample=kind.endsWith("Sample");
                var th=sample?e.getThread("sampledThread"):e.getThread();
                String name=th==null?"-":th.getJavaName();
                String which="Server thread".equals(name)?"server":"Render thread".equals(name)?"client":
                    (kind.endsWith("GCPhasePause")||kind.endsWith("GarbageCollection"))?"gc":"other";
                if(which.equals("other")||(!sample&&e.getDuration().toNanos()<1000000))continue;
                var stack=new ArrayList<String>();
                if(e.getStackTrace()!=null){
                    for(var frame:e.getStackTrace().getFrames()){
                        var m=frame.getMethod();
                        stack.add(HIDDEN.matcher(m.getType().getName()).replaceAll("")+"."+m.getName());
                    }
                }
                System.out.println((t-start)+","+which+","+kind.substring(4)+","+e.getDuration().toNanos()+","+String.join(" ",stack));
            }
        }
    }
}
