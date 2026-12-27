package studio.boloto.vatracolonies.menu;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import javax.net.ssl.SSLException;

/**
 * Sends a skin to Minecraft's own service, the same way the launcher does. The player's session token goes to that one address and nowhere
 * else: no redirects, and nothing about a failure is passed on except which kind it was, as Java's messages can quote what was sent.
 */
final class SkinUpload {
    enum Answer { DONE, SIGN_IN, WAIT, REFUSED, NO_CONNECTION, NO_ANSWER, FAILED }

    private static final URI SERVICE = URI.create("https://api.minecraftservices.com/minecraft/profile/skins");
    private static final Duration PATIENCE = Duration.ofSeconds(20);
    /** Launchers put "0" or "-" here when playing offline. */
    private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9._~+/=-]{32,}");

    private SkinUpload() {}

    /** Whether the player is signed in at all. Doesn't say if the token still works. */
    static boolean isToken(String token) {
        return token != null && TOKEN.matcher(token).matches();
    }

    /** Sends in the background. The answer comes on that same background thread. */
    static void send(String token, byte[] png, boolean slim, Consumer<Answer> then) {
        Thread thread = new Thread(() -> then.accept(post(SERVICE, token, png, slim, PATIENCE)), "Vatra skin upload");
        thread.setDaemon(true);
        thread.start();
    }

    /** Only separate from {@link #send} so it can be tried against a pretend service outside the game. */
    static Answer post(URI address, String token, byte[] png, boolean slim, Duration patience) {
        if (!isToken(token)) return Answer.SIGN_IN;
        try {
            String boundary = "vatra-" + UUID.randomUUID();
            HttpRequest request = HttpRequest.newBuilder(address).timeout(patience)
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(form(boundary, png, slim))).build();
            HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).connectTimeout(patience.dividedBy(2)).build();
            return answer(client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode());
        } catch (ConnectException | HttpConnectTimeoutException | SSLException e) {
            return Answer.NO_CONNECTION;
        } catch (IOException e) { // it may have arrived all the same
            return Answer.NO_ANSWER;
        } catch (InterruptedException | RuntimeException e) {
            return Answer.FAILED;
        }
    }

    private static Answer answer(int status) {
        if (status >= 200 && status < 300) return Answer.DONE;
        return switch (status) {
            case 401, 403 -> Answer.SIGN_IN;
            case 429 -> Answer.WAIT;
            case 400, 413 -> Answer.REFUSED;
            default -> Answer.FAILED;
        };
    }

    private static byte[] form(String boundary, byte[] png, boolean slim) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n" + (slim ? "slim" : "classic")
                + "\r\n--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\nContent-Type: image/png\r\n\r\n")
                .getBytes(StandardCharsets.US_ASCII));
        out.write(png);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.US_ASCII));
        return out.toByteArray();
    }
}
