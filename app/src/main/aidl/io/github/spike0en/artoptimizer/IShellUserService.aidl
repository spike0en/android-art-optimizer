package io.github.spike0en.artoptimizer;

interface IShellUserService {
    void destroy() = 16777114;
    String[] runCommand(String command, long timeoutMillis, int maxOutputBytes) = 1;
    void cancelRunning() = 2;
}
