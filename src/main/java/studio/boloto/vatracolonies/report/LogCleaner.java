package studio.boloto.vatracolonies.report;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Takes private things out of a log before it leaves the computer. When in doubt it removes too much.
 * Java's own crash files copy the command line, and that can hold the sign-in token, so those lines go completely.
 */
final class LogCleaner {
    private static final Pattern DROP = Pattern.compile("(?i)\\[CHAT]|^\\s*(Command Line|java_command|jvm_args|java_class_path \\(initial\\)|Launcher Type|Host)\\s*:|access_?token|session_?id|client_?secret|authorization:|password"
            + "|^\\s*(PATH|USER|USERNAME|LOGNAME|HOME|HOMEPATH|USERPROFILE|HOSTNAME|COMPUTERNAME|USERDOMAIN|JAVA_TOOL_OPTIONS|_JAVA_OPTIONS|DISPLAY|SHELL|LD_LIBRARY_PATH)=");
    private static final Pattern CHAT = Pattern.compile("(?i)(issued server command|<[^<>\\s]{1,40}> )");
    private static final Pattern TOKEN = Pattern.compile("eyJ[\\w-]{8,}(\\.[\\w-]*)*|\\b(ghp|gho|github_pat|glpat)[-_]\\w+|\\b[0-9a-fA-F]{40,}\\b");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)*\\.[A-Za-z]{2,}(?![\\w.]*[:(])");
    private static final Pattern IP4 = Pattern.compile("(?<![\\w.+-])((25[0-5]|2[0-4]\\d|1?\\d?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1?\\d?\\d)(?![\\w.+-])(:\\d+)?");
    /** Mod lists: versions with four parts look just like addresses. */
    private static final Pattern VERSION = Pattern.compile("(?i)\\|\\s*(DONE|SIDED|COMMON|LOAD|CONSTR|NONE|ERROR|ENQUEUE|VALIDATE)|\\bversion\\b|\\.jar\\b.*\\|");
    private static final Pattern IP6 = Pattern.compile("(?i)(?<![\\w:.])(?=[0-9a-f:]*:[0-9a-f:]*:[0-9a-f:]*)(?=[0-9a-f:]*([a-f\\d]{3,}|::))([0-9a-f]{0,4}:){3,7}[0-9a-f]{0,4}(%\\w+)?(?![\\w:.])");
    private static final Pattern CONNECT = Pattern.compile("(?i)(connecting to |connect to |disconnected from |server address:? |resolv\\w+ (?:host )?)[^\\s,]+(,? ?\\d{2,5})?");
    private static final Pattern HOME = Pattern.compile("(?i)([\\\\/](?:home|users|documents and settings)[\\\\/]+)[^\\\\/:*?\"<>|\\r\\n]+(?=[\\\\/])|([\\\\/](?:home|users)[\\\\/]+)[^\\\\/\\s:*?\"<>|,;)\\]]+");

    private final List<Pattern> names = new ArrayList<>();

    /** @param secrets names to take out: the computer's user, the player and the player's id */
    LogCleaner(String... secrets) {
        for (String secret : secrets) {
            if (secret != null && secret.trim().length() >= 3) names.add(Pattern.compile("(?iu)(?:(?<![\\p{L}\\p{N}])|(?<=lwjgl|libgdx))" + Pattern.quote(secret.trim()) + "(?![\\p{L}\\p{N}])"));
        }
    }

    /** @return the cleaned line, or null when nothing of it may stay */
    String line(String line) {
        if (DROP.matcher(line).find() || CHAT.matcher(line).find()) return null;
        line = replace(HOME, line, m -> (m.group(1) != null ? m.group(1) : m.group(2)) + "someone");
        line = replace(CONNECT, line, m -> m.group(1) + "(address)");
        line = TOKEN.matcher(line).replaceAll("(removed)");
        line = EMAIL.matcher(line).replaceAll("(e-mail)");
        if (!VERSION.matcher(line).find()) line = IP4.matcher(line).replaceAll("(address)");
        line = IP6.matcher(line).replaceAll("(address)");
        for (Pattern name : names) line = name.matcher(line).replaceAll("(name)");
        return line.length() > 2000 ? line.substring(0, 2000) + " (cut)" : line;
    }

    String text(List<String> lines) {
        StringBuilder out = new StringBuilder();
        for (String line : lines) {
            String clean = line(line);
            if (clean != null) out.append(clean).append('\n');
        }
        return out.toString();
    }

    private static String replace(Pattern pattern, String line, java.util.function.Function<Matcher, String> with) {
        return pattern.matcher(line).replaceAll(m -> Matcher.quoteReplacement(with.apply((Matcher) m)));
    }
}
