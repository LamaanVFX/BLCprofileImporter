package blcimport;
import java.nio.file.*;
public final class ArchiveTest {
 public static void main(String[] a)throws Exception {
  java.util.List<Converter.Profile> p=Converter.loadAll(Paths.get(a[0]));
  if(p.size()!=2||!p.get(0).name.equals("First")||!p.get(1).name.equals("Second"))throw new AssertionError("multi-profile discovery failed");
  System.out.println("Multi-profile discovery passed");
 }
}
