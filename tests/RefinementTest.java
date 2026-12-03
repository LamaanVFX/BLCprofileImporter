package blcimport;
import java.nio.file.*;
import java.util.*;
public final class RefinementTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void close(double a,double b,String m){check(Math.abs(a-b)<.001,m+": "+a+" != "+b);}
 static Map<String,Object> color(boolean enabled,int r,int g,int b,int a){return Converter.map("enabled",enabled,"color",Converter.map("red",r,"green",g,"blue",b,"alpha",a),"mode","STATIC");}
 static void rgba(Map<String,Object> h,String k,int r,int g,int b,int a){List<?> c=Converter.arr(Converter.value(h.get(k)));int[] want={r,g,b,a};check(c.size()==4,k);for(int i=0;i<4;i++)close(Converter.num(c.get(i),-1),want[i],k+" channel "+i);}
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("blc-refine-test");try{
   Converter c=new Converter(new Converter.Profile(Converter.map(),"synthetic"),root);
   String[] q={"TOP_LEFT","TOP_CENTER","TOP_RIGHT","MIDDLE_LEFT","MIDDLE_CENTER","MIDDLE_RIGHT","BOTTOM_LEFT","BOTTOM_CENTER","BOTTOM_RIGHT"};
   for(int i=0;i<9;i++){double x=.25+.25*(i%3),y=.25+.25*(i/3);for(double w:new double[]{960,1280,1920}){double[] xy=Converter.absolute(Converter.map("quadrant",q[i],"xPosition",x,"yPosition",y),w,w*9/16,100,30);close(xy[0],x*w-(i%3)*50,q[i]+" x");close(xy[1],y*w*9/16-(i/3)*15,q[i]+" y");}}
   double[] off=Converter.absolute(Converter.map("quadrant","BOTTOM_CENTER","xPosition",.975,"yPosition",.9861111),960,540,65,15);close(off[0],895,"right edge clamp");close(off[1],517.499994,"bottom anchor");
   Map<String,Object> keys=c.newHud(Converter.EH+"keystrokes.KeystrokesHud");
   Map<String,Object> src=Converter.map("enabled",true,"keystrokeBackgroundColor",color(true,1,2,3,-128),"keystrokeColorClicked",color(true,-1,40,50,102),"fontColor",color(true,0,-35,-12,-1),"fontColorClicked",color(false,2,3,4,100),"fadeTime",53,"spacebarThickness",3,"selectedCPSMode","SMALL","childMods",Arrays.asList(Converter.map("keyType","REGULAR","keyName","W","enabled",true),Converter.map("keyType","MOUSE","keyName","LMB","enabled",false),Converter.map("keyType","SPACEBAR","keyName","SPACE","enabled",true)));
   c.keystrokes(keys,src);rgba(keys,"unpressedBg",1,2,3,128);rgba(keys,"pressedBg",255,40,50,102);rgba(keys,"unpressedText",0,221,244,255);rgba(keys,"pressedText",2,3,4,0);check(keys.get("rows").equals(Arrays.asList("Movement","Spacebar")),"enabled key rows");close(Converter.num(keys.get("bgFadeInMs"),0),53,"fade");
   Map<String,Object> n=Converter.map("isEnabled",false,"overrideTextColor",true,"textColor",c.poly(0xff333333),"background",true,"backgroundColor",c.poly(0xff111111),"textType",1,"rounded",true,"isShowOwnNametag",false,"isHidePlayerNametagsInHiddenHud",true);
   Map<String,Object> ns=Converter.map("enabled",true,"personalTextColor",color(false,255,255,255,-1),"backgroundColor",color(false,0,0,0,64),"textShadow",false,"roundedCorners",false,"showInF1",true,"showInF5",true);
   c.nametag(n,ns);check(Boolean.FALSE.equals(n.get("overrideTextColor"))&&Boolean.FALSE.equals(n.get("background"))&&Boolean.FALSE.equals(n.get("rounded")),"nametag stale flags");close(Converter.num(n.get("textType"),-1),0,"no shadow");rgba(n,"textColor",255,255,255,255);ns.put("personalTextColor",color(true,12,34,56,78));ns.put("textShadow",true);c.nametag(n,ns);check(Boolean.TRUE.equals(n.get("overrideTextColor")),"enabled override");rgba(n,"textColor",12,34,56,78);close(Converter.num(n.get("textType"),-1),1,"shadow");
   Map<String,Object> line=Converter.map("enabled",true,"lineWidth",1,"shapeStyle","COLLISION_SHAPE","outlineType","AIR_EXPOSED","color",Converter.map("col1",0,"col2",0,"alpha",255,"rainbowSettings",Converter.map("enabled",true,"secondaryEnabled",true)));
   Map<String,Object> bh=Converter.map("enableModRendering",false,"drawVanillaOutline",true,"primary",line,"fillEnabled",false,"fillType","ALL","fillCol",Converter.map("col1",-1,"col2",0,"alpha",255,"rainbowSettings",Converter.map("enabled",true)),"secondary",Converter.map("enabled",true));
   Map<String,Object> bs=Converter.map("enabled",true,"outline",true,"outlineColor",color(true,0,0,0,-1),"fill",true,"fillColor",color(true,0,0,0,36),"thickness",6,"useBlockModels",true,"oneSideOnly",true);c.blockOverlay(bh,bs);check(Boolean.TRUE.equals(bh.get("enableModRendering"))&&Boolean.FALSE.equals(bh.get("drawVanillaOutline"))&&Boolean.TRUE.equals(bh.get("fillEnabled")),"block toggles");check("MODEL_SHAPE".equals(line.get("shapeStyle"))&&"LOOKAT".equals(line.get("outlineType")),"shape and face");close(Converter.num(line.get("lineWidth"),0),6,"width");close(Converter.num(Converter.sub(bh,"fillCol").get("alpha"),0),36,"fill alpha");check(Boolean.FALSE.equals(Converter.sub(bh,"secondary").get("enabled")),"stale extra layer");bs.put("enabled",false);c.blockOverlay(bh,bs);check(Boolean.FALSE.equals(bh.get("enableModRendering"))&&Boolean.TRUE.equals(bh.get("drawVanillaOutline")),"restore vanilla");
   System.out.println("Refinement regression passed: 27 viewport/quadrant placements, edge clamp, all four key colors, row state, contrasting nametag and BlockHighlight settings.");
  }finally{try(java.util.stream.Stream<Path> paths=Files.walk(root)){for(Path p:(Iterable<Path>)paths.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(p);}}
 }
}
