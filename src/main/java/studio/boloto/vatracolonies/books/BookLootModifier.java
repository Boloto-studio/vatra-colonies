package studio.boloto.vatracolonies.books;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;

import java.util.List;
import java.util.regex.Pattern;

/** Puts a skill book in some chests, preferring one the player who opens it hasn't read. "tables" is matched against the loot table's name. */
public class BookLootModifier extends LootModifier {
    public static final Codec<BookLootModifier> CODEC = RecordCodecBuilder.create(i -> codecStart(i)
            .and(Codec.STRING.fieldOf("tables").forGetter(m -> m.tables.pattern()))
            .and(Codec.STRING.optionalFieldOf("except", "").forGetter(m -> m.except))
            .and(Codec.floatRange(0, 1).fieldOf("chance").forGetter(m -> m.chance))
            .apply(i, BookLootModifier::new));

    private final Pattern tables;
    private final String except;
    private final Pattern exceptPattern;
    private final float chance;

    public BookLootModifier(LootItemCondition[] conditions, String tables, String except, float chance) {
        super(conditions);
        this.tables = Pattern.compile(tables);
        this.except = except;
        this.exceptPattern = except.isEmpty() ? null : Pattern.compile(except);
        this.chance = chance;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        String table = context.getQueriedLootTableId().toString();
        if (!tables.matcher(table).find() || exceptPattern != null && exceptPattern.matcher(table).find()) return loot;
        RandomSource random = context.getRandom();
        if (random.nextFloat() >= chance) return loot;
        List<Item> books = SkillBooks.wanted(context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof Player p ? p : null);
        loot.add(new ItemStack(books.get(random.nextInt(books.size()))));
        return loot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
