package studio.boloto.vatracolonies.plans;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** What can be built, in the order of the building window. Made by drafts/building-style/catalogue.py and list.py. */
public record Catalogue(List<String> styles, List<Category> categories) {
    public record Category(String name, String icon, String note, List<Building> buildings) {}

    /** @param hut the block it is built around, or empty; @param many whether it is a collection of small pieces */
    public record Building(String name, String icon, String hut, boolean many, List<Plan> plans) {
        public List<Plan> in(int style) {
            return plans.stream().filter(p -> p.style == style).toList();
        }
    }

    /**
     * @param pack the style's name for the city mod; @param of the variant's name; @param path the file without its level
     * @param levels the levels there are, or just 0; @param wood what it starts with; @param later level and wood, where that changes
     */
    public record Plan(int style, String pack, String of, String name, String path, List<Integer> levels, String wood, List<List<Object>> later) {
        public String file(int level) {
            return path + (levels.get(0) == 0 ? "" : level) + ".blueprint";
        }
    }

    private static Catalogue read;

    public static synchronized Catalogue get() {
        if (read == null) {
            try (var in = new InputStreamReader(Catalogue.class.getResourceAsStream("/vatra_plans/catalogue.json"), StandardCharsets.UTF_8)) {
                read = new Gson().fromJson(in, Catalogue.class);
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
        return read;
    }
}
