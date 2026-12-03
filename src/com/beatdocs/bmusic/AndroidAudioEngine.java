package com.beatdocs.bmusic;

import android.content.Context;
import android.system.Os;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.zip.*;

/** Installs the signed APK's data files privately. Executables run from nativeLibraryDir. */
final class AndroidAudioEngine {
    private static File ready;

    static synchronized File prepare(Context context) throws Exception {
        if (ready != null) return ready;
        File base = new File(context.getNoBackupFilesDir(), "native-audio");
        Files.createDirectories(base.toPath());
        String revision;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                context.getAssets().open("native_audio/revision"), StandardCharsets.US_ASCII))) {
            revision = r.readLine();
        }
        if (revision == null || !revision.matches("[0-9a-f]{64}")) throw new IOException("Motor de audio incompleto.");
        File target = new File(base, revision);
        if (!target.isDirectory()) {
            if (base.getUsableSpace() < 180L*1024*1024) throw new IOException("Libera al menos 180 MB para preparar el motor de audio.");
            File stage = Files.createTempDirectory(base.toPath(), "instalando-").toFile();
            try {
                try (ZipInputStream in = new ZipInputStream(new BufferedInputStream(context.getAssets().open("native_audio/engine.zip")))) {
                    ZipEntry entry;
                    while ((entry = in.getNextEntry()) != null) {
                        check();
                        File dest = inside(stage, entry.getName());
                        Files.createDirectories(dest.toPath().getParent());
                        Files.copy(in, dest.toPath());
                    }
                }
                JSONObject links = new JSONObject(new String(Files.readAllBytes(new File(stage,"links.json").toPath()), StandardCharsets.UTF_8));
                for (Iterator<String> it = links.keys(); it.hasNext();) {
                    String key = it.next();
                    File link = inside(stage, key);
                    String relative = links.getString(key);
                    inside(stage, new File(key).getParent() + "/" + relative);
                    Os.symlink(relative, link.getPath());
                }
                Files.move(stage.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE);
            } finally { clean(stage); }
        }
        File[] old = base.listFiles();
        if (old != null) for (File folder : old) if (!folder.equals(target)) clean(folder);
        ready = target;
        return target;
    }

    private static File inside(File root, String relative) throws IOException {
        File path = new File(root, relative);
        if (!path.getCanonicalPath().startsWith(root.getCanonicalPath()+File.separator))
            throw new IOException("Ruta no válida en el motor.");
        return path;
    }

    static void check() throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
    }

    static void clean(File file) {
        if (!file.exists()) return;
        try {
            Files.walkFileTree(file.toPath(), new SimpleFileVisitor<Path>() {
                public FileVisitResult visitFile(Path p, BasicFileAttributes attrs) throws IOException {
                    Files.delete(p); return FileVisitResult.CONTINUE;
                }
                public FileVisitResult postVisitDirectory(Path p, IOException error) throws IOException {
                    if (error != null) throw error;
                    Files.delete(p); return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException ignored) {}
    }

    static ProcessBuilder command(Context context, File engine, File job, String executable, List<String> args) {
        File bin = new File(context.getApplicationInfo().nativeLibraryDir);
        List<String> command = new ArrayList<>();
        command.add(new File(bin, executable).getPath());
        command.addAll(args);
        ProcessBuilder b = new ProcessBuilder(command).directory(job).redirectErrorStream(true);
        b.environment().put("PYTHONHOME", new File(engine,"python/usr").getPath());
        b.environment().put("PYTHONPATH", new File(engine,"modules").getPath());
        b.environment().put("PYTHONDONTWRITEBYTECODE", "1");
        b.environment().put("SSL_CERT_FILE", new File(engine,"python/usr/etc/tls/cert.pem").getPath());
        String py = new File(engine,"python/usr/lib").getPath(), ff = new File(engine,"ffmpeg/usr/lib").getPath();
        b.environment().put("LD_LIBRARY_PATH", executable.equals("libffmpeg.so") ? ff+":"+py : py+":"+ff);
        b.environment().put("HOME", job.getPath());
        b.environment().put("TMPDIR", job.getPath());
        return b;
    }
}
