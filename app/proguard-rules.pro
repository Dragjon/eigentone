# Started in their own processes by name, as the shell, so R8 can't see that they're used.
-keep class io.github.dragjon.eigentone.engine.MonoUserService { <init>(...); }
-keep class io.github.dragjon.eigentone.shell.ShellMain { public static void main(java.lang.String[]); }
# Attached to Eigentone's own process by the shell helper with am instrument, by name.
-keep class io.github.dragjon.eigentone.shell.StageHost { <init>(); }
