import net.bytebuddy.jar.asm.*;
import java.util.*; import java.util.zip.*; import java.io.*;
public class TfItf {
  static final Map<String, Boolean> IS = new HashMap<>();
  static boolean itf(String owner) {
    if (!owner.startsWith("org/bukkit/") && !owner.startsWith("io/papermc/")) return false;
    return IS.computeIfAbsent(owner, o -> { try { return Class.forName(o.replace('/', '.'), false, TfItf.class.getClassLoader()).isInterface(); } catch (Throwable t) { return false; } });
  }
  public static void main(String[] a) throws Exception {
    int n = 0;
    try (ZipInputStream in = new ZipInputStream(new FileInputStream(a[0])); ZipOutputStream out = new ZipOutputStream(new FileOutputStream(a[1]))) {
      for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
        byte[] d = in.readAllBytes();
        if (e.getName().endsWith(".class")) {
          ClassReader cr = new ClassReader(d); ClassWriter cw = new ClassWriter(0); boolean[] ch = {false};
          cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
            public MethodVisitor visitMethod(int acc, String nm, String ds, String sg, String[] ex) {
              return new MethodVisitor(Opcodes.ASM9, super.visitMethod(acc, nm, ds, sg, ex)) {
                public void visitMethodInsn(int op, String owner, String name, String desc, boolean isItf) {
                  if (!isItf && itf(owner)) { ch[0] = true; isItf = true; if (op == Opcodes.INVOKEVIRTUAL) op = Opcodes.INVOKEINTERFACE; }
                  super.visitMethodInsn(op, owner, name, desc, isItf);
                }
              };
            }
          }, 0);
          if (ch[0]) { d = cw.toByteArray(); n++; }
        }
        out.putNextEntry(new ZipEntry(e.getName())); out.write(d); out.closeEntry();
      }
    }
    System.out.println("itf-fixed " + n + " " + IS);
  }
}
