package blcimport;
import java.util.*;import java.nio.file.*;
public final class UniversalLayoutTest {
 static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 static void close(double a,double b,String msg){check(Math.abs(a-b)<.02,msg+": "+a+" != "+b);}
 static Map<String,Object> box(String q,double left,double top,double width,double height){return Converter.map("quadrant",q,"xPosition",(left+Converter.axis(q,true,left/1920)*.5*width)/1920,"yPosition",(top+Converter.axis(q,false,top/1080)*.5*height)/1080,"width",width,"height",height,"screenWidth",1920,"screenHeight",1080);}
 static void add(Map<String,Object> m,String name,Map<String,Object> b){m.put(name,Converter.map("__blcBox",b));}
 static void del(Path p)throws Exception{try(java.util.stream.Stream<Path> s=Files.walk(p)){for(Path f:(Iterable<Path>)s.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(f);}}
 public enum Edge{None,End} public enum Growth{TopLeft,Top,TopRight,Left,Center,Right,BottomLeft,Bottom,BottomRight}
 public static class FakeHud {
  private Edge x=Edge.End,y=Edge.End; public Growth growth;public float px,py,refW,refH;public boolean clear,merge;public int schema;public String group="old",target="old";
  private void setSnapEdgeX(Edge v){x=v;}private void setSnapEdgeY(Edge v){y=v;}
  public void clearAnchor(){clear=true;} public void clearMergeLink$hud(){merge=true;}
  public void setAnchorTargetId(String t){target=t;}public void setGroupPath(String v){group=v;}
  public void setSnapEdgesKeepingPosition(Edge a,Edge b){setSnapEdgeX(a);setSnapEdgeY(b);}
  public void setGrowthAnchor(Growth g){growth=g;}public void setLayoutRefW(float w){refW=w;}public void setLayoutRefH(float h){refH=h;}
  public void setAbsolutePosition(float a,float b){check(x==Edge.None&&y==Edge.None,"snap edges were not cleared");px=a;py=b;}public void setPosSchema(int v){schema=v;}
 }
 public static void main(String[] args)throws Exception{
  for(double w:new double[]{825,960,1280,1920,2560})for(double h:new double[]{450,540,720,1080,1200}){
   Map<String,Object> m=new LinkedHashMap<>();Map<String,double[]> dims=new LinkedHashMap<>();double sx=w/1920,sy=h/1080;
   add(m,"A",box("TOP_CENTER",900,6,120,30));add(m,"B",box("TOP_CENTER",900,42,120,30));add(m,"C",box("TOP_RIGHT",1750,10,160,90));add(m,"D",box("TOP_RIGHT",1750,105,160,20));add(m,"E",box("BOTTOM_LEFT",12,1040,100,25));add(m,"F",box("BOTTOM_LEFT",119,1040,100,25));add(m,"isolated",box("BOTTOM_CENTER",950,780,20,24));
   dims.put("A",new double[]{100*sx,40*sy});dims.put("B",new double[]{112*sx,27*sy});dims.put("C",new double[]{80*sx,60*sy});dims.put("D",new double[]{70*sx,20*sy});dims.put("E",new double[]{110*sx,25*sy});dims.put("F",new double[]{90*sx,25*sy});
   Map<String,double[]> p=CounterLayout.plan(m,dims,w,h,0,0);
   close(p.get("B")[1]-p.get("A")[1]-40*sy,6*sy,"FPS/CPS source gap");close(p.get("D")[1]-p.get("C")[1]-60*sy,5*sy,"key/CPS source gap");
   close(p.get("F")[0]-p.get("E")[0]-110*sx,7*sx,"horizontal gap");close(p.get("isolated")[1],780*sy,"arbitrary standalone position");
   close(p.get("C")[0]+80*sx,1910*sx,"right edge");
   FakeHud hud=new FakeHud();LiveHudImport.placeNative(FakeHud.class,hud,Converter.sub(Converter.obj(m.get("C")),"__blcBox"),(float)w,(float)h,p.get("C"));check(hud.clear&&hud.merge&&hud.group.isEmpty()&&hud.target.isEmpty()&&hud.schema==1&&hud.growth==Growth.TopRight,"native placement setup");close(hud.px,p.get("C")[0],"native placement x");close(hud.py,p.get("C")[1],"native placement y");
  }
  Map<String,Object> hotbar=Converter.map("vanillahud-hotbar.json",Converter.map("__hotbar",true,"__physicalScale",3.0));double sourceLeft=(1920-182*3)/2,sourceRight=1920-sourceLeft;
  add(hotbar,"left",box("BOTTOM_CENTER",sourceLeft-112,1040,100,25));add(hotbar,"right",box("BOTTOM_CENTER",sourceRight+10,1040,100,25));add(hotbar,"far",box("BOTTOM_LEFT",12,1040,100,25));
  Map<String,double[]> result=CounterLayout.plan(hotbar,Collections.emptyMap(),1920,1080,720,480);close(result.get("left")[0]+100,708,"hotbar left gap");close(result.get("right")[0],1210,"hotbar right gap");close(result.get("far")[0],12,"unrelated bottom HUD stays where saved");
  int profiles=0,rectangles=0;for(String arg:args){Path root=Files.createTempDirectory("blc-universal");try{
   Converter.Profile source=Converter.load(Paths.get(arg));Converter c=new Converter(source,root);Map<String,Object> before=new LinkedHashMap<>();for(Map.Entry<String,Map<String,Object>> e:c.boxes.entrySet())before.put(e.getKey(),Json.write(e.getValue()));
   Converter.write(root.resolve("shaketweaks.json"),Converter.map("disableScreenBobbing",false,"disableHandBobbing",true,"disableHorizontalBobbing",true));
   Converter.write(root.resolve("overflowanimations-1.8.9.json"),Converter.map("sneakAnimation",Converter.map("class","org.polyfrost.overflowanimations.util.enums.SneakAnimationSetting","value","V1_7"),"longerUnsneak",Converter.map("class","org.polyfrost.overflowanimations.util.enums.UnsneakSetting","value","LONG")));
   c.convert();for(String key:new String[]{"fps","cps","ping","reach display","tps","coordinates"})if(before.containsKey(key))check(before.get(key).equals(Json.write(c.boxes.get(key))),"source position modified: "+arg+" "+key);
   for(double[] vp:new double[][]{{960,540},{1280,720},{1280,800},{825,464}}){Map<String,double[]> p=CounterLayout.plan(c.liveHuds,Collections.emptyMap(),vp[0],vp[1],0,0);for(Map.Entry<String,double[]> e:p.entrySet()){Map<String,Object> b=Converter.sub(Converter.obj(c.liveHuds.get(e.getKey())),"__blcBox");double[] r=Converter.sourceRect(b,vp[0],vp[1]);close(e.getValue()[0],r[0],"source X "+arg+" "+e.getKey());close(e.getValue()[1],r[1],"source Y "+arg+" "+e.getKey());rectangles++;}}
   if(source.data.containsKey("betterframesConfig")){Map<String,Object> b=Converter.sub(source.data,"betterframesConfig");if(b.containsKey("modelBobbingOnly")){boolean v=Converter.bool(b.get("modelBobbingOnly"),false);check(v==Converter.bool(Converter.read(root.resolve("shaketweaks.json")).get("disableScreenBobbing"),!v),"bobbing");check(c.liveConfigs.containsKey("shaketweaks.json"),"bobbing live stage");}}
   Map<String,Object> anim=Converter.read(root.resolve("overflowanimations-1.8.9.json"));check("V1_8".equals(Converter.value(anim.get("sneakAnimation")))&&"MATCH_SNEAK_ANIMATION".equals(Converter.value(anim.get("longerUnsneak"))),"animation overrides");
   for(Object v:c.liveHuds.values())if((Converter.EH+"ReachHud").equals(Converter.obj(v).get("hudClass"))&&!Converter.bool(Converter.obj(v).get("hidden"),false))check("0.00".equals(Converter.obj(v).get("noHitMessage"))&&" blocks".equals(Converter.obj(v).get("suffix")),"reach zero");
   profiles++;
  }finally{del(root);}}
  System.out.println("Universal layout: 25 viewport cases, public native API mock, source hotbar adjacency, "+profiles+" profiles and "+rectangles+" exported rectangles verified.");
 }
}
