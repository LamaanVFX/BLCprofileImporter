package blcimport;
import java.nio.file.*;
import java.util.*;
public final class FullProfileGridTest{
 static void check(boolean a,String m){if(!a)throw new AssertionError(m);}
 static void copy(Path source,Path dest)throws Exception{
  try(java.util.stream.Stream<Path>s=Files.walk(source)){for(Path p:(Iterable<Path>)s::iterator){Path to=dest.resolve(source.relativize(p));if(Files.isDirectory(p))Files.createDirectories(to);else Files.copy(p,to);}}
 }
 static Map<String,byte[]> nonHud(Path dir)throws Exception{
  Map<String,byte[]> out=new TreeMap<>();
  try(java.util.stream.Stream<Path>s=Files.walk(dir)){for(Path p:(Iterable<Path>)s::iterator)if(Files.isRegularFile(p)){String k=dir.relativize(p).toString();if(!k.startsWith("huds"+java.io.File.separator))out.put(k,Files.readAllBytes(p));}}
  return out;
 }
 public static void main(String[] args)throws Exception{
  Path source=Paths.get(args[0]);int conversions=0,rects=0,nonHud=0;
  for(int a=1;a<args.length;a++){
   Converter.Profile p=Converter.load(Paths.get(args[a]));Map<String,byte[]> baseline=null;
   for(int[] target:new int[][]{{1920,1080,2},{1920,1080,3},{2560,1440,2},{2560,1440,3}}){
    Path dir=Files.createTempDirectory("full-layout");
    try{copy(source,dir);Converter c=new Converter(p,dir);c.hostGuiScale=target[2];c.targetW=Math.ceil(target[0]/(double)target[2]);c.targetH=Math.ceil(target[1]/(double)target[2]);c.repairLayout=true;c.convert();
     check(Arrays.equals(Files.readAllBytes(source.resolve("cera.json")),Files.readAllBytes(dir.resolve("cera.json"))),"Cera changed");
     Map<String,byte[]> files=nonHud(dir);
     if(baseline==null)baseline=files;else{
      check(baseline.keySet().equals(files.keySet()),"Non-HUD file set differs between resolutions");
      for(String k:files.keySet()){check(Arrays.equals(files.get(k),baseline.get(k)),"Non-HUD config differs: "+k);nonHud++;}
     }
     for(Map.Entry<String,Object> e:c.liveHuds.entrySet()){
      Map<String,Object> b=Converter.sub(Converter.obj(e.getValue()),"__blcBox");if(b.isEmpty())continue;
      double[] r=Converter.sourceRect(b,c.targetW,c.targetH),xy=CounterLayout.place(b,c.targetW,c.targetH,r[2],r[3]);
      check(Double.isFinite(xy[0])&&Double.isFinite(xy[1])&&xy[0]>=0&&xy[1]>=0,"invalid rect "+e.getKey());
      check(Math.abs(xy[0]-r[0])<.01&&Math.abs(xy[1]-r[1])<.01,"source anchor differs at expected size");rects++;
     }
     conversions++;
    }finally{UniversalLayoutTest.del(dir);}
   }
  }
  System.out.println("Full profile matrix: "+conversions+" complete imports; "+rects+" HUD rectangle checks; "+nonHud+" non-HUD file comparisons across destination resolutions; Cera unchanged.");
 }
}
