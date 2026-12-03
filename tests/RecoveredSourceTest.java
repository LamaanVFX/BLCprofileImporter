package blcimport;
import java.nio.file.*;
import java.util.*;
/** Regression oracle: raw source offsets in GUI units, physical dimensions and
 * expected rectangles derived independently of the importer. */
public final class RecoveredSourceTest {
 static int n;
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);n++;}
 static void near(double a,double b,String s){check(Math.abs(a-b)<.08,s+" actual="+a+" expected="+b);}
 static void rect(Converter c,String id,int w,int h,double... expected){
  Map<String,Object> b=c.boxes.get(id);check(b!=null,id);
  for(int[] dst:new int[][]{{1920,1080},{2560,1440},{1600,900},{3440,1440}})for(int gui=1;gui<=4;gui++){
   double tw=Math.ceil(dst[0]/(double)gui),th=Math.ceil(dst[1]/(double)gui);
   double[] r=Converter.sourceRect(b,tw,th);
   for(int i=0;i<4;i++)near(r[i],expected[i]*(i%2==0?tw/w:th/h),id+" rectangle "+i);
   double[] p=CounterLayout.place(b,tw,th,r[2],r[3]);near(p[0],r[0],id+" position x");near(p[1],r[1],id+" position y");
  }
 }
 static Converter read(Path archive,Path root,int w,int h)throws Exception{
  Converter.Profile p=Converter.load(archive);Converter c=new Converter(new Converter.Profile(p.data,UUID.randomUUID().toString()),root);
  check(c.report.stream().anyMatch(x->x.contains(w+"x"+h+" framebuffer")),"source framebuffer "+archive);
  return c;
 }
 static void actual(String[] args,Path root)throws Exception{
  if(args.length==0)return;
  Converter c=read(Paths.get(args[0]),Files.createDirectory(root.resolve("first")),1920,1080);
  rect(c,"fps",1920,1080,604,1047,108,25);rect(c,"reach display",1920,1080,1200,1047,108,25);
  rect(c,"ping",1920,1080,144,1045,108,25);rect(c,"tps",1920,1080,17,1045,108,25);
  rect(c,"cps",1920,1080,1782,129,122,29);
  Converter k=read(Paths.get(args[1]),Files.createDirectory(root.resolve("second")),2560,1440);
  rect(k,"fps",2560,1440,2428,1401,130,30);rect(k,"reach display",2560,1440,1622,1401,130,30);
  rect(k,"speedometer",2560,1440,816,1401,130,30);
  rect(k,"cps",2560,1440,1209.5,1270,139,32);
  rect(k,"ping",2560,1440,2428,5,130,30);rect(k,"tps",2560,1440,2428,35,130,30);
  double[] f=Converter.sourceRect(k.boxes.get("fps"),2560,1440),r=Converter.sourceRect(k.boxes.get("reach display"),2560,1440);
  check(r[0]+r[2]<f[0],"source counters should not overlap");
 }
 static void synthetic(Path root,int w,int h,int variant)throws Exception{
  List<Object> boxes=new ArrayList<>();Map<String,double[]> expected=new LinkedHashMap<>();
  String[] names={"fps","cps","ping","tps","reach display","coordinates","potion status","speedometer","pack display"};
  String[] mods={"showFPS","showCPS","showPing","showTps","reachDisplay","coordinates","potionStatus","speedometer","resourcePackDisplay"};
  String[] xx={"LEFT","CENTER","RIGHT"},yy={"TOP","MIDDLE","BOTTOM"};
  Random rand=new Random(7651+variant);
  Map<String,Object> data=Converter.map("boxes",boxes,"defaultModMode","GRAPHICS","guiMod",Converter.map("enabled",true),
    "lastDisplayWidth",variant%3==0?0:variant%3==1?1920:2560,"lastDisplayHeight",variant%3==0?0:variant%3==1?1080:1440);
  int gridW=(int)Math.ceil(w/3d),gridH=(int)Math.ceil(h/3d);
  for(int i=0;i<9;i++){
   int ax=i%3,ay=i/3;
   int dx=ax==0?27+rand.nextInt(53):ax==2?-29-rand.nextInt(55):rand.nextInt(50)-25;
   int dy=ay==0?31+rand.nextInt(55):ay==2?-35-rand.nextInt(55):rand.nextInt(70)-35;
   int bw=60+rand.nextInt(81),bh=20+rand.nextInt(30);
   boxes.add(Converter.map("identifier",names[i],"type","box","quadrant",yy[ay]+"_"+xx[ax],
      "xPosition",ax*.5+dx/(double)gridW,"yPosition",ay*.5+dy/(double)gridH,"width",bw,"height",bh,
      "screenWidth",variant%2==0?1920:w,"screenHeight",variant%2==0?1080:h));
   data.put(mods[i],Converter.map("enabled",true));
   expected.put(names[i],new double[]{ax*.5*w+dx-ax*.5*bw,ay*.5*h+dy-ay*.5*bh,bw,bh});
  }
  // Dimensionless dormant default widgets and contradictory display metadata
  // must not change the saved lattice of the actual HUDs.
  for(int i=0;i<20;i++)boxes.add(Converter.map("identifier","unused-"+i,"quadrant","TOP_LEFT","xPosition",(17+i*9)/640d,"yPosition",(29+i*7)/360d));
  Converter c=new Converter(new Converter.Profile(data,"arbitrary "+variant),root);
  for(Map.Entry<String,double[]>e:expected.entrySet())rect(c,e.getKey(),w,h,e.getValue());
 }
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("recovered-source");
  try{actual(args,root);
   for(int i=0;i<18;i++){int w=i%2==0?1920:2560,h=i%2==0?1080:1440;synthetic(Files.createDirectory(root.resolve("synthetic"+i)),w,h,i);}
   System.out.println("Recovered source: "+n+" independent assertions; actual Banjee and KSBA when supplied; 18 arbitrary layouts, stale/missing metadata, 16 target viewports.");
  }finally{UniversalLayoutTest.del(root);}
 }
}
