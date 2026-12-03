package blcimport;
import java.nio.file.*;
import java.util.*;
public final class LiveScaleRegressionTest {
 static void check(boolean x,String msg){if(!x)throw new AssertionError(msg);}
 static void close(double a,double b,String msg){check(Math.abs(a-b)<.001,msg+": "+a+" != "+b);}
 public static void main(String[] args)throws Exception{
  Path p=Files.createTempDirectory("blc-scale");
  try{
   Map<String,Object> gui=Converter.map("enabled",true,"hotbarScale",2,"hotbarBonusScaling",.22,"inventoryScale",2,"inventoryBonusScaling",.27);
   Converter c=new Converter(new Converter.Profile(Converter.map("guiMod",gui),"test"),p);
   Converter.write(p.resolve("betterscreens.json"),Converter.map("enabled",true,"containerScale",3,"useModernScaling",false));
   c.guiScales();check(c.liveHuds.size()==7,"all seven hotbar members must enter live queue");
   for(Object v:c.liveHuds.values()){Map<String,Object> h=Converter.obj(v);check(Converter.bool(h.get("__hotbar"),false),"hotbar marker");close(Converter.num(h.get("__physicalScale"),0),2.44,"physical scale");}
   check(Converter.num(Converter.sub(c.liveConfigs,"betterscreens.json").get("containerScale"),0)==3,"unchanged Container Scale must enter live queue");
   Map<String,Object> group=Converter.map("identifier","keystrokes","quadrant","TOP_RIGHT","xPosition",.9765625,"yPosition",.030555556,"width",344,"height",126,"screenWidth",1920,"screenHeight",1080,"boxes",Arrays.asList(Converter.map("identifier","keystrokekey-w-7","xPos",.76793426,"yPos",0,"widthPercent",.11010417,"heightPercent",.29628485),Converter.map("identifier","keystrokekey-a-8","xPos",.6459727,"yPos",.3185237,"widthPercent",.11010417,"heightPercent",.29628485),Converter.map("identifier","keystrokekey-d-10","xPos",.8898958,"yPos",.3185237,"widthPercent",.11010417,"heightPercent",.29628485),Converter.map("identifier","keystrokekey-space-13","xPos",.6449564,"yPos",.66667753,"widthPercent",.35233337,"heightPercent",.22222583),Converter.map("identifier","keystrokekey-lmb-11","xPos",0,"yPos",.7,"widthPercent",.2,"heightPercent",.3)));
   c.boxes.put("keystrokes",group);Map<String,Object> m=Converter.map("childMods",Arrays.asList(Converter.map("id",7,"keyName","W","enabled",true),Converter.map("id",8,"keyName","A","enabled",true),Converter.map("id",10,"keyName","D","enabled",true),Converter.map("id",13,"keyName","SPACE","enabled",true),Converter.map("id",11,"keyName","LMB","enabled",false)));
   Map<String,Object> box=c.keystrokeBox(m);close(Converter.num(box.get("width"),0),344*(1-.6449564),"visible key width");check(Converter.bool(box.get("__fitWidth"),false),"native measurement fit enabled");
   Map<String,Object> nt=Converter.map("isEnabled",true,"overrideTextColor",true,"textColor",c.poly(0xff000000));c.nametag(nt,Converter.map("enabled",true,"personalTextColor",Converter.map("enabled",false,"color",Converter.map("red",0,"green",0,"blue",0,"alpha",255))));check(Converter.arr(Converter.sub(nt,"textColor").get("value")).equals(Arrays.asList(255,255,255,255)),"disabled black override must reset white");
   gui.put("enabled",false);c.guiScales();for(Object v:c.liveHuds.values())check(Converter.bool(Converter.obj(v).get("useGuiScale"),false),"disabled GUIMod restores vanilla scale");check(Converter.num(Converter.sub(c.liveConfigs,"betterscreens.json").get("containerScale"),0)==-1,"disabled GUIMod resets container scale");
   System.out.println("Live queue regression: all seven members, unchanged Container Scale, disabled GUIMod, nested key bounds, and inactive black Nametag color passed.");
  }finally{try(java.util.stream.Stream<Path> paths=Files.walk(p)){for(Path f:(Iterable<Path>)paths.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(f);}}
 }
}
