# Add library-specific keep rules only when required.
# Keep Shizuku UserService entry point instantiated reflectively in the shell process.
-keep class io.github.spike0en.artoptimizer.ShizukuShellService { public <init>(...); }
-keep class io.github.spike0en.artoptimizer.IShellUserService$Stub { *; }
