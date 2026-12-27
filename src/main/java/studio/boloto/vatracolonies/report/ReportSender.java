package studio.boloto.vatracolonies.report;

import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

/** Sends reports from a thread of its own. What can't be sent waits in the vatra-reports folder for the next start. */
final class ReportSender {
    /** number: what the report is called, or 0 when it wasn't sent. */
    record Answer(int number, Outcome outcome) {}

    enum Outcome { SENT, SAVED, REFUSED, FAILED }

    static final Path FOLDER = FMLPaths.GAMEDIR.get().resolve("vatra-reports");
    private static final Logger LOG = LogUtils.getLogger();
    private static final int MOST_WAITING = 10;
    private static final ExecutorService THREAD = Executors.newSingleThreadExecutor(job -> {
        Thread thread = new Thread(job, "Vatra bug reports");
        thread.setDaemon(true);
        return thread;
    });

    private ReportSender() {}

    static void run(Runnable job) {
        THREAD.execute(job);
    }

    /** Not on the game's own thread. */
    static Answer send(String report) {
        Answer answer = post(report);
        if (answer.outcome != Outcome.SAVED) return answer;
        try {
            Files.createDirectories(FOLDER);
            List<Path> waiting = waiting();
            for (int i = 0; i <= waiting.size() - MOST_WAITING; i++) Files.delete(waiting.get(i));
            Files.writeString(FOLDER.resolve(System.currentTimeMillis() + ".json"), report);
            return answer;
        } catch (IOException e) {
            LOG.warn("Couldn't save the bug report", e);
            return new Answer(0, Outcome.FAILED);
        }
    }

    /** Tries the reports that are still waiting, and stops at the first that can't be sent. */
    static void sendWaiting() {
        try {
            for (Path file : waiting()) {
                if (post(Files.readString(file)).outcome == Outcome.SAVED) return;
                Files.delete(file);
            }
        } catch (IOException e) {
            LOG.warn("Couldn't go through the waiting bug reports", e);
        }
    }

    private static List<Path> waiting() throws IOException {
        if (!Files.isDirectory(FOLDER)) return List.of();
        try (Stream<Path> files = Files.list(FOLDER)) {
            return files.filter(file -> file.getFileName().toString().matches("\\d+\\.json")).sorted().toList();
        }
    }

    private static Answer post(String report) {
        String address = ReportConfig.address();
        if (address.isEmpty()) return new Answer(0, Outcome.SAVED);
        try {
            ByteArrayOutputStream packed = new ByteArrayOutputStream();
            try (GZIPOutputStream out = new GZIPOutputStream(packed)) {
                out.write(report.getBytes(StandardCharsets.UTF_8));
            }
            HttpRequest request = HttpRequest.newBuilder(URI.create(address)).timeout(Duration.ofSeconds(30)).header("Content-Type", "application/json")
                    .header("Content-Encoding", "gzip").header("User-Agent", "Vatra").POST(HttpRequest.BodyPublishers.ofByteArray(packed.toByteArray())).build();
            HttpResponse<String> answer = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build().send(request, HttpResponse.BodyHandlers.ofString());
            if (answer.statusCode() == 200) return new Answer(JsonParser.parseString(answer.body()).getAsJsonObject().get("number").getAsInt(), Outcome.SENT);
            LOG.warn("The bug report wasn't taken: {}", answer.statusCode());
            // 4xx means this report will never be taken, except "too many, try later"
            boolean never = answer.statusCode() / 100 == 4 && answer.statusCode() != 429 && answer.statusCode() != 404;
            return new Answer(0, never ? Outcome.REFUSED : Outcome.SAVED);
        } catch (IOException | RuntimeException e) {
            LOG.warn("Couldn't send the bug report: {}", e.toString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return new Answer(0, Outcome.SAVED);
    }
}
