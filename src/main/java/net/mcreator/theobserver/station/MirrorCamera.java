
package net.mcreator.theobserver.station;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Created exclusively by a local button press. The quota includes startup time. */
public final class MirrorCamera implements AutoCloseable {

    private static final ScheduledExecutorService timer =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "Observer mirror timeout");
                t.setDaemon(true);
                return t;
            });

    private final AtomicReference<int[]> latest =
            new AtomicReference<>();

    private final long deadline =
            System.nanoTime() + TimeUnit.SECONDS.toNanos(30);

    private volatile String status = "Ouverture de la caméra…";
    private volatile boolean closed;
    private volatile boolean received;

    private Process child;

    private static final System.Logger LOG =
            System.getLogger(MirrorCamera.class.getName());

    private ScheduledFuture<?> startup, expiry;

    public MirrorCamera(int index, boolean openCv) {

        if (index < 0 || index > 7) {
            throw new IllegalArgumentException("Camera index");
        }

        expiry = timer.schedule(
                () -> end("Aperçu terminé."),
                30,
                TimeUnit.SECONDS
        );

        startup = timer.schedule(() -> {
            if (!received) {
                end("Aucune image. Vérifie la caméra ou change de source.");
            }
        }, 10, TimeUnit.SECONDS);

        Thread thread = new Thread(
                () -> read(index, openCv),
                "Observer local mirror"
        );

        thread.setDaemon(true);
        thread.start();
    }

    private void read(int index, boolean openCv) {

        String file = openCv ? "mirror.py" : "mirror.ps1";
        String resourcePath = "/observer_tools/" + file;

        // Diagnostic de la ressource réellement chargée.

        System.err.println(
                "[Observer] RESOURCE: "
                + MirrorCamera.class.getResource(resourcePath)
        );

        var codeSource = MirrorCamera.class
                .getProtectionDomain()
                .getCodeSource();

        System.err.println(
                "[Observer] MOD: "
                + (codeSource == null
                    ? "Unknown"
                    : codeSource.getLocation())
        );

        try (InputStream resource =
                     MirrorCamera.class.getResourceAsStream(resourcePath)) {

            if (resource == null) {
                throw new FileNotFoundException(file);
            }

            String source = new String(
                    resource.readAllBytes(),
                    StandardCharsets.UTF_8
            );

            // Diagnostic du contenu réellement exécuté.

            System.err.println(
                    "[Observer] SCRIPT: " + file
            );

            System.err.println(
                    "[Observer] SCRIPT LINES: "
                    + source.lines().count()
            );

            System.err.println(
                    "[Observer] V342 PRESENT: "
                    + source.contains("MIRROR V342")
            );

            System.err.println(
                    "[Observer] SCRIPT SIZE: "
                    + source.getBytes(StandardCharsets.UTF_8).length
                    + " bytes"
            );

            List<String> command = openCv
                    ? List.of(
                        "python",
                        "-P",
                        "-c",
                        source
                    )
                    : List.of(
                        "powershell.exe",
                        "-NoLogo",
                        "-NoProfile",
                        "-NonInteractive",
                        "-EncodedCommand",
                        java.util.Base64.getEncoder().encodeToString(
                            source.getBytes(StandardCharsets.UTF_16LE)
                        )
                    );

            if (closed) {
                return;
            }

            Process process = new ProcessBuilder(command)
                    .redirectError(ProcessBuilder.Redirect.INHERIT)
                    .start();

            synchronized (this) {

                if (closed) {
                    process.destroyForcibly();
                    return;
                }

                child = process;
            }

            try (OutputStream stdin = process.getOutputStream()) {

                stdin.write(
                        (index + "\n").getBytes(
                                StandardCharsets.US_ASCII
                        )
                );

                stdin.flush();
            }

            try (var input = new DataInputStream(
                    new BufferedInputStream(process.getInputStream()))) {

                var stream = new MirrorStream(input);

                while (!closed) {

                    int[] frame = stream.read();

                    synchronized (this) {

                        if (closed) {
                            return;
                        }

                        latest.set(frame);
                        received = true;
                        status = "Caméra active · local";
                    }
                }
            }

        } catch (IOException | RuntimeException ex) {

            if (closed) {
                return;
            }

            LOG.log(
                    System.Logger.Level.WARNING,
                    "Erreur de l’aperçu caméra local",
                    ex
            );

            end(received
                    ? "Flux caméra interrompu."
                    : "Caméra indisponible. Vérifie l’autorisation et la source.");

        } finally {
            end("Aperçu terminé.");
        }
    }

    public int[] pollFrame() {
        return latest.getAndSet(null);
    }

    public boolean closed() {
        return closed;
    }

    public String status() {
        return status;
    }

    public int secondsLeft() {
        return Math.max(
                0,
                (int) Math.ceil(
                        (deadline - System.nanoTime()) / 1e9
                )
        );
    }

    private synchronized void end(String message) {

        if (closed) {
            return;
        }

        closed = true;
        status = message;
        latest.set(null);

        if (child != null) {
            child.destroyForcibly();
            child = null;
        }

        if (startup != null) {
            startup.cancel(false);
        }

        if (expiry != null) {
            expiry.cancel(false);
        }
    }

    @Override
    public void close() {
        end("Caméra coupée.");
    }
}
