package blcimport;
import java.nio.file.*;import java.util.*;
public final class EditorScaleTest {
 static void close(double a,double b){if(Math.abs(a-b)>.00001)throw new AssertionError(a+" != "+b);}
 public static void main(String[] a)throws Exception{
  for(double gui:new double[]{1,2,3,4})for(double physical:new double[]{1.5,2.44,3.6,5.25})close(LiveHudImport.editorScale(physical,gui)*gui,physical);
  Path root=Files.createTempDirectory("blc-solid");try{Converter c=new Converter(new Converter.Profile(Converter.map(),"test"),root);Map<String,Object> col=Converter.map("col1",0,"col2",0,"alpha",255,"rainbowSettings",Converter.map("enabled",false,"secondaryEnabled",false));Map<String,Object> src=Converter.map("mode","STATIC","color",Converter.map("red",0,"green",-24,"blue",-1,"alpha",-1),"secondaryColor",Converter.map("red",0,"green",0,"blue",0,"alpha",-1));c.setHighlightColor(col,src);close(Converter.num(col.get("col1"),0),0xff00e8ff);close(Converter.num(col.get("col2"),0),0xff00e8ff);System.out.println("Editor scale: 16 physical/viewport combinations; solid BlockHighlight endpoints passed.");}finally{Files.deleteIfExists(root.resolve("huds"));Files.deleteIfExists(root);}
 }
}
