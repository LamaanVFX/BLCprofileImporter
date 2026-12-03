package blcimport;
import java.util.*;import java.nio.file.*;
public final class RepairLayoutTest {
 static void check(boolean a,String m){if(!a)throw new AssertionError(m);}
 static Map<String,Object> find(Converter c,String identifier){for(Object v:c.liveHuds.values()){Map<String,Object> b=Converter.sub(Converter.obj(v),"__blcBox");if(identifier.equals(b.get("identifier")))return b;}return Converter.EMPTY;}
 static double[] r(Converter c,String id){Map<String,Object>b=find(c,id);check(!b.isEmpty(),"missing "+id);return Converter.sourceRect(b,1920,1080);}
 static String id(Converter c,String k){for(Map.Entry<String,Object>e:c.liveHuds.entrySet())if(k.equals(Converter.sub(Converter.obj(e.getValue()),"__blcBox").get("identifier")))return e.getKey();throw new AssertionError("missing "+k);}
 static Converter make(Path p,String rename,boolean repair)throws Exception{Converter.Profile a=Converter.load(p);Converter c=new Converter(new Converter.Profile(a.data,rename),Files.createTempDirectory("repair-layout"));c.repairLayout=repair;c.convert();return c;}
 static void delete(Converter c)throws Exception{try(java.util.stream.Stream<Path> p=Files.walk(c.dir)){for(Path f:(Iterable<Path>)p.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(f);}}
 static void close(double a,double b,String m){check(Math.abs(a-b)<.05,m+" "+a+" != "+b);}
 public static void main(String[] args)throws Exception{
  Converter b=make(Paths.get(args[0]),"arbitrary name",true),b2=make(Paths.get(args[0]),"another name",true),m=make(Paths.get(args[1]),"not a named layout",true),exact=make(Paths.get(args[1]),"exact",false),cloned=make(Paths.get(args[2]),"large arbitrary FPS",true);
  try{
   close(r(b,"fps")[0],604,"decoded FPS");close(r(b,"tps")[0],17,"decoded TPS");close(r(b,"ping")[0],144,"decoded ping");close(r(b,"reach display")[0],1200,"decoded reach");
   close(r(b,"cps")[1],129,"decoded CPS");close(r(b,"keystrokes")[1],11,"decoded keys");
   for(String k:new String[]{"fps","tps","ping","reach display","cps","keystrokes"})check(Arrays.equals(r(b,k),r(b2,k)),"name independence "+k);
   close(r(exact,"fps")[1],2,"exact FPS");close(r(exact,"cps")[1],14,"exact preserves decoded overlap");
   close(r(m,"ping")[0],608.5,"main ping");close(r(m,"reach display")[0],1199,"main reach");close(r(m,"coordinates")[1],965,"main Y");close(r(m,"cps")[1]-r(m,"fps")[1]-r(m,"fps")[3],6,"mixed-axis gap restored");
   double[] arbitrary=r(cloned,"fps");close(arbitrary[0],(1920-434)/2.0,"unrelated large centre FPS X");close(arbitrary[1],(1080-104)/2.0,"unrelated large centre FPS Y");
   int cases=0;for(Converter c:new Converter[]{b,m})for(double w:new double[]{825,960,1280,1920,2560})for(double h:new double[]{464,540,800,1080}){
    String stack=id(c,"cps"),parent=id(c,c==b?"keystrokes":"fps");double sx=w/1920,sy=h/1080;
    Map<String,double[]> sizes=new LinkedHashMap<>();sizes.put(parent,new double[]{r(c,c==b?"keystrokes":"fps")[2]*sx, r(c,c==b?"keystrokes":"fps")[3]*sy*.8});sizes.put(stack,new double[]{r(c,"cps")[2]*sx,r(c,"cps")[3]*sy});
    Map<String,double[]> p=CounterLayout.plan(c.liveHuds,sizes,w,h,0,0);
    close(p.get(stack)[1]-p.get(parent)[1]-sizes.get(parent)[1],(r(c,"cps")[1]-r(c,c==b?"keystrokes":"fps")[1]-r(c,c==b?"keystrokes":"fps")[3])*sy,"measured vertical gap");cases++;
   }
   System.out.println("Adaptive layout: "+cases+" measured viewport cases, 1080p decoded layouts, source overlap policy and profile-name independence passed.");
  }finally{for(Converter c:new Converter[]{b,b2,m,exact,cloned})delete(c);}
 }
}
