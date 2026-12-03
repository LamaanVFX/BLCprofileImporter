package blcimport;
import java.util.*;import java.nio.file.*;
public final class GeometryRegressionTest {
 static void check(boolean x,String m){if(!x)throw new AssertionError(m);}
 static void close(double a,double b,String m){check(Math.abs(a-b)<.01,m+": "+a+" != "+b);}
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("blc-geometry");try{
   Converter c=new Converter(Converter.load(Paths.get(args[0])),root);
   Map<String,Object> keys=c.keystrokeBox(c.m("keyStroke"));c.boxes.put("keystrokes",keys);Map<String,Object> hud=c.newHud(Converter.EH+"keystrokes.KeystrokesHud");c.keystrokes(hud,c.m("keyStroke"));
   check(((Number)hud.get("textColor")).intValue()==0xff00ddf4,"shared text color must equal BLC unpressed color");
   close(Converter.num(hud.get("spaceH"),0),12.0,"spacebar height ratio");
   check(Converter.num(hud.get("spaceLineW"),0)>16,"space line uses source width ratio");
   check(Converter.num(hud.get("keyGap"),0)>0&&Converter.num(hud.get("keyGap"),0)<2,"source key gap");
   Map<String,Object> b=Converter.map("quadrant","BOTTOM_RIGHT","xPosition",.9,"yPosition",.9,"width",100,"height",30,"screenWidth",1000,"screenHeight",500);
   double[] p=Converter.placeSource(b,1000,500,80,25);close(p[0],820,"right edge preserved after width change");close(p[1],425,"bottom edge preserved after height change");
   Converter.write(root.resolve("overflowanimations-1.8.9.json"),Converter.map("alwaysUsageSwing",false,"disableHurtCamera",true));
   c.applyAnimationOverrides(Converter.map("alwaysUsageSwing",true,"disableHurtCamera",false,"unknown",true));
   Map<String,Object> animation=Converter.read(root.resolve("overflowanimations-1.8.9.json"));check(Boolean.TRUE.equals(animation.get("alwaysUsageSwing"))&&Boolean.FALSE.equals(animation.get("disableHurtCamera"))&&!animation.containsKey("unknown"),"explicit override precedence and known keys");
   c.applyAnimationOverrides(Converter.map("alwaysUsageSwing",true,"disableHurtCamera",false));check(c.liveConfigs.containsKey("overflowanimations-1.8.9.json"),"unchanged overrides still stage for live reload");
   System.out.println("Source rectangle, actual Banjee keystroke geometry and shared color, and optional Old Animations override regression passed.");
  }finally{try(java.util.stream.Stream<Path> paths=Files.walk(root)){for(Path f:(Iterable<Path>)paths.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(f);}}
 }
}
