package dev.mist;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/** A single Windows PowerShell process owns the WinRT objects while media is enabled. */
final class WindowsMedia {
    static final boolean WINDOWS = System.getProperty("os.name", "").startsWith("Windows");
    private static volatile Process process;
    private static long retryAt;
    private static BufferedReader replies;
    private static BufferedWriter commands;

    private static void start() throws IOException {
        long now = System.nanoTime();
        if (retryAt != 0 && now < retryAt)
            throw new IOException("Media bridge unavailable");
        retryAt = now + TimeUnit.SECONDS.toNanos(60);
        String script;
        try (var stream = WindowsMedia.class.getResourceAsStream("media.ps1")) {
            if (stream == null)
                throw new IOException("Missing media helper");
            script = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        Path powershell =
            Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
        var child =
            new ProcessBuilder(powershell.toString(), "-NoProfile", "-NonInteractive", "-Command", script)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
        replies = child.inputReader(StandardCharsets.UTF_8);
        commands = child.outputWriter(StandardCharsets.UTF_8);
        process = child;
    }

    static synchronized JsonObject call(String action, long micros) throws IOException, InterruptedException {
        if (process == null || !process.isAlive())
            start();
        var child = process;
        commands.write(action + " " + micros + "\n");
        commands.flush();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        while (!replies.ready()) {
            if (!child.isAlive() || System.nanoTime() > deadline) {
                child.destroyForcibly();
                throw new IOException("Windows media session unavailable");
            }
            Thread.sleep(25);
        }
        String line = replies.readLine();
        if (line == null)
            throw new EOFException();
        retryAt = 0;
        return JsonParser.parseString(line).getAsJsonObject();
    }

    static void stop() {
        var child = process;
        if (child != null && child.isAlive())
            child.destroy();
    }
}
