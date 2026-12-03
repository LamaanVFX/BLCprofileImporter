package blcimport;
import java.nio.file.*;import java.nio.charset.StandardCharsets;import java.util.*;
public class VisualSettingsTest {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static void eq(double a,Object b){check(Math.abs(a-Converter.num(b,-999))<1e-6,"Expected "+a+", got "+b);}
 static void run(Path root,Converter.Profile p)throws Exception{
  Converter c=new Converter(p,root);c.convert();Map<String,Object> sat=Converter.sub(p.data,"colorSaturation"),anim=Converter.sub(p.data,"animations");boolean on=Converter.bool(sat.get("enabled"),false),a=Converter.bool(anim.get("enabled"),false),off=a&&Converter.bool(anim.get("noShake"),false);double str=Converter.bool(sat.get("grayScale"),false)?0:Converter.clamp(Converter.num(sat.get("saturation"),1),-1,5),mul=a?Converter.clamp(Converter.num(anim.get("shakeIntensity"),100)/100,0,100):1;
  Map<String,Object> out=Converter.read(root.resolve("colorsaturation.json"));eq(str,out.get("strength"));check(out.get("isEnabled").equals(on),"saturation toggle");eq(1,out.get("brightness"));eq(1,out.get("contrast"));eq(0,out.get("hue"));eq(str,Converter.sub(c.liveConfigs,"colorsaturation.json").get("strength"));check(Converter.sub(c.liveConfigs,"colorsaturation.json").get("isEnabled").equals(on),"live sat toggle");
  String raw=new String(Files.readAllBytes(root.resolve("betterhurtcam.toml")),StandardCharsets.UTF_8);check(raw.contains("enabled = "+!off+" # comment"),"TOML toggle "+raw);check(raw.contains("multiplier = "+mul),"TOML multiplier "+raw);check(raw.contains("heartBlink = true")&&raw.contains("type = \"YAW_BASED\""),"unrelated TOML values");
  check(Converter.sub(c.liveConfigs,"betterhurtcam.toml").get("enabled").equals(!off),"live hurtcam toggle");eq(mul,Converter.sub(c.liveConfigs,"betterhurtcam.toml").get("multiplier"));
  Map<String,Object> shake=Converter.read(root.resolve("shaketweaks.json"));for(String k:new String[]{"disableScreenDamage","disableHandDamage"}){check(shake.get(k).equals(off),k);check(Converter.sub(c.liveConfigs,"shaketweaks.json").get(k).equals(off),"live "+k);}check(Converter.read(root.resolve("overflowanimations-1.8.9.json")).get("disableHurtCamera").equals(off),"old animations hurtcam");
 }
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("blc-visual");try{
   Converter.write(root.resolve("colorsaturation.json"),Converter.map("isEnabled",true,"strength",4,"brightness",2,"contrast",2,"hue",90));
   Converter.write(root.resolve("shaketweaks.json"),Converter.map("disableScreenBobbing",false,"disableHandBobbing",false,"disableHorizontalBobbing",false,"disableHandDamage",false,"disableScreenDamage",false));
   Converter.write(root.resolve("overflowanimations-1.8.9.json"),Converter.map("modEnabled",true,"disableHurtCamera",false));
   Files.write(root.resolve("betterhurtcam.toml"),"heartBlink = true\r\nmultiplier = 1.0\r\ntype = \"YAW_BASED\"\r\nenabled = true # comment\r\n".getBytes(StandardCharsets.UTF_8));
   for(String a:args)run(root,Converter.load(Paths.get(a)));
   Map<String,Object> p=Converter.map("colorSaturation",Converter.map("enabled",true,"saturation",1.65),"animations",Converter.map("enabled",true,"noShake",false,"shakeIntensity",40));
   run(root,new Converter.Profile(p,"enabled"));run(root,new Converter.Profile(p,"unchanged"));
   p.put("colorSaturation",Converter.map("enabled",true,"saturation",2,"grayScale",Converter.map("value",true)));p.put("animations",Converter.map("enabled",true,"noShake",Converter.map("value",true),"shakeIntensity",100));run(root,new Converter.Profile(p,"gray + no shake"));
   p.clear();run(root,new Converter.Profile(p,"absent"));
   System.out.println("Visual settings: "+args.length+" actual ZIPs + 4 synthetic sequential cases passed (including unchanged replay, grayscale, hurtcam reverse/reset, TOML comments).");
  }finally{try(java.util.stream.Stream<Path> paths=Files.walk(root)){for(Path p:(Iterable<Path>)paths.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(p);}}
 }
}
